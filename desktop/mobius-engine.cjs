'use strict';
const fs = require('node:fs/promises');
const path = require('node:path');
const { spawn } = require('node:child_process');
const MAX_FILE_BYTES = 2 * 1024 * 1024;
const COMMAND_TIMEOUT_MS = 120000;
// Executables are launched without a shell (shell:false), from the selected
// workspace, after a native approval dialog. Do not add general-purpose shells
// or privilege-escalation tools to this list.
const ALLOWED_COMMANDS = new Set([
  'git',
  'npm', 'npx', 'pnpm', 'yarn', 'bun', 'bunx', 'deno',
  'node', 'tsc', 'eslint', 'prettier', 'vitest', 'jest', 'playwright',
  'python', 'python3', 'pytest', 'ruff', 'mypy', 'black', 'uv', 'pip', 'pip3', 'poetry',
  'go', 'cargo', 'rustc',
  'dotnet', 'java', 'javac', 'gradle', 'mvn',
  'ruby', 'bundle', 'php', 'composer',
  'swift', 'swiftc', 'clang', 'gcc', 'cmake', 'make', 'ctest'
]);
const APPLICATIONS = Object.freeze({
  win32: {'file manager':{command:'explorer.exe',args:[]},notepad:{command:'notepad.exe',args:[]},paint:{command:'mspaint.exe',args:[]},'visual studio code':{command:'code',args:[]},chrome:{command:'chrome',args:[]},edge:{command:'msedge',args:[]}},
  darwin: {'file manager':{command:'open',args:['-a','Finder']},'text editor':{command:'open',args:['-a','TextEdit']},'visual studio code':{command:'open',args:['-a','Visual Studio Code']},safari:{command:'open',args:['-a','Safari']},chrome:{command:'open',args:['-a','Google Chrome']}},
  linux: {'file manager':{command:'xdg-open',args:['.']},'text editor':{command:'gedit',args:[]},'visual studio code':{command:'code',args:[]},firefox:{command:'firefox',args:[]},chrome:{command:'google-chrome',args:[]}}
});
function isSensitivePath(value){const normalized=String(value||'').replace(/\\/g,'/');const name=normalized.split('/').pop().toLowerCase();return name==='.env'||name.startsWith('.env.')||name==='id_rsa'||name==='id_ed25519'||/^credentials(?:\\..+)?$/.test(name)||/^secrets?(?:\\..+)?$/.test(name)||/\\.(?:pem|key|p12|pfx)$/i.test(name);}
function boundedString(value,label,max=500){if(typeof value!=='string'||!value.trim()||value.length>max)throw new Error(label+' must be a non-empty string of at most '+max+' characters.');return value;}
function inside(root,candidate){const relative=path.relative(root,candidate);return relative===''||(!relative.startsWith('..'+path.sep)&&relative!=='..'&&!path.isAbsolute(relative));}
function createMobiusEngine({dialog,shell,getParentWindow=()=>null}){
 let workspaceRoot=null;
 async function confirm(title,message,detail){const result=await dialog.showMessageBox(getParentWindow(),{type:'warning',title,message,detail,buttons:['Cancel','Approve'],defaultId:0,cancelId:0,noLink:true});return result.response===1;}
 function requireWorkspace(){if(!workspaceRoot)throw new Error('Select a project workspace before using file or terminal tools.');return workspaceRoot;}
 async function resolveWorkspacePath(input,{mustExist=false}={}){
  const root=requireWorkspace(),relative=boundedString(input,'Workspace path',1000);
  if(path.isAbsolute(relative))throw new Error('Absolute paths are not accepted. Use a path relative to the selected workspace.');
  const candidate=path.resolve(root,relative);if(!inside(root,candidate))throw new Error('Path is outside the selected workspace.');
  let actual;try{actual=await fs.realpath(candidate);}catch(error){if(mustExist||error.code!=='ENOENT')throw error;let ancestor=path.dirname(candidate);while(true){try{const realAncestor=await fs.realpath(ancestor);if(!inside(root,realAncestor))throw new Error('Parent directory resolves outside the selected workspace.');break;}catch(ancestorError){if(ancestorError.code!=='ENOENT')throw ancestorError;const parent=path.dirname(ancestor);if(parent===ancestor)throw ancestorError;ancestor=parent;}}actual=candidate;}
  if(!inside(root,actual))throw new Error('Symlink or path traversal outside the selected workspace was blocked.');
  return candidate;
 }
 async function selectWorkspace(){const result=await dialog.showOpenDialog(getParentWindow(),{title:'Choose a Mobius project workspace',properties:['openDirectory','createDirectory']});if(result.canceled||!result.filePaths?.[0])return{cancelled:true};workspaceRoot=await fs.realpath(result.filePaths[0]);return{ok:true,workspace:workspaceRoot};}
 function status(){return{workspace:workspaceRoot,platform:process.platform,capabilities:['workspace.select','files.list','files.read','files.create','files.write','files.delete','terminal.run','application.launch','path.open','url.open'],commandAllowlist:[...ALLOWED_COMMANDS]};}
 async function listFiles(relativePath='.'){const target=relativePath==='.'?requireWorkspace():await resolveWorkspacePath(relativePath,{mustExist:true});const entries=await fs.readdir(target,{withFileTypes:true});return entries.filter(entry=>!entry.isSymbolicLink()).map(entry=>({name:entry.name,type:entry.isDirectory()?'directory':'file'}));}
 async function readFile(relativePath){const target=await resolveWorkspacePath(relativePath,{mustExist:true}),stat=await fs.lstat(target);if(!stat.isFile()||stat.isSymbolicLink())throw new Error('Only regular files can be read.');if(stat.size>MAX_FILE_BYTES)throw new Error('File exceeds the 2 MB read limit.');if(isSensitivePath(relativePath)){if(!await confirm('Read a sensitive file?','Allow Mobius to read "'+relativePath+'"?','This file may contain credentials or private keys. Its contents could be sent to your configured AI provider for the requested task.'))return{ok:false,cancelled:true};}return{path:relativePath,content:await fs.readFile(target,'utf8'),bytes:stat.size};}
 async function createDirectory(relativePath){const target=await resolveWorkspacePath(relativePath);await fs.mkdir(target,{recursive:true});return{ok:true,path:relativePath};}
 async function writeFile(relativePath,content){
  const target=await resolveWorkspacePath(relativePath);if(typeof content!=='string'||Buffer.byteLength(content,'utf8')>MAX_FILE_BYTES)throw new Error('File content must be text and no larger than 2 MB.');
  if(!await confirm('Approve file change','Create or replace "'+relativePath+'"?','Mobius will write this text file inside the selected workspace. Existing content may be replaced.'))return{ok:false,cancelled:true};
  try{const existing=await fs.lstat(target);if(existing.isSymbolicLink()||!existing.isFile())throw new Error('Refusing to replace a symlink or non-file target.');}catch(error){if(error.code!=='ENOENT')throw error;}
  await fs.mkdir(path.dirname(target),{recursive:true});const parent=await fs.realpath(path.dirname(target));if(!inside(requireWorkspace(),parent))throw new Error('Target directory resolves outside the selected workspace.');
  await fs.writeFile(target,content,{encoding:'utf8',flag:'w'});return{ok:true,path:relativePath,bytes:Buffer.byteLength(content,'utf8')};
 }
 async function deleteFile(relativePath){
  const target=await resolveWorkspacePath(relativePath,{mustExist:true});if(target===requireWorkspace())throw new Error('Deleting the selected workspace root is blocked.');const stat=await fs.lstat(target);if(stat.isSymbolicLink())throw new Error('Deleting symlinks is blocked.');
  if(!await confirm('Confirm permanent deletion','Delete "'+relativePath+'"?','This removes the selected file or directory from the workspace. This action cannot be undone.'))return{ok:false,cancelled:true};
  await fs.rm(target,{recursive:stat.isDirectory(),force:false});return{ok:true,path:relativePath};
 }
 async function runCommand(executable,args=[]){
  const command=boundedString(executable,'Command',80).toLowerCase();if(!ALLOWED_COMMANDS.has(command))throw new Error('Command "'+command+'" is not on Mobius approved executable list.');
  if(!Array.isArray(args)||args.length>40||args.some(arg=>typeof arg!=='string'||arg.length>1000))throw new Error('Command arguments must be an array of at most 40 strings (1,000 characters each).');
  const cwd=requireWorkspace(),preview=[command,...args].join(' ');
  if(!await confirm('Approve terminal command','Run "'+preview+'"?','Working directory: '+cwd+'\\nThe command runs inside the selected workspace, with a 120-second timeout and restricted environment.'))return{ok:false,cancelled:true};
  let spawnCommand=command,spawnArgs=args;
  if(process.platform==='win32'&&['npm','npx','pnpm','yarn'].includes(command)){
   if(args.some(arg=>/[\\r\\n"&|<>^%!()]/.test(arg)))throw new Error('This Windows command contains shell metacharacters and was blocked.');
   spawnCommand=process.env.ComSpec||'cmd.exe';
   spawnArgs=['/d','/s','/c',command+'.cmd '+args.map(arg=>'"'+arg+'"').join(' ')];
  }
  return new Promise((resolve,reject)=>{const child=spawn(spawnCommand,spawnArgs,{cwd,shell:false,windowsHide:true,env:{PATH:process.env.PATH||'',HOME:process.env.HOME||'',USERPROFILE:process.env.USERPROFILE||'',TEMP:process.env.TEMP||'',TMP:process.env.TMP||'',APPDATA:process.env.APPDATA||'',LOCALAPPDATA:process.env.LOCALAPPDATA||'',SystemRoot:process.env.SystemRoot||'',ComSpec:process.env.ComSpec||'',CI:'1',FORCE_COLOR:'0'},stdio:['ignore','pipe','pipe']});let stdout='',stderr='',settled=false;const timer=setTimeout(()=>child.kill('SIGTERM'),COMMAND_TIMEOUT_MS);const collect=(current,chunk)=>(current+chunk.toString()).slice(-20000);child.stdout.on('data',chunk=>{stdout=collect(stdout,chunk);});child.stderr.on('data',chunk=>{stderr=collect(stderr,chunk);});child.on('error',error=>{if(settled)return;settled=true;clearTimeout(timer);reject(error);});child.on('close',(code,signal)=>{if(settled)return;settled=true;clearTimeout(timer);resolve({ok:code===0,code,signal,stdout,stderr,command:preview});});});
 }
 async function openPath(relativePath){const target=await resolveWorkspacePath(relativePath,{mustExist:true}),error=await shell.openPath(target);if(error)throw new Error(error);return{ok:true,path:relativePath};}
 async function openUrl(value){const raw=boundedString(value,'URL',2048),parsed=new URL(raw);if(!['https:','http:'].includes(parsed.protocol))throw new Error('Only HTTP and HTTPS URLs can be opened.');await shell.openExternal(parsed.toString());return{ok:true,url:parsed.toString()};}
 async function launchApplication(name){const key=boundedString(name,'Application name',80).toLowerCase(),entry=APPLICATIONS[process.platform]?.[key];if(!entry)throw new Error('"'+key+'" is not in the approved application list for '+process.platform+'.');if(!await confirm('Approve application launch','Open '+key+'?','Mobius will launch an application from its platform-specific allowlist.'))return{ok:false,cancelled:true};return new Promise((resolve,reject)=>{const child=spawn(entry.command,entry.args,{detached:true,stdio:'ignore',windowsHide:true});child.once('error',reject);child.once('spawn',()=>{child.unref();resolve({ok:true,application:key});});});}
 return Object.freeze({selectWorkspace,status,listFiles,readFile,createDirectory,writeFile,deleteFile,runCommand,openPath,openUrl,launchApplication});
}
module.exports={createMobiusEngine,ALLOWED_COMMANDS,APPLICATIONS};
