const { contextBridge, ipcRenderer } = require('electron');

const desktopBridge = Object.freeze({
  available: true,
  movePointer: (x, y) => ipcRenderer.invoke('mobius:move', { x, y }),
  click: (button = 'left', count = 1) => ipcRenderer.invoke('mobius:click', { button, count }),
  mouseDown: () => ipcRenderer.invoke('mobius:mouse-down'),
  mouseUp: () => ipcRenderer.invoke('mobius:mouse-up'),
  scroll: (delta) => ipcRenderer.invoke('mobius:scroll', { delta }),
  pressKey: (key) => ipcRenderer.invoke('mobius:key', { key }),
  closeActiveWindow: () => ipcRenderer.invoke('mobius:close-window'),
  getScreen: () => ipcRenderer.invoke('mobius:screen'),
  mobiusEngineStatus: () => ipcRenderer.invoke('mobius:engine:status'),
  selectWorkspace: () => ipcRenderer.invoke('mobius:workspace:select'),
  listWorkspaceFiles: (path = '.') => ipcRenderer.invoke('mobius:files:list', { path }),
  readWorkspaceFile: (path) => ipcRenderer.invoke('mobius:files:read', { path }),
  createWorkspaceDirectory: (path) => ipcRenderer.invoke('mobius:files:mkdir', { path }),
  writeWorkspaceFile: (path, content) => ipcRenderer.invoke('mobius:files:write', { path, content }),
  deleteWorkspaceFile: (path) => ipcRenderer.invoke('mobius:files:delete', { path }),
  runTerminalCommand: (executable, args = []) => ipcRenderer.invoke('mobius:terminal:run', { executable, args }),
  launchApplication: (name) => ipcRenderer.invoke('mobius:application:launch', { name }),
  openWorkspacePath: (path) => ipcRenderer.invoke('mobius:path:open', { path }),
  openUrl: (url) => ipcRenderer.invoke('mobius:url:open', { url }),
  mobiusLockerStatus: () => ipcRenderer.invoke('mobius:locker:status'),
  mobiusLockerRun: (command, args = [], writeAccess = false, timeoutMs = 120000) => ipcRenderer.invoke('mobius:locker:run', { command, args, writeAccess, timeoutMs }),
  freefallAvailable: true,
  freefallStatus: () => ipcRenderer.invoke('freefall:status'),
  freefallObserve: () => ipcRenderer.invoke('freefall:observe'),
  freefallRunTask: (text) => ipcRenderer.invoke('freefall:task', { text }),
  freefallStop: () => ipcRenderer.invoke('freefall:stop')
});
contextBridge.exposeInMainWorld('helixDesktop', desktopBridge);
contextBridge.exposeInMainWorld('hitlerDesktop', desktopBridge);
