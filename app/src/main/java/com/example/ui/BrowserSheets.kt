package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.browser.BrowserTabState
import com.example.browser.PageTranslateEngine
import com.example.data.AccentTheme
import com.example.data.BrowserSettingsState
import com.example.data.SearchEngine
import com.example.data.ThemeMode
import com.example.data.UrlUtils
import com.example.ui.theme.accentPreviewColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreMenuBottomSheet(
    activeTab: BrowserTabState,
    settings: BrowserSettingsState,
    isBookmarked: Boolean,
    hasRecentlyClosedTab: Boolean,
    isImmersiveFullscreen: Boolean,
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onDuplicateTab: () -> Unit,
    onReopenClosedTab: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPinToHome: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenExternal: () -> Unit,
    onPrintPdf: () -> Unit,
    onTranslatePage: () -> Unit,
    onViewPageSource: () -> Unit,
    onScrollToTop: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenOfflinePages: () -> Unit,
    onSavePageOffline: () -> Unit,
    onOpenMediaGrabber: () -> Unit,
    onReadAloud: () -> Unit,
    onGoogleLens: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onToggleImmersiveFullscreen: () -> Unit,
    onToggleTurboLite: () -> Unit,
    onToggleForceDarkWeb: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickMenuTile(
                        icon = Icons.Rounded.Add,
                        label = "Tab",
                        onClick = onNewTab,
                        modifier = Modifier.weight(1f).testTag("menu_new_tab"),
                    )
                    QuickMenuTile(
                        icon = Icons.Rounded.VisibilityOff,
                        label = "Private",
                        onClick = onNewPrivateTab,
                        modifier = Modifier.weight(1f).testTag("menu_new_private_tab"),
                    )
                    QuickMenuTile(
                        icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = if (isBookmarked) "Saved" else "Save",
                        enabled = !activeTab.isHomePage,
                        onClick = onToggleBookmark,
                        modifier = Modifier.weight(1f).testTag("menu_bookmark"),
                    )
                    QuickMenuTile(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        enabled = !activeTab.isHomePage,
                        onClick = onShare,
                        modifier = Modifier.weight(1f).testTag("menu_share"),
                    )
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }

            item {
                MenuRow(
                    icon = Icons.Rounded.Bookmark,
                    label = stringResource(R.string.action_bookmarks),
                    onClick = onOpenBookmarks,
                    modifier = Modifier.testTag("menu_open_bookmarks"),
                )
                MenuRow(
                    icon = Icons.Outlined.History,
                    label = stringResource(R.string.action_history),
                    onClick = onOpenHistory,
                    modifier = Modifier.testTag("menu_open_history"),
                )
                MenuRow(
                    icon = Icons.Outlined.Download,
                    label = "Downloads",
                    onClick = onOpenDownloads,
                    modifier = Modifier.testTag("menu_open_downloads"),
                )
                MenuRow(
                    icon = Icons.Rounded.PermMedia,
                    label = "Download page media (Videos & Images)",
                    enabled = !activeTab.isHomePage,
                    onClick = onOpenMediaGrabber,
                    modifier = Modifier.testTag("menu_media_grabber"),
                )
                MenuRow(
                    icon = Icons.Rounded.OfflinePin,
                    label = "Save page for offline",
                    enabled = !activeTab.isHomePage,
                    onClick = onSavePageOffline,
                    modifier = Modifier.testTag("menu_save_offline"),
                )
                MenuRow(
                    icon = Icons.Rounded.OfflinePin,
                    label = "Offline pages",
                    onClick = onOpenOfflinePages,
                    modifier = Modifier.testTag("menu_open_offline_pages"),
                )
                MenuRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    label = "Read Aloud",
                    enabled = !activeTab.isHomePage,
                    onClick = onReadAloud,
                    modifier = Modifier.testTag("menu_read_aloud"),
                )
                MenuRow(
                    icon = Icons.Rounded.CenterFocusWeak,
                    label = "Google Lens",
                    onClick = onGoogleLens,
                    modifier = Modifier.testTag("menu_google_lens"),
                )
                MenuRow(
                    icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                    label = "Reader mode",
                    enabled = !activeTab.isHomePage,
                    onClick = onOpenReaderMode,
                    modifier = Modifier.testTag("menu_reader_mode"),
                )
                MenuRow(
                    icon = Icons.Outlined.FindInPage,
                    label = stringResource(R.string.action_find_in_page),
                    enabled = !activeTab.isHomePage,
                    onClick = onFindInPage,
                    modifier = Modifier.testTag("menu_find_in_page"),
                )
                MenuRow(
                    icon = Icons.Rounded.Translate,
                    label = "Translate page (14 languages)",
                    enabled = !activeTab.isHomePage,
                    onClick = onTranslatePage,
                    modifier = Modifier.testTag("menu_translate_page"),
                )
                MenuRow(
                    icon = Icons.Rounded.Code,
                    label = "View page source (HTML)",
                    enabled = !activeTab.isHomePage,
                    onClick = onViewPageSource,
                    modifier = Modifier.testTag("menu_view_page_source"),
                )
                MenuRow(
                    icon = Icons.Rounded.Print,
                    label = "Save as PDF / Print",
                    enabled = !activeTab.isHomePage,
                    onClick = onPrintPdf,
                    modifier = Modifier.testTag("menu_print_pdf"),
                )
                MenuRow(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Duplicate tab",
                    onClick = onDuplicateTab,
                    modifier = Modifier.testTag("menu_duplicate_tab"),
                )
                if (hasRecentlyClosedTab) {
                    MenuRow(
                        icon = Icons.Rounded.Restore,
                        label = "Reopen closed tab",
                        onClick = onReopenClosedTab,
                        modifier = Modifier.testTag("menu_reopen_closed_tab"),
                    )
                }
                MenuRow(
                    icon = Icons.Rounded.PushPin,
                    label = "Pin page to Home",
                    enabled = !activeTab.isHomePage,
                    onClick = onPinToHome,
                    modifier = Modifier.testTag("menu_pin_to_home"),
                )
                MenuRow(
                    icon = Icons.Rounded.VerticalAlignTop,
                    label = "Scroll to top",
                    enabled = !activeTab.isHomePage,
                    onClick = onScrollToTop,
                    modifier = Modifier.testTag("menu_scroll_to_top"),
                )
                MenuRow(
                    icon = Icons.Outlined.ContentCopy,
                    label = stringResource(R.string.action_copy_url),
                    enabled = !activeTab.isHomePage,
                    onClick = onCopyUrl,
                )
                MenuRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = stringResource(R.string.action_open_external),
                    enabled = !activeTab.isHomePage,
                    onClick = onOpenExternal,
                )
            }

            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                MenuSwitchRow(
                    icon = Icons.Outlined.DesktopWindows,
                    label = stringResource(R.string.action_desktop_site),
                    checked = activeTab.isDesktopMode,
                    onToggle = onToggleDesktopSite,
                    modifier = Modifier.testTag("menu_desktop_switch"),
                )
                MenuSwitchRow(
                    icon = Icons.Rounded.Fullscreen,
                    label = "Immersive fullscreen",
                    checked = isImmersiveFullscreen,
                    onToggle = onToggleImmersiveFullscreen,
                    modifier = Modifier.testTag("menu_immersive_switch"),
                )
                MenuSwitchRow(
                    icon = Icons.Rounded.Bolt,
                    label = "Turbo Lite (Data Saver)",
                    checked = settings.turboLiteMode,
                    onToggle = onToggleTurboLite,
                    modifier = Modifier.testTag("menu_turbo_switch"),
                )
                MenuSwitchRow(
                    icon = Icons.Rounded.DarkMode,
                    label = if (settings.forceDarkWeb) {
                        "Dark web pages (${settings.webDarknessLevel}%)"
                    } else {
                        "Force dark web pages"
                    },
                    checked = settings.forceDarkWeb,
                    onToggle = onToggleForceDarkWeb,
                    modifier = Modifier.testTag("menu_dark_web_switch"),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }

            item {
                MenuRow(
                    icon = Icons.Rounded.VerifiedUser,
                    label = stringResource(R.string.action_security_center),
                    onClick = onOpenSecurityCenter,
                    modifier = Modifier.testTag("menu_open_security_center"),
                )
                MenuRow(
                    icon = Icons.Rounded.Science,
                    label = stringResource(R.string.action_workbench),
                    onClick = onOpenWorkbench,
                    modifier = Modifier.testTag("menu_open_workbench"),
                )
                MenuRow(
                    icon = Icons.Outlined.Settings,
                    label = stringResource(R.string.settings_title),
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("menu_open_settings"),
                )
            }
        }
    }
}

@Composable
private fun MenuSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            M3CheckSwitch(
                checked = checked,
                onCheckedChange = { onToggle() },
                modifier = modifier,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onToggle),
    )
}

@Composable
private fun QuickMenuTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(70.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = {
            Text(
                text = label,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            )
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldInfoBottomSheet(
    activeTab: BrowserTabState,
    settings: BrowserSettingsState,
    sessionBlocked: Int,
    onToggleShield: (Boolean) -> Unit,
    onToggleTurboLite: (Boolean) -> Unit,
    onToggleJavaScript: (Boolean) -> Unit,
    onWebDarknessChange: (Int) -> Unit,
    onTextZoomChange: (Int) -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        val isSecure = !activeTab.isHomePage && UrlUtils.isSecureUrl(activeTab.url)
        val host = if (activeTab.isHomePage) "oxide://newtab" else UrlUtils.extractDomain(activeTab.url)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (settings.shieldEnabled) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (settings.shieldEnabled) Icons.Rounded.Shield else Icons.Rounded.GppBad,
                        contentDescription = null,
                        tint = if (settings.shieldEnabled) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settings.shieldEnabled) "Oxide Shield Active" else "Oxide Shield Paused",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = host,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "${activeTab.blockedOnPage}", style = MaterialTheme.typography.titleLarge)
                        Text(text = "On page", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = activeTab.lastLoadTimeMs?.let { "${it}ms" } ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(text = "Load speed", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "$sessionBlocked", style = MaterialTheme.typography.titleLarge)
                        Text(text = "Session", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (!activeTab.isHomePage) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSecure) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (isSecure) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (isSecure) Icons.Rounded.Lock else Icons.Rounded.GppBad,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSecure) "Encrypted HTTPS connection" else "Unencrypted HTTP connection",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            activeTab.tlsCert?.let { cert ->
                                Text(
                                    text = "CA: ${cert.issuer} · Valid until ${cert.validNotAfter}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenSecurityCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("shield_open_security_center"),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Security Center & TLS Pins")
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                ToggleListItem(
                    icon = Icons.Rounded.Shield,
                    title = stringResource(R.string.settings_oxide_shield),
                    subtitle = stringResource(R.string.settings_oxide_shield_desc),
                    checked = settings.shieldEnabled,
                    onCheckedChange = onToggleShield,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ToggleListItem(
                    icon = Icons.Rounded.Bolt,
                    title = "Turbo Lite (Block Images)",
                    subtitle = "Skip network images for ultra-fast loading on slow connections",
                    checked = settings.turboLiteMode,
                    onCheckedChange = onToggleTurboLite,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ToggleListItem(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.settings_js_default),
                    subtitle = stringResource(R.string.settings_js_default_desc),
                    checked = settings.javaScriptEnabled,
                    onCheckedChange = onToggleJavaScript,
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.action_text_size)) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalIconButton(onClick = { onTextZoomChange(settings.textZoom - 10) }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease text size")
                            }
                            Text(
                                text = "${settings.textZoom}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            FilledTonalIconButton(onClick = { onTextZoomChange(settings.textZoom + 10) }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase text size")
                            }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                WebDarknessSliderCard(
                    enabled = settings.forceDarkWeb,
                    level = settings.webDarknessLevel,
                    onLevelChange = onWebDarknessChange,
                    showLivePreview = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: BrowserSettingsState,
    webViewVersion: String,
    webViewPackage: String,
    onSearchEngineChange: (SearchEngine) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentThemeChange: (AccentTheme) -> Unit,
    onBottomAddressBarChange: (Boolean) -> Unit,
    onPullToRefreshChange: (Boolean) -> Unit,
    onEdgeSwipeNavChange: (Boolean) -> Unit,
    onOmniboxGesturesChange: (Boolean) -> Unit,
    onShowScrollToTopFabChange: (Boolean) -> Unit,
    onPreferredTranslateLangChange: (String) -> Unit,
    onBiometricAppLockChange: (Boolean) -> Unit,
    onBiometricPrivateLockChange: (Boolean) -> Unit,
    onShieldChange: (Boolean) -> Unit,
    onTurboLiteChange: (Boolean) -> Unit,
    onForceDarkWebChange: (Boolean) -> Unit,
    onWebDarknessChange: (Int) -> Unit,
    onAskBeforeDownloadChange: (Boolean) -> Unit,
    onWifiOnlyDownloadsChange: (Boolean) -> Unit,
    onJsChange: (Boolean) -> Unit,
    onDesktopDefaultChange: (Boolean) -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onClearAllData: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    var showClearDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = { Text(stringResource(R.string.settings_title)) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                SectionBlock(title = stringResource(R.string.settings_search_engine)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchEngine.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { engine ->
                                    val selected = settings.searchEngine == engine
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSearchEngineChange(engine) },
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
                                        label = { Text(engine.displayName) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionBlock(title = stringResource(R.string.settings_appearance)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size,
                                ),
                            ) {
                                Text(mode.displayName)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Accent Theme",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentTheme.entries.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { accent ->
                                    val selected = settings.accentTheme == accent
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onAccentThemeChange(accent) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(accentPreviewColor(accent)),
                                            )
                                        },
                                        label = { Text(accent.displayName, maxLines = 1) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("accent_${accent.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionBlock(title = "Gestures & Navigation") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        ToggleListItem(
                            icon = Icons.Rounded.VerticalAlignBottom,
                            title = "Bottom address bar",
                            subtitle = "Place the omnibox at the bottom for easy one-handed reach",
                            checked = settings.bottomAddressBar,
                            onCheckedChange = onBottomAddressBarChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Refresh,
                            title = "Pull to refresh",
                            subtitle = "Pull down at the top of a webpage to reload it",
                            checked = settings.pullToRefreshEnabled,
                            onCheckedChange = onPullToRefreshChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Swipe,
                            title = "Edge swipe Back & Forward",
                            subtitle = "Swipe inward from the left or right screen edge to navigate history",
                            checked = settings.edgeSwipeNavEnabled,
                            onCheckedChange = onEdgeSwipeNavChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.TouchApp,
                            title = "Address bar gestures",
                            subtitle = "Swipe bar left/right to switch tabs · Pull bar to open Tab Switcher",
                            checked = settings.omniboxGesturesEnabled,
                            onCheckedChange = onOmniboxGesturesChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.VerticalAlignTop,
                            title = "Floating Scroll-to-Top button",
                            subtitle = "Show a quick jump-to-top button on long webpages",
                            checked = settings.showScrollToTopFab,
                            onCheckedChange = onShowScrollToTopFabChange,
                        )
                    }
                }
            }

            item {
                SectionBlock(title = "Default Translate Language") {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(PageTranslateEngine.supportedLanguages, key = { it.code }) { lang ->
                            val selected = settings.preferredTranslateLang.equals(lang.code, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onPreferredTranslateLangChange(lang.code) },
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
                                label = { Text("${lang.displayName} (${lang.nativeName})") },
                            )
                        }
                    }
                }
            }

            item {
                SectionBlock(title = "Biometric Lock & Privacy Guard") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        ToggleListItem(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Biometric app lock",
                            subtitle = "Require fingerprint, face unlock, or device PIN when opening Oxide",
                            checked = settings.biometricAppLock,
                            onCheckedChange = onBiometricAppLockChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Lock,
                            title = "Lock Private tabs",
                            subtitle = "Protect Incognito / Private tabs with biometrics after leaving Oxide",
                            checked = settings.biometricPrivateLock,
                            onCheckedChange = onBiometricPrivateLockChange,
                        )
                    }
                }
            }

            item {
                SectionBlock(title = "Speed, Privacy & Web") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        ToggleListItem(
                            icon = Icons.Rounded.Shield,
                            title = stringResource(R.string.settings_oxide_shield),
                            subtitle = "Blocks 90+ ad networks, trackers, and cryptominers for faster page loads",
                            checked = settings.shieldEnabled,
                            onCheckedChange = onShieldChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Bolt,
                            title = "Turbo Lite (Data Saver)",
                            subtitle = "Skip loading network images to maximize speed on mobile data",
                            checked = settings.turboLiteMode,
                            onCheckedChange = onTurboLiteChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.DarkMode,
                            title = "Custom Web Page Color (Force Dark)",
                            subtitle = "Dial exact webpage tone from pure White (#FFFFFF) to pure AMOLED Black (#000000)",
                            checked = settings.forceDarkWeb,
                            onCheckedChange = onForceDarkWebChange,
                        )
                        WebDarknessSliderCard(
                            enabled = settings.forceDarkWeb,
                            level = settings.webDarknessLevel,
                            onLevelChange = onWebDarknessChange,
                            showLivePreview = true,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Download,
                            title = "Ask before downloading",
                            subtitle = "Confirm file name and network before saving files",
                            checked = settings.askBeforeDownload,
                            onCheckedChange = onAskBeforeDownloadChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Wifi,
                            title = "Wi-Fi only downloads",
                            subtitle = "Wait for Wi-Fi before downloading files by default",
                            checked = settings.wifiOnlyDownloads,
                            onCheckedChange = onWifiOnlyDownloadsChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Rounded.Code,
                            title = stringResource(R.string.settings_js_default),
                            subtitle = stringResource(R.string.settings_js_default_desc),
                            checked = settings.javaScriptEnabled,
                            onCheckedChange = onJsChange,
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ToggleListItem(
                            icon = Icons.Outlined.DesktopWindows,
                            title = stringResource(R.string.settings_desktop_default),
                            subtitle = stringResource(R.string.settings_desktop_default_desc),
                            checked = settings.desktopModeDefault,
                            onCheckedChange = onDesktopDefaultChange,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onOpenSecurityCenter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_security_center"),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Security Center & TLS Pinning")
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_data_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_clear_data))
                    }
                }
            }

            item {
                SectionBlock(title = stringResource(R.string.settings_engine_section)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            KeyValueRow("App Version", "Oxide v${BuildConfig.VERSION_NAME}")
                            KeyValueRow("Engine", "System Chromium WebView")
                            KeyValueRow("WebView Version", webViewVersion)
                            KeyValueRow("Package", webViewPackage)
                            KeyValueRow("Acceleration", "Hardware GPU + High Priority Renderer")
                            KeyValueRow("UI Shell", "Material 3 · Jetpack Compose")
                            KeyValueRow("Total Blocked", settings.totalBlockedRequests.toString())
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            icon = { Icon(Icons.Rounded.DeleteForever, contentDescription = null) },
            title = { Text(stringResource(R.string.action_clear_data)) },
            text = { Text(stringResource(R.string.settings_clear_confirm_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllData()
                    },
                ) {
                    Text(stringResource(R.string.action_clear_all), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SectionBlock(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun ToggleListItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = { M3CheckSwitch(checked = checked, onCheckedChange = onCheckedChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}

@Composable
private fun M3CheckSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
        modifier = modifier,
    )
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
