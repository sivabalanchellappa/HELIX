const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('hitlerDesktop', Object.freeze({
  available: true,
  movePointer: (x, y) => ipcRenderer.invoke('skydive:move', { x, y }),
  click: (button = 'left', count = 1) => ipcRenderer.invoke('skydive:click', { button, count }),
  mouseDown: () => ipcRenderer.invoke('skydive:mouse-down'),
  mouseUp: () => ipcRenderer.invoke('skydive:mouse-up'),
  scroll: (delta) => ipcRenderer.invoke('skydive:scroll', { delta }),
  pressKey: (key) => ipcRenderer.invoke('skydive:key', { key }),
  closeActiveWindow: () => ipcRenderer.invoke('skydive:close-window'),
  getScreen: () => ipcRenderer.invoke('skydive:screen'),
  freefallAvailable: true,
  freefallStatus: () => ipcRenderer.invoke('freefall:status'),
  freefallObserve: () => ipcRenderer.invoke('freefall:observe'),
  freefallRunTask: (text) => ipcRenderer.invoke('freefall:task', { text }),
  freefallStop: () => ipcRenderer.invoke('freefall:stop')
}));
