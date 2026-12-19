package com.example.workbench

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BrowserDatabase
import com.example.data.BrowserPreferences
import com.example.data.BrowserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WorkbenchTab(val label: String) {
    ROADMAP("Roadmap"),
    PARITY_LAB("Parity Lab"),
    BLUEPRINTS("Blueprints"),
}

enum class PhaseFilter(val label: String) {
    ALL("All Phases"),
    PHASE_1("Phase 1: //url"),
    REMAINING("Phases 2–5"),
}

data class WorkbenchUiState(
    val selectedTab: WorkbenchTab = WorkbenchTab.ROADMAP,
    val phaseFilter: PhaseFilter = PhaseFilter.ALL,
    val expandedPhaseIds: Set<String> = setOf("phase_1_url"),
    val urlInput: String = "HTTPS://WWW.RUST-LANG.ORG:443/a/b/../learn?lang=rust#top",
    val baseUrlInput: String = "",
    val liveParseResult: ParsedUrlResult = UrlCanonicalizer.parse(
        "HTTPS://WWW.RUST-LANG.ORG:443/a/b/../learn?lang=rust#top",
    ),
    val parityResults: List<ParityTestResult> = emptyList(),
    val isRunningSuite: Boolean = false,
    val selectedBlueprintId: String = MigrationCatalog.blueprints.first().id,
) {
    val passedParityCount: Int get() = parityResults.count { it.passed }
    val totalParityCount: Int get() = parityResults.size
}

class WorkbenchViewModel(application: Application) : AndroidViewModel(application) {
    private val database = BrowserDatabase.getInstance(application)
    private val repository = BrowserRepository(
        bookmarkDao = database.bookmarkDao(),
        historyDao = database.historyDao(),
        tabSnapshotDao = database.tabSnapshotDao(),
        migrationProgressDao = database.migrationProgressDao(),
        downloadDao = database.downloadDao(),
        pinnedShortcutDao = database.pinnedShortcutDao(),
        offlinePageDao = database.offlinePageDao(),
        preferences = BrowserPreferences(application),
    )

    val completedStepIds: StateFlow<Set<String>> = repository.migrationProgress
        .map { rows -> rows.filter { it.completed }.map { it.stepId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private val _uiState = MutableStateFlow(WorkbenchUiState())
    val uiState: StateFlow<WorkbenchUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    fun selectTab(tab: WorkbenchTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectPhaseFilter(filter: PhaseFilter) {
        _uiState.update { it.copy(phaseFilter = filter) }
    }

    fun togglePhaseExpanded(phaseId: String) {
        _uiState.update { state ->
            val next = if (phaseId in state.expandedPhaseIds) {
                state.expandedPhaseIds - phaseId
            } else {
                state.expandedPhaseIds + phaseId
            }
            state.copy(expandedPhaseIds = next)
        }
    }

    fun toggleStepCompleted(stepId: String) {
        val currentlyDone = stepId in completedStepIds.value
        viewModelScope.launch {
            repository.setMigrationStepCompleted(stepId, !currentlyDone)
        }
    }

    fun resetMigrationProgress() {
        viewModelScope.launch {
            repository.resetMigrationProgress()
            _messages.tryEmit("Migration progress reset")
        }
    }

    fun updateUrlInput(value: String) {
        _uiState.update { state ->
            state.copy(
                urlInput = value,
                liveParseResult = UrlCanonicalizer.parse(
                    rawInput = value,
                    baseUrl = state.baseUrlInput.ifBlank { null },
                ),
            )
        }
    }

    fun updateBaseUrlInput(value: String) {
        _uiState.update { state ->
            state.copy(
                baseUrlInput = value,
                liveParseResult = UrlCanonicalizer.parse(
                    rawInput = state.urlInput,
                    baseUrl = value.ifBlank { null },
                ),
            )
        }
    }

    fun inspectUrl(url: String, baseUrl: String = "") {
        _uiState.update {
            it.copy(
                selectedTab = WorkbenchTab.PARITY_LAB,
                urlInput = url,
                baseUrlInput = baseUrl,
                liveParseResult = UrlCanonicalizer.parse(
                    rawInput = url,
                    baseUrl = baseUrl.ifBlank { null },
                ),
            )
        }
    }

    fun runParitySuite() {
        if (_uiState.value.isRunningSuite) return
        _uiState.update { it.copy(isRunningSuite = true) }
        viewModelScope.launch {
            val results = withContext(Dispatchers.Default) {
                UrlParitySuite.runAll()
            }
            _uiState.update {
                it.copy(
                    parityResults = results,
                    isRunningSuite = false,
                )
            }
            val passed = results.count { it.passed }
            _messages.tryEmit("Parity suite finished: $passed/${results.size} passed")
        }
    }

    fun selectBlueprint(id: String) {
        _uiState.update { it.copy(selectedBlueprintId = id) }
    }

    fun notifyMessage(message: String) {
        _messages.tryEmit(message)
    }
}
