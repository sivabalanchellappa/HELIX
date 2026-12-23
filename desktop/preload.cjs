const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('hitlerDesktop', Object.freeze({
  available: true,
  movePointer: (x, y) => ipcRenderer.invoke('mobius:move', { x, y }),
  click: (button = 'left', count = 1) => ipcRenderer.invoke('mobius:click', { button, count }),
  mouseDown: () => ipcRenderer.invoke('mobius:mouse-down'),
  mouseUp: () => ipcRenderer.invoke('mobius:mouse-up'),
  scroll: (delta) => ipcRenderer.invoke('mobius:scroll', { delta }),
  pressKey: (key) => ipcRenderer.invoke('mobius:key', { key }),
  closeActiveWindow: () => ipcRenderer.invoke('mobius:close-window'),
  getScreen: () => ipcRenderer.invoke('mobius:screen'),
  freefallAvailable: true,
  freefallStatus: () => ipcRenderer.invoke('freefall:status'),
  freefallObserve: () => ipcRenderer.invoke('freefall:observe'),
  freefallRunTask: (text) => ipcRenderer.invoke('freefall:task', { text }),
  freefallStop: () => ipcRenderer.invoke('freefall:stop')
}));
