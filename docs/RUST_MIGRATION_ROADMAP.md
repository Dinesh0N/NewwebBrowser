# Chromium-to-Rust Incremental Migration Roadmap (`//url` + `cxx`)

This document outlines the phased architecture for incrementally migrating Chromium subsystems (~10k LOC slices) into memory-safe idiomatic Rust while preserving strict behavioral parity via `cxx` C++/Rust FFI bridges.

## Phase 1: URL Parser & Canonicalizer (`//url`)
- **Scope**: Scheme parsing, authority/userinfo/host/port splitting, IPv4/IPv6 normalization, path dot-segment resolution, percent-encoding, and RFC 3986 / WHATWG URL canonicalization.
- **Safety Boundary**: Eliminates raw pointer arithmetic and buffer indexing in `url/third_party/mozilla/url_parse.cc` and `url/url_canon_*.cc`.
- **FFI Bridge**: Uses Chromium's standard `cxx` safe C++ bridge (`#[cxx::bridge]`) exposing opaque Rust `ParsedUrl` handles and UTF-8 `str` slices without unsafe raw C string ownership transfers.
- **Parity Verification**: Implemented in `app/src/main/java/com/example/workbench/UrlCanonicalizer.kt` and tested by `app/src/test/java/com/example/UrlCanonicalizerTest.kt` (16 Chromium `//url` parity cases + interactive Workbench UI inside Oxide).

## Phase 2: Network & Security Parsers (`//net/http`, `//components/safe_browsing`)
- **Scope**: HTTP header tokenization, CSP directive parser, cookie attribute parser, and Safe Browsing URL prefix hashing.
- **Bridge**: Zero-copy `&[u8]` slices across `cxx` with explicit fallible `Result<T, ParseError>` mapping.

## Phase 3: Media & Image Decoders (`//third_party/blink/renderer/platform/image-decoders`)
- **Scope**: Memory-safe PNG/JPEG/WebP/AVIF container parsers running inside isolated utility/renderer sandboxes.

## Phase 4: Font & Text Shaping (`//third_party/skia` + `skrifa`/`fontations`)
- **Scope**: Adopt Google's Rust `fontations` stack (`read-fonts`, `skrifa`) for untrusted web font parsing.
