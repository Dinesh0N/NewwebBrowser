package com.example

import com.example.workbench.ParsedOrigin
import com.example.workbench.UrlCanonicalizer
import com.example.workbench.UrlParitySuite
import com.example.workbench.UrlParseError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlCanonicalizerTest {

    @Test
    fun allSixteenChromiumParityCasesPass() {
        val results = UrlParitySuite.runAll()
        assertEquals(16, results.size)
        val failures = results.filterNot { it.passed }
        assertTrue(
            "Parity failures: ${failures.joinToString { "${it.testCase.id}: got '${it.parsed.canonicalSpec}' (valid=${it.parsed.isValid})" }}",
            failures.isEmpty(),
        )
    }

    @Test
    fun byteSpansSliceExactComponentsFromCanonicalSpec() {
        val parsed = UrlCanonicalizer.parse("https://docs.rs:8443/cxx/latest/?q=bridge#ffi")
        assertTrue(parsed.isValid)
        val spec = parsed.canonicalSpec
        assertEquals("https", spec.substring(parsed.schemeSpan.start, parsed.schemeSpan.start + parsed.schemeSpan.length))
        assertEquals("docs.rs", spec.substring(parsed.hostSpan.start, parsed.hostSpan.start + parsed.hostSpan.length))
        assertEquals("8443", spec.substring(parsed.portSpan.start, parsed.portSpan.start + parsed.portSpan.length))
        assertEquals("/cxx/latest/", spec.substring(parsed.pathSpan.start, parsed.pathSpan.start + parsed.pathSpan.length))
        assertEquals("q=bridge", spec.substring(parsed.querySpan.start, parsed.querySpan.start + parsed.querySpan.length))
        assertEquals("ffi", spec.substring(parsed.fragmentSpan.start, parsed.fragmentSpan.start + parsed.fragmentSpan.length))
        assertEquals(ParsedOrigin.Tuple("https", "docs.rs", 8443), parsed.origin)
    }

    @Test
    fun rejectsEmptyAndMissingSchemeWithoutBase() {
        val empty = UrlCanonicalizer.parse("   ")
        assertFalse(empty.isValid)
        assertEquals(UrlParseError.EMPTY_INPUT, empty.error)

        val noScheme = UrlCanonicalizer.parse("rust-lang.org/learn")
        assertFalse(noScheme.isValid)
        assertEquals(UrlParseError.MISSING_SCHEME, noScheme.error)
    }
}
