package com.example

import com.example.browser.WebDarkModeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDarkModeEngineTest {

    @Test
    fun `level 0 produces pure white and removes custom style`() {
        val palette = WebDarkModeEngine.computePalette(0)
        assertEquals("#FFFFFF", palette.backgroundHex)
        assertFalse(palette.isDark)
        assertEquals(0xFFFFFFFF.toInt(), WebDarkModeEngine.backgroundArgb(0))

        val js = WebDarkModeEngine.buildInjectionJs(enabled = true, rawLevel = 0)
        assertTrue(js.contains("remove()"))
        assertFalse(js.contains("invert("))
    }

    @Test
    fun `level 100 produces pure AMOLED black without css filter inversion`() {
        val palette = WebDarkModeEngine.computePalette(100)
        assertEquals("#000000", palette.backgroundHex)
        assertTrue(palette.isDark)
        assertEquals("AMOLED Black", palette.label)
        assertEquals(0xFF000000.toInt(), WebDarkModeEngine.backgroundArgb(100))

        val js = WebDarkModeEngine.buildInjectionJs(enabled = true, rawLevel = 100)
        assertTrue(js.contains("#000000"))
        assertTrue(js.contains("color-scheme: dark"))
        assertFalse(js.contains("invert("))
    }

    @Test
    fun `intermediate levels smoothly darken from white to black`() {
        val light = WebDarkModeEngine.computePalette(25)
        val mid = WebDarkModeEngine.computePalette(50)
        val deep = WebDarkModeEngine.computePalette(85)

        assertFalse(light.isDark)
        assertTrue(mid.isDark)
        assertTrue(deep.isDark)

        // Ensure ARGB brightness strictly decreases as darkness level increases
        val c0 = WebDarkModeEngine.backgroundArgb(0) and 0xFF
        val c25 = WebDarkModeEngine.backgroundArgb(25) and 0xFF
        val c50 = WebDarkModeEngine.backgroundArgb(50) and 0xFF
        val c85 = WebDarkModeEngine.backgroundArgb(85) and 0xFF
        val c100 = WebDarkModeEngine.backgroundArgb(100) and 0xFF

        assertTrue(c0 > c25 && c25 > c50 && c50 > c85 && c85 > c100)
        assertEquals(255, c0)
        assertEquals(0, c100)
    }

    @Test
    fun `disabled state removes injected style regardless of level`() {
        val js = WebDarkModeEngine.buildInjectionJs(enabled = false, rawLevel = 100)
        assertTrue(js.contains("remove()"))
        assertFalse(js.contains("#000000"))
    }
}
