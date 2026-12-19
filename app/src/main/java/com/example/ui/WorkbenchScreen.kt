package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.workbench.MigrationCatalog
import com.example.workbench.MigrationPhaseDef
import com.example.workbench.PhaseFilter
import com.example.workbench.SafetyRisk
import com.example.workbench.WorkbenchTab
import com.example.workbench.WorkbenchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkbenchScreen(
    workbenchViewModel: WorkbenchViewModel,
    activeBrowserUrl: String,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val uiState by workbenchViewModel.uiState.collectAsStateWithLifecycle()
    val completedStepIds by workbenchViewModel.completedStepIds.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(workbenchViewModel.messages) {
        workbenchViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("workbench_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.workbench_title),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.workbench_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        if (completedStepIds.isNotEmpty() && uiState.selectedTab == WorkbenchTab.ROADMAP) {
                            IconButton(
                                onClick = { showResetDialog = true },
                                modifier = Modifier.testTag("workbench_reset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = stringResource(R.string.cd_reset_progress),
                                )
                            }
                        }
                    },
                )
                PrimaryTabRow(
                    selectedTabIndex = uiState.selectedTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    WorkbenchTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            WorkbenchTab.ROADMAP -> Icons.Rounded.Route
                            WorkbenchTab.PARITY_LAB -> Icons.Rounded.Science
                            WorkbenchTab.BLUEPRINTS -> Icons.Rounded.Code
                        }
                        Tab(
                            selected = uiState.selectedTab == tab,
                            onClick = { workbenchViewModel.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            text = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag("workbench_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (uiState.selectedTab) {
                WorkbenchTab.ROADMAP -> RoadmapTabContent(
                    phaseFilter = uiState.phaseFilter,
                    expandedPhaseIds = uiState.expandedPhaseIds,
                    completedStepIds = completedStepIds,
                    onSelectFilter = workbenchViewModel::selectPhaseFilter,
                    onTogglePhaseExpanded = workbenchViewModel::togglePhaseExpanded,
                    onToggleStep = workbenchViewModel::toggleStepCompleted,
                    onOpenParityLab = { workbenchViewModel.selectTab(WorkbenchTab.PARITY_LAB) },
                    onOpenBlueprints = { workbenchViewModel.selectTab(WorkbenchTab.BLUEPRINTS) },
                )

                WorkbenchTab.PARITY_LAB -> ParityLabTabContent(
                    urlInput = uiState.urlInput,
                    baseUrlInput = uiState.baseUrlInput,
                    liveResult = uiState.liveParseResult,
                    parityResults = uiState.parityResults,
                    isRunningSuite = uiState.isRunningSuite,
                    activeBrowserUrl = activeBrowserUrl,
                    onUrlChange = workbenchViewModel::updateUrlInput,
                    onBaseUrlChange = workbenchViewModel::updateBaseUrlInput,
                    onInspectActiveTab = {
                        if (activeBrowserUrl.isNotBlank()) {
                            workbenchViewModel.inspectUrl(activeBrowserUrl)
                            workbenchViewModel.notifyMessage("Loaded active tab URL")
                        } else {
                            workbenchViewModel.notifyMessage("Open a webpage first to inspect its URL")
                        }
                    },
                    onLoadSample = { url, base -> workbenchViewModel.inspectUrl(url, base) },
                    onRunSuite = workbenchViewModel::runParitySuite,
                )

                WorkbenchTab.BLUEPRINTS -> BlueprintsTabContent(
                    selectedBlueprintId = uiState.selectedBlueprintId,
                    onSelectBlueprint = workbenchViewModel::selectBlueprint,
                    onCopyCode = { label, code ->
                        copyText(context, label, code)
                        workbenchViewModel.notifyMessage("Copied $label")
                    },
                    onShareBundle = {
                        shareBundle(context, MigrationCatalog.buildFullExportBundle())
                    },
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_progress_title)) },
            text = { Text(stringResource(R.string.reset_progress_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        workbenchViewModel.resetMigrationProgress()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_reset),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun RoadmapTabContent(
    phaseFilter: PhaseFilter,
    expandedPhaseIds: Set<String>,
    completedStepIds: Set<String>,
    onSelectFilter: (PhaseFilter) -> Unit,
    onTogglePhaseExpanded: (String) -> Unit,
    onToggleStep: (String) -> Unit,
    onOpenParityLab: () -> Unit,
    onOpenBlueprints: () -> Unit,
) {
    val totalSteps = MigrationCatalog.totalStepCount
    val doneSteps = completedStepIds.size
    val fraction by animateFloatAsState(
        targetValue = if (totalSteps == 0) 0f else doneSteps.toFloat() / totalSteps.toFloat(),
        label = "migration_progress",
    )

    val visiblePhases = remember(phaseFilter) {
        when (phaseFilter) {
            PhaseFilter.ALL -> MigrationCatalog.phases
            PhaseFilter.PHASE_1 -> MigrationCatalog.phases.filter { it.phaseNumber == 1 }
            PhaseFilter.REMAINING -> MigrationCatalog.phases.filter { it.phaseNumber > 1 }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chromium -> Rust Migration",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = "Leaf-first via cxx bridge · Phase 1: //url",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Text(
                            text = "$doneSteps / $totalSteps",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                        strokeCap = StrokeCap.Round,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = onOpenParityLab,
                            leadingIcon = {
                                Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Open //url Parity Lab") },
                            modifier = Modifier.testTag("roadmap_open_parity_chip"),
                        )
                        AssistChip(
                            onClick = onOpenBlueprints,
                            leadingIcon = {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("cxx Blueprints") },
                            modifier = Modifier.testTag("roadmap_open_blueprints_chip"),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhaseFilter.entries.forEach { filter ->
                    val selected = phaseFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                                )
                            }
                        } else {
                            null
                        },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("phase_filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        items(visiblePhases, key = { it.id }) { phase ->
            MigrationPhaseCard(
                phase = phase,
                expanded = phase.id in expandedPhaseIds,
                completedStepIds = completedStepIds,
                onToggleExpanded = { onTogglePhaseExpanded(phase.id) },
                onToggleStep = onToggleStep,
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MigrationPhaseCard(
    phase: MigrationPhaseDef,
    expanded: Boolean,
    completedStepIds: Set<String>,
    onToggleExpanded: () -> Unit,
    onToggleStep: (String) -> Unit,
) {
    val phaseDone = phase.steps.count { it.id in completedStepIds }
    val phaseFraction = if (phase.steps.isEmpty()) 0f else phaseDone.toFloat() / phase.steps.size

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("phase_card_${phase.phaseNumber}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (phase.phaseNumber == 1) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Text(
                        text = "P${phase.phaseNumber}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (phase.phaseNumber == 1) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${phase.modulePath} · ${phase.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$phaseDone/${phase.steps.size} steps · ${phase.risk.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (phase.risk == SafetyRisk.CRITICAL) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onToggleExpanded) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse phase" else "Expand phase",
                    )
                }
            }

            LinearProgressIndicator(
                progress = { phaseFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(4.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = phase.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        phase.upstreamDeps.forEach { dep ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = dep,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = "FFI Boundary: ${phase.ffiStrategy}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )

                    phase.steps.forEach { step ->
                        val checked = step.id in completedStepIds
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = step.title,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            },
                            supportingContent = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = step.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = "Deliverable: ${step.deliverable}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            leadingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleStep(step.id) },
                                    modifier = Modifier.testTag("step_checkbox_${step.id}"),
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onToggleStep(step.id) },
                        )
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareBundle(context: Context, bundle: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Oxide Chromium-to-Rust Phase 1 Migration Kit (//url + cxx)")
            putExtra(Intent.EXTRA_TEXT, bundle)
        }
        context.startActivity(Intent.createChooser(intent, "Share Phase 1 Rust Migration Kit"))
    }
}
