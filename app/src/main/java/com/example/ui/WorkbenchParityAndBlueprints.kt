package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.workbench.MigrationCatalog
import com.example.workbench.ParityTestResult
import com.example.workbench.ParsedUrlResult
import com.example.workbench.UrlParitySuite
import com.example.workbench.UrlSpan

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParityLabTabContent(
    urlInput: String,
    baseUrlInput: String,
    liveResult: ParsedUrlResult,
    parityResults: List<ParityTestResult>,
    isRunningSuite: Boolean,
    activeBrowserUrl: String,
    onUrlChange: (String) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onInspectActiveTab: () -> Unit,
    onLoadSample: (url: String, base: String) -> Unit,
    onRunSuite: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Phase 1 //url Live Canonicalizer",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Inspect real GURL component byte-spans, IPv4/IPv6 canonicalization, dot-segment folding, and url::Origin derivation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AssistChip(
                            onClick = onInspectActiveTab,
                            leadingIcon = {
                                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    if (activeBrowserUrl.isNotBlank()) "Inspect Active Tab"
                                    else "Active Tab (Home)",
                                )
                            },
                            modifier = Modifier.testTag("parity_inspect_active_tab"),
                        )
                        AssistChip(
                            onClick = {
                                onLoadSample(
                                    "https://[2001:0db8:0000:0000:0000:0000:0000:0001]:443/a/../b",
                                    "",
                                )
                            },
                            label = { Text("IPv6 + Port") },
                        )
                        AssistChip(
                            onClick = {
                                onLoadSample(
                                    "../origin.rs?line=42",
                                    "https://chromium.googlesource.com/chromium/src/+/main/url/gurl.cc",
                                )
                            },
                            label = { Text("Relative URL") },
                        )
                        AssistChip(
                            onClick = { onLoadSample("https://example.com:70000/bad", "") },
                            label = { Text("Invalid Port") },
                        )
                    }

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        label = { Text("Raw URL Input") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parity_url_input"),
                    )

                    OutlinedTextField(
                        value = baseUrlInput,
                        onValueChange = onBaseUrlChange,
                        label = { Text("Optional Base URL (for relative resolution)") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parity_base_input"),
                    )

                    LiveParseOutputBox(result = liveResult)
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Differential Parity Suite",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = if (parityResults.isEmpty()) {
                                "${UrlParitySuite.cases.size} Chromium //url assertions ready to execute"
                            } else {
                                val passed = parityResults.count { it.passed }
                                val totalUs = parityResults.sumOf { it.durationMicros }
                                "$passed / ${parityResults.size} passed in ${totalUs}µs"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Button(
                        onClick = onRunSuite,
                        enabled = !isRunningSuite,
                        modifier = Modifier.testTag("run_parity_suite_button"),
                    ) {
                        if (isRunningSuite) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Run Suite")
                        }
                    }
                }
            }
        }

        items(parityResults, key = { it.testCase.id }) { item ->
            ParityResultCard(result = item)
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun LiveParseOutputBox(result: ParsedUrlResult) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (result.isValid) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        },
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (result.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                    contentDescription = null,
                    tint = if (result.isValid) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (result.isValid) "Valid Canonical GURL" else "Err(${result.error?.code ?: "Invalid"})",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (result.isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            if (result.isValid) {
                Text(
                    text = result.canonicalSpec,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SpanRow("scheme", result.scheme, result.schemeSpan)
                SpanRow("host", result.host.ifBlank { "(none)" }, result.hostSpan)
                SpanRow(
                    "port",
                    buildString {
                        append(result.port?.toString() ?: "default")
                        result.effectivePort?.let { append(" (effective $it)") }
                        if (result.isDefaultPortStripped) append(" · elided")
                    },
                    result.portSpan,
                )
                SpanRow("path", result.path, result.pathSpan)
                if (result.query != null) SpanRow("query", result.query, result.querySpan)
                if (result.fragment != null) SpanRow("fragment", result.fragment, result.fragmentSpan)
                SpanRow("url::Origin", result.origin.serialized, UrlSpan(-1, 0))
            } else {
                Text(
                    text = result.error?.message ?: "Invalid URL input.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun SpanRow(label: String, value: String, span: UrlSpan) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (span.isValid) {
            Text(
                text = "[${span.start}..${span.start + span.length}]",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun ParityResultCard(result: ParityTestResult) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (result.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                    contentDescription = null,
                    tint = if (result.passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = result.testCase.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${result.durationMicros}µs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Input: ${result.testCase.input}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (result.parsed.isValid) {
                    "Output: ${result.parsed.canonicalSpec}"
                } else {
                    "Rejected: ${result.parsed.error?.code}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (result.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlueprintsTabContent(
    selectedBlueprintId: String,
    onSelectBlueprint: (String) -> Unit,
    onCopyCode: (label: String, code: String) -> Unit,
    onShareBundle: () -> Unit,
) {
    val activeBlueprint = remember(selectedBlueprintId) {
        MigrationCatalog.blueprints.firstOrNull { it.id == selectedBlueprintId }
            ?: MigrationCatalog.blueprints.first()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MigrationCatalog.blueprints.forEach { bp ->
                    val selected = bp.id == activeBlueprint.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectBlueprint(bp.id) },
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
                        label = { Text(bp.shortLabel) },
                        modifier = Modifier.testTag("blueprint_chip_${bp.id}"),
                    )
                }
            }
        }

        item {
            ElevatedCard(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeBlueprint.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = activeBlueprint.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Text(
                                text = activeBlueprint.language,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = { onCopyCode(activeBlueprint.shortLabel, activeBlueprint.code) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("copy_blueprint_button"),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Snippet")
                        }
                        Button(
                            onClick = onShareBundle,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_bundle_button"),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Full Kit")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = MaterialTheme.shapes.medium,
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(14.dp),
                    ) {
                        Text(
                            text = activeBlueprint.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
