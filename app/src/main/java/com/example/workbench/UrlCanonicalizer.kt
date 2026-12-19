package com.example.workbench

import java.util.Locale

data class UrlSpan(val start: Int, val length: Int) {
    val isValid: Boolean get() = start >= 0 && length > 0
}

enum class UrlParseError(val code: String, val message: String) {
    EMPTY_INPUT("EmptyInput", "URL input is empty."),
    MISSING_SCHEME("MissingScheme", "Absolute URL requires a valid scheme (e.g., https://)."),
    INVALID_SCHEME("InvalidScheme", "Scheme must start with an ASCII letter and contain only [a-z0-9+.-]."),
    MISSING_HOST("MissingHost", "Special hierarchical URL requires a non-empty host."),
    INVALID_PORT("InvalidPort", "Port must be an unsigned 16-bit integer (0..65535)."),
    INVALID_IPV6("InvalidIpv6", "Malformed IPv6 bracketed literal."),
    INVALID_BASE("InvalidBase", "Cannot resolve relative URL against an invalid base URL."),
}

sealed interface ParsedOrigin {
    val serialized: String

    data class Tuple(val scheme: String, val host: String, val port: Int) : ParsedOrigin {
        override val serialized: String
            get() = if (UrlCanonicalizer.defaultPortFor(scheme) == port) {
                "$scheme://$host"
            } else {
                "$scheme://$host:$port"
            }
    }

    data object Opaque : ParsedOrigin {
        override val serialized: String = "null (opaque)"
    }
}

data class ParsedUrlResult(
    val rawInput: String,
    val baseUrl: String? = null,
    val canonicalSpec: String = "",
    val isValid: Boolean = false,
    val error: UrlParseError? = null,
    val scheme: String = "",
    val host: String = "",
    val port: Int? = null,
    val effectivePort: Int? = null,
    val isDefaultPortStripped: Boolean = false,
    val path: String = "",
    val query: String? = null,
    val fragment: String? = null,
    val schemeSpan: UrlSpan = UrlSpan(-1, 0),
    val hostSpan: UrlSpan = UrlSpan(-1, 0),
    val portSpan: UrlSpan = UrlSpan(-1, 0),
    val pathSpan: UrlSpan = UrlSpan(-1, 0),
    val querySpan: UrlSpan = UrlSpan(-1, 0),
    val fragmentSpan: UrlSpan = UrlSpan(-1, 0),
    val origin: ParsedOrigin = ParsedOrigin.Opaque,
)

/**
 * Deterministic URL parser and canonicalizer modeling Chromium's //url (url_parse + url_canon + GURL + Origin).
 * Pure JVM/Kotlin with zero Android framework dependencies so identical parity assertions execute in both
 * the in-app Parity Lab and JVM JUnit tests.
 */
object UrlCanonicalizer {
    private val specialSchemes = mapOf(
        "http" to 80,
        "https" to 443,
        "ws" to 80,
        "wss" to 443,
        "ftp" to 21,
        "file" to -1,
    )

    fun defaultPortFor(scheme: String): Int? {
        val port = specialSchemes[scheme.lowercase(Locale.US)] ?: return null
        return if (port > 0) port else null
    }

    fun parse(rawInput: String, baseUrl: String? = null): ParsedUrlResult {
        val cleaned = stripControlCharsAndTrim(rawInput)
        if (cleaned.isEmpty()) {
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.EMPTY_INPUT)
        }

        val schemeSplit = extractScheme(cleaned)
        if (schemeSplit == null) {
            if (!baseUrl.isNullOrBlank()) {
                return resolveRelative(rawInput, cleaned, baseUrl)
            }
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.MISSING_SCHEME)
        }

        val (scheme, rest) = schemeSplit
        if (!isValidScheme(scheme)) {
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.INVALID_SCHEME)
        }

        val isSpecial = specialSchemes.containsKey(scheme)
        return if (isSpecial) {
            parseSpecialUrl(rawInput, baseUrl, scheme, rest)
        } else {
            parseOpaqueOrGenericUrl(rawInput, baseUrl, scheme, rest)
        }
    }

    private fun resolveRelative(rawInput: String, relative: String, baseRaw: String): ParsedUrlResult {
        val base = parse(baseRaw)
        if (!base.isValid || !specialSchemes.containsKey(base.scheme)) {
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseRaw, error = UrlParseError.INVALID_BASE)
        }

        val normalizedRel = relative.replace('\\', '/')
        val candidate = when {
            normalizedRel.startsWith("//") -> "${base.scheme}:$normalizedRel"
            normalizedRel.startsWith("#") -> {
                val withoutFrag = base.canonicalSpec.substringBefore('#')
                "$withoutFrag$normalizedRel"
            }
            normalizedRel.startsWith("?") -> {
                val withoutQueryOrFrag = base.canonicalSpec.substringBefore('#').substringBefore('?')
                "$withoutQueryOrFrag$normalizedRel"
            }
            normalizedRel.startsWith("/") -> {
                val authority = buildAuthority(base.scheme, base.host, base.port)
                "${base.scheme}://$authority$normalizedRel"
            }
            else -> {
                val authority = buildAuthority(base.scheme, base.host, base.port)
                val baseDir = base.path.substringBeforeLast('/', "") + "/"
                "${base.scheme}://$authority$baseDir$normalizedRel"
            }
        }
        return parse(candidate).copy(rawInput = rawInput, baseUrl = baseRaw)
    }

    private fun parseSpecialUrl(
        rawInput: String,
        baseUrl: String?,
        scheme: String,
        rest: String,
    ): ParsedUrlResult {
        val normalizedSlashes = rest.replace('\\', '/')
        val withoutLeadingSlashes = normalizedSlashes.trimStart('/')
        if (scheme == "file") {
            val (pathAndQuery, fragment) = splitOnce(withoutLeadingSlashes, '#')
            val (rawPath, rawQuery) = splitOnce(pathAndQuery, '?')
            val canonicalPath = canonicalizePath("/$rawPath")
            val canonicalQuery = rawQuery?.let { canonicalizeQuery(it) }
            val canonicalFragment = fragment?.let { canonicalizeFragment(it) }
            return assembleResult(
                rawInput = rawInput,
                baseUrl = baseUrl,
                scheme = scheme,
                host = "",
                explicitPort = null,
                effectivePort = null,
                isDefaultPortStripped = false,
                path = canonicalPath,
                query = canonicalQuery,
                fragment = canonicalFragment,
                origin = ParsedOrigin.Opaque,
            )
        }

        val (beforeFragment, rawFragment) = splitOnce(withoutLeadingSlashes, '#')
        val (beforeQuery, rawQuery) = splitOnce(beforeFragment, '?')

        val slashIdx = beforeQuery.indexOf('/')
        val authorityPart = if (slashIdx >= 0) beforeQuery.substring(0, slashIdx) else beforeQuery
        val rawPath = if (slashIdx >= 0) beforeQuery.substring(slashIdx) else "/"

        // Strip optional userinfo for host extraction while preserving canonical safety
        val hostPortPart = authorityPart.substringAfterLast('@')
        if (hostPortPart.isEmpty()) {
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.MISSING_HOST)
        }

        val (rawHost, rawPortStr) = splitHostAndPort(hostPortPart)
            ?: return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.INVALID_IPV6)

        if (rawHost.isEmpty()) {
            return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.MISSING_HOST)
        }

        val canonicalHost = canonicalizeHost(rawHost)
            ?: return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.INVALID_IPV6)

        val defaultPort = defaultPortFor(scheme)
        var parsedPort: Int? = null
        var defaultStripped = false
        if (rawPortStr != null) {
            if (rawPortStr.isNotEmpty()) {
                val portVal = rawPortStr.toIntOrNull()
                if (portVal == null || portVal !in 0..65535) {
                    return ParsedUrlResult(rawInput = rawInput, baseUrl = baseUrl, error = UrlParseError.INVALID_PORT)
                }
                if (defaultPort != null && portVal == defaultPort) {
                    parsedPort = null
                    defaultStripped = true
                } else {
                    parsedPort = portVal
                }
            }
        }

        val effectivePort = parsedPort ?: defaultPort
        val canonicalPath = canonicalizePath(rawPath)
        val canonicalQuery = rawQuery?.let { canonicalizeQuery(it) }
        val canonicalFragment = rawFragment?.let { canonicalizeFragment(it) }
        val origin = if (effectivePort != null) {
            ParsedOrigin.Tuple(scheme = scheme, host = canonicalHost, port = effectivePort)
        } else {
            ParsedOrigin.Opaque
        }

        return assembleResult(
            rawInput = rawInput,
            baseUrl = baseUrl,
            scheme = scheme,
            host = canonicalHost,
            explicitPort = parsedPort,
            effectivePort = effectivePort,
            isDefaultPortStripped = defaultStripped,
            path = canonicalPath,
            query = canonicalQuery,
            fragment = canonicalFragment,
            origin = origin,
        )
    }

    private fun parseOpaqueOrGenericUrl(
        rawInput: String,
        baseUrl: String?,
        scheme: String,
        rest: String,
    ): ParsedUrlResult {
        val (beforeFragment, rawFragment) = splitOnce(rest, '#')
        val (rawPath, rawQuery) = splitOnce(beforeFragment, '?')
        val canonicalQuery = rawQuery?.let { canonicalizeQuery(it) }
        val canonicalFragment = rawFragment?.let { canonicalizeFragment(it) }

        val sb = StringBuilder()
        val schemeStart = 0
        sb.append(scheme)
        val schemeSpan = UrlSpan(schemeStart, scheme.length)
        sb.append(':')
        val pathStart = sb.length
        sb.append(rawPath)
        val pathSpan = UrlSpan(pathStart, rawPath.length)

        var querySpan = UrlSpan(-1, 0)
        if (canonicalQuery != null) {
            sb.append('?')
            val qStart = sb.length
            sb.append(canonicalQuery)
            querySpan = UrlSpan(qStart, canonicalQuery.length)
        }
        var fragmentSpan = UrlSpan(-1, 0)
        if (canonicalFragment != null) {
            sb.append('#')
            val fStart = sb.length
            sb.append(canonicalFragment)
            fragmentSpan = UrlSpan(fStart, canonicalFragment.length)
        }

        return ParsedUrlResult(
            rawInput = rawInput,
            baseUrl = baseUrl,
            canonicalSpec = sb.toString(),
            isValid = true,
            scheme = scheme,
            path = rawPath,
            query = canonicalQuery,
            fragment = canonicalFragment,
            schemeSpan = schemeSpan,
            pathSpan = pathSpan,
            querySpan = querySpan,
            fragmentSpan = fragmentSpan,
            origin = ParsedOrigin.Opaque,
        )
    }

    private fun assembleResult(
        rawInput: String,
        baseUrl: String?,
        scheme: String,
        host: String,
        explicitPort: Int?,
        effectivePort: Int?,
        isDefaultPortStripped: Boolean,
        path: String,
        query: String?,
        fragment: String?,
        origin: ParsedOrigin,
    ): ParsedUrlResult {
        val sb = StringBuilder()
        val schemeStart = 0
        sb.append(scheme)
        val schemeSpan = UrlSpan(schemeStart, scheme.length)
        sb.append("://")

        val hostStart = sb.length
        sb.append(host)
        val hostSpan = if (host.isNotEmpty()) UrlSpan(hostStart, host.length) else UrlSpan(-1, 0)

        var portSpan = UrlSpan(-1, 0)
        if (explicitPort != null) {
            sb.append(':')
            val portStr = explicitPort.toString()
            val pStart = sb.length
            sb.append(portStr)
            portSpan = UrlSpan(pStart, portStr.length)
        }

        val pathStart = sb.length
        sb.append(path)
        val pathSpan = UrlSpan(pathStart, path.length)

        var querySpan = UrlSpan(-1, 0)
        if (query != null) {
            sb.append('?')
            val qStart = sb.length
            sb.append(query)
            querySpan = UrlSpan(qStart, query.length)
        }

        var fragmentSpan = UrlSpan(-1, 0)
        if (fragment != null) {
            sb.append('#')
            val fStart = sb.length
            sb.append(fragment)
            fragmentSpan = UrlSpan(fStart, fragment.length)
        }

        return ParsedUrlResult(
            rawInput = rawInput,
            baseUrl = baseUrl,
            canonicalSpec = sb.toString(),
            isValid = true,
            scheme = scheme,
            host = host,
            port = explicitPort,
            effectivePort = effectivePort,
            isDefaultPortStripped = isDefaultPortStripped,
            path = path,
            query = query,
            fragment = fragment,
            schemeSpan = schemeSpan,
            hostSpan = hostSpan,
            portSpan = portSpan,
            pathSpan = pathSpan,
            querySpan = querySpan,
            fragmentSpan = fragmentSpan,
            origin = origin,
        )
    }

    private fun buildAuthority(scheme: String, host: String, port: Int?): String {
        val defaultPort = defaultPortFor(scheme)
        return if (port != null && port != defaultPort) "$host:$port" else host
    }

    private fun stripControlCharsAndTrim(input: String): String {
        val trimmed = input.trim { it <= ' ' }
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            if (ch != '\t' && ch != '\r' && ch != '\n') {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun extractScheme(input: String): Pair<String, String>? {
        val colonIndex = input.indexOf(':')
        if (colonIndex <= 0) return null
        val candidate = input.substring(0, colonIndex)
        if (!candidate.first().isLetter()) return null
        if (!candidate.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) {
            return null
        }
        return candidate.lowercase(Locale.US) to input.substring(colonIndex + 1)
    }

    private fun isValidScheme(scheme: String): Boolean {
        if (scheme.isEmpty() || !scheme.first().isLetter()) return false
        return scheme.all { it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '-' || it == '.' }
    }

    private fun splitOnce(input: String, delimiter: Char): Pair<String, String?> {
        val idx = input.indexOf(delimiter)
        return if (idx < 0) input to null else input.substring(0, idx) to input.substring(idx + 1)
    }

    private fun splitHostAndPort(hostPort: String): Pair<String, String?>? {
        if (hostPort.startsWith("[")) {
            val closeIdx = hostPort.indexOf(']')
            if (closeIdx < 0) return null
            val host = hostPort.substring(0, closeIdx + 1)
            val tail = hostPort.substring(closeIdx + 1)
            return when {
                tail.isEmpty() -> host to null
                tail.startsWith(":") -> host to tail.substring(1)
                else -> null
            }
        }
        val colonIdx = hostPort.lastIndexOf(':')
        return if (colonIdx < 0) {
            hostPort to null
        } else {
            hostPort.substring(0, colonIdx) to hostPort.substring(colonIdx + 1)
        }
    }

    private fun canonicalizeHost(rawHost: String): String? {
        if (rawHost.startsWith("[") && rawHost.endsWith("]")) {
            val inner = rawHost.substring(1, rawHost.length - 1)
            val compressed = canonicalizeIpv6(inner) ?: return null
            return "[$compressed]"
        }
        val lowered = rawHost.lowercase(Locale.US)
        val ipv4 = tryCanonicalizeIpv4(lowered)
        if (ipv4 != null) return ipv4
        return normalizePercentEncoding(lowered, encodeSpace = false)
    }

    private fun tryCanonicalizeIpv4(host: String): String? {
        val stripped = if (host.endsWith('.')) host.dropLast(1) else host
        if (stripped.isEmpty()) return null
        val parts = stripped.split('.')
        if (parts.size > 4 || parts.any { it.isEmpty() }) return null
        val parsedNumbers = ArrayList<Long>(parts.size)
        for (part in parts) {
            val value = parseIpv4Part(part) ?: return null
            parsedNumbers.add(value)
        }
        for (i in 0 until parsedNumbers.lastIndex) {
            if (parsedNumbers[i] > 255L) return null
        }
        val maxLast = 1L shl (8 * (5 - parsedNumbers.size))
        if (parsedNumbers.last() >= maxLast) return null

        var ipv4 = parsedNumbers.last()
        for (i in 0 until parsedNumbers.lastIndex) {
            ipv4 += parsedNumbers[i] shl (8 * (3 - i))
        }
        val b0 = (ipv4 shr 24) and 0xFF
        val b1 = (ipv4 shr 16) and 0xFF
        val b2 = (ipv4 shr 8) and 0xFF
        val b3 = ipv4 and 0xFF
        return "$b0.$b1.$b2.$b3"
    }

    private fun parseIpv4Part(part: String): Long? {
        return when {
            part.startsWith("0x") || part.startsWith("0X") -> {
                val hex = part.substring(2)
                if (hex.isEmpty()) 0L else hex.toLongOrNull(16)
            }
            part.length > 1 && part.startsWith("0") -> {
                part.substring(1).toLongOrNull(8)
            }
            else -> part.toLongOrNull(10)
        }
    }

    private fun canonicalizeIpv6(raw: String): String? {
        val lower = raw.lowercase(Locale.US)
        val doubleColonIdx = lower.indexOf("::")
        if (doubleColonIdx != lower.lastIndexOf("::")) return null

        val groups = IntArray(8)
        if (doubleColonIdx >= 0) {
            val leftStr = lower.substring(0, doubleColonIdx)
            val rightStr = lower.substring(doubleColonIdx + 2)
            val leftParts = if (leftStr.isEmpty()) emptyList() else leftStr.split(':')
            val rightParts = if (rightStr.isEmpty()) emptyList() else rightStr.split(':')
            if (leftParts.size + rightParts.size >= 8) return null
            for (i in leftParts.indices) {
                val v = parseHexGroup(leftParts[i]) ?: return null
                groups[i] = v
            }
            val rightStart = 8 - rightParts.size
            for (i in rightParts.indices) {
                val v = parseHexGroup(rightParts[i]) ?: return null
                groups[rightStart + i] = v
            }
        } else {
            val parts = lower.split(':')
            if (parts.size != 8) return null
            for (i in 0 until 8) {
                val v = parseHexGroup(parts[i]) ?: return null
                groups[i] = v
            }
        }

        // RFC 5952 longest zero-run compression (length >= 2)
        var bestStart = -1
        var bestLen = 0
        var curStart = -1
        var curLen = 0
        for (i in 0 until 8) {
            if (groups[i] == 0) {
                if (curStart == -1) curStart = i
                curLen++
                if (curLen > bestLen) {
                    bestStart = curStart
                    bestLen = curLen
                }
            } else {
                curStart = -1
                curLen = 0
            }
        }
        if (bestLen < 2) {
            bestStart = -1
            bestLen = 0
        }

        val sb = StringBuilder()
        var i = 0
        while (i < 8) {
            if (i == bestStart) {
                sb.append("::")
                i += bestLen
            } else {
                if (sb.isNotEmpty() && !sb.endsWith(":")) sb.append(':')
                sb.append(groups[i].toString(16))
                i++
            }
        }
        return sb.toString()
    }

    private fun parseHexGroup(part: String): Int? {
        if (part.isEmpty() || part.length > 4) return null
        return part.toIntOrNull(16)?.takeIf { it in 0..0xFFFF }
    }

    private fun canonicalizePath(rawPath: String): String {
        val prefixed = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
        val trailingSlash = prefixed.endsWith("/") ||
            prefixed.endsWith("/.") ||
            prefixed.endsWith("/..")
        val segments = prefixed.split('/')
        val resolved = ArrayDeque<String>()

        for (seg in segments) {
            when (seg) {
                "", "." -> Unit
                ".." -> if (resolved.isNotEmpty()) resolved.removeLast()
                else -> resolved.addLast(normalizePercentEncoding(seg, encodeSpace = true))
            }
        }

        if (resolved.isEmpty()) return "/"
        val joined = "/" + resolved.joinToString("/")
        return if (trailingSlash && !joined.endsWith("/")) "$joined/" else joined
    }

    private fun canonicalizeQuery(rawQuery: String): String {
        return normalizePercentEncoding(rawQuery, encodeSpace = true)
    }

    private fun canonicalizeFragment(rawFragment: String): String {
        return normalizePercentEncoding(rawFragment, encodeSpace = true)
    }

    private fun normalizePercentEncoding(input: String, encodeSpace: Boolean): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '%' && i + 2 < input.length &&
                isHexDigit(input[i + 1]) && isHexDigit(input[i + 2])
            ) {
                sb.append('%')
                sb.append(input[i + 1].uppercaseChar())
                sb.append(input[i + 2].uppercaseChar())
                i += 3
            } else if (encodeSpace && ch == ' ') {
                sb.append("%20")
                i++
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun isHexDigit(c: Char): Boolean {
        return c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
    }
}

data class ParityTestCase(
    val id: String,
    val name: String,
    val category: String,
    val input: String,
    val baseUrl: String? = null,
    val expectValid: Boolean,
    val expectedCanonical: String = "",
    val expectedOrigin: String? = null,
)

data class ParityTestResult(
    val testCase: ParityTestCase,
    val parsed: ParsedUrlResult,
    val passed: Boolean,
    val durationMicros: Long,
)

object UrlParitySuite {
    val cases: List<ParityTestCase> = listOf(
        ParityTestCase(
            id = "scheme_case",
            name = "Lowercase scheme & host",
            category = "Canonicalization",
            input = "HTTPS://WWW.RUST-LANG.ORG/Learn",
            expectValid = true,
            expectedCanonical = "https://www.rust-lang.org/Learn",
            expectedOrigin = "https://www.rust-lang.org",
        ),
        ParityTestCase(
            id = "default_https_port",
            name = "Elide default HTTPS port 443",
            category = "Ports",
            input = "https://crates.io:443/crates/cxx",
            expectValid = true,
            expectedCanonical = "https://crates.io/crates/cxx",
            expectedOrigin = "https://crates.io",
        ),
        ParityTestCase(
            id = "default_http_port",
            name = "Elide default HTTP port 80",
            category = "Ports",
            input = "http://example.com:80/",
            expectValid = true,
            expectedCanonical = "http://example.com/",
            expectedOrigin = "http://example.com",
        ),
        ParityTestCase(
            id = "non_default_port",
            name = "Preserve non-default port",
            category = "Ports",
            input = "https://example.com:8443/api",
            expectValid = true,
            expectedCanonical = "https://example.com:8443/api",
            expectedOrigin = "https://example.com:8443",
        ),
        ParityTestCase(
            id = "dot_segments",
            name = "Collapse dot-segments in path",
            category = "Path",
            input = "https://chromium.org/a/b/c/./../../g",
            expectValid = true,
            expectedCanonical = "https://chromium.org/a/g",
        ),
        ParityTestCase(
            id = "backslash_normalization",
            name = "Normalize Windows backslashes",
            category = "Path",
            input = "https://example.com\\foo\\bar\\..\\baz",
            expectValid = true,
            expectedCanonical = "https://example.com/foo/baz",
        ),
        ParityTestCase(
            id = "empty_path_root",
            name = "Insert root slash on empty path",
            category = "Path",
            input = "https://docs.rs",
            expectValid = true,
            expectedCanonical = "https://docs.rs/",
        ),
        ParityTestCase(
            id = "ipv4_shorthand",
            name = "Canonicalize shorthand IPv4",
            category = "Hosts & IP",
            input = "http://127.1:8080/health",
            expectValid = true,
            expectedCanonical = "http://127.0.0.1:8080/health",
            expectedOrigin = "http://127.0.0.1:8080",
        ),
        ParityTestCase(
            id = "ipv4_hex",
            name = "Canonicalize hex IPv4 literal",
            category = "Hosts & IP",
            input = "http://0x7f.0.0.1/",
            expectValid = true,
            expectedCanonical = "http://127.0.0.1/",
        ),
        ParityTestCase(
            id = "ipv6_compression",
            name = "RFC 5952 IPv6 zero compression",
            category = "Hosts & IP",
            input = "https://[2001:0db8:0000:0000:0000:0000:0000:0001]:443/v6",
            expectValid = true,
            expectedCanonical = "https://[2001:db8::1]/v6",
            expectedOrigin = "https://[2001:db8::1]",
        ),
        ParityTestCase(
            id = "percent_encoding",
            name = "Uppercase percent-escapes & spaces",
            category = "Encoding",
            input = "https://example.com/hello world?q=a%2fb#top sec",
            expectValid = true,
            expectedCanonical = "https://example.com/hello%20world?q=a%2Fb#top%20sec",
        ),
        ParityTestCase(
            id = "control_chars",
            name = "Strip ASCII tabs & newlines",
            category = "Sanitization",
            input = "  https://ex\tample.com/pa\nth  ",
            expectValid = true,
            expectedCanonical = "https://example.com/path",
        ),
        ParityTestCase(
            id = "relative_resolution",
            name = "Resolve relative URL against base",
            category = "Relative",
            input = "../origin.rs?line=42",
            baseUrl = "https://chromium.googlesource.com/chromium/src/+/main/url/gurl.cc",
            expectValid = true,
            expectedCanonical = "https://chromium.googlesource.com/chromium/src/+/main/origin.rs?line=42",
        ),
        ParityTestCase(
            id = "opaque_data_origin",
            name = "Opaque origin for data: URI",
            category = "Origins",
            input = "data:text/html,<h1>Oxide</h1>",
            expectValid = true,
            expectedCanonical = "data:text/html,<h1>Oxide</h1>",
            expectedOrigin = "null (opaque)",
        ),
        ParityTestCase(
            id = "reject_port_overflow",
            name = "Reject port overflow (> 65535)",
            category = "Error Safety",
            input = "https://example.com:70000/test",
            expectValid = false,
        ),
        ParityTestCase(
            id = "reject_malformed_ipv6",
            name = "Reject unclosed IPv6 literal",
            category = "Error Safety",
            input = "https://[2001:db8::1/broken",
            expectValid = false,
        ),
    )

    fun runAll(): List<ParityTestResult> {
        return cases.map { tc ->
            val startNs = System.nanoTime()
            val parsed = UrlCanonicalizer.parse(tc.input, tc.baseUrl)
            val elapsedUs = ((System.nanoTime() - startNs) / 1_000L).coerceAtLeast(1L)
            val validMatch = parsed.isValid == tc.expectValid
            val specMatch = if (tc.expectValid) parsed.canonicalSpec == tc.expectedCanonical else true
            val originMatch = if (tc.expectedOrigin != null) {
                parsed.origin.serialized == tc.expectedOrigin
            } else {
                true
            }
            ParityTestResult(
                testCase = tc,
                parsed = parsed,
                passed = validMatch && specMatch && originMatch,
                durationMicros = elapsedUs,
            )
        }
    }
}
