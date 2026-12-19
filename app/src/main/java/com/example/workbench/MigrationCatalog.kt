package com.example.workbench

enum class SafetyRisk(val label: String) {
    CRITICAL("Critical Attack Surface"),
    HIGH("High Pointer Risk"),
    MEDIUM("Medium Risk"),
}

data class MigrationStepDef(
    val id: String,
    val title: String,
    val detail: String,
    val deliverable: String,
)

data class MigrationPhaseDef(
    val id: String,
    val phaseNumber: Int,
    val modulePath: String,
    val title: String,
    val summary: String,
    val risk: SafetyRisk,
    val upstreamDeps: List<String>,
    val ffiStrategy: String,
    val steps: List<MigrationStepDef>,
)

data class RustBlueprintDef(
    val id: String,
    val shortLabel: String,
    val title: String,
    val language: String,
    val description: String,
    val code: String,
)

object MigrationCatalog {
    val phases: List<MigrationPhaseDef> = listOf(
        MigrationPhaseDef(
            id = "phase_1_url",
            phaseNumber = 1,
            modulePath = "//url",
            title = "URL Parser, Canonicalizer & Origin",
            summary = "Leaf subsystem handling untrusted URLs, IPv4/IPv6 literals, IDNA hosts, dot-segment paths, and security Origins. Lowest dependency footprint with immediate Rule-of-2 memory-safety ROI.",
            risk = SafetyRisk.CRITICAL,
            upstreamDeps = listOf("//base (minimal)", "//third_party/icu (IDNA)", "//build/rust:cxx_cppdeps"),
            ffiStrategy = "cxx #[cxx::bridge] in //url:url_rust paired with //url:url_shim exposing rust::Str and opaque cxx::UniquePtr<GURL>.",
            steps = listOf(
                MigrationStepDef(
                    id = "p1_dep_audit",
                    title = "Audit //url C++ dependency graph",
                    detail = "Map internal headers (url_parse.h, url_canon_internal.h, gurl.h, origin.h) and isolate ICU IDNA hooks behind a clean trait.",
                    deliverable = "Seam interface + zero-cycle GN dependency chart",
                ),
                MigrationStepDef(
                    id = "p1_parity_tests",
                    title = "Build deterministic parity test suite",
                    detail = "Mirror url_canon_unittest.cc and gurl_unittest.cc cases: scheme folding, default port elision, IPv4/IPv6 compression, dot-segments, and opaque Origins.",
                    deliverable = "Passing Rust + C++ differential test suite",
                ),
                MigrationStepDef(
                    id = "p1_rust_core",
                    title = "Implement #![forbid(unsafe_code)] Rust core",
                    detail = "Translate url_parse & url_canon into slice-safe Rust returning Result<ParsedUrl, UrlError> with exact url::Parsed byte-span offsets.",
                    deliverable = "//url:url_rust static library",
                ),
                MigrationStepDef(
                    id = "p1_cxx_bridge",
                    title = "Wire cxx bridge & C++ shim layer",
                    detail = "Declare #[cxx::bridge] in gurl_bridge.rs and isolate string/UniquePtr conversions inside gurl_shim.cc without leaking FFI types to Blink or Net.",
                    deliverable = "//url:url_shim + generated cxx headers",
                ),
                MigrationStepDef(
                    id = "p1_fuzz_rollout",
                    title = "Run libFuzzer differential shadow checks",
                    detail = "Execute differential fuzzing comparing C++ GURL vs Rust canonicalizer behind a base::Feature flag before switching default callers.",
                    deliverable = "Zero-divergence fuzz corpus report",
                ),
            ),
        ),
        MigrationPhaseDef(
            id = "phase_2_base",
            phaseNumber = 2,
            modulePath = "//base",
            title = "Safe Parsers, JSON & Path Codecs",
            summary = "Isolate untrusted structured data parsers (JSON, UTF-8/UTF-16 codecs, FilePath normalization) into pure Rust crates consumed by browser and utility processes.",
            risk = SafetyRisk.HIGH,
            upstreamDeps = listOf("//third_party/rust/serde_json_lenient", "//build/rust:cxx_cppdeps"),
            ffiStrategy = "cxx slice-based parser entry points returning Rust-owned opaque Value handles or streaming callbacks into base::Value.",
            steps = listOf(
                MigrationStepDef(
                    id = "p2_json_audit",
                    title = "Inventory base::JSONReader call sites",
                    detail = "Identify non-standard Chromium JSON options (comments, trailing commas, max nesting depth) needed for parity.",
                    deliverable = "JSON compatibility matrix",
                ),
                MigrationStepDef(
                    id = "p2_utf_codecs",
                    title = "Verify UTF-8 / UTF-16 boundary safety",
                    detail = "Ensure lossy/strict conversion parity between base::UTF8ToUTF16 and Rust str/Vec<u16> routines.",
                    deliverable = "Unicode edge-case test suite",
                ),
                MigrationStepDef(
                    id = "p2_cxx_json",
                    title = "Bridge Rust JSON parser via cxx",
                    detail = "Connect Rust parser to base::Value builder with zero raw pointer arithmetic and bounded recursion.",
                    deliverable = "//base:rust_json_parser target",
                ),
            ),
        ),
        MigrationPhaseDef(
            id = "phase_3_net",
            phaseNumber = 3,
            modulePath = "//net",
            title = "HTTP Wire Parsers, Cookies & Filters",
            summary = "Replace raw C++ buffer manipulation in HTTP header parsing, Set-Cookie canonicalization, HSTS lists, and domain tracker filtering with bounds-checked Rust slices.",
            risk = SafetyRisk.CRITICAL,
            upstreamDeps = listOf("//url:url_rust", "//base:rust_json_parser", "//net/base"),
            ffiStrategy = "Consume Rust GURL/Origin directly; expose stateless &[u8] wire-buffer parsers over cxx::Slice.",
            steps = listOf(
                MigrationStepDef(
                    id = "p3_cookie_parse",
                    title = "Migrate CanonicalCookie parser",
                    detail = "Port attribute parsing (SameSite, Path, Domain, Max-Age) with RFC 6265bis parity tests.",
                    deliverable = "//net/cookies:cookie_rust",
                ),
                MigrationStepDef(
                    id = "p3_http_headers",
                    title = "Port HTTP/1.1 & HPACK header parsers",
                    detail = "Eliminate manual char* pointer scanning on network socket buffers using zero-copy &[u8] slicing.",
                    deliverable = "//net/http:headers_rust",
                ),
                MigrationStepDef(
                    id = "p3_domain_filter",
                    title = "Build Rust domain & tracker matcher",
                    detail = "Implement suffix-trie host matching for request interception with deterministic sub-millisecond lookups.",
                    deliverable = "//net/filter:shield_matcher_rust",
                ),
            ),
        ),
        MigrationPhaseDef(
            id = "phase_4_blink",
            phaseNumber = 4,
            modulePath = "//third_party/blink",
            title = "HTML Tokenizer & CSS Parser Front-End",
            summary = "Incrementally rewrite Blink's untrusted document tokenizers (HTML5 state machine, CSS tokenizer, SVG path parser) while keeping Oilpan DOM/Layout intact during transition.",
            risk = SafetyRisk.CRITICAL,
            upstreamDeps = listOf("//url:url_rust", "//base", "//third_party/blink/renderer/platform"),
            ffiStrategy = "Batch token-stream ring buffer passed across cxx boundary to amortize FFI overhead on large documents.",
            steps = listOf(
                MigrationStepDef(
                    id = "p4_css_tokenizer",
                    title = "Translate CSS tokenizer state machine",
                    detail = "Adopt WHATWG CSS Syntax Level 3 token stream in safe Rust with WPT (Web Platform Tests) parity.",
                    deliverable = "blink_css_tokenizer_rust",
                ),
                MigrationStepDef(
                    id = "p4_html_tokenizer",
                    title = "Bridge HTML5 tokenizer behind interface",
                    detail = "Stream batched tokens to Blink's HTMLTreeBuilder while verifying WPT html5lib-tests.",
                    deliverable = "blink_html_tokenizer_rust",
                ),
                MigrationStepDef(
                    id = "p4_media_fonts",
                    title = "Swap font & image decoders (Skia/Fontations)",
                    detail = "Adopt Rust Fontations and safe PNG/WebP decoders for zero-CVEs in renderer media decoding.",
                    deliverable = "Skia Rust decoder integration",
                ),
            ),
        ),
        MigrationPhaseDef(
            id = "phase_5_content",
            phaseNumber = 5,
            modulePath = "//content",
            title = "Site Isolation & Security Policy Core",
            summary = "Migrate high-trust browser-process policy decisions (ChildProcessSecurityPolicy, Origin lock checks, Mojo validator hooks) to consume Rust GURL and Origin natively.",
            risk = SafetyRisk.HIGH,
            upstreamDeps = listOf("//url:url_rust", "//net:net_rust", "//content/browser"),
            ffiStrategy = "Opaque Rust SecurityPolicyState held by BrowserContext via cxx::Box<T> with zero IPC re-serialization.",
            steps = listOf(
                MigrationStepDef(
                    id = "p5_origin_locks",
                    title = "Port ProcessLock & Origin matching",
                    detail = "Express site-isolation invariants with Rust enums/newtypes so invalid lock states become unrepresentable.",
                    deliverable = "//content/browser:security_policy_rust",
                ),
                MigrationStepDef(
                    id = "p5_policy_audit",
                    title = "End-to-end browser security tests",
                    detail = "Verify SitePerProcess browser tests and Android WebView isolation invariants pass with zero regressions.",
                    deliverable = "Green browser_tests + Android APK smoke pass",
                ),
            ),
        ),
    )

    val totalStepCount: Int = phases.sumOf { it.steps.size }

    val blueprints: List<RustBlueprintDef> = listOf(
        RustBlueprintDef(
            id = "dep_map",
            shortLabel = "Deps",
            title = "Phase 1: //url Dependency & Seam Map",
            language = "ARCHITECTURE",
            description = "Exact leaf dependency graph of Chromium //url and how //url:url_rust plugs in without breaking Blink, Net, or Content callers.",
            code = """
// Upstream Chromium //url dependency boundary
// ------------------------------------------------------------------
// Callers (unchanged during Phase 1):
//   //net, //third_party/blink, //content, //components, //chrome
//       │
//       ▼  (existing C++ GURL & url::Origin public headers)
//   //url:url  [gurl.h, origin.h]
//       │
//       ▼  (internal seam behind feature flag)
//   //url:url_shim  [gurl_shim.h, gurl_shim.cc]
//       │  ◄── cxx::UniquePtr / rust::Str / Result<T>
//       ▼  (statically checked #[cxx::bridge])
//   //url:url_rust  [gurl.rs, url_parse.rs, url_canon.rs, origin.rs]
//       │
//       └── Minimal leaf dependencies:
//             1. Rust core / alloc (no_std compatible parsing core)
//             2. IDNA/Punycode hook (//third_party/icu or idna crate)
//             3. //build/rust:cxx_cppdeps (bridge glue only)
//
// Invariants enforced at the seam:
//   • Zero `unsafe` inside url_parse.rs, url_canon.rs, origin.rs
//   • Deterministic byte-offset `Parsed` spans identical to url::Parsed
//   • Explicit UrlError variants instead of silent null/sentinel states
            """.trimIndent(),
        ),
        RustBlueprintDef(
            id = "parity_tests",
            shortLabel = "Tests",
            title = "Phase 1: Rust Parity Unit Tests (gurl_tests.rs)",
            language = "RUST",
            description = "Differential unit tests mirroring Chromium url_canon_unittest.cc to lock down behavior before swapping C++ callers.",
            code = """
#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn canonicalizes_scheme_host_and_elides_default_ports() {
        let g = ParsedUrl::parse("HTTPS://WWW.RUST-LANG.ORG:443/Learn", None).unwrap();
        assert_eq!(g.as_str(), "https://www.rust-lang.org/Learn");
        assert_eq!(g.scheme(), "https");
        assert_eq!(g.host(), "www.rust-lang.org");
        assert_eq!(g.port(), None);
        assert_eq!(g.effective_port(), Some(443));
        assert_eq!(g.origin().serialize(), "https://www.rust-lang.org");
    }

    #[test]
    fn collapses_dot_segments_and_backslashes() {
        let g = ParsedUrl::parse("https://chromium.org\\a\\b\\c\\.\\..\\..\\g", None).unwrap();
        assert_eq!(g.as_str(), "https://chromium.org/a/g");
    }

    #[test]
    fn canonicalizes_ipv4_shorthand_and_ipv6_rfc5952() {
        let v4 = ParsedUrl::parse("http://127.1:8080/health", None).unwrap();
        assert_eq!(v4.as_str(), "http://127.0.0.1:8080/health");

        let v6 = ParsedUrl::parse(
            "https://[2001:0db8:0000:0000:0000:0000:0000:0001]:443/v6",
            None,
        ).unwrap();
        assert_eq!(v6.as_str(), "https://[2001:db8::1]/v6");
    }

    #[test]
    fn resolves_relative_url_and_computes_opaque_origin() {
        let base = "https://chromium.googlesource.com/chromium/src/+/main/url/gurl.cc";
        let resolved = ParsedUrl::parse("../origin.rs?line=42", Some(base)).unwrap();
        assert_eq!(
            resolved.as_str(),
            "https://chromium.googlesource.com/chromium/src/+/main/origin.rs?line=42"
        );

        let data = ParsedUrl::parse("data:text/html,<h1>Oxide</h1>", None).unwrap();
        assert_eq!(data.origin(), Origin::Opaque);
    }

    #[test]
    fn rejects_invalid_ports_and_malformed_ipv6() {
        assert_eq!(
            ParsedUrl::parse("https://example.com:70000/", None),
            Err(UrlError::InvalidPort)
        );
        assert_eq!(
            ParsedUrl::parse("https://[2001:db8::1/broken", None),
            Err(UrlError::InvalidIpv6)
        );
    }
}
            """.trimIndent(),
        ),
        RustBlueprintDef(
            id = "rust_core",
            shortLabel = "Rust Core",
            title = "Phase 1: Memory-Safe Rust Core (gurl.rs)",
            language = "RUST",
            description = "Idiomatic #![forbid(unsafe_code)] Rust model for ParsedUrl, byte-offset Component spans, typed UrlError, and Origin.",
            code = """
#![forbid(unsafe_code)]

use std::fmt;
use std::net::{Ipv4Addr, Ipv6Addr};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Component {
    pub begin: usize,
    pub len: usize,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum UrlError {
    EmptyInput,
    MissingScheme,
    InvalidScheme,
    MissingHost,
    InvalidPort,
    InvalidIpv6,
    InvalidBase,
}

impl fmt::Display for UrlError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        write!(f, "{self:?}")
    }
}
impl std::error::Error for UrlError {}

#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub enum Origin {
    Tuple { scheme: String, host: String, port: u16 },
    Opaque,
}

impl Origin {
    pub fn serialize(&self) -> String {
        match self {
            Origin::Opaque => "null".to_owned(),
            Origin::Tuple { scheme, host, port } => {
                if default_port(scheme) == Some(*port) {
                    format!("{scheme}://{host}")
                } else {
                    format!("{scheme}://{host}:{port}")
                }
            }
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedUrl {
    spec: String,
    scheme: Component,
    host: Option<Component>,
    port: Option<u16>,
    path: Component,
    query: Option<Component>,
    fragment: Option<Component>,
    origin: Origin,
}

pub fn default_port(scheme: &str) -> Option<u16> {
    match scheme {
        "http" | "ws" => Some(80),
        "https" | "wss" => Some(443),
        "ftp" => Some(21),
        _ => None,
    }
}

impl ParsedUrl {
    pub fn as_str(&self) -> &str { &self.spec }
    pub fn scheme(&self) -> &str { &self.spec[self.scheme.begin..self.scheme.begin + self.scheme.len] }
    pub fn host(&self) -> &str {
        self.host.map(|c| &self.spec[c.begin..c.begin + c.len]).unwrap_or("")
    }
    pub fn port(&self) -> Option<u16> { self.port }
    pub fn effective_port(&self) -> Option<u16> { self.port.or_else(|| default_port(self.scheme())) }
    pub fn origin(&self) -> &Origin { &self.origin }

    pub fn canonicalize_ipv6(raw: &str) -> Result<String, UrlError> {
        let addr: Ipv6Addr = raw.parse().map_err(|_| UrlError::InvalidIpv6)?;
        Ok(format!("[{addr}]"))
    }

    pub fn canonicalize_ipv4_std(raw: &str) -> Option<String> {
        raw.parse::<Ipv4Addr>().ok().map(|ip| ip.to_string())
    }
}
            """.trimIndent(),
        ),
        RustBlueprintDef(
            id = "cxx_bridge",
            shortLabel = "cxx FFI",
            title = "Phase 1: cxx Bridge & C++ Shim (gurl_bridge.rs + gurl_shim.cc)",
            language = "RUST / C++",
            description = "Chromium-standard #[cxx::bridge] boundary with zero-copy rust::Str slices and typed FFI result struct.",
            code = """
// ---- url/rust/gurl_bridge.rs ----
#[cxx::bridge(namespace = "url::rust_bridge")]
mod ffi {
    struct CanonicalUrlResult {
        valid: bool,
        spec: String,
        origin: String,
        scheme_begin: u32,
        scheme_len: u32,
        host_begin: u32,
        host_len: u32,
        path_begin: u32,
        path_len: u32,
        effective_port: i32,
        error_code: String,
    }

    extern "Rust" {
        fn canonicalize_url(raw: &str, base: &str) -> CanonicalUrlResult;
    }
}

fn canonicalize_url(raw: &str, base: &str) -> ffi::CanonicalUrlResult {
    let base_opt = if base.is_empty() { None } else { Some(base) };
    match crate::gurl::ParsedUrl::parse(raw, base_opt) {
        Ok(u) => ffi::CanonicalUrlResult {
            valid: true,
            spec: u.as_str().to_owned(),
            origin: u.origin().serialize(),
            scheme_begin: u.scheme_span().begin as u32,
            scheme_len: u.scheme_span().len as u32,
            host_begin: u.host_span().begin as u32,
            host_len: u.host_span().len as u32,
            path_begin: u.path_span().begin as u32,
            path_len: u.path_span().len as u32,
            effective_port: u.effective_port().map(i32::from).unwrap_or(-1),
            error_code: String::new(),
        },
        Err(err) => ffi::CanonicalUrlResult {
            valid: false,
            spec: String::new(),
            origin: "null".to_owned(),
            scheme_begin: 0, scheme_len: 0,
            host_begin: 0, host_len: 0,
            path_begin: 0, path_len: 0,
            effective_port: -1,
            error_code: format!("{err:?}"),
        },
    }
}

// ---- url/gurl_shim.cc ----
// #include "url/rust/gurl_bridge.rs.h"
//
// GURL ParseWithRustEngine(std::string_view raw, std::string_view base) {
//   rust::Str rust_raw(raw.data(), raw.size());
//   rust::Str rust_base(base.data(), base.size());
//   auto res = url::rust_bridge::canonicalize_url(rust_raw, rust_base);
//   if (!res.valid) return GURL();
//   url::Parsed parsed;
//   parsed.scheme = url::Component(res.scheme_begin, res.scheme_len);
//   parsed.host   = url::Component(res.host_begin, res.host_len);
//   parsed.path   = url::Component(res.path_begin, res.path_len);
//   return GURL(std::string(res.spec), parsed, true);
// }
            """.trimIndent(),
        ),
        RustBlueprintDef(
            id = "build_gn",
            shortLabel = "BUILD.gn",
            title = "Phase 1: Chromium GN Target (url/BUILD.gn)",
            language = "GN",
            description = "Standard Chromium GN rust_static_library + cxx_bindings configuration wiring //url:url_rust into //url:url_shim.",
            code = """
# url/BUILD.gn (Chromium Rust + cxx integration target)
import("//build/rust/rust_static_library.gni")

rust_static_library("url_rust") {
  crate_root = "rust/lib.rs"
  sources = [
    "rust/lib.rs",
    "rust/gurl.rs",
    "rust/gurl_bridge.rs",
    "rust/origin.rs",
  ]

  # Generates url/rust/gurl_bridge.rs.h automatically during Ninja build
  cxx_bindings = [ "rust/gurl_bridge.rs" ]

  visibility = [ ":url_shim" ]
  allow_unsafe = true  # Restricted exclusively to cxx bridge macro expansion
}

source_set("url_shim") {
  sources = [
    "gurl_shim.cc",
    "gurl_shim.h",
  ]
  deps = [
    ":url_rust",
    "//base",
    "//build/rust:cxx_cppdeps",
  ]
}
            """.trimIndent(),
        ),
    )

    fun buildFullExportBundle(): String {
        val sb = StringBuilder()
        sb.appendLine("# Oxide Chromium-to-Rust Phase 1 Migration Kit (//url + cxx)")
        sb.appendLine()
        blueprints.forEach { bp ->
            sb.appendLine("## ${bp.title} [${bp.language}]")
            sb.appendLine(bp.description)
            sb.appendLine()
            sb.appendLine(bp.code)
            sb.appendLine()
            sb.appendLine("------------------------------------------------------------")
            sb.appendLine()
        }
        return sb.toString()
    }
}
