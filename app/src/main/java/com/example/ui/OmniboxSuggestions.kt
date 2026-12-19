package com.example.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntity
import com.example.data.SearchEngine

private val QuickUrlSuffixes = listOf(".com", ".org", ".net", ".dev", ".io", "https://", "/")

@Composable
fun OmniboxSuggestionsOverlay(
    query: String,
    searchEngine: SearchEngine,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onAppendToken: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onSubmitUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardUrl = remember(query) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (clip.startsWith("http://", ignoreCase = true) || clip.startsWith("https://", ignoreCase = true)) {
            clip
        } else {
            null
        }
    }

    val trimmed = query.trim()
    val matchingBookmarks = remember(trimmed, bookmarks) {
        if (trimmed.isEmpty()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
        }.take(5)
    }
    val matchingHistory = remember(trimmed, history, matchingBookmarks) {
        val bookmarkUrls = matchingBookmarks.map { it.url }.toSet()
        val deduped = history.distinctBy { it.url }.filterNot { it.url in bookmarkUrls }
        if (trimmed.isEmpty()) deduped.take(6)
        else deduped.filter {
            it.title.contains(trimmed, ignoreCase = true) || it.url.contains(trimmed, ignoreCase = true)
        }.take(6)
    }

    val looksLikeUrl = trimmed.isNotEmpty() && !trimmed.contains(' ') && trimmed.contains('.')

    Surface(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Quick URL suffix helper bar for fast one-hand typing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                QuickUrlSuffixes.forEach { token ->
                    AssistChip(
                        onClick = { onAppendToken(token) },
                        label = { Text(token, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (clipboardUrl != null && clipboardUrl != trimmed) {
                    item(key = "clipboard_paste_go") {
                        ListItem(
                            headlineContent = { Text("Link you copied") },
                            supportingContent = {
                                Text(
                                    text = clipboardUrl,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPasteGo,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable { onSubmitUrl(clipboardUrl) }
                                .testTag("omnibox_paste_go"),
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                }

                if (trimmed.isNotEmpty()) {
                    item(key = "direct_action") {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = if (looksLikeUrl) "Go to $trimmed" else "Search \"$trimmed\"",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = if (looksLikeUrl) "Open website directly" else "Search with ${searchEngine.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = if (looksLikeUrl) Icons.Rounded.Public else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .clickable { onSubmitUrl(trimmed) }
                                .testTag("omnibox_direct_submit"),
                        )
                    }
                }

                items(matchingBookmarks, key = { "bm_${it.id}" }) { bm ->
                    ListItem(
                        headlineContent = {
                            Text(bm.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                bm.domain.ifBlank { bm.url },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { onFillQuery(bm.url) }) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthWest,
                                    contentDescription = "Fill address bar",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onSubmitUrl(bm.url) },
                    )
                }

                items(matchingHistory, key = { "hist_${it.id}" }) { entry ->
                    ListItem(
                        headlineContent = {
                            Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        supportingContent = {
                            Text(
                                entry.domain.ifBlank { entry.url },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { onFillQuery(entry.url) }) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthWest,
                                    contentDescription = "Fill address bar",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onSubmitUrl(entry.url) },
                    )
                }
            }
        }
    }
}
