const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const run = promisify(execFile);

let screenCache = null;\nlet screenCacheAt = 0;\nconst KEY_CODES = Object.freeze({
  ENTER: 0x0D, ESC: 0x1B, TAB: 0x09, SPACE: 0x20, BACKSPACE: 0x08,
  UP: 0x26, DOWN: 0x28, LEFT: 0x25, RIGHT: 0x27,
  CTRL: 0x11, ALT: 0x12, SHIFT: 0x10, WIN: 0x5B,
  DELETE: 0x2E, HOME: 0x24, END: 0x23, PAGEUP: 0x21, PAGEDOWN: 0x22
});
const ps = String.raw`
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class SkydiveNative {
 [DllImport("user32.dll")] public static extern bool SetCursorPos(int X,int Y);
 [DllImport("user32.dll")] public static extern bool GetCursorPos(out POINT p);
 [DllImport("user32.dll")] public static extern int GetSystemMetrics(int n);
 [DllImport("user32.dll")] public static extern void mouse_event(uint f,uint dx,uint dy,int data,UIntPtr extra);
 [DllImport("user32.dll")] public static extern void keybd_event(byte key,byte scan,uint flags,UIntPtr extra);
 [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
 [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h,uint m,IntPtr w,IntPtr l);
 [StructLayout(LayoutKind.Sequential)] public struct POINT { public int X; public int Y; }
}
'@
`;
async function powershell(script) {
  return run('powershell.exe', ['-NoLogo','-NoProfile','-NonInteractive','-ExecutionPolicy','Bypass','-Command', ps + script], { windowsHide: true, timeout: 5000, maxBuffer: 1024 * 1024 });
}
function num(n,min,max){if(typeof n!=='number'||!Number.isFinite(n))throw new Error('Invalid numeric input');return Math.max(min,Math.min(max,n));}
async function screen(){if(screenCache&&Date.now()-screenCacheAt<5000)return screenCache;const {stdout}=await powershell('[pscustomobject]@{width=[SkydiveNative]::GetSystemMetrics(0);height=[SkydiveNative]::GetSystemMetrics(1)} | ConvertTo-Json -Compress');screenCache=JSON.parse(stdout.trim());screenCacheAt=Date.now();return screenCache;}
async function move(x,y){const s=await screen();const px=Math.round(num(x,0,1)*(s.width-1)),py=Math.round(num(y,0,1)*(s.height-1));await powershell(`[SkydiveNative]::SetCursorPos(${px},${py}) | Out-Null`);return {ok:true,x:px,y:py};}
async function click(button='left',count=1){const flags={left:[2,4],right:[8,16],middle:[32,64]};if(!flags[button])throw new Error('Unsupported mouse button');const n=Math.max(1,Math.min(2,Math.round(num(count,1,2))));for(let i=0;i<n;i++)await powershell(`[SkydiveNative]::mouse_event(${flags[button][0]},0,0,0,[UIntPtr]::Zero); Start-Sleep -Milliseconds 35; [SkydiveNative]::mouse_event(${flags[button][1]},0,0,0,[UIntPtr]::Zero)`);return {ok:true};}
async function mouse(down){await powershell(`[SkydiveNative]::mouse_event(${down?2:4},0,0,0,[UIntPtr]::Zero)`);return {ok:true};}
async function scroll(delta){const d=Math.round(num(delta,-1200,1200));await powershell(`[SkydiveNative]::mouse_event(2048,0,0,${d},[UIntPtr]::Zero)`);return {ok:true};}
async function key(key){const k=String(key||'').toUpperCase();const code=KEY_CODES[k]||(/^[A-Z0-9]$/.test(k)?k.charCodeAt(0):null);if(!code)throw new Error('Key is not on the allowed list');await powershell(`[SkydiveNative]::keybd_event(${code},0,0,[UIntPtr]::Zero); [SkydiveNative]::keybd_event(${code},0,2,[UIntPtr]::Zero)`);return {ok:true};}
async function foregroundWindow(){const {stdout}=await powershell('[SkydiveNative]::GetForegroundWindow().ToInt64().ToString(\'X\')');return stdout.trim();}
async function closeWindow(handle){const value=String(handle||'');if(!/^[0-9A-Fa-f]{1,16}$/.test(value))throw new Error('Invalid foreground window handle');await powershell(`[SkydiveNative]::PostMessage([IntPtr]::new([Convert]::ToInt64('${value}',16)),0x0010,[IntPtr]::Zero,[IntPtr]::Zero) | Out-Null`);return {ok:true};}
module.exports={screen,move,click,mouse,scroll,key,foregroundWindow,closeWindow};
