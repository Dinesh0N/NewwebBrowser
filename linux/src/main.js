'use strict';

const fs = require('node:fs');
const path = require('node:path');
const {
  app,
  BrowserWindow,
  ipcMain,
  session,
  shell,
  dialog,
  webContents,
} = require('electron');

const engines = require('./core/engines');

// Enable GPU acceleration & Wayland/X11 Ozone auto-detection on Linux
app.commandLine.appendSwitch('enable-features', 'UseOzonePlatform,VaapiVideoDecoder');
app.commandLine.appendSwitch('ozone-platform-hint', 'auto');

const DEFAULT_SETTINGS = {
  searchEngine: 'google',
  themeMode: 'dark', // 'dark' | 'light'
  accentColor: '#E06C3A',
  shieldEnabled: true,
  httpsOnly: true,
  antiPhishing: true,
  turboLite: false,
  strictCsp: false,
  blockThirdPartyCookies: true,
  forceDarkWeb: false,
  webDarknessLevel: 92,
  preferredTranslateLang: 'en',
  totalBlockedRequests: 0,
};

const DEFAULT_SHORTCUTS = [
  { title: 'Wikipedia', url: 'https://www.wikipedia.org', monogram: 'W' },
  { title: 'GitHub', url: 'https://github.com', monogram: 'GH' },
  { title: 'DuckDuckGo', url: 'https://duckduckgo.com', monogram: 'DD' },
  { title: 'Rust Lang', url: 'https://www.rust-lang.org', monogram: 'RS' },
  { title: 'Hacker News', url: 'https://news.ycombinator.com', monogram: 'HN' },
  { title: 'MDN Docs', url: 'https://developer.mozilla.org', monogram: 'M' },
  { title: 'Arch Wiki', url: 'https://wiki.archlinux.org', monogram: 'AW' },
  { title: 'YouTube', url: 'https://www.youtube.com', monogram: 'YT' },
];

let mainWindow = null;
let storePath = '';
let state = {
  settings: { ...DEFAULT_SETTINGS },
  bookmarks: [],
  history: [],
  downloads: [],
  shortcuts: [...DEFAULT_SHORTCUTS],
};
const configuredSessions = new WeakSet();

function loadStore() {
  storePath = path.join(app.getPath('userData'), 'oxide-state.json');
  try {
    if (fs.existsSync(storePath)) {
      const raw = JSON.parse(fs.readFileSync(storePath, 'utf8'));
      state = {
        settings: { ...DEFAULT_SETTINGS, ...(raw.settings || {}) },
        bookmarks: Array.isArray(raw.bookmarks) ? raw.bookmarks : [],
        history: Array.isArray(raw.history) ? raw.history : [],
        downloads: Array.isArray(raw.downloads) ? raw.downloads : [],
        shortcuts: Array.isArray(raw.shortcuts) && raw.shortcuts.length > 0
          ? raw.shortcuts
          : [...DEFAULT_SHORTCUTS],
      };
    }
  } catch {
    state.settings = { ...DEFAULT_SETTINGS };
  }
}

function persistStore() {
  if (!storePath) return;
  try {
    fs.writeFileSync(storePath, JSON.stringify(state, null, 2), 'utf8');
  } catch {
    // Ignore transient disk write failures
  }
}

function hardenSession(ses) {
  if (!ses || configuredSessions.has(ses)) return;
  configuredSessions.add(ses);

  // Oxide Shield ad/tracker blocker + Turbo Lite + HTTPS-Only enforcement
  ses.webRequest.onBeforeRequest((details, callback) => {
    const url = details.url || '';
    if (url.startsWith('file://') || url.startsWith('devtools://') || url.startsWith('chrome-extension://')) {
      return callback({});
    }

    if (state.settings.shieldEnabled && details.resourceType !== 'mainFrame') {
      if (engines.shouldBlockRequest(url)) {
        state.settings.totalBlockedRequests += 1;
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('oxide:blocked-count', {
            total: state.settings.totalBlockedRequests,
          });
        }
        return callback({ cancel: true });
      }
    }

    if (state.settings.turboLite && details.resourceType === 'image') {
      return callback({ cancel: true });
    }

    if (state.settings.httpsOnly && url.startsWith('http://')) {
      const upgraded = engines.enforceHttps(url, true);
      if (upgraded.wasUpgraded) {
        return callback({ redirectURL: upgraded.targetUrl });
      }
    }

    return callback({});
  });

  // Strict CSP & privacy response headers
  ses.webRequest.onHeadersReceived((details, callback) => {
    const headers = { ...(details.responseHeaders || {}) };
    if (state.settings.strictCsp && details.resourceType === 'mainFrame') {
      headers['Content-Security-Policy'] = [
        "upgrade-insecure-requests; block-all-mixed-content; object-src 'none';",
      ];
    }
    callback({ responseHeaders: headers });
  });

  // Least-privilege permission handler (deny unsolicited camera/mic/geo/notifications)
  ses.setPermissionRequestHandler((_wc, permission, callback) => {
    const safeAutoAllow = new Set(['fullscreen', 'clipboard-sanitized-write']);
    callback(safeAutoAllow.has(permission));
  });

  // Native Download Manager tracking
  ses.on('will-download', (_event, item) => {
    const downloadId = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    const saveDir = app.getPath('downloads');
    const safeName = item.getFilename().replace(/[\\/:*?"<>|]/g, '_') || `oxide-${downloadId}`;
    const savePath = path.join(saveDir, safeName);
    item.setSavePath(savePath);

    const record = {
      id: downloadId,
      fileName: safeName,
      url: item.getURL(),
      savePath,
      mimeType: item.getMimeType() || 'application/octet-stream',
      receivedBytes: 0,
      totalBytes: item.getTotalBytes(),
      state: 'progressing',
      startedAt: Date.now(),
    };

    state.downloads = [record, ...state.downloads].slice(0, 100);
    const broadcast = () => {
      if (mainWindow && !mainWindow.isDestroyed()) {
        mainWindow.webContents.send('oxide:download-updated', { ...record });
      }
    };
    broadcast();

    item.on('updated', (_e, downloadState) => {
      record.receivedBytes = item.getReceivedBytes();
      record.totalBytes = item.getTotalBytes();
      record.state = downloadState;
      broadcast();
    });

    item.once('done', (_e, downloadState) => {
      record.receivedBytes = item.getReceivedBytes();
      record.totalBytes = item.getTotalBytes();
      record.state = downloadState;
      persistStore();
      broadcast();
    });
  });
}

function createWindow() {
  const iconPath = path.join(__dirname, '..', 'build', 'icons', '512x512.png');
  mainWindow = new BrowserWindow({
    width: 1360,
    height: 880,
    minWidth: 820,
    minHeight: 560,
    title: 'Oxide Browser v2.0',
    backgroundColor: '#121316',
    icon: fs.existsSync(iconPath) ? iconPath : undefined,
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webviewTag: true,
      spellcheck: true,
    },
  });

  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));

  mainWindow.on('enter-full-screen', () => {
    mainWindow?.webContents.send('oxide:fullscreen-changed', true);
  });
  mainWindow.on('leave-full-screen', () => {
    mainWindow?.webContents.send('oxide:fullscreen-changed', false);
  });
  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

// Fail-closed TLS certificate verification across all tabs
app.on('certificate-error', (event, _wc, url, error, cert, callback) => {
  event.preventDefault();
  callback(false);
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send('oxide:tls-blocked', {
      url,
      error,
      issuer: cert?.issuerName || 'Unknown CA',
    });
  }
});

// Harden every guest <webview> session (including ephemeral Private partitions)
app.on('web-contents-created', (_event, contents) => {
  if (contents.getType() === 'webview') {
    hardenSession(contents.session);
    contents.setWindowOpenHandler(({ url }) => {
      if (mainWindow && !mainWindow.isDestroyed() && /^https?:\/\//i.test(url)) {
        mainWindow.webContents.send('oxide:open-url', url);
      }
      return { action: 'deny' };
    });
  }
});

function registerIpcHandlers() {
  ipcMain.handle('oxide:bootstrap', () => ({
    version: app.getVersion(),
    chromiumVersion: process.versions.chrome,
    electronVersion: process.versions.electron,
    platform: process.platform,
    arch: process.arch,
    settings: state.settings,
    bookmarks: state.bookmarks,
    history: state.history,
    downloads: state.downloads,
    shortcuts: state.shortcuts,
    searchEngines: Object.values(engines.SEARCH_ENGINES),
    languages: engines.SUPPORTED_LANGUAGES,
  }));

  ipcMain.handle('oxide:save-settings', (_e, patch) => {
    state.settings = { ...state.settings, ...(patch || {}) };
    persistStore();
    return state.settings;
  });

  ipcMain.handle('oxide:resolve-url', (_e, rawInput) => {
    const resolved = engines.resolveInputToUrl(rawInput, state.settings.searchEngine);
    const httpsResult = engines.enforceHttps(resolved, state.settings.httpsOnly);
    return {
      url: httpsResult.targetUrl,
      wasUpgraded: httpsResult.wasUpgraded,
    };
  });

  ipcMain.handle('oxide:check-phishing', (_e, url) => {
    if (!state.settings.antiPhishing) {
      return { url, host: '', riskLevel: 'LOW', shouldWarn: false, reasons: [] };
    }
    return engines.analyzePhishing(url);
  });

  ipcMain.handle('oxide:translate-url', (_e, { url, langCode }) => {
    const target = langCode || state.settings.preferredTranslateLang;
    state.settings.preferredTranslateLang = target;
    persistStore();
    return {
      translatedUrl: engines.buildTranslateUrl(url, target),
      language: engines.findLanguage(target),
    };
  });

  ipcMain.handle('oxide:restore-original-url', (_e, url) => ({
    originalUrl: engines.restoreOriginalUrl(url),
  }));

  ipcMain.handle('oxide:translate-state', (_e, url) => {
    const isTranslated = engines.isTranslatedUrl(url);
    const code = engines.detectCurrentTargetLang(url);
    return {
      isTranslated,
      language: code ? engines.findLanguage(code) : null,
    };
  });

  ipcMain.handle('oxide:web-tone-css', (_e, { enabled, level }) => ({
    css: engines.buildWebToneCss(enabled, level),
    palette: engines.computeWebTonePalette(level),
  }));

  ipcMain.handle('oxide:toggle-bookmark', (_e, item) => {
    if (!item?.url) return { saved: false, bookmarks: state.bookmarks };
    const exists = state.bookmarks.some((b) => b.url === item.url);
    if (exists) {
      state.bookmarks = state.bookmarks.filter((b) => b.url !== item.url);
    } else {
      state.bookmarks = [
        { title: item.title || item.url, url: item.url, createdAt: Date.now() },
        ...state.bookmarks,
      ].slice(0, 500);
    }
    persistStore();
    return { saved: !exists, bookmarks: state.bookmarks };
  });

  ipcMain.handle('oxide:delete-bookmark', (_e, url) => {
    state.bookmarks = state.bookmarks.filter((b) => b.url !== url);
    persistStore();
    return state.bookmarks;
  });

  ipcMain.handle('oxide:export-bookmarks', async () => {
    const markdown = engines.exportBookmarksMarkdown(state.bookmarks);
    const result = await dialog.showSaveDialog(mainWindow, {
      title: 'Export Oxide Bookmarks',
      defaultPath: path.join(app.getPath('documents'), 'oxide-bookmarks.md'),
      filters: [{ name: 'Markdown', extensions: ['md'] }],
    });
    if (result.canceled || !result.filePath) return { saved: false };
    fs.writeFileSync(result.filePath, markdown, 'utf8');
    return { saved: true, filePath: result.filePath };
  });

  ipcMain.handle('oxide:record-history', (_e, item) => {
    if (!item?.url || item.isPrivate) return state.history;
    state.history = [
      { title: item.title || item.url, url: item.url, visitedAt: Date.now() },
      ...state.history.filter((h) => h.url !== item.url),
    ].slice(0, 500);
    persistStore();
    return state.history;
  });

  ipcMain.handle('oxide:clear-history', () => {
    state.history = [];
    persistStore();
    return state.history;
  });

  ipcMain.handle('oxide:add-shortcut', (_e, item) => {
    const resolved = engines.resolveInputToUrl(item?.url || '', state.settings.searchEngine);
    if (!resolved) return state.shortcuts;
    const title = (item?.title || resolved).trim().slice(0, 24);
    const monogram = title.replace(/[^a-zA-Z0-9]/g, '').slice(0, 2).toUpperCase() || 'OX';
    state.shortcuts = [
      ...state.shortcuts.filter((s) => s.url !== resolved),
      { title, url: resolved, monogram },
    ].slice(0, 16);
    persistStore();
    return state.shortcuts;
  });

  ipcMain.handle('oxide:delete-shortcut', (_e, url) => {
    state.shortcuts = state.shortcuts.filter((s) => s.url !== url);
    persistStore();
    return state.shortcuts;
  });

  ipcMain.handle('oxide:get-downloads', () => state.downloads);
  ipcMain.handle('oxide:open-download', (_e, filePath) => shell.openPath(filePath));
  ipcMain.handle('oxide:show-download-folder', (_e, filePath) => shell.showItemInFolder(filePath));
  ipcMain.handle('oxide:clear-downloads', () => {
    state.downloads = [];
    persistStore();
    return state.downloads;
  });

  ipcMain.handle('oxide:clear-all-data', async () => {
    state.history = [];
    state.settings.totalBlockedRequests = 0;
    persistStore();
    await session.defaultSession.clearCache();
    await session.defaultSession.clearStorageData();
    return { ok: true };
  });

  ipcMain.handle('oxide:save-pdf', async (_e, { webContentsId, suggestedTitle }) => {
    const target = webContents.fromId(webContentsId);
    if (!target) return { saved: false };
    const safeName = `${(suggestedTitle || 'oxide-page').replace(/[\\/:*?"<>|]/g, '_')}.pdf`;
    const result = await dialog.showSaveDialog(mainWindow, {
      title: 'Save Webpage as PDF',
      defaultPath: path.join(app.getPath('downloads'), safeName),
      filters: [{ name: 'PDF Document', extensions: ['pdf'] }],
    });
    if (result.canceled || !result.filePath) return { saved: false };
    const pdfBuffer = await target.printToPDF({ printBackground: true });
    fs.writeFileSync(result.filePath, pdfBuffer);
    return { saved: true, filePath: result.filePath };
  });

  ipcMain.handle('oxide:save-mhtml', async (_e, { webContentsId, suggestedTitle }) => {
    const target = webContents.fromId(webContentsId);
    if (!target) return { saved: false };
    const safeName = `${(suggestedTitle || 'oxide-page').replace(/[\\/:*?"<>|]/g, '_')}.mhtml`;
    const result = await dialog.showSaveDialog(mainWindow, {
      title: 'Save Webpage for Offline Reading (MHTML)',
      defaultPath: path.join(app.getPath('downloads'), safeName),
      filters: [{ name: 'Web Archive (MHTML)', extensions: ['mhtml'] }],
    });
    if (result.canceled || !result.filePath) return { saved: false };
    await target.savePage(result.filePath, 'MHTML');
    return { saved: true, filePath: result.filePath };
  });

  ipcMain.handle('oxide:toggle-fullscreen', () => {
    if (!mainWindow) return false;
    const next = !mainWindow.isFullScreen();
    mainWindow.setFullScreen(next);
    return next;
  });

  ipcMain.handle('oxide:set-fullscreen', (_e, flag) => {
    if (!mainWindow) return false;
    mainWindow.setFullScreen(Boolean(flag));
    return mainWindow.isFullScreen();
  });
}

app.whenReady().then(() => {
  loadStore();
  hardenSession(session.defaultSession);
  registerIpcHandlers();
  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
