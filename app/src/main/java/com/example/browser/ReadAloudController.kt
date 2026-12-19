package com.example.browser

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class ReadAloudState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isEngineReady: Boolean = false,
    val title: String = "",
    val paragraphs: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val speechRate: Float = 1.0f,
    val errorMessage: String? = null,
) {
    val currentText: String
        get() = paragraphs.getOrNull(currentIndex).orEmpty()

    val progressFraction: Float
        get() = if (paragraphs.isEmpty()) 0f else ((currentIndex + 1).toFloat() / paragraphs.size).coerceIn(0f, 1f)
}

/**
 * On-device Read Aloud controller backed by Android's built-in TextToSpeech engine.
 * Requires zero cloud APIs or microphone permissions.
 */
class ReadAloudController(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var pendingStart = false

    private val _state = MutableStateFlow(ReadAloudState())
    val state: StateFlow<ReadAloudState> = _state.asStateFlow()

    private fun ensureEngine() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                initialized = true
                tts?.language = Locale.getDefault()
                tts?.setSpeechRate(_state.value.speechRate)
                tts?.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.update { it.copy(isPlaying = true, errorMessage = null) }
                        }

                        override fun onDone(utteranceId: String?) {
                            val current = _state.value
                            if (!current.isActive || !current.isPlaying) return
                            val nextIdx = current.currentIndex + 1
                            if (nextIdx < current.paragraphs.size) {
                                _state.update { it.copy(currentIndex = nextIdx) }
                                speakCurrentParagraph()
                            } else {
                                _state.update { it.copy(isPlaying = false, currentIndex = 0) }
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(utteranceId: String?) {
                            _state.update { it.copy(isPlaying = false, errorMessage = "Speech playback interrupted") }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _state.update { it.copy(isPlaying = false, errorMessage = "Speech playback interrupted") }
                        }
                    },
                )
                _state.update { it.copy(isEngineReady = true, errorMessage = null) }
                if (pendingStart && _state.value.isActive) {
                    pendingStart = false
                    speakCurrentParagraph()
                }
            } else {
                _state.update {
                    it.copy(
                        isEngineReady = false,
                        isPlaying = false,
                        errorMessage = "Device Text-to-Speech engine unavailable",
                    )
                }
            }
        }
    }

    fun start(title: String, paragraphs: List<String>) {
        val cleaned = paragraphs.map { it.trim() }.filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return
        ensureEngine()
        _state.update {
            it.copy(
                isActive = true,
                isPlaying = true,
                title = title.ifBlank { "Webpage" },
                paragraphs = cleaned,
                currentIndex = 0,
                errorMessage = null,
            )
        }
        if (initialized) {
            speakCurrentParagraph()
        } else {
            pendingStart = true
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        if (current.isPlaying) {
            tts?.stop()
            _state.update { it.copy(isPlaying = false) }
        } else {
            _state.update { it.copy(isPlaying = true, errorMessage = null) }
            speakCurrentParagraph()
        }
    }

    fun next() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        val nextIdx = (current.currentIndex + 1).coerceAtMost(current.paragraphs.lastIndex)
        _state.update { it.copy(currentIndex = nextIdx, isPlaying = true) }
        speakCurrentParagraph()
    }

    fun previous() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        val prevIdx = (current.currentIndex - 1).coerceAtLeast(0)
        _state.update { it.copy(currentIndex = prevIdx, isPlaying = true) }
        speakCurrentParagraph()
    }

    fun cycleSpeed() {
        val rates = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f)
        val currentRate = _state.value.speechRate
        val idx = rates.indexOfFirst { kotlin.math.abs(it - currentRate) < 0.05f }
        val nextRate = rates[(idx + 1) % rates.size]
        setSpeed(nextRate)
    }

    fun setSpeed(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.5f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
        if (_state.value.isActive && _state.value.isPlaying) {
            speakCurrentParagraph()
        }
    }

    fun stop() {
        pendingStart = false
        tts?.stop()
        _state.update {
            it.copy(
                isActive = false,
                isPlaying = false,
                paragraphs = emptyList(),
                currentIndex = 0,
                errorMessage = null,
            )
        }
    }

    fun shutdown() {
        pendingStart = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        initialized = false
    }

    private fun speakCurrentParagraph() {
        val current = _state.value
        val text = current.paragraphs.getOrNull(current.currentIndex)?.take(3500) ?: return
        val engine = tts ?: return
        if (!initialized) {
            pendingStart = true
            return
        }
        engine.setSpeechRate(current.speechRate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "oxide_tts_${current.currentIndex}")
    }
}
