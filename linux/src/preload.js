'use strict';

const { contextBridge, ipcRenderer } = require('electron');

/**
 * Hardened preload bridge between the Oxide Browser Linux UI shell and the
 * Electron main process (contextIsolation = true, nodeIntegration = false).
 */
contextBridge.exposeInMainWorld('oxide', {
  getBootstrap: () => ipcRenderer.invoke('oxide:bootstrap'),
  saveSettings: (patch) => ipcRenderer.invoke('oxide:save-settings', patch),
  resolveUrl: (input) => ipcRenderer.invoke('oxide:resolve-url', input),
  checkPhishing: (url) => ipcRenderer.invoke('oxide:check-phishing', url),
  buildTranslateUrl: (url, langCode) => ipcRenderer.invoke('oxide:translate-url', { url, langCode }),
  restoreOriginalUrl: (url) => ipcRenderer.invoke('oxide:restore-original-url', url),
  getTranslateState: (url) => ipcRenderer.invoke('oxide:translate-state', url),
  getWebToneCss: (enabled, level) => ipcRenderer.invoke('oxide:web-tone-css', { enabled, level }),

  // Bookmarks, History & Shortcuts
  toggleBookmark: (item) => ipcRenderer.invoke('oxide:toggle-bookmark', item),
  deleteBookmark: (url) => ipcRenderer.invoke('oxide:delete-bookmark', url),
  exportBookmarks: () => ipcRenderer.invoke('oxide:export-bookmarks'),
  recordHistory: (item) => ipcRenderer.invoke('oxide:record-history', item),
  clearHistory: () => ipcRenderer.invoke('oxide:clear-history'),
  addShortcut: (item) => ipcRenderer.invoke('oxide:add-shortcut', item),
  deleteShortcut: (url) => ipcRenderer.invoke('oxide:delete-shortcut', url),

  // Downloads & Page Export
  getDownloads: () => ipcRenderer.invoke('oxide:get-downloads'),
  openDownload: (filePath) => ipcRenderer.invoke('oxide:open-download', filePath),
  showDownloadInFolder: (filePath) => ipcRenderer.invoke('oxide:show-download-folder', filePath),
  clearDownloads: () => ipcRenderer.invoke('oxide:clear-downloads'),
  clearAllBrowsingData: () => ipcRenderer.invoke('oxide:clear-all-data'),
  savePageAsPdf: (webContentsId, suggestedTitle) =>
    ipcRenderer.invoke('oxide:save-pdf', { webContentsId, suggestedTitle }),
  savePageOffline: (webContentsId, suggestedTitle) =>
    ipcRenderer.invoke('oxide:save-mhtml', { webContentsId, suggestedTitle }),
  toggleFullscreen: () => ipcRenderer.invoke('oxide:toggle-fullscreen'),
  setFullscreen: (flag) => ipcRenderer.invoke('oxide:set-fullscreen', flag),

  // Live main -> renderer events
  onBlockedCount: (cb) => ipcRenderer.on('oxide:blocked-count', (_e, payload) => cb(payload)),
  onDownloadUpdated: (cb) => ipcRenderer.on('oxide:download-updated', (_e, payload) => cb(payload)),
  onTlsBlocked: (cb) => ipcRenderer.on('oxide:tls-blocked', (_e, payload) => cb(payload)),
  onFullscreenChanged: (cb) => ipcRenderer.on('oxide:fullscreen-changed', (_e, isFs) => cb(isFs)),
  onOpenExternalUrl: (cb) => ipcRenderer.on('oxide:open-url', (_e, url) => cb(url)),
});
