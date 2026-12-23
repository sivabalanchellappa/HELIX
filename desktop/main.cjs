const { app, BrowserWindow, shell, ipcMain, dialog } = require('electron');
const path = require('node:path');
const native = process.platform === 'win32'\n  ? require('./native-control.cjs')\n  : require('./native-control-portable.cjs');
const freefall = require('./freefall-mcp.cjs');

const DEFAULT_APP_URL = 'https://hitler-ai.vercel.app';
let mainWindow;
let trustedOrigin;

function assertTrusted(event) {
  const frameUrl = event.senderFrame?.url || '';
  let origin;
  try { origin = new URL(frameUrl).origin; } catch { throw new Error('Untrusted renderer.'); }
  if (!trustedOrigin || origin !== trustedOrigin) throw new Error('Control request rejected: untrusted page.');
  if (!['win32', 'darwin', 'linux'].includes(process.platform)) throw new Error('Native Skydive control is not supported on this operating system.');
}

function registerControl(channel, handler, windowsOnly = false) {
  ipcMain.handle(channel, async (event, args = {}) => {
    assertTrusted(event, windowsOnly);
    return handler(args);
  });
}

function registerNativeControls() {
  registerControl('skydive:move', ({ x, y }) => native.move(x, y));
  registerControl('skydive:click', ({ button, count }) => native.click(button, count), true);
  registerControl('skydive:mouse-down', () => native.mouse(true), true);
  registerControl('skydive:mouse-up', () => native.mouse(false), true);
  registerControl('skydive:scroll', ({ delta }) => native.scroll(delta), true);
  registerControl('skydive:key', ({ key }) => native.key(key), true);
  registerControl('skydive:screen', () => native.screen(), true);
  registerControl('skydive:close-window', async () => {
    const targetWindow = await native.foregroundWindow();
    const choice = await dialog.showMessageBox(mainWindow, {
      type: 'warning',
      buttons: ['Cancel', 'Close active window'],
      defaultId: 0,
      cancelId: 0,
      title: 'Confirm window close',
      message: `Allow HITLER AI to close the currently focused ${process.platform === 'darwin' ? 'macOS application' : process.platform === 'linux' ? 'Linux window' : 'Windows application'}?`,
      detail: 'This sends a normal close request. Unsaved work may be lost.'
    });
    if (choice.response !== 1) return { ok: false, cancelled: true };
    return native.closeWindow(targetWindow);
  }, true);
}

function registerFreefallControls() {
  registerControl('freefall:status', () => freefall.status());
  registerControl('freefall:observe', () => freefall.observe());
  registerControl('freefall:task', ({ text }) => freefall.runTask(text));
  registerControl('freefall:stop', () => freefall.stop());
}

function createWindow() {
  const target = process.env.HITLER_AI_CLOUD_URL || DEFAULT_APP_URL;
  trustedOrigin = new URL(target).origin;
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 920,
    minWidth: 900,
    minHeight: 640,
    backgroundColor: '#08090f',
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
  registerFreefallControls();
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
