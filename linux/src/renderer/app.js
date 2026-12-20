'use strict';

(async function initOxideLinux() {
  const bootstrap = await window.oxide.getBootstrap();

  const appState = {
    version: bootstrap.version,
    chromiumVersion: bootstrap.chromiumVersion,
    settings: bootstrap.settings,
    bookmarks: bootstrap.bookmarks,
    history: bootstrap.history,
    downloads: bootstrap.downloads,
    shortcuts: bootstrap.shortcuts,
    searchEngines: bootstrap.searchEngines,
    languages: bootstrap.languages,
    tabs: [],
    activeTabId: null,
    recentlyClosed: [],
    isFullscreen: false,
    drawerMode: null,
    pendingWarning: null,
    bypassPhishingHosts: new Set(),
    readAloud: {
      active: false,
      playing: false,
      expanded: false,
      title: '',
      chunks: [],
      index: 0,
      speed: 1.0,
      pitch: 1.0,
      voiceUri: '',
    },
  };

  const SPEED_STEPS = [0.75, 1.0, 1.25, 1.5, 1.75, 2.0];
  const PITCH_STEPS = [0.85, 1.0, 1.15];
  const ACCENT_PRESETS = [
    { name: 'Copper', hex: '#E06C3A' },
    { name: 'Ocean', hex: '#2B8AF7' },
    { name: 'Emerald', hex: '#10B981' },
    { name: 'Amethyst', hex: '#8B5CF6' },
    { name: 'Crimson', hex: '#EF4444' },
  ];

  // DOM references
  const el = {
    tabStrip: document.getElementById('tab-strip'),
    tabsContainer: document.getElementById('tabs-container'),
    navBar: document.getElementById('nav-bar'),
    btnNewTab: document.getElementById('btn-new-tab'),
    btnNewPrivate: document.getElementById('btn-new-private'),
    btnReopenTab: document.getElementById('btn-reopen-tab'),
    btnBack: document.getElementById('btn-back'),
    btnForward: document.getElementById('btn-forward'),
    btnReload: document.getElementById('btn-reload'),
    btnHome: document.getElementById('btn-home'),
    btnShield: document.getElementById('btn-shield'),
    shieldCount: document.getElementById('shield-count'),
    securityIcon: document.getElementById('security-icon'),
    omniboxForm: document.getElementById('omnibox-form'),
    omniboxInput: document.getElementById('omnibox-input'),
    btnBookmark: document.getElementById('btn-bookmark'),
    btnTranslate: document.getElementById('btn-translate'),
    btnReadAloud: document.getElementById('btn-read-aloud'),
    btnReader: document.getElementById('btn-reader'),
    btnDownloads: document.getElementById('btn-downloads'),
    btnMenu: document.getElementById('btn-menu'),
    loadProgress: document.getElementById('load-progress'),
    translateBanner: document.getElementById('translate-banner'),
    translateBannerText: document.getElementById('translate-banner-text'),
    btnBannerLang: document.getElementById('btn-banner-lang'),
    btnBannerOriginal: document.getElementById('btn-banner-original'),
    findBar: document.getElementById('find-bar'),
    findInput: document.getElementById('find-input'),
    findMatches: document.getElementById('find-matches'),
    btnFindPrev: document.getElementById('btn-find-prev'),
    btnFindNext: document.getElementById('btn-find-next'),
    btnFindClose: document.getElementById('btn-find-close'),
    webviewsHost: document.getElementById('webviews-host'),
    homeScreen: document.getElementById('home-screen'),
    homeTitle: document.getElementById('home-title'),
    homeSubtitle: document.getElementById('home-subtitle'),
    homeSearchForm: document.getElementById('home-search-form'),
    homeSearchInput: document.getElementById('home-search-input'),
    statBlocked: document.getElementById('stat-blocked'),
    statTurboCard: document.getElementById('stat-turbo-card'),
    statTurbo: document.getElementById('stat-turbo'),
    statDownloadsCard: document.getElementById('stat-downloads-card'),
    statDownloads: document.getElementById('stat-downloads'),
    btnAddShortcut: document.getElementById('btn-add-shortcut'),
    shortcutsGrid: document.getElementById('shortcuts-grid'),
    homeBookmarksSection: document.getElementById('home-bookmarks-section'),
    homeBookmarksList: document.getElementById('home-bookmarks-list'),
    btnOpenAllBookmarks: document.getElementById('btn-open-all-bookmarks'),
    interstitial: document.getElementById('security-interstitial'),
    warningTitle: document.getElementById('warning-title'),
    warningUrl: document.getElementById('warning-url'),
    warningReasons: document.getElementById('warning-reasons'),
    btnWarningSafe: document.getElementById('btn-warning-safe'),
    btnWarningProceed: document.getElementById('btn-warning-proceed'),
    btnExitFullscreen: document.getElementById('btn-exit-fullscreen'),
    raPlayer: document.getElementById('read-aloud-player'),
    raTitle: document.getElementById('ra-title'),
    raProgressLabel: document.getElementById('ra-progress-label'),
    raSnippet: document.getElementById('ra-snippet'),
    raExpanded: document.getElementById('ra-expanded'),
    raSeek: document.getElementById('ra-seek'),
    raVoiceSelect: document.getElementById('ra-voice-select'),
    btnRaPrev: document.getElementById('btn-ra-prev'),
    btnRaPlay: document.getElementById('btn-ra-play'),
    btnRaNext: document.getElementById('btn-ra-next'),
    btnRaSpeed: document.getElementById('btn-ra-speed'),
    btnRaPitch: document.getElementById('btn-ra-pitch'),
    btnRaExpand: document.getElementById('btn-ra-expand'),
    btnRaClose: document.getElementById('btn-ra-close'),
    sideDrawer: document.getElementById('side-drawer'),
    drawerTitle: document.getElementById('drawer-title'),
    drawerBody: document.getElementById('drawer-body'),
    btnCloseDrawer: document.getElementById('btn-close-drawer'),
    modalBackdrop: document.getElementById('modal-backdrop'),
    modalTitle: document.getElementById('modal-title'),
    modalBody: document.getElementById('modal-body'),
    btnCloseModal: document.getElementById('btn-close-modal'),
    toast: document.getElementById('toast'),
  };

  let toastTimer = null;
  function showToast(msg) {
    el.toast.textContent = msg;
    el.toast.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.toast.classList.add('hidden'), 2600);
  }

  function applyTheme() {
    document.documentElement.setAttribute('data-theme', appState.settings.themeMode || 'dark');
    const accent = appState.settings.accentColor || '#E06C3A';
    document.documentElement.style.setProperty('--accent', accent);
    el.shieldCount.textContent = String(appState.settings.totalBlockedRequests || 0);
    el.btnShield.classList.toggle('paused', !appState.settings.shieldEnabled);
    el.statBlocked.textContent = String(appState.settings.totalBlockedRequests || 0);
    el.statTurbo.textContent = appState.settings.turboLite ? 'Turbo Lite ON' : 'Full Speed';
    el.statDownloads.textContent = String(appState.downloads.length);
  }

  function getActiveTab() {
    return appState.tabs.find((t) => t.id === appState.activeTabId) || null;
  }

  async function applyWebToneToTab(tab) {
    if (!tab || !tab.webview || tab.isHome) return;
    try {
      if (tab.toneCssKey) {
        await tab.webview.removeInsertedCSS(tab.toneCssKey).catch(() => {});
        tab.toneCssKey = null;
      }
      if (appState.settings.forceDarkWeb && appState.settings.webDarknessLevel > 0) {
        const { css } = await window.oxide.getWebToneCss(true, appState.settings.webDarknessLevel);
        if (css) {
          tab.toneCssKey = await tab.webview.insertCSS(css);
        }
      }
    } catch {
      // Ignore while webview is still initializing
    }
  }

  function createTab({ isPrivate = false, initialUrl = '' } = {}) {
    const id = `tab-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    const webview = document.createElement('webview');
    webview.setAttribute('allowpopups', '');
    if (isPrivate) {
      webview.setAttribute('partition', `oxide-private-${id}`);
    } else {
      webview.setAttribute('partition', 'persist:oxide-main');
    }
    webview.src = 'about:blank';
    el.webviewsHost.appendChild(webview);

    const tab = {
      id,
      isPrivate,
      isHome: !initialUrl,
      url: '',
      title: isPrivate ? 'Private Tab' : 'New Tab',
      loading: false,
      canGoBack: false,
      canGoForward: false,
      webview,
      toneCssKey: null,
    };

    webview.addEventListener('did-start-loading', () => {
      if (tab.isHome) return;
      tab.loading = true;
      updateToolbar();
    });

    webview.addEventListener('did-stop-loading', () => {
      tab.loading = false;
      tab.canGoBack = webview.canGoBack();
      tab.canGoForward = webview.canGoForward();
      updateToolbar();
      applyWebToneToTab(tab);
    });

    webview.addEventListener('page-title-updated', (e) => {
      if (!tab.isHome && e.title) {
        tab.title = e.title;
        renderTabs();
      }
    });

    webview.addEventListener('did-navigate', async (e) => {
      if (!e.url || e.url === 'about:blank') return;
      tab.isHome = false;
      tab.url = e.url;
      tab.canGoBack = webview.canGoBack();
      tab.canGoForward = webview.canGoForward();
      updateToolbar();
      if (!tab.isPrivate) {
        appState.history = await window.oxide.recordHistory({
          url: tab.url,
          title: tab.title || tab.url,
          isPrivate: false,
        });
      }
      renderTabs();
    });

    webview.addEventListener('did-navigate-in-page', (e) => {
      if (e.isMainFrame && e.url && e.url !== 'about:blank') {
        tab.url = e.url;
        updateToolbar();
      }
    });

    webview.addEventListener('found-in-page', (e) => {
      if (e.result) {
        el.findMatches.textContent = `${e.result.activeMatchOrdinal || 0}/${e.result.matches || 0}`;
      }
    });

    appState.tabs.push(tab);
    selectTab(id);

    if (initialUrl) {
      navigateTab(tab, initialUrl);
    }
    return tab;
  }

  function selectTab(tabId) {
    appState.activeTabId = tabId;
    for (const tab of appState.tabs) {
      tab.webview.classList.toggle('active', tab.id === tabId && !tab.isHome);
    }
    renderTabs();
    updateToolbar();
    renderHomeScreen();
  }

  function closeTab(tabId) {
    const idx = appState.tabs.findIndex((t) => t.id === tabId);
    if (idx < 0) return;
    const [removed] = appState.tabs.splice(idx, 1);
    if (!removed.isPrivate && !removed.isHome && removed.url) {
      appState.recentlyClosed.unshift({ title: removed.title, url: removed.url });
      appState.recentlyClosed = appState.recentlyClosed.slice(0, 10);
      el.btnReopenTab.classList.remove('hidden');
    }
    removed.webview.remove();

    if (appState.tabs.length === 0) {
      createTab();
    } else if (appState.activeTabId === tabId) {
      const next = appState.tabs[Math.max(0, idx - 1)];
      selectTab(next.id);
    } else {
      renderTabs();
    }
  }

  async function navigateTab(tab, rawInput) {
    const { url, wasUpgraded } = await window.oxide.resolveUrl(rawInput);
    if (!url) return;

    const phishing = await window.oxide.checkPhishing(url);
    if (phishing.shouldWarn && !appState.bypassPhishingHosts.has(phishing.host)) {
      showSecurityWarning({
        title: `Suspicious Site Warning (${phishing.riskLevel})`,
        url: phishing.url,
        host: phishing.host,
        reasons: phishing.reasons,
        allowProceed: phishing.host.length > 0,
        tabId: tab.id,
      });
      return;
    }

    hideSecurityWarning();
    tab.isHome = false;
    tab.url = url;
    tab.title = url;
    tab.loading = true;
    tab.webview.classList.toggle('active', tab.id === appState.activeTabId);
    tab.webview.src = url;
    if (wasUpgraded) showToast('Upgraded to HTTPS');
    renderTabs();
    updateToolbar();
    renderHomeScreen();
  }

  function goHome(tab) {
    if (!tab) return;
    tab.isHome = true;
    tab.url = '';
    tab.title = tab.isPrivate ? 'Private Tab' : 'New Tab';
    tab.loading = false;
    tab.webview.src = 'about:blank';
    tab.webview.classList.remove('active');
    hideSecurityWarning();
    renderTabs();
    updateToolbar();
    renderHomeScreen();
  }

  function renderTabs() {
    el.tabsContainer.textContent = '';
    for (const tab of appState.tabs) {
      const pill = document.createElement('div');
      pill.className = `tab-pill${tab.id === appState.activeTabId ? ' active' : ''}${tab.isPrivate ? ' private' : ''}`;
      pill.addEventListener('click', () => selectTab(tab.id));

      const title = document.createElement('span');
      title.className = 'tab-title';
      title.textContent = (tab.isPrivate ? '🕶 ' : '') + (tab.title || 'New Tab');

      const close = document.createElement('button');
      close.className = 'tab-close';
      close.textContent = '×';
      close.title = 'Close tab';
      close.addEventListener('click', (e) => {
        e.stopPropagation();
        closeTab(tab.id);
      });

      pill.appendChild(title);
      pill.appendChild(close);
      el.tabsContainer.appendChild(pill);
    }
  }

  async function updateToolbar() {
    const tab = getActiveTab();
    if (!tab) return;

    el.btnBack.disabled = tab.isHome && !tab.canGoBack;
    el.btnForward.disabled = !tab.canGoForward;
    el.btnReload.textContent = tab.loading ? '✕' : '↻';
    el.omniboxInput.value = tab.isHome ? '' : tab.url;

    const isHttps = tab.url.startsWith('https://');
    el.securityIcon.textContent = tab.isHome ? '◈' : isHttps ? '🔒' : '⚠';
    el.securityIcon.title = tab.isHome
      ? 'Oxide Home'
      : isHttps
      ? 'Encrypted HTTPS Connection'
      : 'Unencrypted Connection';

    const bookmarked = !tab.isHome && appState.bookmarks.some((b) => b.url === tab.url);
    el.btnBookmark.textContent = bookmarked ? '★' : '☆';
    el.btnBookmark.disabled = tab.isHome;

    el.loadProgress.classList.toggle('loading', tab.loading);
    el.loadProgress.style.width = tab.loading ? '75%' : '0%';

    if (!tab.isHome && tab.url) {
      const tr = await window.oxide.getTranslateState(tab.url);
      if (tr.isTranslated) {
        el.translateBannerText.textContent = `Translated to ${tr.language ? tr.language.displayName : 'Target Language'}`;
        el.translateBanner.classList.remove('hidden');
      } else {
        el.translateBanner.classList.add('hidden');
      }
    } else {
      el.translateBanner.classList.add('hidden');
    }
  }

  function renderHomeScreen() {
    const tab = getActiveTab();
    const showHome = !tab || tab.isHome;
    el.homeScreen.classList.toggle('hidden', !showHome);
    if (!showHome) return;

    el.homeTitle.textContent = tab?.isPrivate ? 'Oxide Private' : 'Oxide Browser';
    el.homeSubtitle.textContent = `v${appState.version} · Linux Desktop · Chromium ${appState.chromiumVersion}`;

    el.shortcutsGrid.textContent = '';
    for (const sc of appState.shortcuts) {
      const tile = document.createElement('div');
      tile.className = 'shortcut-tile';
      tile.addEventListener('click', () => navigateTab(getActiveTab(), sc.url));

      const del = document.createElement('button');
      del.className = 'shortcut-del';
      del.textContent = '×';
      del.title = 'Remove shortcut';
      del.addEventListener('click', async (e) => {
        e.stopPropagation();
        appState.shortcuts = await window.oxide.deleteShortcut(sc.url);
        renderHomeScreen();
      });

      const circle = document.createElement('div');
      circle.className = 'shortcut-circle';
      circle.textContent = sc.monogram || sc.title.slice(0, 2).toUpperCase();

      const name = document.createElement('span');
      name.className = 'shortcut-name';
      name.textContent = sc.title;

      tile.appendChild(del);
      tile.appendChild(circle);
      tile.appendChild(name);
      el.shortcutsGrid.appendChild(tile);
    }

    if (appState.bookmarks.length > 0) {
      el.homeBookmarksSection.classList.remove('hidden');
      el.homeBookmarksList.textContent = '';
      for (const b of appState.bookmarks.slice(0, 4)) {
        const row = document.createElement('div');
        row.className = 'list-row';
        row.addEventListener('click', () => navigateTab(getActiveTab(), b.url));
        const txt = document.createElement('div');
        txt.className = 'row-text';
        const t = document.createElement('span');
        t.className = 'row-title';
        t.textContent = b.title;
        const s = document.createElement('span');
        s.className = 'row-sub';
        s.textContent = b.url;
        txt.appendChild(t);
        txt.appendChild(s);
        row.appendChild(txt);
        el.homeBookmarksList.appendChild(row);
      }
    } else {
      el.homeBookmarksSection.classList.add('hidden');
    }
  }

  // -------------------------------------------------------------------------
  // Security Warning Interstitial
  // -------------------------------------------------------------------------
  function showSecurityWarning(warning) {
    appState.pendingWarning = warning;
    el.warningTitle.textContent = warning.title;
    el.warningUrl.textContent = warning.url;
    el.warningReasons.textContent = '';
    for (const reason of warning.reasons || []) {
      const li = document.createElement('li');
      li.textContent = reason;
      el.warningReasons.appendChild(li);
    }
    el.btnWarningProceed.classList.toggle('hidden', !warning.allowProceed);
    el.interstitial.classList.remove('hidden');
  }

  function hideSecurityWarning() {
    appState.pendingWarning = null;
    el.interstitial.classList.add('hidden');
  }

  el.btnWarningSafe.addEventListener('click', () => {
    hideSecurityWarning();
    const tab = getActiveTab();
    if (tab && !tab.isHome && tab.canGoBack) tab.webview.goBack();
    else goHome(tab);
  });

  el.btnWarningProceed.addEventListener('click', () => {
    const w = appState.pendingWarning;
    if (!w) return;
    if (w.host) appState.bypassPhishingHosts.add(w.host);
    hideSecurityWarning();
    const tab = appState.tabs.find((t) => t.id === w.tabId) || getActiveTab();
    if (tab) navigateTab(tab, w.url);
  });

  // -------------------------------------------------------------------------
  // Read Aloud (Web Speech API)
  // -------------------------------------------------------------------------
  function splitSpeakable(paragraphs, maxChars = 550) {
    const out = [];
    for (const raw of paragraphs) {
      const clean = String(raw || '').replace(/\s+/g, ' ').trim();
      if (clean.length < 4) continue;
      if (clean.length <= maxChars) {
        out.push(clean);
      } else {
        const sentences = clean.split(/(?<=[.!?।。！？])\s+/);
        let buf = '';
        for (const s of sentences) {
          if (buf && buf.length + s.length + 1 > maxChars) {
            out.push(buf.trim());
            buf = '';
          }
          buf += (buf ? ' ' : '') + s;
        }
        if (buf.trim()) out.push(buf.trim());
      }
    }
    return out;
  }

  function populateVoices() {
    const voices = window.speechSynthesis ? window.speechSynthesis.getVoices() : [];
    el.raVoiceSelect.textContent = '';
    const autoOpt = document.createElement('option');
    autoOpt.value = '';
    autoOpt.textContent = 'System Default Voice';
    el.raVoiceSelect.appendChild(autoOpt);
    for (const v of voices) {
      const opt = document.createElement('option');
      opt.value = v.voiceURI;
      opt.textContent = `${v.name} (${v.lang})`;
      if (v.voiceURI === appState.readAloud.voiceUri) opt.selected = true;
      el.raVoiceSelect.appendChild(opt);
    }
  }

  if (window.speechSynthesis) {
    window.speechSynthesis.onvoiceschanged = populateVoices;
    populateVoices();
  }

  function updateReadAloudUi() {
    const ra = appState.readAloud;
    el.raPlayer.classList.toggle('hidden', !ra.active);
    if (!ra.active) return;
    el.raTitle.textContent = ra.title || 'Read Aloud';
    const remainingWords = ra.chunks
      .slice(ra.index)
      .reduce((acc, c) => acc + c.split(/\s+/).length, 0);
    const mins = Math.max(1, Math.ceil(remainingWords / (165 * ra.speed)));
    el.raProgressLabel.textContent = `${ra.index + 1}/${ra.chunks.length} · ~${mins} min left`;
    el.raSnippet.textContent = ra.chunks[ra.index] || '';
    el.btnRaPlay.textContent = ra.playing ? '⏸' : '▶';
    el.btnRaSpeed.textContent = `${ra.speed}x`;
    el.btnRaPitch.textContent = ra.pitch < 0.95 ? 'Low' : ra.pitch > 1.05 ? 'High' : 'Tone';
    el.raExpanded.classList.toggle('hidden', !ra.expanded);
    el.raSeek.max = String(Math.max(0, ra.chunks.length - 1));
    el.raSeek.value = String(ra.index);
  }

  function speakCurrentChunk() {
    const ra = appState.readAloud;
    if (!window.speechSynthesis || !ra.active) return;
    window.speechSynthesis.cancel();
    const text = ra.chunks[ra.index];
    if (!text) return;
    const utter = new SpeechSynthesisUtterance(text);
    utter.rate = ra.speed;
    utter.pitch = ra.pitch;
    if (ra.voiceUri) {
      const match = window.speechSynthesis.getVoices().find((v) => v.voiceURI === ra.voiceUri);
      if (match) utter.voice = match;
    }
    utter.onend = () => {
      if (!appState.readAloud.active || !appState.readAloud.playing) return;
      if (appState.readAloud.index + 1 < appState.readAloud.chunks.length) {
        appState.readAloud.index += 1;
        speakCurrentChunk();
      } else {
        appState.readAloud.playing = false;
        updateReadAloudUi();
      }
    };
    ra.playing = true;
    window.speechSynthesis.speak(utter);
    updateReadAloudUi();
  }

  async function startReadAloudFromPage() {
    const tab = getActiveTab();
    if (!tab || tab.isHome) {
      showToast('Open a webpage to use Read Aloud');
      return;
    }
    try {
      const extracted = await tab.webview.executeJavaScript(`(() => {
        const sel = window.getSelection ? String(window.getSelection()).trim() : '';
        if (sel.length >= 10) {
          return { title: document.title + ' (Selection)', paragraphs: sel.split(/\\n+/).filter(Boolean) };
        }
        const root = document.querySelector('article, main, [role="main"]') || document.body;
        const nodes = Array.from(root.querySelectorAll('h1, h2, h3, p, li')).filter(n => !n.closest('nav, footer, aside, script, style'));
        let paras = nodes.map(n => (n.innerText || '').trim()).filter(t => t.length >= 12);
        if (paras.length === 0 && document.body) {
          paras = (document.body.innerText || '').split(/\\n+/).map(s => s.trim()).filter(t => t.length >= 12);
        }
        return { title: document.title || location.hostname, paragraphs: paras.slice(0, 120) };
      })()`);
      const chunks = splitSpeakable(extracted.paragraphs || []);
      if (chunks.length === 0) {
        showToast('No readable text found on this page');
        return;
      }
      appState.readAloud.active = true;
      appState.readAloud.title = extracted.title;
      appState.readAloud.chunks = chunks;
      appState.readAloud.index = 0;
      populateVoices();
      speakCurrentChunk();
    } catch {
      showToast('Could not extract text from this page');
    }
  }

  function stopReadAloud() {
    if (window.speechSynthesis) window.speechSynthesis.cancel();
    appState.readAloud.active = false;
    appState.readAloud.playing = false;
    updateReadAloudUi();
  }

  // -------------------------------------------------------------------------
  // Modals: Translate (14 Languages), Reader Mode, View Page Source, Add Shortcut
  // -------------------------------------------------------------------------
  function openModal(title, renderFn) {
    el.modalTitle.textContent = title;
    el.modalBody.textContent = '';
    renderFn(el.modalBody);
    el.modalBackdrop.classList.remove('hidden');
  }

  function closeModal() {
    el.modalBackdrop.classList.add('hidden');
  }

  async function openTranslateModal() {
    const tab = getActiveTab();
    if (!tab || tab.isHome) {
      showToast('Open a live webpage to translate');
      return;
    }
    const trState = await window.oxide.getTranslateState(tab.url);
    openModal('Translate Page (14 Languages)', (container) => {
      if (trState.isTranslated) {
        const origBtn = document.createElement('button');
        origBtn.className = 'primary-btn';
        origBtn.textContent = 'Show Original Page';
        origBtn.addEventListener('click', async () => {
          const { originalUrl } = await window.oxide.restoreOriginalUrl(tab.url);
          closeModal();
          navigateTab(tab, originalUrl);
          showToast('Showing original page');
        });
        container.appendChild(origBtn);
      }

      const search = document.createElement('input');
      search.className = 'drawer-input';
      search.placeholder = 'Search language (e.g. Hindi, Tamil, Spanish, Japanese)...';
      container.appendChild(search);

      const list = document.createElement('div');
      list.className = 'list-card';
      container.appendChild(list);

      const renderLangs = () => {
        const q = search.value.trim().toLowerCase();
        list.textContent = '';
        const filtered = appState.languages.filter(
          (l) =>
            !q ||
            l.displayName.toLowerCase().includes(q) ||
            l.nativeName.toLowerCase().includes(q) ||
            l.code.toLowerCase().includes(q)
        );
        for (const lang of filtered) {
          const row = document.createElement('div');
          row.className = 'list-row';
          row.addEventListener('click', async () => {
            const { translatedUrl, language } = await window.oxide.buildTranslateUrl(tab.url, lang.code);
            appState.settings.preferredTranslateLang = lang.code;
            closeModal();
            navigateTab(tab, translatedUrl);
            showToast(`Translating to ${language.displayName}`);
          });
          const txt = document.createElement('div');
          txt.className = 'row-text';
          const title = document.createElement('span');
          title.className = 'row-title';
          title.textContent = lang.displayName;
          const sub = document.createElement('span');
          sub.className = 'row-sub';
          sub.textContent = `${lang.nativeName} (${lang.code})`;
          txt.appendChild(title);
          txt.appendChild(sub);
          row.appendChild(txt);
          if (lang.code === appState.settings.preferredTranslateLang) {
            const check = document.createElement('span');
            check.textContent = '✓';
            row.appendChild(check);
          }
          list.appendChild(row);
        }
      };

      search.addEventListener('input', renderLangs);
      renderLangs();
    });
  }

  async function openReaderModeModal() {
    const tab = getActiveTab();
    if (!tab || tab.isHome) {
      showToast('Open an article to use Reader Mode');
      return;
    }
    try {
      const article = await tab.webview.executeJavaScript(`(() => {
        const root = document.querySelector('article, main, [role="main"]') || document.body;
        const paras = Array.from(root.querySelectorAll('h1, h2, p, blockquote'))
          .filter(n => !n.closest('nav, footer, aside'))
          .map(n => (n.innerText || '').trim())
          .filter(t => t.length >= 25);
        return { title: document.title || location.hostname, paragraphs: paras.slice(0, 100) };
      })()`);
      if (!article.paragraphs || article.paragraphs.length === 0) {
        showToast('No readable article found');
        return;
      }
      openModal(`Reader Mode · ${article.title}`, (container) => {
        const raBtn = document.createElement('button');
        raBtn.className = 'primary-btn';
        raBtn.textContent = '🔊 Read Article Aloud';
        raBtn.addEventListener('click', () => {
          closeModal();
          appState.readAloud.active = true;
          appState.readAloud.title = article.title;
          appState.readAloud.chunks = splitSpeakable(article.paragraphs);
          appState.readAloud.index = 0;
          speakCurrentChunk();
        });
        container.appendChild(raBtn);

        const body = document.createElement('article');
        body.className = 'reader-article';
        for (const p of article.paragraphs) {
          const para = document.createElement('p');
          para.textContent = p;
          body.appendChild(para);
        }
        container.appendChild(body);
      });
    } catch {
      showToast('Could not extract article content');
    }
  }

  async function openPageSourceModal() {
    const tab = getActiveTab();
    if (!tab || tab.isHome) {
      showToast('Open a webpage to inspect HTML source');
      return;
    }
    try {
      const html = await tab.webview.executeJavaScript('document.documentElement.outerHTML');
      openModal(`Page Source · ${tab.url}`, (container) => {
        const bar = document.createElement('div');
        bar.style.display = 'flex';
        bar.style.gap = '8px';

        const filter = document.createElement('input');
        filter.className = 'drawer-input';
        filter.placeholder = 'Filter HTML lines (e.g. script, video, meta)...';

        const copyBtn = document.createElement('button');
        copyBtn.className = 'primary-btn';
        copyBtn.textContent = 'Copy HTML';
        copyBtn.addEventListener('click', async () => {
          await navigator.clipboard.writeText(html);
          showToast('HTML source copied');
        });

        bar.appendChild(filter);
        bar.appendChild(copyBtn);
        container.appendChild(bar);

        const pre = document.createElement('pre');
        pre.className = 'source-pre';
        pre.textContent = html.slice(0, 120000);
        container.appendChild(pre);

        filter.addEventListener('input', () => {
          const q = filter.value.trim().toLowerCase();
          if (!q) {
            pre.textContent = html.slice(0, 120000);
          } else {
            const matched = html
              .split('\n')
              .filter((line) => line.toLowerCase().includes(q))
              .join('\n');
            pre.textContent = matched || `<!-- No lines matched "${filter.value}" -->`;
          }
        });
      });
    } catch {
      showToast('Unable to inspect source for this page');
    }
  }

  function openAddShortcutModal() {
    openModal('Add Quick Access Shortcut', (container) => {
      const nameInput = document.createElement('input');
      nameInput.className = 'drawer-input';
      nameInput.placeholder = 'Shortcut name (e.g. Linux Kernel)';
      const urlInput = document.createElement('input');
      urlInput.className = 'drawer-input';
      urlInput.placeholder = 'URL (e.g. kernel.org)';
      const saveBtn = document.createElement('button');
      saveBtn.className = 'primary-btn';
      saveBtn.textContent = 'Add Shortcut';
      saveBtn.addEventListener('click', async () => {
        if (!urlInput.value.trim()) return;
        appState.shortcuts = await window.oxide.addShortcut({
          title: nameInput.value.trim() || urlInput.value.trim(),
          url: urlInput.value.trim(),
        });
        closeModal();
        renderHomeScreen();
        showToast('Shortcut added');
      });
      container.appendChild(nameInput);
      container.appendChild(urlInput);
      container.appendChild(saveBtn);
    });
  }

  // -------------------------------------------------------------------------
  // Side Drawer: Menu, Bookmarks, History, Downloads, Settings
  // -------------------------------------------------------------------------
  function openDrawer(mode) {
    appState.drawerMode = mode;
    el.sideDrawer.classList.remove('hidden');
    renderDrawer();
  }

  function closeDrawer() {
    appState.drawerMode = null;
    el.sideDrawer.classList.add('hidden');
  }

  function addMenuButton(container, label, shortcut, onClick) {
    const btn = document.createElement('button');
    btn.className = 'menu-btn';
    const left = document.createElement('span');
    left.textContent = label;
    const right = document.createElement('span');
    right.className = 'muted';
    right.textContent = shortcut || '';
    btn.appendChild(left);
    btn.appendChild(right);
    btn.addEventListener('click', onClick);
    container.appendChild(btn);
  }

  function addToggleSetting(container, label, checked, onChange) {
    const row = document.createElement('label');
    row.className = 'setting-row';
    const span = document.createElement('span');
    span.textContent = label;
    const input = document.createElement('input');
    input.type = 'checkbox';
    input.checked = Boolean(checked);
    input.addEventListener('change', () => onChange(input.checked));
    row.appendChild(span);
    row.appendChild(input);
    container.appendChild(row);
  }

  async function updateSettingsPatch(patch) {
    appState.settings = await window.oxide.saveSettings(patch);
    applyTheme();
    for (const tab of appState.tabs) {
      await applyWebToneToTab(tab);
    }
  }

  async function renderDrawer() {
    const mode = appState.drawerMode;
    el.drawerBody.textContent = '';

    if (mode === 'menu') {
      el.drawerTitle.textContent = `Oxide v${appState.version} Tools`;
      const tab = getActiveTab();
      addMenuButton(el.drawerBody, 'New Tab', 'Ctrl+T', () => {
        closeDrawer();
        createTab();
      });
      addMenuButton(el.drawerBody, 'New Private Tab', 'Ctrl+Shift+N', () => {
        closeDrawer();
        createTab({ isPrivate: true });
      });
      addMenuButton(el.drawerBody, 'Bookmarks', '', () => openDrawer('bookmarks'));
      addMenuButton(el.drawerBody, 'History', 'Ctrl+H', () => openDrawer('history'));
      addMenuButton(el.drawerBody, 'Downloads', 'Ctrl+J', () => openDrawer('downloads'));
      addMenuButton(el.drawerBody, 'Translate Page (14 Languages)', '', () => {
        closeDrawer();
        openTranslateModal();
      });
      addMenuButton(el.drawerBody, 'Read Aloud (TTS)', '', () => {
        closeDrawer();
        startReadAloudFromPage();
      });
      addMenuButton(el.drawerBody, 'Reader Mode', '', () => {
        closeDrawer();
        openReaderModeModal();
      });
      addMenuButton(el.drawerBody, 'Find in Page', 'Ctrl+F', () => {
        closeDrawer();
        openFindBar();
      });
      addMenuButton(el.drawerBody, 'View Page Source (HTML)', 'Ctrl+U', () => {
        closeDrawer();
        openPageSourceModal();
      });
      addMenuButton(el.drawerBody, 'Save Page as PDF', 'Ctrl+P', async () => {
        closeDrawer();
        if (!tab || tab.isHome) return showToast('Open a webpage first');
        const res = await window.oxide.savePageAsPdf(tab.webview.getWebContentsId(), tab.title);
        if (res.saved) showToast('Saved PDF');
      });
      addMenuButton(el.drawerBody, 'Save Offline Page (MHTML)', '', async () => {
        closeDrawer();
        if (!tab || tab.isHome) return showToast('Open a webpage first');
        const res = await window.oxide.savePageOffline(tab.webview.getWebContentsId(), tab.title);
        if (res.saved) showToast('Saved offline MHTML archive');
      });
      addMenuButton(el.drawerBody, 'Immersive Fullscreen', 'F11', async () => {
        closeDrawer();
        await window.oxide.toggleFullscreen();
      });
      addMenuButton(el.drawerBody, 'Settings & Custom Page Color', '', () => openDrawer('settings'));
      return;
    }

    if (mode === 'bookmarks') {
      el.drawerTitle.textContent = `Bookmarks (${appState.bookmarks.length})`;
      const exportBtn = document.createElement('button');
      exportBtn.className = 'primary-btn';
      exportBtn.textContent = 'Export Bookmarks (Markdown)';
      exportBtn.addEventListener('click', async () => {
        const res = await window.oxide.exportBookmarks();
        if (res.saved) showToast('Exported bookmarks to Markdown');
      });
      el.drawerBody.appendChild(exportBtn);

      const list = document.createElement('div');
      list.className = 'list-card';
      if (appState.bookmarks.length === 0) {
        const empty = document.createElement('p');
        empty.className = 'muted';
        empty.style.padding = '14px';
        empty.textContent = 'No saved bookmarks yet. Click ☆ in the address bar to save a page.';
        list.appendChild(empty);
      } else {
        for (const b of appState.bookmarks) {
          const row = document.createElement('div');
          row.className = 'list-row';
          row.addEventListener('click', () => {
            closeDrawer();
            navigateTab(getActiveTab(), b.url);
          });
          const txt = document.createElement('div');
          txt.className = 'row-text';
          const t = document.createElement('span');
          t.className = 'row-title';
          t.textContent = b.title;
          const s = document.createElement('span');
          s.className = 'row-sub';
          s.textContent = b.url;
          txt.appendChild(t);
          txt.appendChild(s);
          const del = document.createElement('button');
          del.className = 'icon-btn compact';
          del.textContent = '✕';
          del.addEventListener('click', async (e) => {
            e.stopPropagation();
            appState.bookmarks = await window.oxide.deleteBookmark(b.url);
            renderDrawer();
            renderHomeScreen();
            updateToolbar();
          });
          row.appendChild(txt);
          row.appendChild(del);
          list.appendChild(row);
        }
      }
      el.drawerBody.appendChild(list);
      return;
    }

    if (mode === 'history') {
      el.drawerTitle.textContent = `History (${appState.history.length})`;
      const clearBtn = document.createElement('button');
      clearBtn.className = 'text-btn danger';
      clearBtn.textContent = 'Clear History';
      clearBtn.addEventListener('click', async () => {
        appState.history = await window.oxide.clearHistory();
        renderDrawer();
        showToast('History cleared');
      });
      el.drawerBody.appendChild(clearBtn);

      const list = document.createElement('div');
      list.className = 'list-card';
      for (const h of appState.history.slice(0, 80)) {
        const row = document.createElement('div');
        row.className = 'list-row';
        row.addEventListener('click', () => {
          closeDrawer();
          navigateTab(getActiveTab(), h.url);
        });
        const txt = document.createElement('div');
        txt.className = 'row-text';
        const t = document.createElement('span');
        t.className = 'row-title';
        t.textContent = h.title;
        const s = document.createElement('span');
        s.className = 'row-sub';
        s.textContent = h.url;
        txt.appendChild(t);
        txt.appendChild(s);
        row.appendChild(txt);
        list.appendChild(row);
      }
      el.drawerBody.appendChild(list);
      return;
    }

    if (mode === 'downloads') {
      el.drawerTitle.textContent = `Downloads (${appState.downloads.length})`;
      const clearBtn = document.createElement('button');
      clearBtn.className = 'text-btn danger';
      clearBtn.textContent = 'Clear Download List';
      clearBtn.addEventListener('click', async () => {
        appState.downloads = await window.oxide.clearDownloads();
        applyTheme();
        renderDrawer();
      });
      el.drawerBody.appendChild(clearBtn);

      const list = document.createElement('div');
      list.className = 'list-card';
      if (appState.downloads.length === 0) {
        const empty = document.createElement('p');
        empty.className = 'muted';
        empty.style.padding = '14px';
        empty.textContent = 'Downloaded files appear here automatically.';
        list.appendChild(empty);
      } else {
        for (const d of appState.downloads) {
          const row = document.createElement('div');
          row.className = 'list-row';
          const txt = document.createElement('div');
          txt.className = 'row-text';
          const t = document.createElement('span');
          t.className = 'row-title';
          t.textContent = d.fileName;
          const pct =
            d.totalBytes > 0 ? `${Math.round((d.receivedBytes / d.totalBytes) * 100)}%` : '';
          const s = document.createElement('span');
          s.className = 'row-sub';
          s.textContent = `${d.state} ${pct}`.trim();
          txt.appendChild(t);
          txt.appendChild(s);

          const openBtn = document.createElement('button');
          openBtn.className = 'text-btn';
          openBtn.textContent = 'Open';
          openBtn.addEventListener('click', () => window.oxide.openDownload(d.savePath));

          const folderBtn = document.createElement('button');
          folderBtn.className = 'text-btn';
          folderBtn.textContent = 'Folder';
          folderBtn.addEventListener('click', () => window.oxide.showDownloadInFolder(d.savePath));

          row.appendChild(txt);
          row.appendChild(openBtn);
          row.appendChild(folderBtn);
          list.appendChild(row);
        }
      }
      el.drawerBody.appendChild(list);
      return;
    }

    if (mode === 'settings' || mode === 'shield') {
      el.drawerTitle.textContent = mode === 'shield' ? 'Oxide Shield & Security' : 'Settings';

      // Security & Speed Card
      const secCard = document.createElement('div');
      secCard.className = 'setting-card';
      addToggleSetting(secCard, 'Oxide Shield (Block Ads & Trackers)', appState.settings.shieldEnabled, (v) =>
        updateSettingsPatch({ shieldEnabled: v })
      );
      addToggleSetting(secCard, 'Strict HTTPS-Only Auto-Upgrade', appState.settings.httpsOnly, (v) =>
        updateSettingsPatch({ httpsOnly: v })
      );
      addToggleSetting(secCard, 'Anti-Phishing & Homograph Guard', appState.settings.antiPhishing, (v) =>
        updateSettingsPatch({ antiPhishing: v })
      );
      addToggleSetting(secCard, 'Strict Content Security Policy (CSP)', appState.settings.strictCsp, (v) =>
        updateSettingsPatch({ strictCsp: v })
      );
      addToggleSetting(secCard, 'Turbo Lite (Block Images for Speed)', appState.settings.turboLite, (v) =>
        updateSettingsPatch({ turboLite: v })
      );
      el.drawerBody.appendChild(secCard);

      // Custom Web Page Color Slider Card (White #FFFFFF -> Pure Black #000000)
      const toneCard = document.createElement('div');
      toneCard.className = 'setting-card';
      addToggleSetting(
        toneCard,
        'Custom Web Page Color (White → Black)',
        appState.settings.forceDarkWeb,
        (v) => {
          updateSettingsPatch({ forceDarkWeb: v }).then(renderDrawer);
        }
      );

      const levelLabel = document.createElement('span');
      levelLabel.className = 'muted';
      const slider = document.createElement('input');
      slider.type = 'range';
      slider.min = '0';
      slider.max = '100';
      slider.value = String(appState.settings.webDarknessLevel ?? 92);

      const preview = document.createElement('div');
      preview.className = 'tone-preview';
      preview.textContent = 'Live webpage tone preview (images & videos stay true-color)';

      const syncTonePreview = async (lvl) => {
        const { palette } = await window.oxide.getWebToneCss(true, lvl);
        levelLabel.textContent = `Tone: ${lvl}% (${palette.bgHex})`;
        preview.style.background = palette.bgHex;
        preview.style.color = palette.textHex;
      };
      syncTonePreview(Number(slider.value));

      slider.addEventListener('input', () => {
        const lvl = Number(slider.value);
        syncTonePreview(lvl);
        updateSettingsPatch({ forceDarkWeb: lvl > 0, webDarknessLevel: lvl });
      });

      const presets = document.createElement('div');
      presets.className = 'chip-row';
      for (const p of [
        { label: 'White (0%)', val: 0 },
        { label: 'Soft (30%)', val: 30 },
        { label: 'Dark (85%)', val: 85 },
        { label: 'AMOLED (100%)', val: 100 },
      ]) {
        const chip = document.createElement('button');
        chip.className = 'chip';
        chip.textContent = p.label;
        chip.addEventListener('click', () => {
          slider.value = String(p.val);
          syncTonePreview(p.val);
          updateSettingsPatch({ forceDarkWeb: p.val > 0, webDarknessLevel: p.val });
        });
        presets.appendChild(chip);
      }

      toneCard.appendChild(levelLabel);
      toneCard.appendChild(slider);
      toneCard.appendChild(presets);
      toneCard.appendChild(preview);
      el.drawerBody.appendChild(toneCard);

      // Appearance & Search Engine Card
      const uiCard = document.createElement('div');
      uiCard.className = 'setting-card';

      const themeRow = document.createElement('div');
      themeRow.className = 'chip-row';
      for (const m of ['dark', 'light']) {
        const c = document.createElement('button');
        c.className = `chip${appState.settings.themeMode === m ? ' selected' : ''}`;
        c.textContent = m === 'dark' ? 'Dark Theme' : 'Light Theme';
        c.addEventListener('click', () => updateSettingsPatch({ themeMode: m }).then(renderDrawer));
        themeRow.appendChild(c);
      }
      uiCard.appendChild(themeRow);

      const accentRow = document.createElement('div');
      accentRow.className = 'chip-row';
      for (const a of ACCENT_PRESETS) {
        const c = document.createElement('button');
        c.className = `chip${appState.settings.accentColor === a.hex ? ' selected' : ''}`;
        c.textContent = a.name;
        c.addEventListener('click', () => updateSettingsPatch({ accentColor: a.hex }).then(renderDrawer));
        accentRow.appendChild(c);
      }
      uiCard.appendChild(accentRow);

      const seLabel = document.createElement('span');
      seLabel.className = 'muted';
      seLabel.textContent = 'Default Search Engine';
      const seSelect = document.createElement('select');
      seSelect.className = 'drawer-input';
      for (const se of appState.searchEngines) {
        const opt = document.createElement('option');
        opt.value = se.id;
        opt.textContent = se.name;
        if (se.id === appState.settings.searchEngine) opt.selected = true;
        seSelect.appendChild(opt);
      }
      seSelect.addEventListener('change', () => updateSettingsPatch({ searchEngine: seSelect.value }));
      uiCard.appendChild(seLabel);
      uiCard.appendChild(seSelect);
      el.drawerBody.appendChild(uiCard);

      const clearAllBtn = document.createElement('button');
      clearAllBtn.className = 'text-btn danger';
      clearAllBtn.textContent = 'Clear All Browsing Data (Cache, Cookies, History)';
      clearAllBtn.addEventListener('click', async () => {
        await window.oxide.clearAllBrowsingData();
        appState.history = [];
        appState.settings.totalBlockedRequests = 0;
        applyTheme();
        showToast('All browsing data cleared');
      });
      el.drawerBody.appendChild(clearAllBtn);
    }
  }

  // -------------------------------------------------------------------------
  // Find-in-Page
  // -------------------------------------------------------------------------
  function openFindBar() {
    el.findBar.classList.remove('hidden');
    el.findInput.focus();
    el.findInput.select();
  }

  function closeFindBar() {
    el.findBar.classList.add('hidden');
    el.findInput.value = '';
    el.findMatches.textContent = '0/0';
    const tab = getActiveTab();
    if (tab && !tab.isHome) tab.webview.stopFindInPage('clearSelection');
  }

  // -------------------------------------------------------------------------
  // Event Bindings & Keyboard Shortcuts
  // -------------------------------------------------------------------------
  el.btnNewTab.addEventListener('click', () => createTab());
  el.btnNewPrivate.addEventListener('click', () => createTab({ isPrivate: true }));
  el.btnReopenTab.addEventListener('click', () => {
    const last = appState.recentlyClosed.shift();
    if (appState.recentlyClosed.length === 0) el.btnReopenTab.classList.add('hidden');
    if (last) createTab({ initialUrl: last.url });
  });

  el.btnBack.addEventListener('click', () => {
    const tab = getActiveTab();
    if (!tab) return;
    if (tab.canGoBack) tab.webview.goBack();
    else if (!tab.isHome) goHome(tab);
  });
  el.btnForward.addEventListener('click', () => {
    const tab = getActiveTab();
    if (tab && tab.canGoForward) tab.webview.goForward();
  });
  el.btnReload.addEventListener('click', () => {
    const tab = getActiveTab();
    if (!tab || tab.isHome) return;
    if (tab.loading) tab.webview.stop();
    else tab.webview.reload();
  });
  el.btnHome.addEventListener('click', () => goHome(getActiveTab()));

  el.omniboxForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const tab = getActiveTab() || createTab();
    navigateTab(tab, el.omniboxInput.value);
    el.omniboxInput.blur();
  });

  el.homeSearchForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const tab = getActiveTab() || createTab();
    navigateTab(tab, el.homeSearchInput.value);
    el.homeSearchInput.value = '';
  });

  el.btnBookmark.addEventListener('click', async () => {
    const tab = getActiveTab();
    if (!tab || tab.isHome) return;
    const res = await window.oxide.toggleBookmark({ title: tab.title, url: tab.url });
    appState.bookmarks = res.bookmarks;
    updateToolbar();
    renderHomeScreen();
    showToast(res.saved ? 'Bookmark saved' : 'Bookmark removed');
  });

  el.btnShield.addEventListener('click', () =>
    appState.drawerMode === 'shield' ? closeDrawer() : openDrawer('shield')
  );
  el.btnTranslate.addEventListener('click', openTranslateModal);
  el.btnBannerLang.addEventListener('click', openTranslateModal);
  el.btnBannerOriginal.addEventListener('click', async () => {
    const tab = getActiveTab();
    if (!tab || tab.isHome) return;
    const { originalUrl } = await window.oxide.restoreOriginalUrl(tab.url);
    navigateTab(tab, originalUrl);
    showToast('Showing original page');
  });
  el.btnReadAloud.addEventListener('click', startReadAloudFromPage);
  el.btnReader.addEventListener('click', openReaderModeModal);
  el.btnDownloads.addEventListener('click', () =>
    appState.drawerMode === 'downloads' ? closeDrawer() : openDrawer('downloads')
  );
  el.btnMenu.addEventListener('click', () =>
    appState.drawerMode === 'menu' ? closeDrawer() : openDrawer('menu')
  );
  el.btnCloseDrawer.addEventListener('click', closeDrawer);
  el.btnCloseModal.addEventListener('click', closeModal);
  el.modalBackdrop.addEventListener('click', (e) => {
    if (e.target === el.modalBackdrop) closeModal();
  });
  el.btnAddShortcut.addEventListener('click', openAddShortcutModal);
  el.btnOpenAllBookmarks.addEventListener('click', () => openDrawer('bookmarks'));
  el.statDownloadsCard.addEventListener('click', () => openDrawer('downloads'));
  el.statTurboCard.addEventListener('click', () =>
    updateSettingsPatch({ turboLite: !appState.settings.turboLite })
  );
  el.btnExitFullscreen.addEventListener('click', () => window.oxide.setFullscreen(false));

  // Find bar events
  el.findInput.addEventListener('input', () => {
    const tab = getActiveTab();
    if (!tab || tab.isHome) return;
    const q = el.findInput.value;
    if (!q) {
      tab.webview.stopFindInPage('clearSelection');
      el.findMatches.textContent = '0/0';
    } else {
      tab.webview.findInPage(q);
    }
  });
  el.btnFindNext.addEventListener('click', () => {
    const tab = getActiveTab();
    if (tab && !tab.isHome && el.findInput.value) {
      tab.webview.findInPage(el.findInput.value, { findNext: true, forward: true });
    }
  });
  el.btnFindPrev.addEventListener('click', () => {
    const tab = getActiveTab();
    if (tab && !tab.isHome && el.findInput.value) {
      tab.webview.findInPage(el.findInput.value, { findNext: true, forward: false });
    }
  });
  el.btnFindClose.addEventListener('click', closeFindBar);

  // Read Aloud events
  el.btnRaPlay.addEventListener('click', () => {
    if (!appState.readAloud.active) return;
    if (appState.readAloud.playing) {
      window.speechSynthesis.cancel();
      appState.readAloud.playing = false;
      updateReadAloudUi();
    } else {
      speakCurrentChunk();
    }
  });
  el.btnRaPrev.addEventListener('click', () => {
    appState.readAloud.index = Math.max(0, appState.readAloud.index - 1);
    speakCurrentChunk();
  });
  el.btnRaNext.addEventListener('click', () => {
    appState.readAloud.index = Math.min(appState.readAloud.chunks.length - 1, appState.readAloud.index + 1);
    speakCurrentChunk();
  });
  el.btnRaSpeed.addEventListener('click', () => {
    const idx = SPEED_STEPS.indexOf(appState.readAloud.speed);
    appState.readAloud.speed = SPEED_STEPS[(idx + 1) % SPEED_STEPS.length];
    if (appState.readAloud.playing) speakCurrentChunk();
    else updateReadAloudUi();
  });
  el.btnRaPitch.addEventListener('click', () => {
    const idx = PITCH_STEPS.indexOf(appState.readAloud.pitch);
    appState.readAloud.pitch = PITCH_STEPS[(idx + 1) % PITCH_STEPS.length];
    if (appState.readAloud.playing) speakCurrentChunk();
    else updateReadAloudUi();
  });
  el.btnRaExpand.addEventListener('click', () => {
    appState.readAloud.expanded = !appState.readAloud.expanded;
    updateReadAloudUi();
  });
  el.raSeek.addEventListener('input', () => {
    appState.readAloud.index = Number(el.raSeek.value);
    speakCurrentChunk();
  });
  el.raVoiceSelect.addEventListener('change', () => {
    appState.readAloud.voiceUri = el.raVoiceSelect.value;
    if (appState.readAloud.playing) speakCurrentChunk();
  });
  el.btnRaClose.addEventListener('click', stopReadAloud);

  // Desktop keyboard shortcuts
  window.addEventListener('keydown', (e) => {
    if (e.key === 'F11') {
      e.preventDefault();
      window.oxide.toggleFullscreen();
      return;
    }
    if (e.key === 'Escape') {
      if (!el.modalBackdrop.classList.contains('hidden')) closeModal();
      else if (!el.findBar.classList.contains('hidden')) closeFindBar();
      else if (appState.drawerMode) closeDrawer();
      return;
    }
    if (e.ctrlKey && !e.shiftKey && e.key.toLowerCase() === 't') {
      e.preventDefault();
      createTab();
    } else if (e.ctrlKey && e.shiftKey && e.key.toLowerCase() === 'n') {
      e.preventDefault();
      createTab({ isPrivate: true });
    } else if (e.ctrlKey && e.shiftKey && e.key.toLowerCase() === 't') {
      e.preventDefault();
      el.btnReopenTab.click();
    } else if (e.ctrlKey && e.key.toLowerCase() === 'w') {
      e.preventDefault();
      if (appState.activeTabId) closeTab(appState.activeTabId);
    } else if (e.ctrlKey && e.key.toLowerCase() === 'l') {
      e.preventDefault();
      el.omniboxInput.focus();
      el.omniboxInput.select();
    } else if (e.ctrlKey && e.key.toLowerCase() === 'r') {
      e.preventDefault();
      el.btnReload.click();
    } else if (e.ctrlKey && e.key.toLowerCase() === 'f') {
      e.preventDefault();
      openFindBar();
    } else if (e.ctrlKey && e.key.toLowerCase() === 'd') {
      e.preventDefault();
      el.btnBookmark.click();
    } else if (e.ctrlKey && e.key.toLowerCase() === 'h') {
      e.preventDefault();
      openDrawer('history');
    } else if (e.ctrlKey && e.key.toLowerCase() === 'j') {
      e.preventDefault();
      openDrawer('downloads');
    } else if (e.ctrlKey && e.key.toLowerCase() === 'u') {
      e.preventDefault();
      openPageSourceModal();
    } else if (e.altKey && e.key === 'ArrowLeft') {
      e.preventDefault();
      el.btnBack.click();
    } else if (e.altKey && e.key === 'ArrowRight') {
      e.preventDefault();
      el.btnForward.click();
    }
  });

  // Live IPC listeners from Electron Main
  window.oxide.onBlockedCount(({ total }) => {
    appState.settings.totalBlockedRequests = total;
    el.shieldCount.textContent = String(total);
    el.statBlocked.textContent = String(total);
  });

  window.oxide.onDownloadUpdated((item) => {
    const idx = appState.downloads.findIndex((d) => d.id === item.id);
    if (idx >= 0) appState.downloads[idx] = item;
    else appState.downloads.unshift(item);
    applyTheme();
    if (appState.drawerMode === 'downloads') renderDrawer();
    if (item.state === 'completed') showToast(`Downloaded ${item.fileName}`);
  });

  window.oxide.onTlsBlocked(({ url, error, issuer }) => {
    showSecurityWarning({
      title: 'Connection Blocked — Untrusted TLS Certificate',
      url,
      host: '',
      reasons: [
        `TLS error: ${error}`,
        `Certificate issuer: ${issuer}`,
        'Oxide enforces fail-closed TLS verification and blocked this connection.',
      ],
      allowProceed: false,
      tabId: appState.activeTabId,
    });
  });

  window.oxide.onFullscreenChanged((isFs) => {
    appState.isFullscreen = isFs;
    el.tabStrip.classList.toggle('hidden', isFs);
    el.navBar.classList.toggle('hidden', isFs);
    el.btnExitFullscreen.classList.toggle('hidden', !isFs);
  });

  window.oxide.onOpenExternalUrl((url) => {
    createTab({ initialUrl: url });
  });

  // Boot UI
  applyTheme();
  createTab();
})();
