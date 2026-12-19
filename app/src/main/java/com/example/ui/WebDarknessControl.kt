package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.browser.WebDarkModeEngine
import kotlin.math.roundToInt

private data class DarknessPreset(val label: String, val level: Int)

private val DarknessPresets = listOf(
    DarknessPreset("White", 0),
    DarknessPreset("Soft", 35),
    DarknessPreset("Dark", 80),
    DarknessPreset("AMOLED Black", 100),
)

@Composable
fun WebDarknessSliderCard(
    enabled: Boolean,
    level: Int,
    onLevelChange: (Int) -> Unit,
    showLivePreview: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val effectiveLevel = if (enabled) level.coerceIn(0, 100) else 0
    val palette = WebDarkModeEngine.computePalette(effectiveLevel)
    val previewBg = Color(WebDarkModeEngine.backgroundArgb(effectiveLevel))
    val previewInk = if (palette.isDark) Color(0xFFF2F2F2) else Color(0xFF141414)
    val previewLink = if (palette.isDark) Color(0xFF8AB4F8) else Color(0xFF1A56DB)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Contrast,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Page Color Tone",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(previewBg)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
                Text(
                    text = "${palette.label} · ${palette.backgroundHex} ($effectiveLevel%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Visual White -> Black gradient bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFBDBDBD),
                            Color(0xFF616161),
                            Color(0xFF1A1A1A),
                            Color(0xFF000000),
                        ),
                    ),
                )
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )

        Slider(
            value = effectiveLevel.toFloat(),
            onValueChange = { onLevelChange(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("web_darkness_slider"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "White (#FFFFFF)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Black (#000000)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Quick preset chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DarknessPresets.forEach { preset ->
                val selected = effectiveLevel == preset.level
                FilterChip(
                    selected = selected,
                    onClick = { onLevelChange(preset.level) },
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
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("darkness_preset_${preset.level}"),
                )
            }
        }

        if (showLivePreview) {
            Spacer(Modifier.height(2.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = previewBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Live Web Page Preview",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = previewInk,
                    )
                    Text(
                        text = "Text stays sharp and readable while photos and videos keep their original colors.",
                        style = MaterialTheme.typography.bodySmall,
                        color = previewInk.copy(alpha = 0.85f),
                    )
                    Text(
                        text = "oxide.browser/docs",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewLink,
                    )
                }
            }
        }
    }
}
