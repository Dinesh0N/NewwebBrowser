'use strict';

/**
 * Oxide Browser v2.0 — Core Cross-Platform Engines (Linux Desktop)
 * Mirrors Android Oxide v2.0 security, translation, ad-blocking, dark-mode,
 * and URL canonicalization engines with zero external dependencies.
 */

const SEARCH_ENGINES = {
  google: { id: 'google', name: 'Google', template: 'https://www.google.com/search?q=%s' },
  duckduckgo: { id: 'duckduckgo', name: 'DuckDuckGo', template: 'https://duckduckgo.com/?q=%s' },
  brave: { id: 'brave', name: 'Brave Search', template: 'https://search.brave.com/search?q=%s' },
  startpage: { id: 'startpage', name: 'Startpage', template: 'https://www.startpage.com/do/search?q=%s' },
  bing: { id: 'bing', name: 'Bing', template: 'https://www.bing.com/search?q=%s' },
  wikipedia: { id: 'wikipedia', name: 'Wikipedia', template: 'https://en.wikipedia.org/wiki/Special:Search?search=%s' },
};

const SUPPORTED_LANGUAGES = [
  { code: 'en', displayName: 'English', nativeName: 'English', ttsLocale: 'en-US' },
  { code: 'hi', displayName: 'Hindi', nativeName: 'हिन्दी', ttsLocale: 'hi-IN' },
  { code: 'ta', displayName: 'Tamil', nativeName: 'தமிழ்', ttsLocale: 'ta-IN' },
  { code: 'te', displayName: 'Telugu', nativeName: 'తెలుగు', ttsLocale: 'te-IN' },
  { code: 'bn', displayName: 'Bengali', nativeName: 'বাংলা', ttsLocale: 'bn-IN' },
  { code: 'mr', displayName: 'Marathi', nativeName: 'मराठी', ttsLocale: 'mr-IN' },
  { code: 'es', displayName: 'Spanish', nativeName: 'Español', ttsLocale: 'es-ES' },
  { code: 'fr', displayName: 'French', nativeName: 'Français', ttsLocale: 'fr-FR' },
  { code: 'de', displayName: 'German', nativeName: 'Deutsch', ttsLocale: 'de-DE' },
  { code: 'pt', displayName: 'Portuguese', nativeName: 'Português', ttsLocale: 'pt-BR' },
  { code: 'ar', displayName: 'Arabic', nativeName: 'العربية', ttsLocale: 'ar-SA' },
  { code: 'ja', displayName: 'Japanese', nativeName: '日本語', ttsLocale: 'ja-JP' },
  { code: 'ko', displayName: 'Korean', nativeName: '한국어', ttsLocale: 'ko-KR' },
  { code: 'zh-CN', displayName: 'Chinese', nativeName: '中文', ttsLocale: 'zh-CN' },
];

const AD_BLOCK_DOMAINS = new Set([
  'doubleclick.net',
  'googlesyndication.com',
  'googleadservices.com',
  'google-analytics.com',
  'googletagmanager.com',
  'googletagservices.com',
  'pagead2.googlesyndication.com',
  'adservice.google.com',
  'adnxs.com',
  'adsrvr.org',
  'adform.net',
  'adroll.com',
  'adsafeprotected.com',
  'amazon-adsystem.com',
  'bingads.microsoft.com',
  'bat.bing.com',
  'casalemedia.com',
  'chartbeat.com',
  'chartbeat.net',
  'criteo.com',
  'criteo.net',
  'demdex.net',
  'exoclick.com',
  'facebook.net',
  'connect.facebook.net',
  'hotjar.com',
  'hotjar.io',
  'indexww.com',
  'krxd.net',
  'liadm.com',
  'lijit.com',
  'media.net',
  'mediavine.com',
  'mgid.com',
  'mixpanel.com',
  'moatads.com',
  'newrelic.com',
  'nr-data.net',
  'omtrdc.net',
  'openx.net',
  'outbrain.com',
  'parsely.com',
  'popads.net',
  'popcash.net',
  'propellerads.com',
  'pubmatic.com',
  'quantserve.com',
  'revcontent.com',
  'rubiconproject.com',
  'scorecardresearch.com',
  'segment.io',
  'segment.com',
  'sharethrough.com',
  'smartadserver.com',
  'snap.licdn.com',
  'px.ads.linkedin.com',
  'spotxchange.com',
  'taboola.com',
  'tapad.com',
  'teads.tv',
  'tiktokcdn.com',
  'analytics.tiktok.com',
  'trc.taboola.com',
  'tribalfusion.com',
  'turn.com',
  'unityads.unity3d.com',
  'vungle.com',
  'yieldmo.com',
  'zedo.com',
  'coinhive.com',
  'coin-hive.com',
  'cryptoloot.pro',
  'minero.cc',
  'jsecoin.com',
  '2mdn.net',
  '3lift.com',
  'adblade.com',
  'adcolony.com',
  'addthis.com',
  'adkernel.com',
  'admanmedia.com',
  'admixer.net',
  'adrecover.com',
  'ads-twitter.com',
  'analytics.twitter.com',
  'appnexus.com',
  'bluekai.com',
  'branch.io',
  'bugsnag.com',
  'crazyegg.com',
  'fullstory.com',
  'heapanalytics.com',
  'imrworldwide.com',
  'kissmetrics.com',
  'logrocket.io',
  'mathtag.com',
  'mouseflow.com',
  'optimizely.com',
]);

const PROTECTED_BRANDS = [
  'google', 'paypal', 'apple', 'microsoft', 'amazon', 'github',
  'netflix', 'facebook', 'instagram', 'whatsapp', 'chase', 'coinbase', 'binance',
];

const SUSPICIOUS_TLDS = new Set(['tk', 'ml', 'ga', 'cf', 'gq', 'zip', 'mov', 'top', 'xyz', 'click']);

function isLocalOrLanHost(host) {
  if (!host) return false;
  const h = host.toLowerCase().replace(/^\[|\]$/g, '');
  if (h === 'localhost' || h === '127.0.0.1' || h === '::1' || h.endsWith('.local')) return true;
  if (/^10\.\d{1,3}\.\d{1,3}\.\d{1,3}$/.test(h)) return true;
  if (/^192\.168\.\d{1,3}\.\d{1,3}$/.test(h)) return true;
  if (/^172\.(1[6-9]|2\d|3[0-1])\.\d{1,3}\.\d{1,3}$/.test(h)) return true;
  return false;
}

function resolveInputToUrl(rawInput, engineKey = 'google') {
  const trimmed = String(rawInput || '').trim();
  if (!trimmed) return '';
  if (/^(https?|file|about|oxide):\/\//i.test(trimmed)) {
    return trimmed;
  }
  const hasSpaces = /\s/.test(trimmed);
  const looksLikeHost =
    !hasSpaces &&
    (/^(localhost|\d{1,3}(\.\d{1,3}){3})(:\d+)?(\/.*)?$/i.test(trimmed) ||
      /^[a-z0-9-]+(\.[a-z0-9-]+)+(:\d+)?(\/.*)?$/i.test(trimmed));

  if (looksLikeHost) {
    const scheme = isLocalOrLanHost(trimmed.split('/')[0].split(':')[0]) ? 'http' : 'https';
    return `${scheme}://${trimmed}`;
  }
  const engine = SEARCH_ENGINES[engineKey] || SEARCH_ENGINES.google;
  return engine.template.replace('%s', encodeURIComponent(trimmed));
}

function enforceHttps(rawUrl, httpsOnly = true) {
  const input = String(rawUrl || '').trim();
  if (!httpsOnly || !input.toLowerCase().startsWith('http://')) {
    return { targetUrl: input, wasUpgraded: false };
  }
  try {
    const parsed = new URL(input);
    if (isLocalOrLanHost(parsed.hostname)) {
      return { targetUrl: input, wasUpgraded: false };
    }
    parsed.protocol = 'https:';
    return { targetUrl: parsed.toString(), wasUpgraded: true };
  } catch {
    return { targetUrl: input, wasUpgraded: false };
  }
}

function shouldBlockRequest(rawUrl) {
  if (!rawUrl) return false;
  try {
    const host = new URL(rawUrl).hostname.toLowerCase();
    if (!host) return false;
    if (AD_BLOCK_DOMAINS.has(host)) return true;
    const parts = host.split('.');
    for (let i = 1; i < parts.length - 1; i++) {
      const candidate = parts.slice(i).join('.');
      if (AD_BLOCK_DOMAINS.has(candidate)) return true;
    }
    return false;
  } catch {
    return false;
  }
}

function analyzePhishing(rawUrl) {
  const input = String(rawUrl || '').trim();
  const reasons = [];
  let host = '';

  if (/^(javascript|vbscript|data:text\/html)/i.test(input)) {
    return {
      url: input,
      host: '',
      riskLevel: 'HIGH',
      shouldWarn: true,
      reasons: ['Potentially unsafe executable URL scheme blocked.'],
    };
  }

  let parsed;
  try {
    parsed = new URL(input);
    host = parsed.hostname.toLowerCase();
  } catch {
    return { url: input, host: '', riskLevel: 'LOW', shouldWarn: false, reasons: [] };
  }

  if (parsed.username || parsed.password || input.includes('@')) {
    const beforePath = input.replace(/^https?:\/\//i, '').split('/')[0];
    if (beforePath.includes('@')) {
      reasons.push('URL contains embedded userinfo (@) commonly used to spoof trusted domains.');
    }
  }

  if (host.includes('xn--')) {
    reasons.push('Internationalized Punycode (IDN) domain detected — verify for lookalike homograph spoofing.');
  }

  const isIp = /^\d{1,3}(\.\d{1,3}){3}$/.test(host);
  const pathLower = (parsed.pathname + parsed.search).toLowerCase();
  if (isIp && !isLocalOrLanHost(host) && /(login|signin|verify|account|wallet|bank|password)/.test(pathLower)) {
    reasons.push('Direct public IP address hosting a credential or login path.');
  }

  const labels = host.split('.');
  const tld = labels[labels.length - 1] || '';
  const registrable = labels.length >= 2 ? `${labels[labels.length - 2]}.${tld}` : host;

  for (const brand of PROTECTED_BRANDS) {
    const isOfficial =
      registrable === `${brand}.com` ||
      registrable === `${brand}.org` ||
      registrable === `${brand}.net` ||
      host.endsWith(`.${brand}.com`);
    if (!isOfficial && host.includes(brand)) {
      if (SUSPICIOUS_TLDS.has(tld) || labels.length >= 4 || /(login|secure|verify|update|account|support)/.test(host)) {
        reasons.push(`Domain impersonates "${brand}" on an unverified host (${host}).`);
        break;
      }
    }
  }

  const riskLevel = reasons.length >= 2 ? 'HIGH' : reasons.length === 1 ? 'MEDIUM' : 'LOW';
  return {
    url: input,
    host,
    riskLevel,
    shouldWarn: reasons.length > 0,
    reasons,
  };
}

// ---------------------------------------------------------------------------
// 14-Language Page Translation Engine (.translate.goog direct proxy)
// ---------------------------------------------------------------------------

function findLanguage(code) {
  const clean = String(code || '').trim().toLowerCase();
  return (
    SUPPORTED_LANGUAGES.find((l) => l.code.toLowerCase() === clean) ||
    SUPPORTED_LANGUAGES[0]
  );
}

function encodeTranslateHost(host) {
  return String(host || '').toLowerCase().replace(/-/g, '--').replace(/\./g, '-');
}

function decodeTranslateHost(encodedHost) {
  const sentinel = '\u0000';
  return String(encodedHost || '')
    .toLowerCase()
    .replace(/--/g, sentinel)
    .replace(/-/g, '.')
    .replace(new RegExp(sentinel, 'g'), '-');
}

function isTranslatedUrl(rawUrl) {
  if (!rawUrl) return false;
  try {
    const parsed = new URL(rawUrl);
    const host = parsed.hostname.toLowerCase();
    return (
      host.endsWith('.translate.goog') ||
      (host === 'translate.google.com' && parsed.pathname.startsWith('/translate'))
    );
  } catch {
    return false;
  }
}

function detectCurrentTargetLang(rawUrl) {
  if (!rawUrl) return null;
  try {
    const parsed = new URL(rawUrl);
    return parsed.searchParams.get('_x_tr_tl') || parsed.searchParams.get('tl') || null;
  } catch {
    return null;
  }
}

function stripTranslateSearchParams(searchParams) {
  const out = new URLSearchParams();
  for (const [k, v] of searchParams.entries()) {
    if (!k.startsWith('_x_tr_')) {
      out.append(k, v);
    }
  }
  return out;
}

function restoreOriginalUrl(rawUrl) {
  if (!rawUrl) return rawUrl;
  try {
    const parsed = new URL(rawUrl);
    const host = parsed.hostname.toLowerCase();
    if (host === 'translate.google.com') {
      const embedded = parsed.searchParams.get('u');
      return embedded ? decodeURIComponent(embedded) : rawUrl;
    }
    if (!host.endsWith('.translate.goog')) return rawUrl;
    const encodedHost = host.slice(0, -'.translate.goog'.length);
    const originalHost = decodeTranslateHost(encodedHost);
    const cleaned = stripTranslateSearchParams(parsed.searchParams);
    const queryStr = cleaned.toString();
    const path = parsed.pathname || '/';
    return `https://${originalHost}${path}${queryStr ? `?${queryStr}` : ''}${parsed.hash || ''}`;
  } catch {
    return rawUrl;
  }
}

function buildTranslateUrl(rawUrl, targetLangCode = 'en') {
  const target = findLanguage(targetLangCode).code;
  const baseUrl = isTranslatedUrl(rawUrl) ? restoreOriginalUrl(rawUrl) : String(rawUrl || '').trim();
  let parsed;
  try {
    parsed = new URL(baseUrl);
  } catch {
    return `https://translate.google.com/translate?sl=auto&tl=${target}&hl=${target}&u=${encodeURIComponent(baseUrl)}`;
  }

  const scheme = parsed.protocol.toLowerCase();
  const host = parsed.hostname.toLowerCase();
  if ((scheme !== 'http:' && scheme !== 'https:') || !host) {
    return baseUrl;
  }

  const isIp = /^[\d.:]+$/.test(host);
  if (isIp || (parsed.port && parsed.port !== '80' && parsed.port !== '443')) {
    return `https://translate.google.com/translate?sl=auto&tl=${target}&hl=${target}&u=${encodeURIComponent(baseUrl)}`;
  }

  const proxyHost = `${encodeTranslateHost(host)}.translate.goog`;
  const cleaned = stripTranslateSearchParams(parsed.searchParams);
  cleaned.set('_x_tr_sl', 'auto');
  cleaned.set('_x_tr_tl', target);
  cleaned.set('_x_tr_hl', target);
  cleaned.set('_x_tr_pto', 'wapp');

  return `https://${proxyHost}${parsed.pathname || '/'}?${cleaned.toString()}${parsed.hash || ''}`;
}

// ---------------------------------------------------------------------------
// Custom Web Page Color Slider (White #FFFFFF -> Pure AMOLED Black #000000)
// ---------------------------------------------------------------------------

function clamp(val, min, max) {
  return Math.max(min, Math.min(max, val));
}

function toHexByte(n) {
  return clamp(Math.round(n), 0, 255).toString(16).padStart(2, '0').toUpperCase();
}

function grayHex(channel) {
  const b = toHexByte(channel);
  return `#${b}${b}${b}`;
}

function computeWebTonePalette(darknessLevel) {
  const level = clamp(Number(darknessLevel) || 0, 0, 100);
  const bgVal = Math.round(255 * (1 - level / 100));
  const surfaceVal = level >= 80 ? clamp(bgVal + 14, 0, 255) : clamp(bgVal - 10, 0, 255);
  const isDark = level >= 45;
  return {
    level,
    bgHex: grayHex(bgVal),
    surfaceHex: grayHex(surfaceVal),
    textHex: isDark ? '#F1F3F5' : '#14171A',
    mutedTextHex: isDark ? '#B4BCC6' : '#4E5865',
    linkHex: isDark ? '#7CC4FA' : '#1A5FB4',
    borderHex: isDark ? 'rgba(255,255,255,0.14)' : 'rgba(0,0,0,0.14)',
    colorScheme: isDark ? 'dark' : 'light',
  };
}

function buildWebToneCss(enabled, darknessLevel) {
  if (!enabled || (Number(darknessLevel) || 0) <= 0) return '';
  const p = computeWebTonePalette(darknessLevel);
  return `
    :root, html {
      color-scheme: ${p.colorScheme} !important;
      background-color: ${p.bgHex} !important;
      color: ${p.textHex} !important;
    }
    body, main, article, section, header, footer, nav, aside, div, p, li, ul, ol, td, th, table, blockquote {
      background-color: ${p.bgHex} !important;
      color: ${p.textHex} !important;
      border-color: ${p.borderHex} !important;
    }
    input, textarea, select, button, pre, code {
      background-color: ${p.surfaceHex} !important;
      color: ${p.textHex} !important;
      border-color: ${p.borderHex} !important;
    }
    a, a * {
      color: ${p.linkHex} !important;
    }
    img, video, picture, canvas, svg, iframe {
      background-color: transparent !important;
      filter: none !important;
    }
  `.trim();
}

function exportBookmarksMarkdown(bookmarks) {
  const list = Array.isArray(bookmarks) ? bookmarks : [];
  const lines = [`# Oxide Bookmarks (${list.length})`, ''];
  for (const b of list) {
    const title = (b.title || b.url || 'Untitled').replace(/[\r\n]/g, ' ');
    lines.push(`- [${title}](${b.url})`);
  }
  return `${lines.join('\n')}\n`;
}

module.exports = {
  SEARCH_ENGINES,
  SUPPORTED_LANGUAGES,
  AD_BLOCK_DOMAINS,
  isLocalOrLanHost,
  resolveInputToUrl,
  enforceHttps,
  shouldBlockRequest,
  analyzePhishing,
  findLanguage,
  encodeTranslateHost,
  decodeTranslateHost,
  isTranslatedUrl,
  detectCurrentTargetLang,
  restoreOriginalUrl,
  buildTranslateUrl,
  computeWebTonePalette,
  buildWebToneCss,
  exportBookmarksMarkdown,
};
