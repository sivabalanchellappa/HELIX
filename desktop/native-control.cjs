const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const run = promisify(execFile);

let screenCache = null;
let screenCacheAt = 0;
const KEY_CODES = Object.freeze({
  ENTER: 0x0D, ESC: 0x1B, TAB: 0x09, SPACE: 0x20, BACKSPACE: 0x08,
  UP: 0x26, DOWN: 0x28, LEFT: 0x25, RIGHT: 0x27,
  CTRL: 0x11, ALT: 0x12, SHIFT: 0x10, WIN: 0x5B,
  DELETE: 0x2E, HOME: 0x24, END: 0x23, PAGEUP: 0x21, PAGEDOWN: 0x22
});
const ps = String.raw`
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class MobiusNative {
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
async function screen(){if(screenCache&&Date.now()-screenCacheAt<5000)return screenCache;const {stdout}=await powershell('[pscustomobject]@{width=[MobiusNative]::GetSystemMetrics(0);height=[MobiusNative]::GetSystemMetrics(1)} | ConvertTo-Json -Compress');screenCache=JSON.parse(stdout.trim());screenCacheAt=Date.now();return screenCache;}
async function move(x,y){const s=await screen();const px=Math.round(num(x,0,1)*(s.width-1)),py=Math.round(num(y,0,1)*(s.height-1));await powershell(`[MobiusNative]::SetCursorPos(${px},${py}) | Out-Null`);return {ok:true,x:px,y:py};}
async function click(button='left',count=1){const flags={left:[2,4],right:[8,16],middle:[32,64]};if(!flags[button])throw new Error('Unsupported mouse button');const n=Math.max(1,Math.min(2,Math.round(num(count,1,2))));for(let i=0;i<n;i++)await powershell(`[MobiusNative]::mouse_event(${flags[button][0]},0,0,0,[UIntPtr]::Zero); Start-Sleep -Milliseconds 35; [MobiusNative]::mouse_event(${flags[button][1]},0,0,0,[UIntPtr]::Zero)`);return {ok:true};}
async function mouse(down){await powershell(`[MobiusNative]::mouse_event(${down?2:4},0,0,0,[UIntPtr]::Zero)`);return {ok:true};}
async function scroll(delta){const d=Math.round(num(delta,-1200,1200));await powershell(`[MobiusNative]::mouse_event(2048,0,0,${d},[UIntPtr]::Zero)`);return {ok:true};}
async function key(key){const k=String(key||'').toUpperCase();const code=KEY_CODES[k]||(/^[A-Z0-9]$/.test(k)?k.charCodeAt(0):null);if(!code)throw new Error('Key is not on the allowed list');await powershell(`[MobiusNative]::keybd_event(${code},0,0,[UIntPtr]::Zero); [MobiusNative]::keybd_event(${code},0,2,[UIntPtr]::Zero)`);return {ok:true};}
async function foregroundWindow(){const {stdout}=await powershell('[MobiusNative]::GetForegroundWindow().ToInt64().ToString(\'X\')');return stdout.trim();}
async function closeWindow(handle){const value=String(handle||'');if(!/^[0-9A-Fa-f]{1,16}$/.test(value))throw new Error('Invalid foreground window handle');await powershell(`[MobiusNative]::PostMessage([IntPtr]::new([Convert]::ToInt64('${value}',16)),0x0010,[IntPtr]::Zero,[IntPtr]::Zero) | Out-Null`);return {ok:true};}

function runTool(command,args,timeout=5000){
  return run(command,args,{windowsHide:true,timeout,maxBuffer:1024*1024});
}
async function requireTool(command){
  if(process.platform==='win32')return true;
  try{await runTool(process.platform==='darwin'?'which':'which',[command]);return true;}
  catch{throw new Error('Mobius native desktop control requires '+command+' to be installed and accessible on PATH.');}
}
async function linuxScreen(){
  await requireTool('xdotool');
  const {stdout}=await runTool('xdotool',['getdisplaygeometry']);
  const [width,height]=stdout.trim().split(/\s+/).map(Number);
  if(!width||!height)throw new Error('Could not determine the Linux display size.');
  return {width,height};
}
async function macScreen(){
  const {stdout}=await runTool('system_profiler',['SPDisplaysDataType','-json'],10000);
  const parsed=JSON.parse(stdout);
  const displays=parsed.SPDisplaysDataType||[];
  const text=JSON.stringify(displays);
  const matches=[...text.matchAll(/(\d{3,5}) x (\d{3,5})/g)].map(match=>({width:Number(match[1]),height:Number(match[2])}));
  if(!matches.length)throw new Error('Could not determine the macOS display size.');
  return matches.sort((a,b)=>b.width*b.height-a.width*a.height)[0];
}
async function platformScreen(){
  if(process.platform==='win32')return screen();
  return process.platform==='darwin'?macScreen():linuxScreen();
}
async function platformMove(x,y){
  if(process.platform==='win32')return move(x,y);
  const s=await platformScreen(),px=Math.round(num(x,0,1)*(s.width-1)),py=Math.round(num(y,0,1)*(s.height-1));
  if(process.platform==='darwin'){await requireTool('cliclick');await runTool('cliclick',['m:'+px+','+py]);}
  else{await requireTool('xdotool');await runTool('xdotool',['mousemove',String(px),String(py)]);}
  return {ok:true,x:px,y:py};
}
async function platformClick(button='left',count=1){
  if(!['left','right','middle'].includes(button))throw new Error('Unsupported mouse button');
  if(process.platform==='win32')return click(button,count);
  const n=Math.max(1,Math.min(2,Math.round(num(count,1,2))));
  if(process.platform==='darwin'){
    if(button==='middle')throw new Error('Middle-click is not supported by the current macOS cliclick adapter.');
    await requireTool('cliclick');
    const code=button==='right'?'rc':'c';
    for(let i=0;i<n;i++)await runTool('cliclick',[code+':']);
  }else{
    await requireTool('xdotool');
    const code=button==='right'?'3':button==='middle'?'2':'1';
    await runTool('xdotool',['click','--repeat',String(n),code]);
  }
  return {ok:true};
}
async function platformMouse(down){
  if(process.platform==='win32')return mouse(down);
  if(process.platform==='darwin'){
    await requireTool('cliclick');
    await runTool('cliclick',[down?'dd:.':'du:.']);
    return {ok:true};
  }
  await requireTool('xdotool');await runTool('xdotool',[down?'mousedown':'mouseup','1']);return {ok:true};
}
async function platformScroll(delta){
  if(process.platform==='win32')return scroll(delta);
  const amount=Math.max(-1200,Math.min(1200,Math.round(num(delta,-1200,1200))));
  const clicks=Math.max(1,Math.min(12,Math.round(Math.abs(amount)/100)));
  if(process.platform==='darwin'){
    if(amount===0)return {ok:true};
    const swift = 'import CoreGraphics; let amount = Int32(' + amount + '); let event = CGEvent(scrollWheelEvent2Source: nil, units: .line, wheelCount: 1, wheel1: amount, wheel2: 0, wheel3: 0); event?.post(tap: .cghidEventTap)';
    await runTool('swift',['-e',swift],15000);
  }else{await requireTool('xdotool');await runTool('xdotool',['click','--repeat',String(clicks),amount>0?'4':'5']);}
  return {ok:true};
}
async function platformKey(key){
  if(process.platform==='win32')return module.exports.key(key);
  const value=String(key||'').toLowerCase();
  const aliases={esc:'Escape',escape:'Escape',pageup:'Page_Up',pagedown:'Page_Down',ctrl:'Control_L',win:'Super_L'};
  const mapped=aliases[value]||value;
  if(process.platform==='darwin'){
    await requireTool('cliclick');
    const keyNames={enter:'return',return:'return',escape:'esc',esc:'esc',tab:'tab',space:'space',backspace:'delete',delete:'fwd-delete',up:'arrow-up',down:'arrow-down',left:'arrow-left',right:'arrow-right',pageup:'page-up',pagedown:'page-down'};
    const name=keyNames[value]||value.toLowerCase();
    if(/^[a-z0-9]$/.test(value))await runTool('cliclick',['t:'+value]);
    else if(/^f(?:[1-9]|1[0-6])$/.test(value))await runTool('cliclick',['kp:'+name]);
    else if(Object.values(keyNames).includes(name)||['home','end'].includes(name))await runTool('cliclick',['kp:'+name]);
    else throw new Error('Key is not supported by the macOS adapter: '+value);
  }else{await requireTool('xdotool');await runTool('xdotool',['key',mapped]);}
  return {ok:true};
}
async function platformCloseWindow(){
  if(process.platform==='win32')return closeWindow(await foregroundWindow());
  if(process.platform==='darwin'){await runTool('osascript',['-e','tell application "System Events" to keystroke "w" using {command down}']);return {ok:true};}
  await requireTool('xdotool');await runTool('xdotool',['key','alt+F4']);return {ok:true};
}

module.exports={screen:platformScreen,move:platformMove,click:platformClick,mouse:platformMouse,scroll:platformScroll,key:platformKey,foregroundWindow,closeWindow:platformCloseWindow};
