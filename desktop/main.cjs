const { app, BrowserWindow, shell, ipcMain, dialog } = require('electron');
const path = require('node:path');
const native = require('./native-control.cjs');
const freefall = require('./freefall-mcp.cjs');
const { createMobiusEngine } = require('./mobius-engine.cjs');
const { createNocaBridge } = require('./noca-bridge.cjs');

const DEFAULT_APP_URL = 'https://helix-ai.vercel.app';
let mainWindow;
let trustedOrigin;
let mobiusEngine;
let nocaBridge;

function assertTrusted(event, windowsOnly = false) {
  const frameUrl = event.senderFrame?.url || '';
  let origin;
  try { origin = new URL(frameUrl).origin; } catch { throw new Error('Untrusted renderer.'); }
  if (!trustedOrigin || origin !== trustedOrigin) throw new Error('Control request rejected: untrusted page.');
  if (windowsOnly && process.platform !== 'win32') throw new Error('Native Mobius pointer control is currently supported on Windows.');
}

function registerControl(channel, handler, windowsOnly = false) {
  ipcMain.handle(channel, async (event, args = {}) => {
    assertTrusted(event, windowsOnly);
    return handler(args);
  });
}

function registerNativeControls() {
  registerControl('mobius:move', ({ x, y }) => native.move(x, y));
  registerControl('mobius:click', ({ button, count }) => native.click(button, count));
  registerControl('mobius:mouse-down', () => native.mouse(true));
  registerControl('mobius:mouse-up', () => native.mouse(false));
  registerControl('mobius:scroll', ({ delta }) => native.scroll(delta));
  registerControl('mobius:key', ({ key }) => native.key(key));
  registerControl('mobius:screen', () => native.screen());
  registerControl('mobius:close-window', async () => {
    const choice = await dialog.showMessageBox(mainWindow, {
      type: 'warning',
      buttons: ['Cancel', 'Close active window'],
      defaultId: 0,
      cancelId: 0,
      title: 'Confirm window close',
      message: 'Allow Mobius to close the currently focused application?',
      detail: 'This sends a normal close request. Unsaved work may be lost.'
    });
    if (choice.response !== 1) return { ok: false, cancelled: true };
    return native.closeWindow();
  }, true);
}

function registerMobiusEngine() {
  mobiusEngine = createMobiusEngine({ dialog, shell, getParentWindow: () => mainWindow });
  registerControl('mobius:engine:status', () => mobiusEngine.status());
  registerControl('mobius:workspace:select', () => mobiusEngine.selectWorkspace());
  registerControl('mobius:files:list', ({ path: relativePath = '.' }) => mobiusEngine.listFiles(relativePath));
  registerControl('mobius:files:read', ({ path: relativePath }) => mobiusEngine.readFile(relativePath));
  registerControl('mobius:files:mkdir', ({ path: relativePath }) => mobiusEngine.createDirectory(relativePath));
  registerControl('mobius:files:write', ({ path: relativePath, content }) => mobiusEngine.writeFile(relativePath, content));
  registerControl('mobius:files:delete', ({ path: relativePath }) => mobiusEngine.deleteFile(relativePath));
  registerControl('mobius:terminal:run', ({ executable, args = [] }) => mobiusEngine.runCommand(executable, args));
  registerControl('mobius:application:launch', ({ name }) => mobiusEngine.launchApplication(name));
  registerControl('mobius:path:open', ({ path: relativePath }) => mobiusEngine.openPath(relativePath));
  registerControl('mobius:url:open', ({ url }) => mobiusEngine.openUrl(url));
}

function registerNocaControls() {
  nocaBridge = createNocaBridge({ dialog, getParentWindow: () => mainWindow });
  registerControl('noca:status', () => nocaBridge.status());
  registerControl('noca:task:start', ({ target, query }) => nocaBridge.startTask({ target, query }));
  registerControl('noca:task:status', ({ target, taskId }) => nocaBridge.taskStatus({ target, taskId }));
  registerControl('noca:task:events', ({ target, taskId, after, limit }) => nocaBridge.taskEvents({ target, taskId, after, limit }));
  registerControl('noca:task:stop', ({ target, taskId }) => nocaBridge.stopTask({ target, taskId }));
}

function registerFreefallControls() {
  registerControl('freefall:status', () => freefall.status());
  registerControl('freefall:observe', () => freefall.observe());
  registerControl('freefall:task', ({ text }) => freefall.runTask(text));
  registerControl('freefall:stop', () => freefall.stop());
}

function createWindow() {
  const target = process.env.HELIX_CLOUD_URL || process.env.HITLER_AI_CLOUD_URL || DEFAULT_APP_URL;
  trustedOrigin = new URL(target).origin;
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 900,
    minHeight: 640,
    backgroundColor: '#08090f',
    icon: path.join(__dirname, process.platform === 'win32' ? '../assets/helix.ico' : '../assets/helix.png'),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      webSecurity: true
    }
  });
  mainWindow.webContents.on('will-navigate', (event, url) => {
    try { if (new URL(url).origin !== trustedOrigin) event.preventDefault(); }
    catch { event.preventDefault(); }
  });
  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    try {
      const parsed = new URL(url);
      if (parsed.protocol === 'https:' || parsed.protocol === 'mailto:') shell.openExternal(url);
    } catch {}
    return { action: 'deny' };
  });
  mainWindow.loadURL(target);
  mainWindow.on('closed', () => { mainWindow = null; });
}

app.whenReady().then(() => {
  registerNativeControls();
  registerMobiusEngine();
  registerFreefallControls();
  registerNocaControls();
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
