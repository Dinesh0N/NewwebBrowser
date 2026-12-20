package com.example

import com.example.browser.PageTranslateEngine
import com.example.browser.ReadAloudController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslateAndReadAloudTest {

    @Test
    fun buildTranslateUrl_encodesStandardAndHyphenatedHosts() {
        val standard = PageTranslateEngine.buildTranslateUrl(
            rawUrl = "https://en.wikipedia.org/wiki/Rust?oldid=123#intro",
            targetLangCode = "hi",
        )
        assertTrue(standard.startsWith("https://en-wikipedia-org.translate.goog/wiki/Rust?"))
        assertTrue(standard.contains("oldid=123"))
        assertTrue(standard.contains("_x_tr_tl=hi"))
        assertTrue(standard.endsWith("#intro"))
        assertTrue(PageTranslateEngine.isTranslatedUrl(standard))
        assertEquals("hi", PageTranslateEngine.detectCurrentTargetLang(standard))

        val hyphenated = PageTranslateEngine.buildTranslateUrl(
            rawUrl = "https://www.rust-lang.org/learn",
            targetLangCode = "ta",
        )
        assertTrue(hyphenated.startsWith("https://www-rust--lang-org.translate.goog/learn?"))
        assertTrue(hyphenated.contains("_x_tr_tl=ta"))
    }

    @Test
    fun buildTranslateUrl_unwrapsAlreadyTranslatedUrlWithoutDoubleWrapping() {
        val first = PageTranslateEngine.buildTranslateUrl("https://www.rust-lang.org/tools", "hi")
        val switched = PageTranslateEngine.buildTranslateUrl(first, "es")
        assertTrue(switched.startsWith("https://www-rust--lang-org.translate.goog/tools?"))
        assertFalse(switched.contains("translate-goog.translate.goog"))
        assertEquals("es", PageTranslateEngine.detectCurrentTargetLang(switched))
    }

    @Test
    fun restoreOriginalUrl_reversesHyphenatedHostsAndLegacyProxy() {
        val translated = PageTranslateEngine.buildTranslateUrl(
            rawUrl = "https://www.rust-lang.org/learn?tab=book#start",
            targetLangCode = "fr",
        )
        val restored = PageTranslateEngine.restoreOriginalUrl(translated)
        assertEquals("https://www.rust-lang.org/learn?tab=book#start", restored)
        assertFalse(PageTranslateEngine.isTranslatedUrl(restored))

        val legacy = "https://translate.google.com/translate?sl=auto&tl=en&u=https%3A%2F%2Fexample.com%2Fdocs%3Fp%3D1"
        assertTrue(PageTranslateEngine.isTranslatedUrl(legacy))
        assertEquals("https://example.com/docs?p=1", PageTranslateEngine.restoreOriginalUrl(legacy))
    }

    @Test
    fun buildTranslateUrl_usesLegacyFallbackForIpLiterals() {
        val ipUrl = PageTranslateEngine.buildTranslateUrl("http://192.168.1.5/status", "de")
        assertTrue(ipUrl.startsWith("https://translate.google.com/translate?"))
        assertTrue(ipUrl.contains("tl=de"))
    }

    @Test
    fun splitIntoSpeakableChunks_preservesShortAndSplitsLongOnSentenceBoundaries() {
        val shortParagraph = "Oxide Browser v2.0 reads webpages smoothly."
        val longParagraph = buildString {
            repeat(12) { idx ->
                append("Sentence number $idx explains how on-device Text-to-Speech handles long articles cleanly. ")
            }
        }
        val chunks = ReadAloudController.splitIntoSpeakableChunks(
            paragraphs = listOf(" ", "a", shortParagraph, longParagraph),
            maxChars = 220,
        )
        assertTrue(chunks.size >= 4)
        assertEquals(shortParagraph, chunks.first())
        assertTrue(chunks.all { it.length <= 220 })
    }
}
