package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Phishing
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.security.PhishingRiskLevel
import com.example.security.SecurityWarningState

@Composable
fun SecurityWarningInterstitial(
    warning: SecurityWarningState,
    onGoBackSafe: () -> Unit,
    onProceedPhishing: () -> Unit,
    onRemovePinAndRetry: (String) -> Unit,
) {
    BackHandler(onBack = onGoBackSafe)

    val (icon, title, subtitle, details) = when (warning) {
        is SecurityWarningState.PhishingWarning -> Quad(
            Icons.Rounded.Phishing,
            if (warning.riskLevel == PhishingRiskLevel.HIGH_RISK) {
                "Suspected Phishing Site Blocked"
            } else {
                "Suspicious Link Detected"
            },
            "Oxide's anti-phishing guard paused navigation to protect your credentials.",
            warning.reasons,
        )
        is SecurityWarningState.SafeBrowsingWarning -> Quad(
            Icons.Rounded.ReportProblem,
            "Dangerous Site Ahead",
            "Google Safe Browsing flagged this page as: ${warning.threatTypeLabel}.",
            listOf(
                "Attackers on this site may attempt to steal passwords, payment details, or install harmful software.",
                "Connection has been safely halted.",
            ),
        )
        is SecurityWarningState.TlsErrorWarning -> Quad(
            Icons.Rounded.LockOpen,
            "Your Connection Is Not Private",
            warning.primaryErrorLabel,
            listOf(
                "Certificate issuer: ${warning.issuer}",
                "Oxide enforces fail-closed TLS validation and refuses untrusted certificates to prevent interception.",
            ),
        )
        is SecurityWarningState.PinMismatchWarning -> Quad(
            Icons.Rounded.GppMaybe,
            "Certificate Pin Mismatch",
            "The TLS public key presented by ${warning.host} does not match your saved SPKI pin.",
            listOf(
                "Observed key: ${warning.observedPin}",
                "Expected pin: ${warning.expectedPins.firstOrNull().orEmpty()}",
                "This may indicate a certificate rotation or an active network interception attempt.",
            ),
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(40.dp),
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = warning.url,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        details.forEach { line ->
                            Text(
                                text = "• $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onGoBackSafe,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("warning_back_to_safety_button"),
                ) {
                    Text("Back to safety")
                }

                when (warning) {
                    is SecurityWarningState.PhishingWarning -> {
                        OutlinedButton(
                            onClick = onProceedPhishing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("warning_proceed_button"),
                        ) {
                            Text("Continue anyway (not recommended)")
                        }
                    }
                    is SecurityWarningState.PinMismatchWarning -> {
                        OutlinedButton(
                            onClick = { onRemovePinAndRetry(warning.host) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("warning_remove_pin_button"),
                        ) {
                            Text("Remove saved pin for ${warning.host}")
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
