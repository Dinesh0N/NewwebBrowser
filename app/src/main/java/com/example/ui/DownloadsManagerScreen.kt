package com.example.ui

import android.app.DownloadManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.PendingDownloadRequest
import com.example.data.DownloadEntity
import com.example.data.UrlUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DownloadCategory(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    DOCUMENTS("Docs"),
    MEDIA("Media"),
    ARCHIVES("Archives"),
}

private data class LiveDownloadProgress(
    val status: Int,
    val bytesDownloaded: Long,
    val bytesTotal: Long,
) {
    val progressFraction: Float?
        get() = if (bytesTotal > 0L) (bytesDownloaded.toFloat() / bytesTotal.toFloat()).coerceIn(0f, 1f) else null

    val statusLabel: String
        get() = when (status) {
            DownloadManager.STATUS_RUNNING -> "Downloading"
            DownloadManager.STATUS_PENDING -> "Queued"
            DownloadManager.STATUS_PAUSED -> "Paused"
            DownloadManager.STATUS_SUCCESSFUL -> "Completed"
            DownloadManager.STATUS_FAILED -> "Failed"
            else -> "Saved"
        }

    val isActive: Boolean
        get() = status == DownloadManager.STATUS_RUNNING ||
            status == DownloadManager.STATUS_PENDING ||
            status == DownloadManager.STATUS_PAUSED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsManagerScreen(
    downloads: List<DownloadEntity>,
    onOpenDownload: (DownloadEntity) -> Unit,
    onShareDownload: (DownloadEntity) -> Unit,
    onCopyDownloadUrl: (String) -> Unit,
    onRetryDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onAddManualDownload: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DownloadCategory.ALL) }
    var showAddUrlDialog by remember { mutableStateOf(false) }
    var progressMap by remember { mutableStateOf<Map<Long, LiveDownloadProgress>>(emptyMap()) }

    // Poll Android's DownloadManager for live progress & status while Downloads screen is visible
    LaunchedEffect(downloads) {
        val ids = downloads.map { it.systemDownloadId }.filter { it >= 0L }
        if (ids.isEmpty()) {
            progressMap = emptyMap()
            return@LaunchedEffect
        }
        while (true) {
            progressMap = queryLiveDownloadProgress(context, ids)
            val anyActive = progressMap.values.any { it.isActive }
            delay(if (anyActive) 800L else 3000L)
        }
    }

    val filtered = remember(downloads, searchQuery, selectedCategory) {
        downloads.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                item.url.contains(searchQuery, ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                DownloadCategory.ALL -> true
                DownloadCategory.IMAGES -> isImageDownload(item)
                DownloadCategory.DOCUMENTS -> isDocumentDownload(item)
                DownloadCategory.MEDIA -> isMediaDownload(item)
                DownloadCategory.ARCHIVES -> isArchiveDownload(item)
            }
            matchesQuery && matchesCategory
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("downloads_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text("Downloads")
                        if (downloads.isNotEmpty()) {
                            Text(
                                text = "${downloads.size} file${if (downloads.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (downloads.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("clear_downloads_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_clear_all),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddUrlDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New Download") },
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("new_download_fab"),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (downloads.isNotEmpty()) {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter downloads…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DownloadCategory.entries.forEach { category ->
                        val selected = selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = category },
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
                            label = { Text(category.label) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (downloads.isEmpty()) "No downloads yet" else "No matching downloads",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (downloads.isEmpty()) {
                            "Download files from webpages or tap \"New Download\" to fetch any direct URL."
                        } else {
                            "Try clearing your filter or switching categories."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val live = progressMap[item.systemDownloadId]
                        DownloadItemCard(
                            item = item,
                            live = live,
                            timestampLabel = formatter.format(Date(item.createdAt)),
                            onOpen = { onOpenDownload(item) },
                            onShare = { onShareDownload(item) },
                            onCopyUrl = { onCopyDownloadUrl(item.url) },
                            onRetry = { onRetryDownload(item) },
                            onDelete = { onDeleteDownload(item) },
                        )
                    }
                }
            }
        }
    }

    if (showAddUrlDialog) {
        AddManualDownloadDialog(
            onDismiss = { showAddUrlDialog = false },
            onStart = { rawUrl ->
                showAddUrlDialog = false
                onAddManualDownload(rawUrl)
            },
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadEntity,
    live: LiveDownloadProgress?,
    timestampLabel: String,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = when (live?.status) {
        DownloadManager.STATUS_FAILED -> MaterialTheme.colorScheme.error
        DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING -> MaterialTheme.colorScheme.primary
        DownloadManager.STATUS_PAUSED -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconForDownload(item),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val totalBytes = live?.bytesTotal?.takeIf { it > 0L } ?: item.contentLengthBytes
                    val sizeText = if (live != null && live.isActive && totalBytes > 0L) {
                        "${formatBytes(live.bytesDownloaded) ?: "0 B"} / ${formatBytes(totalBytes)}"
                    } else {
                        formatBytes(totalBytes)
                    }
                    val statusText = live?.statusLabel ?: "Saved"
                    Text(
                        text = listOfNotNull(statusText, sizeText, timestampLabel).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = UrlUtils.extractDomain(item.url).ifBlank { item.url },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (live != null && live.isActive) {
                val frac = live.progressFraction
                if (frac != null) {
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        strokeCap = StrokeCap.Round,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        strokeCap = StrokeCap.Round,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (live?.status == DownloadManager.STATUS_FAILED) {
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry download",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onCopyUrl) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadConfirmDialog(
    request: PendingDownloadRequest,
    onDismiss: () -> Unit,
    onCopyUrl: () -> Unit,
    onConfirm: (fileName: String, wifiOnly: Boolean) -> Unit,
) {
    var fileName by remember(request) { mutableStateOf(request.suggestedFileName) }
    var wifiOnly by remember(request) { mutableStateOf(request.wifiOnly) }
    val sizeLabel = formatBytes(request.contentLengthBytes) ?: "Unknown size"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
        title = { Text("Download file?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${UrlUtils.extractDomain(request.url)} · $sizeLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_filename_input"),
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { wifiOnly = !wifiOnly }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Download on Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(fileName, wifiOnly) },
                modifier = Modifier.testTag("confirm_download_button"),
            ) {
                Text("Download")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCopyUrl) {
                    Text("Copy link")
                }
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun AddManualDownloadDialog(
    onDismiss: () -> Unit,
    onStart: (String) -> Unit,
) {
    var urlInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Download, contentDescription = null) },
        title = { Text("Download from URL") },
        text = {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Direct file URL (https://…)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_download_url_input"),
            )
        },
        confirmButton = {
            TextButton(
                enabled = urlInput.trim().startsWith("http", ignoreCase = true) || urlInput.contains('.'),
                onClick = {
                    val normalized = if (urlInput.trim().startsWith("http", ignoreCase = true)) {
                        urlInput.trim()
                    } else {
                        "https://${urlInput.trim()}"
                    }
                    onStart(normalized)
                },
            ) {
                Text("Download")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun queryLiveDownloadProgress(
    context: Context,
    ids: List<Long>,
): Map<Long, LiveDownloadProgress> {
    return runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(*ids.toLongArray())
        val map = mutableMapOf<Long, LiveDownloadProgress>()
        dm.query(query)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
            val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val dlIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (cursor.moveToNext()) {
                val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                val dl = if (dlIdx >= 0) cursor.getLong(dlIdx) else 0L
                val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                map[id] = LiveDownloadProgress(status = status, bytesDownloaded = dl, bytesTotal = total)
            }
        }
        map.toMap()
    }.getOrDefault(emptyMap())
}

private fun isImageDownload(item: DownloadEntity): Boolean {
    val lower = item.fileName.lowercase(Locale.US)
    return item.mimeType.startsWith("image/", ignoreCase = true) ||
        lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
        lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".svg")
}

private fun isDocumentDownload(item: DownloadEntity): Boolean {
    val lower = item.fileName.lowercase(Locale.US)
    return item.mimeType.contains("pdf", ignoreCase = true) ||
        item.mimeType.startsWith("text/", ignoreCase = true) ||
        lower.endsWith(".pdf") || lower.endsWith(".doc") || lower.endsWith(".docx") ||
        lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") ||
        lower.endsWith(".xls") || lower.endsWith(".xlsx")
}

private fun isMediaDownload(item: DownloadEntity): Boolean {
    val lower = item.fileName.lowercase(Locale.US)
    return item.mimeType.startsWith("video/", ignoreCase = true) ||
        item.mimeType.startsWith("audio/", ignoreCase = true) ||
        lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".mp3") ||
        lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".webm")
}

private fun isArchiveDownload(item: DownloadEntity): Boolean {
    val lower = item.fileName.lowercase(Locale.US)
    return item.mimeType.contains("zip", ignoreCase = true) ||
        item.mimeType.contains("android.package-archive", ignoreCase = true) ||
        lower.endsWith(".zip") || lower.endsWith(".tar") || lower.endsWith(".gz") ||
        lower.endsWith(".7z") || lower.endsWith(".rar") || lower.endsWith(".apk")
}

private fun iconForDownload(item: DownloadEntity): ImageVector = when {
    isImageDownload(item) -> Icons.Rounded.Image
    item.mimeType.startsWith("video/", ignoreCase = true) || item.fileName.endsWith(".mp4", true) -> Icons.Rounded.VideoFile
    item.mimeType.startsWith("audio/", ignoreCase = true) || item.fileName.endsWith(".mp3", true) -> Icons.Rounded.AudioFile
    isArchiveDownload(item) -> Icons.Rounded.FolderZip
    else -> Icons.Rounded.Description
}

private fun formatBytes(bytes: Long): String? {
    if (bytes <= 0L) return null
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
