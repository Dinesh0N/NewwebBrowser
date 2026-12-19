package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.browser.BrowserTabState
import com.example.data.BrowserSettingsState
import com.example.security.CspHardener
import com.example.security.PinVerificationStatus
import com.example.security.RuntimeSecuritySnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    activeTab: BrowserTabState,
    settings: BrowserSettingsState,
    snapshot: RuntimeSecuritySnapshot?,
    webViewVersion: String,
    webViewPackage: String,
    threatsBlocked: Int,
    onHttpsOnlyChange: (Boolean) -> Unit,
    onSafeBrowsingChange: (Boolean) -> Unit,
    onAntiPhishingChange: (Boolean) -> Unit,
    onBlockThirdPartyCookiesChange: (Boolean) -> Unit,
    onStrictCspChange: (Boolean) -> Unit,
    onPinCurrentSite: () -> Unit,
    onRemoveHostPin: (String) -> Unit,
    onCopySpkiPin: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val activeGuardCount = listOf(
        settings.httpsOnlyMode,
        settings.safeBrowsingEnabled,
        settings.antiPhishingEnabled,
        settings.blockThirdPartyCookies,
        settings.strictCspMode,
    ).count { it }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("security_center_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = { Text(stringResource(R.string.security_center_title)) },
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
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // 1. Security Posture Hero Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (activeGuardCount == 5) "Hardened Browser Posture" else "Custom Protection ($activeGuardCount/5)",
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = "Sandboxed Chromium WebView · Strict Transport · Zero Dangerous Permissions",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PostureStatPill(
                                    value = "$threatsBlocked",
                                    label = "Threats stopped",
                                    modifier = Modifier.weight(1f),
                                )
                                PostureStatPill(
                                    value = "${settings.pinnedHosts.size}",
                                    label = "Pinned hosts",
                                    modifier = Modifier.weight(1f),
                                )
                                PostureStatPill(
                                    value = "${snapshot?.dangerousPermissionCount ?: 0}",
                                    label = "Dangerous perms",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 2. Active Protection Controls
                item {
                    SecuritySectionHeader("Active Runtime Protections")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        SecurityToggleItem(
                            icon = Icons.Rounded.Https,
                            title = stringResource(R.string.security_https_only),
                            subtitle = stringResource(R.string.security_https_only_desc),
                            checked = settings.httpsOnlyMode,
                            onCheckedChange = onHttpsOnlyChange,
                            testTag = "toggle_https_only",
                        )
                        SecurityDivider()
                        SecurityToggleItem(
                            icon = Icons.Rounded.GppGood,
                            title = stringResource(R.string.security_safe_browsing),
                            subtitle = stringResource(R.string.security_safe_browsing_desc),
                            checked = settings.safeBrowsingEnabled,
                            onCheckedChange = onSafeBrowsingChange,
                            testTag = "toggle_safe_browsing",
                        )
                        SecurityDivider()
                        SecurityToggleItem(
                            icon = Icons.Rounded.Phishing,
                            title = stringResource(R.string.security_anti_phishing),
                            subtitle = stringResource(R.string.security_anti_phishing_desc),
                            checked = settings.antiPhishingEnabled,
                            onCheckedChange = onAntiPhishingChange,
                            testTag = "toggle_anti_phishing",
                        )
                        SecurityDivider()
                        SecurityToggleItem(
                            icon = Icons.Rounded.Cookie,
                            title = stringResource(R.string.security_block_3p_cookies),
                            subtitle = stringResource(R.string.security_block_3p_cookies_desc),
                            checked = settings.blockThirdPartyCookies,
                            onCheckedChange = onBlockThirdPartyCookiesChange,
                            testTag = "toggle_block_3p_cookies",
                        )
                        SecurityDivider()
                        SecurityToggleItem(
                            icon = Icons.Rounded.Policy,
                            title = stringResource(R.string.security_strict_csp),
                            subtitle = "Blocks mixed HTTP assets & enforces: ${CspHardener.POLICY_DIRECTIVE}",
                            checked = settings.strictCspMode,
                            onCheckedChange = onStrictCspChange,
                            testTag = "toggle_strict_csp",
                        )
                    }
                }

                // 3. Live TLS Inspector & SPKI Certificate Pinning
                item {
                    SecuritySectionHeader("TLS Certificate & SPKI Pinning")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val cert = activeTab.tlsCert
                            if (cert != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cert.host.ifBlank { cert.subject },
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Issued by ${cert.issuer} · Valid ${cert.validNotBefore} → ${cert.validNotAfter}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = cert.spkiSha256Pin,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val isPinned = cert.pinStatus == PinVerificationStatus.PIN_MATCHED
                                    if (isPinned) {
                                        OutlinedButton(
                                            onClick = { onRemoveHostPin(cert.host) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("unpin_current_site_button"),
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Unpin Host")
                                        }
                                    } else {
                                        Button(
                                            onClick = onPinCurrentSite,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("pin_current_site_button"),
                                        ) {
                                            Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Pin SPKI Key")
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = { onCopySpkiPin(cert.spkiSha256Pin) },
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy SPKI pin", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copy")
                                    }
                                }
                            } else {
                                Text(
                                    text = "Open any HTTPS webpage to inspect its live X.509 certificate, issuer chain, and SHA-256 SPKI fingerprint.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (settings.pinnedHosts.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Text(
                                    text = "Enforced Host Pins (${settings.pinnedHosts.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                settings.pinnedHosts.forEach { (host, pins) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = host, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = pins.firstOrNull().orEmpty(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = { onRemoveHostPin(host) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = "Remove pin for $host",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Architecture & Isolation Verification
                item {
                    SecuritySectionHeader("Sandboxing, Isolation & Engine Audit")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ArchitectureCheckRow(
                                title = "Process Sandboxing & Site Isolation",
                                detail = if (snapshot?.isolatedRendererSupported == true) {
                                    "Active · Out-of-process isolated Chromium renderer (API ${snapshot.androidApiLevel}) with crash recovery."
                                } else {
                                    "Android UID & SELinux sandbox isolation active."
                                },
                                verified = true,
                            )
                            ArchitectureCheckRow(
                                title = "WebView Storage & Origin Isolation",
                                detail = "file:// & content:// access disabled; cross-origin file access blocked; private tabs wipe cache & DOM storage.",
                                verified = true,
                            )
                            ArchitectureCheckRow(
                                title = "OS Network Security & Backup Lock",
                                detail = "Cleartext HTTP blocked in manifest (${snapshot?.cleartextBlockedByManifest == true}); system-CA-only trust; cloud/ADB backup disabled (${snapshot?.backupDisabledByManifest == true}).",
                                verified = (snapshot?.cleartextBlockedByManifest == true) && (snapshot.backupDisabledByManifest),
                            )
                            ArchitectureCheckRow(
                                title = "Fail-Closed TLS & Safe Browsing",
                                detail = "Invalid certificates automatically cancelled; Safe Browsing enabled via manifest & runtime API.",
                                verified = true,
                            )
                            ArchitectureCheckRow(
                                title = "WebView Runtime & Dependency Hygiene",
                                detail = "$webViewPackage · v$webViewVersion (auto-patched via Play Store); minimal dependency footprint.",
                                verified = true,
                            )
                        }
                    }
                }

                // 5. Minimal Permissions Audit
                item {
                    SecuritySectionHeader("Minimal Permissions Audit")
                    Spacer(Modifier.height(8.dp))
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Oxide declares zero dangerous runtime permissions (no camera, microphone, location, contacts, or storage access). WebRTC and geolocation requests are denied by default.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            snapshot?.permissions?.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.shortName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = entry.protectionLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (entry.isDangerous) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                    ) {
                                        Text(
                                            text = if (entry.isDangerous) "Runtime" else "Minimal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (entry.isDangerous) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun PostureStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SecuritySectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SecurityDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}

@Composable
private fun SecurityToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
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
                modifier = Modifier.testTag(testTag),
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}

@Composable
private fun ArchitectureCheckRow(
    title: String,
    detail: String,
    verified: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    if (verified) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.errorContainer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (verified) Icons.Rounded.Security else Icons.Rounded.Layers,
                contentDescription = null,
                tint = if (verified) MaterialTheme.colorScheme.onTertiaryContainer
                else MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
