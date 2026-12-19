package com.example.browser

import kotlin.math.roundToInt

/**
 * Pure-Kotlin color math and CSS generator for Oxide's custom White-to-Black Web Page Tone slider.
 *
 * Level range: 0 (Pure White #FFFFFF) -> 100 (Pure AMOLED Black #000000).
 * Replaces buggy CSS filter inversion (which caused double-inversion light gray artifacts)
 * with explicit high-contrast color-scheme & surface overrides while preserving images/videos.
 */
data class WebTonePalette(
    val level: Int,
    val backgroundHex: String,
    val surfaceHex: String,
    val textHex: String,
    val mutedTextHex: String,
    val linkHex: String,
    val borderHex: String,
    val isDark: Boolean,
    val label: String,
)

object WebDarkModeEngine {

    fun computePalette(rawLevel: Int): WebTonePalette {
        val level = rawLevel.coerceIn(0, 100)
        // Map 0 -> 255 (#FFFFFF Pure White) smoothly down to 100 -> 0 (#000000 Pure Black)
        val bgChannel = ((100 - level) * 255.0 / 100.0).roundToInt().coerceIn(0, 255)
        val isDark = level >= 50

        val surfaceChannel = if (isDark) {
            (bgChannel + 18).coerceAtMost(255)
        } else {
            (bgChannel - 12).coerceAtLeast(0)
        }

        val borderChannel = if (isDark) {
            (bgChannel + 38).coerceAtMost(255)
        } else {
            (bgChannel - 34).coerceAtLeast(0)
        }

        val textHex = when {
            level >= 90 -> "#F5F5F5"
            level >= 50 -> "#EAEAEA"
            else -> "#121212"
        }
        val mutedTextHex = when {
            level >= 50 -> "#B8BCC2"
            else -> "#44474E"
        }
        val linkHex = if (isDark) "#8AB4F8" else "#1A56DB"

        val label = when {
            level == 0 -> "Pure White"
            level < 35 -> "Warm Light"
            level < 50 -> "Dimmed Paper"
            level < 75 -> "Slate Dark"
            level < 95 -> "Deep Dark"
            else -> "AMOLED Black"
        }

        return WebTonePalette(
            level = level,
            backgroundHex = grayHex(bgChannel),
            surfaceHex = grayHex(surfaceChannel),
            textHex = textHex,
            mutedTextHex = mutedTextHex,
            linkHex = linkHex,
            borderHex = grayHex(borderChannel),
            isDark = isDark,
            label = label,
        )
    }

    fun backgroundArgb(rawLevel: Int): Int {
        val level = rawLevel.coerceIn(0, 100)
        val c = ((100 - level) * 255.0 / 100.0).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (c shl 16) or (c shl 8) or c
    }

    fun buildInjectionJs(enabled: Boolean, rawLevel: Int): String {
        val level = rawLevel.coerceIn(0, 100)
        if (!enabled || level == 0) {
            return REMOVE_STYLE_JS
        }
        val p = computePalette(level)
        val scheme = if (p.isDark) "dark" else "light"
        val css = buildString {
            append(":root { color-scheme: $scheme !important; } ")
            append("html, body { background-color: ${p.backgroundHex} !important; background-image: none !important; color: ${p.textHex} !important; } ")
            append("main, article, section, header, nav, footer, aside, div, form, fieldset, dialog, table, thead, tbody, tr, td, th, ul, ol, li, dl, dd, dt, blockquote, figure, figcaption, pre, code { ")
            append("background-color: ${p.backgroundHex} !important; color: ${p.textHex} !important; border-color: ${p.borderHex} !important; } ")
            append("input, textarea, select, button, [role='button'], [role='textbox'], [role='search'] { ")
            append("background-color: ${p.surfaceHex} !important; color: ${p.textHex} !important; border-color: ${p.borderHex} !important; } ")
            append("h1, h2, h3, h4, h5, h6, p, span, label, strong, em, small, b, i { color: ${p.textHex} !important; } ")
            append("a, a * { color: ${p.linkHex} !important; } ")
            append("::placeholder { color: ${p.mutedTextHex} !important; } ")
            append("img, video, picture, canvas, svg, iframe { filter: none !important; background-color: transparent !important; }")
        }
        val escapedCss = css.replace("\\", "\\\\").replace("'", "\\'")
        return """
(function() {
  try {
    var oldLegacy = document.getElementById('__oxide_force_dark__');
    if (oldLegacy) oldLegacy.remove();
    var id = '__oxide_web_tone__';
    var st = document.getElementById(id);
    if (!st) {
      st = document.createElement('style');
      st.id = id;
      (document.head || document.documentElement).appendChild(st);
    }
    st.textContent = '$escapedCss';
  } catch (e) {}
})();
        """.trimIndent()
    }

    private fun grayHex(channel: Int): String {
        val hex = channel.coerceIn(0, 255).toString(16).uppercase().padStart(2, '0')
        return "#$hex$hex$hex"
    }

    private const val REMOVE_STYLE_JS = """
(function() {
  try {
    var el1 = document.getElementById('__oxide_web_tone__');
    if (el1) el1.remove();
    var el2 = document.getElementById('__oxide_force_dark__');
    if (el2) el2.remove();
  } catch (e) {}
})();
"""
}
