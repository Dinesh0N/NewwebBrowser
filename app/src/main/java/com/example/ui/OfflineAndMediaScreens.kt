package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.DetectedMediaItem
import com.example.browser.MediaKind
import com.example.browser.ReadAloudState
import com.example.data.OfflinePageEntity
import com.example.security.BiometricHelper
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflinePagesScreen(
    pages: List<OfflinePageEntity>,
    canSaveCurrentPage: Boolean,
    onSaveCurrentPage: () -> Unit,
    onOpenPage: (OfflinePageEntity) -> Unit,
    onDeletePage: (OfflinePageEntity) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var query by remember { mutableStateOf("") }
    val filtered = remember(pages, query) {
        if (query.isBlank()) pages else pages.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("offline_pages_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text("Offline Pages")
                        Text(
                            text = "${pages.size} saved for offline reading",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (pages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("offline_clear_all_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all offline pages")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (canSaveCurrentPage) {
                FilledTonalButton(
                    onClick = onSaveCurrentPage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_current_offline_button"),
                ) {
                    Icon(Icons.Rounded.OfflinePin, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save current webpage for offline reading")
                }
            }

            if (pages.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search saved offline pages") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text("No offline pages yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Save articles or documentation as MHT archives to read anytime with zero internet connection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.id }) { page ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(page) },
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    val dateText = remember(page.savedAt) {
                                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                            .format(Date(page.savedAt))
                                    }
                                    Text(
                                        text = "${page.domain} · ${formatOfflineSize(page.sizeBytes)} · $dateText",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OfflinePin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                },
                                trailingContent = {
                                    IconButton(onClick = { onDeletePage(page) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete offline page",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class MediaFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    IMAGES("Images"),
    AUDIO("Audio"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageMediaGrabberScreen(
    pageTitle: String,
    items: List<DetectedMediaItem>,
    isScanning: Boolean,
    onRescan: () -> Unit,
    onDownloadItem: (DetectedMediaItem) -> Unit,
    onDownloadAllImages: (List<DetectedMediaItem>) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenInTab: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var selectedFilter by remember { mutableStateOf(MediaFilter.ALL) }

    val videoCount = remember(items) { items.count { it.kind == MediaKind.VIDEO } }
    val imageCount = remember(items) { items.count { it.kind == MediaKind.IMAGE } }
    val audioCount = remember(items) { items.count { it.kind == MediaKind.AUDIO } }

    val filtered = remember(items, selectedFilter) {
        when (selectedFilter) {
            MediaFilter.ALL -> items
            MediaFilter.VIDEOS -> items.filter { it.kind == MediaKind.VIDEO }
            MediaFilter.IMAGES -> items.filter { it.kind == MediaKind.IMAGE }
            MediaFilter.AUDIO -> items.filter { it.kind == MediaKind.AUDIO }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("media_grabber_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text("Page Media Downloader", maxLines = 1)
                        Text(
                            text = "${items.size} detected · ${pageTitle.ifBlank { "Active Tab" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRescan,
                        modifier = Modifier.testTag("media_rescan_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan webpage media")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MediaFilter.entries) { filter ->
                    val count = when (filter) {
                        MediaFilter.ALL -> items.size
                        MediaFilter.VIDEOS -> videoCount
                        MediaFilter.IMAGES -> imageCount
                        MediaFilter.AUDIO -> audioCount
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                    )
                }
            }

            if (imageCount > 0) {
                FilledTonalButton(
                    onClick = { onDownloadAllImages(items) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_all_images_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Download All Images (${imageCount.coerceAtMost(25)})")
                }
            }

            if (isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Scanning page DOM & media streams…", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (filtered.isEmpty() && !isScanning) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                        Text("No media found in this category", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Play a video on the page first or tap Rescan to capture dynamic video, audio, and image sources.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.url }) { media ->
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val icon = when (media.kind) {
                                        MediaKind.VIDEO -> Icons.Rounded.VideoLibrary
                                        MediaKind.IMAGE -> Icons.Rounded.Image
                                        MediaKind.AUDIO -> Icons.Rounded.AudioFile
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when (media.kind) {
                                                    MediaKind.VIDEO -> MaterialTheme.colorScheme.primaryContainer
                                                    MediaKind.IMAGE -> MaterialTheme.colorScheme.secondaryContainer
                                                    MediaKind.AUDIO -> MaterialTheme.colorScheme.tertiaryContainer
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = media.kind.label,
                                            tint = when (media.kind) {
                                                MediaKind.VIDEO -> MaterialTheme.colorScheme.onPrimaryContainer
                                                MediaKind.IMAGE -> MaterialTheme.colorScheme.onSecondaryContainer
                                                MediaKind.AUDIO -> MaterialTheme.colorScheme.onTertiaryContainer
                                            },
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = media.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${media.kind.label} · ${media.metaLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = media.url,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { onCopyUrl(media.url) }) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy media URL")
                                    }
                                    IconButton(onClick = { onOpenInTab(media.url) }) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open media in tab")
                                    }
                                    FilledTonalButton(
                                        onClick = { onDownloadItem(media) },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Download")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val ReadAloudVoiceOptions = listOf(
    "auto" to "Auto",
    "en-US" to "English",
    "hi-IN" to "Hindi",
    "ta-IN" to "Tamil",
    "es-ES" to "Spanish",
    "fr-FR" to "French",
    "de-DE" to "German",
    "ja-JP" to "Japanese",
)

@Composable
fun ReadAloudMiniPlayer(
    state: ReadAloudState,
    onToggleExpanded: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCyclePitch: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.isActive,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("read_aloud_mini_player"),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onToggleExpanded),
                    ) {
                        Text(
                            text = state.title.ifBlank { "Read Aloud" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.errorMessage ?: state.currentText.ifBlank {
                                "Paragraph ${state.currentIndex + 1} of ${state.paragraphs.size}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (state.isExpanded) 5 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier.testTag("read_aloud_expand_button"),
                    ) {
                        Icon(
                            imageVector = if (state.isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (state.isExpanded) "Collapse Read Aloud" else "Expand Read Aloud",
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("read_aloud_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Stop Read Aloud")
                    }
                }

                if (state.isExpanded && state.paragraphs.size > 1) {
                    Slider(
                        value = state.currentIndex.toFloat(),
                        onValueChange = { onSeekTo(it.toInt()) },
                        valueRange = 0f..state.paragraphs.lastIndex.toFloat(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("read_aloud_seek_slider"),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        items(ReadAloudVoiceOptions, key = { it.first }) { (tag, label) ->
                            FilterChip(
                                selected = state.languageTag == tag,
                                onClick = { onSelectLanguage(tag) },
                                label = { Text(label) },
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { state.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        strokeCap = StrokeCap.Round,
                    )
                    Spacer(Modifier.height(6.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${state.currentIndex + 1}/${state.paragraphs.size} · ~${state.estimatedMinutesLeft}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = onCycleSpeed,
                            modifier = Modifier.testTag("read_aloud_speed_button"),
                        ) {
                            Text("${state.speechRate}x", fontWeight = FontWeight.Bold)
                        }
                        if (state.isExpanded) {
                            val pitchLabel = when {
                                state.speechPitch < 0.95f -> "Low"
                                state.speechPitch > 1.05f -> "High"
                                else -> "Tone"
                            }
                            TextButton(
                                onClick = onCyclePitch,
                                modifier = Modifier.testTag("read_aloud_pitch_button"),
                            ) {
                                Text(pitchLabel)
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous paragraph")
                        }
                        FilledTonalIconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.testTag("read_aloud_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                            )
                        }
                        IconButton(onClick = onNext) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next paragraph")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PullToRefreshPillIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    if (progress <= 0.05f) return
    Surface(
        modifier = modifier.padding(top = 12.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(progress * 270f),
            )
            Text(
                text = if (progress >= 1f) "Release to refresh" else "Pull to refresh",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun BiometricLockOverlay(
    isPrivateLockOnly: Boolean,
    onUnlocked: () -> Unit,
    onSwitchToNormalTabs: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        val hostActivity = activity ?: return
        errorMessage = null
        BiometricHelper.authenticate(
            activity = hostActivity,
            title = if (isPrivateLockOnly) "Unlock Private Tabs" else "Unlock Oxide Browser",
            subtitle = "Confirm your fingerprint, face, or device screen lock",
            onSuccess = onUnlocked,
            onError = { err -> errorMessage = err },
        )
    }

    LaunchedEffect(Unit) {
        triggerPrompt()
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_lock_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Biometric lock",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text(
                    text = if (isPrivateLockOnly) "Private Tabs Locked" else "Oxide is Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = errorMessage ?: "Use your fingerprint, face unlock, or device PIN to continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = ::triggerPrompt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("biometric_unlock_button"),
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Biometrics")
                }
                if (isPrivateLockOnly && onSwitchToNormalTabs != null) {
                    TextButton(onClick = onSwitchToNormalTabs) {
                        Text("Return to normal tabs")
                    }
                }
            }
        }
    }
}

private fun formatOfflineSize(bytes: Long): String {
    if (bytes <= 0L) return "Archive"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.toInt()} KB"
    val mb = kb / 1024.0
    return String.format("%.1f MB", mb)
}
