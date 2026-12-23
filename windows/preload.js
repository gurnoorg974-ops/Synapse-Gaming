const { contextBridge, ipcRenderer } = require('electron');

const call = (channel) => (arg) => ipcRenderer.invoke(channel, arg);

contextBridge.exposeInMainWorld('api', {
  getSettings: call('settings:get'),
  setSettings: call('settings:set'),
  pickFolder: call('dialog:folder'),
  pickFiles: call('dialog:files'),
  pickExe: call('dialog:exe'),
  ensureFolders: call('lib:ensure'),
  scan: call('lib:scan'),
  importFiles: call('lib:import'),
  launch: call('game:launch'),
  openApp: call('app:open'),
  steamGames: call('steam:games'),
  steamLaunch: call('steam:launch'),
  steamOpen: call('steam:open'),
  detectEmulators: call('emu:detect'),
  installEmulator: call('emu:install'),
  gpuInfo: call('gpu:info'),
  xeniaGet: call('xenia:get'),
  xeniaSet: call('xenia:set'),
  xeniaOptimize: call('xenia:optimize'),
  updateCheck: call('update:check'),
  updateDownload: call('update:download'),
  updateApply: call('update:apply'),
  onUpdateProgress: (cb) => ipcRenderer.on('update:progress', (_e, p) => cb(p)),
  onInstallProgress: (cb) => ipcRenderer.on('install:progress', (_e, p) => cb(p)),
  cover: call('cover:get'),
  openExternal: call('web:external'),
  openCloud: call('web:cloud'),
  openPath: call('shell:path'),
  onImportProgress: (cb) => ipcRenderer.on('import:progress', (_e, p) => cb(p))
});
