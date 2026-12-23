const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const os = require('node:os');
const run = promisify(execFile);
const platform = process.platform;
const allowedKeys = new Set(['ENTER','ESC','TAB','SPACE','BACKSPACE','UP','DOWN','LEFT','RIGHT','CTRL','ALT','SHIFT','CMD','META','DELETE','HOME','END','PAGEUP','PAGEDOWN']);
let cachedScreen;
let cachedAt = 0;

function number(value, min, max) {
  if (typeof value !== 'number' || !Number.isFinite(value)) throw new Error('Invalid numeric input');
  return Math.max(min, Math.min(max, value));
}
function keyName(value) {
  const key = String(value || '').toUpperCase();
  if (!allowedKeys.has(key) && !/^[A-Z0-9]$/.test(key)) throw new Error('Key is not on the allowed list');
  return key === 'ESC' ? 'Escape' : key === 'ENTER' ? 'Return' : key.toLowerCase();
}
async function command(bin, args, timeout = 5000) {
  try { return await run(bin, args, { timeout, windowsHide: true, maxBuffer: 1024 * 1024 }); }
  catch (error) {
    if (error.code === 'ENOENT') throw new Error(`Required helper "${bin}" is not installed.`);
    if (error.code === 'ETIMEDOUT') throw new Error(`Desktop command "${bin}" timed out.`);
    throw error;
  }
}
async function screen() {
  if (cachedScreen && Date.now() - cachedAt < 5000) return cachedScreen;
  let width, height;
  if (platform === 'darwin') {
    const { stdout } = await command('system_profiler', ['SPDisplaysDataType', '-json'], 15000);
    const data = JSON.parse(stdout);
    const displays = data.SPDisplaysDataType?.flatMap(x => x.spdisplays_ndrvs || []) || [];
    const match = displays.find(x => x.spdisplays_resolution);
    const dimensions = String(match?.spdisplays_resolution || '').match(/(\d+)\s*x\s*(\d+)/i);
    if (!dimensions) throw new Error('Unable to read macOS display dimensions.');
    width = Number(dimensions[1]); height = Number(dimensions[2]);
  } else {
    const { stdout } = await command('xrandr', ['--current']);
    const match = stdout.match(/current\s+(\d+)\s+x\s+(\d+)/);
    if (!match) throw new Error('Unable to read Linux display dimensions. X11/xrandr is required.');
    width = Number(match[1]); height = Number(match[2]);
  }
  cachedScreen = { width, height, platform, requiresPermission: platform === 'darwin' ? 'Accessibility and Screen Recording' : 'Desktop session access' };
  cachedAt = Date.now();
  return cachedScreen;
}
async function move(x, y) {
  const s = await screen();
  const px = Math.round(number(x, 0, 1) * (s.width - 1));
  const py = Math.round(number(y, 0, 1) * (s.height - 1));
  if (platform === 'darwin') await command('cliclick', [`m:${px},${py}`]);
  else await command('xdotool', ['mousemove', String(px), String(py)]);
  return { ok: true, x: px, y: py };
}
async function click(button = 'left', count = 1) {
  const n = Math.max(1, Math.min(2, Math.round(number(count, 1, 2))));
  if (!['left','right','middle'].includes(button)) throw new Error('Unsupported mouse button');
  if (platform === 'darwin') {
    if (button !== 'left') throw new Error('macOS helper currently supports left-click only.');
    for (let i = 0; i < n; i++) await command('cliclick', ['c:.']);
  } else {
    const buttonCode = { left:'1', middle:'2', right:'3' }[button];
    for (let i = 0; i < n; i++) await command('xdotool', ['click', '--clearmodifiers', buttonCode]);
  }
  return { ok: true };
}
async function mouse(down) {
  if (platform === 'darwin') await command('cliclick', [down ? 'dd:.' : 'du:.']);
  else await command('xdotool', [down ? 'mousedown' : 'mouseup', '1']);
  return { ok: true };
}
async function scroll(delta) {
  const amount = Math.round(number(delta, -1200, 1200));
  if (platform === 'darwin') throw new Error('macOS scrolling is not enabled in this adapter yet.');
  const button = amount < 0 ? '5' : '4';
  for (let i = 0; i < Math.max(1, Math.min(20, Math.ceil(Math.abs(amount) / 60))); i++) await command('xdotool', ['click', button]);
  return { ok: true };
}
async function key(key) {
  const name = keyName(key);
  if (platform === 'darwin') {
    const code = ({return:36,escape:53,tab:48,space:49,backspace:51,up:126,down:125,left:123,right:124,delete:117,home:115,end:119,pageup:116,pagedown:121})[name] ?? (name.length === 1 ? name.toUpperCase().charCodeAt(0) : -1);
    const script = `tell application "System Events" to key code ${code}`;
    if (script.endsWith('-1')) throw new Error('This macOS key is not supported by the current adapter.');
    await command('osascript', ['-e', script]);
  } else await command('xdotool', ['key', name]);
  return { ok: true };
}
async function foregroundWindow() {
  if (platform === 'darwin') {
    const { stdout } = await command('osascript', ['-e', 'tell application "System Events" to get name of first application process whose frontmost is true']);
    return stdout.trim();
  }
  const { stdout } = await command('xdotool', ['getwindowfocus']);
  return stdout.trim();
}
async function closeWindow(target) {
  if (platform === 'darwin') {
    const name = String(target || '');
    if (!/^[A-Za-z0-9 ._-]{1,100}$/.test(name)) throw new Error('Invalid foreground application name.');
    await command('osascript', ['-e', `tell application ${JSON.stringify(name)} to quit`]);
  } else {
    const id = String(target || '');
    if (!/^\d+$/.test(id)) throw new Error('Invalid foreground window id.');
    await command('wmctrl', ['-ic', id]);
  }
  return { ok: true };
}
module.exports = { screen, move, click, mouse, scroll, key, foregroundWindow, closeWindow };
