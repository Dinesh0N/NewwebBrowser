package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserTabState
import com.example.data.UrlUtils

@Composable
fun OxideTopBar(
    activeTab: BrowserTabState,
    isEditingUrl: Boolean,
    urlInput: String,
    shieldEnabled: Boolean,
    onStartEditing: () -> Unit,
    onUrlInputChange: (String) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onCancelEditing: () -> Unit,
    onShieldClick: () -> Unit,
    onReloadOrStop: () -> Unit,
    onVoiceSearch: () -> Unit,
    onGoogleLens: () -> Unit,
    onSwipeTab: (delta: Int) -> Unit,
    onPullForTabs: () -> Unit,
    omniboxGesturesEnabled: Boolean = true,
    isBottomBarMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isEditingUrl) {
        if (isEditingUrl) focusRequester.requestFocus()
    }

    val progressFraction by animateFloatAsState(
        targetValue = if (activeTab.isLoading) (activeTab.progress / 100f).coerceIn(0.05f, 1f) else 0f,
        animationSpec = spring(stiffness = 320f),
        label = "page_progress",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isBottomBarMode) 3.dp else 1.dp,
    ) {
        Column(modifier = if (isBottomBarMode) Modifier else Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isEditingUrl) {
                    val containerColor = when {
                        activeTab.isPrivate -> MaterialTheme.colorScheme.primaryContainer
                        shieldEnabled -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val contentColor = when {
                        activeTab.isPrivate -> MaterialTheme.colorScheme.onPrimaryContainer
                        shieldEnabled -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val shieldIcon = when {
                        activeTab.isPrivate -> Icons.Rounded.VisibilityOff
                        shieldEnabled && (activeTab.isHomePage || UrlUtils.isSecureUrl(activeTab.url)) -> Icons.Rounded.Shield
                        !shieldEnabled -> Icons.Outlined.Shield
                        else -> Icons.Rounded.GppBad
                    }

                    FilledTonalIconButton(
                        onClick = onShieldClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = containerColor,
                            contentColor = contentColor,
                        ),
                        modifier = Modifier.testTag("shield_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (activeTab.blockedOnPage > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ) {
                                        Text(
                                            if (activeTab.blockedOnPage > 99) "99+"
                                            else activeTab.blockedOnPage.toString(),
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = shieldIcon,
                                contentDescription = stringResource(R.string.cd_shield),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Material 3 SearchBar-style pill Omnibox (swipe left/right to switch tabs, pull vertically for Tab Switcher)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .pointerInput(isEditingUrl, omniboxGesturesEnabled, isBottomBarMode) {
                            if (!isEditingUrl && omniboxGesturesEnabled) {
                                var totalX = 0f
                                var totalY = 0f
                                detectDragGestures(
                                    onDragStart = {
                                        totalX = 0f
                                        totalY = 0f
                                    },
                                    onDrag = { _, dragAmount ->
                                        totalX += dragAmount.x
                                        totalY += dragAmount.y
                                    },
                                    onDragEnd = {
                                        val absX = kotlin.math.abs(totalX)
                                        val absY = kotlin.math.abs(totalY)
                                        if (absX > absY && absX > 85f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSwipeTab(if (totalX > 0f) -1 else 1)
                                        } else if (absY > absX && absY > 70f) {
                                            val validVertical = if (isBottomBarMode) totalY < -70f else totalY > 70f
                                            if (validVertical) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onPullForTabs()
                                            }
                                        }
                                        totalX = 0f
                                        totalY = 0f
                                    },
                                )
                            }
                        }
                        .testTag("omnibox_container"),
                    shape = CircleShape,
                    color = if (isEditingUrl) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    tonalElevation = if (isEditingUrl) 4.dp else 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isEditingUrl) { onStartEditing() }
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isEditingUrl) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (urlInput.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            if (activeTab.isPrivate) R.string.omnibox_private_placeholder
                                            else R.string.omnibox_placeholder,
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = urlInput,
                                    onValueChange = onUrlInputChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            keyboard?.hide()
                                            onSubmitUrl(urlInput)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("omnibox_input"),
                                )
                            }
                            if (urlInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { onUrlInputChange("") },
                                    modifier = Modifier.testTag("clear_url_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_url),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        } else {
                            if (!activeTab.isHomePage && UrlUtils.isSecureUrl(activeTab.url)) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                            } else if (activeTab.isHomePage) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = if (activeTab.isHomePage) {
                                    stringResource(
                                        if (activeTab.isPrivate) R.string.omnibox_private_placeholder
                                        else R.string.omnibox_placeholder,
                                    )
                                } else {
                                    UrlUtils.displayAddress(activeTab.url)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (activeTab.isHomePage) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (!activeTab.isHomePage) {
                                IconButton(
                                    onClick = onReloadOrStop,
                                    modifier = Modifier.testTag("reload_button"),
                                ) {
                                    Icon(
                                        imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                        contentDescription = stringResource(
                                            if (activeTab.isLoading) R.string.cd_stop else R.string.cd_reload,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = onVoiceSearch,
                                    modifier = Modifier.testTag("omnibox_voice_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Voice search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = onGoogleLens,
                                    modifier = Modifier.testTag("omnibox_lens_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CenterFocusWeak,
                                        contentDescription = "Google Lens",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (isEditingUrl) {
                    TextButton(
                        onClick = {
                            keyboard?.hide()
                            onCancelEditing()
                        },
                        modifier = Modifier.testTag("cancel_edit_url_button"),
                    ) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            }

            if (activeTab.isLoading && progressFraction > 0f) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

@Composable
fun FindInPageBar(
    query: String,
    activeIndex: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.find_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("find_input"),
                )
            }
            if (query.isNotEmpty()) {
                Text(
                    text = "$activeIndex/$totalMatches",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            IconButton(onClick = onPrev, modifier = Modifier.testTag("find_prev_button")) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_find_prev),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("find_next_button")) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_find_next),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("find_close_button")) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_find),
                )
            }
        }
    }
}

@Composable
fun OxideBottomBar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isHomePage: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        NavigationBarItem(
            selected = false,
            onClick = onBack,
            enabled = canGoBack,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            },
            label = { Text("Back", maxLines = 1) },
            modifier = Modifier.testTag("nav_back_button"),
        )
        NavigationBarItem(
            selected = false,
            onClick = onForward,
            enabled = canGoForward,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                )
            },
            label = { Text("Forward", maxLines = 1) },
            modifier = Modifier.testTag("nav_forward_button"),
        )
        NavigationBarItem(
            selected = isHomePage,
            onClick = onHome,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.cd_home),
                )
            },
            label = { Text("Home", maxLines = 1) },
            modifier = Modifier.testTag("nav_home_button"),
        )
        NavigationBarItem(
            selected = false,
            onClick = onTabs,
            icon = {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(if (tabCount > 99) "99+" else tabCount.toString())
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tab,
                        contentDescription = stringResource(R.string.cd_tabs),
                    )
                }
            },
            label = { Text("Tabs", maxLines = 1) },
            modifier = Modifier.testTag("nav_tabs_button"),
        )
        NavigationBarItem(
            selected = false,
            onClick = onMenu,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_menu),
                )
            },
            label = { Text("Menu", maxLines = 1) },
            modifier = Modifier.testTag("nav_menu_button"),
        )
    }
}

@Composable
fun OxideNavigationRail(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isHomePage: Boolean,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onNewTab: () -> Unit,
    onTabs: () -> Unit,
    onWorkbench: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = WindowInsets(0, 0, 0, 0),
        header = {
            FloatingActionButton(
                onClick = onNewTab,
                elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 12.dp)
                    .testTag("rail_new_tab_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_tab),
                )
            }
        },
    ) {
        NavigationRailItem(
            selected = false,
            onClick = onBack,
            enabled = canGoBack,
            icon = {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            },
            label = { Text("Back") },
        )
        NavigationRailItem(
            selected = false,
            onClick = onForward,
            enabled = canGoForward,
            icon = {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                )
            },
            label = { Text("Forward") },
        )
        NavigationRailItem(
            selected = isHomePage,
            onClick = onHome,
            icon = {
                Icon(
                    Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.cd_home),
                )
            },
            label = { Text("Home") },
        )
        NavigationRailItem(
            selected = false,
            onClick = onTabs,
            icon = {
                BadgedBox(
                    badge = {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(if (tabCount > 99) "99+" else tabCount.toString())
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tab,
                        contentDescription = stringResource(R.string.cd_tabs),
                    )
                }
            },
            label = { Text("Tabs") },
            modifier = Modifier.testTag("rail_tabs_button"),
        )
        NavigationRailItem(
            selected = false,
            onClick = onWorkbench,
            icon = {
                Icon(
                    Icons.Rounded.Science,
                    contentDescription = stringResource(R.string.action_workbench),
                )
            },
            label = { Text("Rust") },
            modifier = Modifier.testTag("rail_workbench_button"),
        )
        NavigationRailItem(
            selected = false,
            onClick = onMenu,
            icon = {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_menu),
                )
            },
            label = { Text("Menu") },
        )
    }
}

@Composable
fun AnimatedFindBarVisibility(
    visible: Boolean,
    query: String,
    activeIndex: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    AnimatedVisibility(visible = visible) {
        FindInPageBar(
            query = query,
            activeIndex = activeIndex,
            totalMatches = totalMatches,
            onQueryChange = onQueryChange,
            onPrev = onPrev,
            onNext = onNext,
            onClose = onClose,
        )
    }
}
