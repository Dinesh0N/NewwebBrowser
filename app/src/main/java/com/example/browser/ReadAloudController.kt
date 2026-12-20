package com.example.browser

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class ReadAloudState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isEngineReady: Boolean = false,
    val isExpanded: Boolean = false,
    val title: String = "",
    val paragraphs: List<String> = emptyList(),
    val currentIndex: Int = 0,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val languageTag: String = "auto",
    val detectedPageLang: String = "",
    val errorMessage: String? = null,
) {
    val currentText: String
        get() = paragraphs.getOrNull(currentIndex).orEmpty()

    val progressFraction: Float
        get() = if (paragraphs.isEmpty()) 0f else ((currentIndex + 1).toFloat() / paragraphs.size).coerceIn(0f, 1f)

    val estimatedMinutesLeft: Int
        get() {
            if (paragraphs.isEmpty()) return 0
            val remainingWords = paragraphs.drop(currentIndex)
                .sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            val wpm = (165f * speechRate).coerceAtLeast(80f)
            return kotlin.math.ceil(remainingWords / wpm).toInt().coerceAtLeast(1)
        }
}

/**
 * Upgraded on-device Read Aloud controller backed by Android's built-in TextToSpeech engine.
 * Fixes OEM thread-race issues via main-thread dispatch + atomic session tokens,
 * splits long paragraphs into sentence-safe chunks, and supports pitch, speed,
 * seek-to-paragraph, and automatic page-language locale matching with graceful fallback.
 */
class ReadAloudController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val utteranceToken = AtomicLong(0L)

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var pendingStart = false

    private val _state = MutableStateFlow(ReadAloudState())
    val state: StateFlow<ReadAloudState> = _state.asStateFlow()

    private fun ensureEngine() {
        if (tts != null) return
        tts = TextToSpeech(appContext) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    initialized = true
                    applyBestLocale(_state.value.languageTag, _state.value.detectedPageLang)
                    tts?.setSpeechRate(_state.value.speechRate)
                    tts?.setPitch(_state.value.speechPitch)
                    tts?.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                val expectedPrefix = "oxide_${utteranceToken.get()}_"
                                if (utteranceId?.startsWith(expectedPrefix) != true) return
                                mainHandler.post {
                                    _state.update { it.copy(isPlaying = true, errorMessage = null) }
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                val expectedPrefix = "oxide_${utteranceToken.get()}_"
                                if (utteranceId?.startsWith(expectedPrefix) != true) return
                                mainHandler.post {
                                    val current = _state.value
                                    if (!current.isActive || !current.isPlaying) return@post
                                    val nextIdx = current.currentIndex + 1
                                    if (nextIdx < current.paragraphs.size) {
                                        _state.update { it.copy(currentIndex = nextIdx) }
                                        speakCurrentChunk()
                                    } else {
                                        _state.update { it.copy(isPlaying = false, currentIndex = 0) }
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Android API")
                            override fun onError(utteranceId: String?) {
                                handleTtsError(utteranceId)
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                handleTtsError(utteranceId)
                            }
                        },
                    )
                    _state.update { it.copy(isEngineReady = true, errorMessage = null) }
                    if (pendingStart && _state.value.isActive) {
                        pendingStart = false
                        speakCurrentChunk()
                    }
                } else {
                    _state.update {
                        it.copy(
                            isEngineReady = false,
                            isPlaying = false,
                            errorMessage = "Device Text-to-Speech engine unavailable. Check Android TTS settings.",
                        )
                    }
                }
            }
        }
    }

    private fun handleTtsError(utteranceId: String?) {
        val expectedPrefix = "oxide_${utteranceToken.get()}_"
        if (utteranceId != null && !utteranceId.startsWith(expectedPrefix)) return
        mainHandler.post {
            _state.update { it.copy(isPlaying = false, errorMessage = "Speech interrupted — tap Play to retry") }
        }
    }

    fun start(title: String, paragraphs: List<String>, pageLang: String = "") {
        val chunks = splitIntoSpeakableChunks(paragraphs)
        if (chunks.isEmpty()) return
        ensureEngine()
        val detected = pageLang.trim()
        _state.update {
            it.copy(
                isActive = true,
                isPlaying = true,
                title = title.ifBlank { "Webpage" },
                paragraphs = chunks,
                currentIndex = 0,
                detectedPageLang = detected,
                errorMessage = null,
            )
        }
        if (initialized) {
            applyBestLocale(_state.value.languageTag, detected)
            speakCurrentChunk()
        } else {
            pendingStart = true
        }
    }

    fun toggleExpanded() {
        _state.update { it.copy(isExpanded = !it.isExpanded) }
    }

    fun togglePlayPause() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        if (current.isPlaying) {
            utteranceToken.incrementAndGet()
            tts?.stop()
            _state.update { it.copy(isPlaying = false) }
        } else {
            _state.update { it.copy(isPlaying = true, errorMessage = null) }
            speakCurrentChunk()
        }
    }

    fun seekTo(index: Int) {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        val clamped = index.coerceIn(0, current.paragraphs.lastIndex)
        _state.update { it.copy(currentIndex = clamped, isPlaying = true, errorMessage = null) }
        speakCurrentChunk()
    }

    fun next() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        val nextIdx = (current.currentIndex + 1).coerceAtMost(current.paragraphs.lastIndex)
        seekTo(nextIdx)
    }

    fun previous() {
        val current = _state.value
        if (!current.isActive || current.paragraphs.isEmpty()) return
        val prevIdx = (current.currentIndex - 1).coerceAtLeast(0)
        seekTo(prevIdx)
    }

    fun cycleSpeed() {
        val rates = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        val currentRate = _state.value.speechRate
        val idx = rates.indexOfFirst { kotlin.math.abs(it - currentRate) < 0.05f }
        setSpeed(rates[(idx + 1) % rates.size])
    }

    fun setSpeed(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.5f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
        if (_state.value.isActive && _state.value.isPlaying) {
            speakCurrentChunk()
        }
    }

    fun cyclePitch() {
        val pitches = listOf(0.85f, 1.0f, 1.15f)
        val currentPitch = _state.value.speechPitch
        val idx = pitches.indexOfFirst { kotlin.math.abs(it - currentPitch) < 0.05f }
        val nextPitch = pitches[(idx + 1) % pitches.size]
        tts?.setPitch(nextPitch)
        _state.update { it.copy(speechPitch = nextPitch) }
        if (_state.value.isActive && _state.value.isPlaying) {
            speakCurrentChunk()
        }
    }

    fun setLanguage(langTag: String) {
        _state.update { it.copy(languageTag = langTag, errorMessage = null) }
        if (initialized) {
            applyBestLocale(langTag, _state.value.detectedPageLang)
            if (_state.value.isActive && _state.value.isPlaying) {
                speakCurrentChunk()
            }
        }
    }

    fun stop() {
        pendingStart = false
        utteranceToken.incrementAndGet()
        tts?.stop()
        _state.update {
            it.copy(
                isActive = false,
                isPlaying = false,
                isExpanded = false,
                paragraphs = emptyList(),
                currentIndex = 0,
                errorMessage = null,
            )
        }
    }

    fun shutdown() {
        pendingStart = false
        utteranceToken.incrementAndGet()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        initialized = false
    }

    private fun applyBestLocale(selectedTag: String, pageLang: String) {
        val engine = tts ?: return
        val candidates = buildList {
            if (selectedTag.isNotBlank() && selectedTag != "auto") {
                add(Locale.forLanguageTag(selectedTag))
            }
            if (pageLang.isNotBlank()) {
                add(Locale.forLanguageTag(pageLang))
            }
            add(Locale.getDefault())
            add(Locale.US)
            add(Locale.ENGLISH)
        }
        for (locale in candidates) {
            val avail = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = locale
                return
            }
        }
    }

    private fun speakCurrentChunk() {
        val current = _state.value
        val text = current.paragraphs.getOrNull(current.currentIndex)?.take(2400) ?: return
        val engine = tts ?: return
        if (!initialized) {
            pendingStart = true
            return
        }
        val token = utteranceToken.incrementAndGet()
        engine.setSpeechRate(current.speechRate)
        engine.setPitch(current.speechPitch)
        val result = engine.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "oxide_${token}_${current.currentIndex}",
        )
        if (result == TextToSpeech.ERROR) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = "Could not start speech — tap Play to retry",
                )
            }
        }
    }

    companion object {
        /**
         * Splits long paragraphs into sentence-safe chunks (<= 650 chars) so TTS starts
         * immediately without engine buffer timeouts and paragraph progress stays crisp.
         */
        fun splitIntoSpeakableChunks(paragraphs: List<String>, maxChars: Int = 650): List<String> {
            val out = mutableListOf<String>()
            for (raw in paragraphs) {
                val cleaned = raw.replace(Regex("\\s+"), " ").trim()
                if (cleaned.length < 2) continue
                if (cleaned.length <= maxChars) {
                    out.add(cleaned)
                    continue
                }
                val sentences = cleaned.split(Regex("(?<=[.!?।。！？])\\s+"))
                val buf = StringBuilder()
                for (sentence in sentences) {
                    if (sentence.isBlank()) continue
                    if (buf.isNotEmpty() && buf.length + 1 + sentence.length > maxChars) {
                        out.add(buf.toString().trim())
                        buf.clear()
                    }
                    if (sentence.length > maxChars) {
                        var start = 0
                        while (start < sentence.length) {
                            val end = (start + maxChars).coerceAtMost(sentence.length)
                            out.add(sentence.substring(start, end).trim())
                            start = end
                        }
                    } else {
                        if (buf.isNotEmpty()) buf.append(' ')
                        buf.append(sentence)
                    }
                }
                if (buf.isNotEmpty()) {
                    out.add(buf.toString().trim())
                }
            }
            return out
        }
    }
}
