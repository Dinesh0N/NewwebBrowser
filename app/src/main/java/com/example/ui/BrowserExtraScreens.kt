package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.LongPressTarget
import com.example.browser.ReaderArticleState

private enum class ReaderPaper(val label: String, val bg: Color, val ink: Color) {
    SYSTEM("Default", Color.Unspecified, Color.Unspecified),
    SEPIA("Sepia", Color(0xFFF6EFE2), Color(0xFF2B2118)),
    DARK("Night", Color(0xFF121212), Color(0xFFE5E5E5)),
    AMOLED("AMOLED", Color(0xFF000000), Color(0xFFF5F5F5)),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderModeScreen(
    article: ReaderArticleState,
    onReadAloud: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var fontSizeSp by remember { mutableIntStateOf(17) }
    var paper by remember { mutableStateOf(ReaderPaper.SYSTEM) }

    val bgColor = if (paper == ReaderPaper.SYSTEM) MaterialTheme.colorScheme.background else paper.bg
    val inkColor = if (paper == ReaderPaper.SYSTEM) MaterialTheme.colorScheme.onBackground else paper.ink

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = bgColor,
                    titleContentColor = inkColor,
                    navigationIconContentColor = inkColor,
                    actionIconContentColor = inkColor,
                ),
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("reader_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text("Reader Mode", maxLines = 1)
                        Text(
                            text = "${article.domain} · ${article.readingMinutes} min read",
                            style = MaterialTheme.typography.labelSmall,
                            color = inkColor.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onReadAloud,
                        modifier = Modifier.testTag("reader_listen_button"),
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = "Read Aloud")
                    }
                    IconButton(onClick = { fontSizeSp = (fontSizeSp - 2).coerceAtLeast(13) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Smaller text")
                    }
                    IconButton(onClick = { fontSizeSp = (fontSizeSp + 2).coerceAtMost(26) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Larger text")
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderPaper.entries.forEach { option ->
                            FilterChip(
                                selected = paper == option,
                                onClick = { paper = option },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
                item {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = inkColor,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${article.wordCount} words · ${article.domain}",
                        style = MaterialTheme.typography.labelSmall,
                        color = inkColor.copy(alpha = 0.65f),
                    )
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = inkColor.copy(alpha = 0.15f))
                }
                items(article.paragraphs) { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.6f).sp,
                        ),
                        color = inkColor.copy(alpha = 0.92f),
                    )
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongPressContextSheet(
    target: LongPressTarget,
    onDismiss: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenInPrivateTab: () -> Unit,
    onCopyLink: () -> Unit,
    onShareLink: () -> Unit,
    onDownload: () -> Unit,
    onSearchWithLens: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = target.url,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            ContextActionRow(Icons.Rounded.Tab, "Open in new tab", onOpenInNewTab)
            ContextActionRow(Icons.Rounded.VisibilityOff, "Open in private tab", onOpenInPrivateTab)
            ContextActionRow(Icons.Outlined.ContentCopy, "Copy link address", onCopyLink)
            ContextActionRow(Icons.Outlined.Share, "Share link", onShareLink)
            if (target.isImage) {
                ContextActionRow(
                    icon = Icons.Rounded.CenterFocusWeak,
                    label = "Search image with Google Lens",
                    onClick = onSearchWithLens,
                )
            }
            ContextActionRow(
                icon = if (target.isImage) Icons.Rounded.Download else Icons.AutoMirrored.Rounded.OpenInNew,
                label = if (target.isImage) "Download image" else "Download link",
                onClick = onDownload,
            )
        }
    }
}

@Composable
private fun ContextActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
