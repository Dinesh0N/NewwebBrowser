'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const engines = require('../src/core/engines');

test('resolveInputToUrl handles domains, localhost, and search queries', () => {
  assert.equal(engines.resolveInputToUrl('rust-lang.org'), 'https://rust-lang.org');
  assert.equal(engines.resolveInputToUrl('localhost:3000/api'), 'http://localhost:3000/api');
  assert.equal(
    engines.resolveInputToUrl('linux appimage guide', 'duckduckgo'),
    'https://duckduckgo.com/?q=linux%20appimage%20guide'
  );
});

test('enforceHttps upgrades public HTTP and spares localhost/LAN', () => {
  const upgraded = engines.enforceHttps('http://example.com/path?a=1', true);
  assert.equal(upgraded.wasUpgraded, true);
  assert.equal(upgraded.targetUrl, 'https://example.com/path?a=1');

  const local = engines.enforceHttps('http://127.0.0.1:8080/health', true);
  assert.equal(local.wasUpgraded, false);
  assert.equal(local.targetUrl, 'http://127.0.0.1:8080/health');
});

test('shouldBlockRequest blocks known ad/tracker domains and subdomains', () => {
  assert.equal(engines.shouldBlockRequest('https://ads.doubleclick.net/pixel.gif'), true);
  assert.equal(engines.shouldBlockRequest('https://www.google-analytics.com/g/collect'), true);
  assert.equal(engines.shouldBlockRequest('https://wiki.archlinux.org/title/AppImage'), false);
});

test('analyzePhishing flags punycode, userinfo spoofs, and brand impersonation', () => {
  const userinfo = engines.analyzePhishing('https://paypal.com@evil.example.com/login');
  assert.equal(userinfo.shouldWarn, true);

  const punycode = engines.analyzePhishing('https://xn--pple-43d.com/signin');
  assert.equal(punycode.shouldWarn, true);

  const safe = engines.analyzePhishing('https://github.com/login');
  assert.equal(safe.shouldWarn, false);
});

test('14-language translate engine encodes hyphenated hosts, unwraps, and restores cleanly', () => {
  assert.equal(engines.SUPPORTED_LANGUAGES.length, 14);
  const translated = engines.buildTranslateUrl('https://www.rust-lang.org/learn?tab=book#start', 'hi');
  assert.ok(translated.startsWith('https://www-rust--lang-org.translate.goog/learn?'));
  assert.ok(translated.includes('_x_tr_tl=hi'));
  assert.equal(engines.isTranslatedUrl(translated), true);
  assert.equal(engines.detectCurrentTargetLang(translated), 'hi');

  // Switch language without double-wrapping
  const switched = engines.buildTranslateUrl(translated, 'ta');
  assert.ok(switched.startsWith('https://www-rust--lang-org.translate.goog/learn?'));
  assert.equal(switched.includes('translate-goog.translate.goog'), false);
  assert.equal(engines.detectCurrentTargetLang(switched), 'ta');

  // Restore original
  const restored = engines.restoreOriginalUrl(switched);
  assert.equal(restored, 'https://www.rust-lang.org/learn?tab=book#start');
  assert.equal(engines.isTranslatedUrl(restored), false);
});

test('buildWebToneCss maps 0% to pure white and 100% to pure AMOLED black while preserving media', () => {
  assert.equal(engines.computeWebTonePalette(0).bgHex, '#FFFFFF');
  assert.equal(engines.computeWebTonePalette(100).bgHex, '#000000');

  const css = engines.buildWebToneCss(true, 100);
  assert.ok(css.includes('#000000'));
  assert.ok(css.includes('img, video'));
  assert.equal(engines.buildWebToneCss(false, 100), '');
});

test('exportBookmarksMarkdown renders valid markdown list', () => {
  const md = engines.exportBookmarksMarkdown([
    { title: 'Arch Wiki', url: 'https://wiki.archlinux.org' },
  ]);
  assert.ok(md.includes('# Oxide Bookmarks (1)'));
  assert.ok(md.includes('- [Arch Wiki](https://wiki.archlinux.org)'));
});
