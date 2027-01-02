'use strict';

const path = require('node:path');
const fs = require('node:fs/promises');
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const run = promisify(execFile);

const IMAGE = 'helix-mobius-sandbox:latest';
const COMMANDS = new Set(['node','npm','npx','git','python3','pip3']);
const MAX_OUTPUT = 48 * 1024;
const MAX_TIMEOUT = 5 * 60 * 1000;

function bounded(value,label,max=500){
  if(typeof value!=='string'||!value.trim()||value.length>max)throw new Error(label+' must be a non-empty string of at most '+max+' characters.');
  return value.trim();
}
function inside(root,candidate){
  const rel=path.relative(root,candidate);
  return rel===''||(!rel.startsWith('..'+path.sep)&&rel!=='..'&&!path.isAbsolute(rel));
}
function quoteDisplay(args){return args.map(value=>JSON.stringify(value)).join(' ');}

function createMobiusLocker({dialog,getParentWindow=()=>null,getWorkspace=()=>null,execFileImpl=run}){
  async function approve(title,message,detail){
    const result=await dialog.showMessageBox(getParentWindow(),{type:'warning',title,message,detail,buttons:['Cancel','Approve'],defaultId:0,cancelId:0,noLink:true});
    return result.response===1;
  }
  async function status(){
    try{
      const {stdout}=await execFileImpl('docker',['info','--format','{{.ServerVersion}}'],{timeout:10000,maxBuffer:4096,windowsHide:true});
      return {available:true,runtime:'Docker',version:stdout.trim(),image:IMAGE,network:'disabled by default'};
    }catch(error){return {available:false,runtime:'Docker',image:IMAGE,error:error.code==='ENOENT'?'Docker CLI is not installed or not on PATH.':'Docker is unavailable. Start Docker Desktop or the Docker daemon.'};}
  }
  async function runTask({command,args=[],writeAccess=false,timeoutMs=120000}){
    const workspace=getWorkspace();
    if(!workspace)throw new Error('Select a Mobius project workspace before opening the Locker.');
    const root=await fs.realpath(workspace);
    const executable=bounded(command,'Command',32).toLowerCase();
    if(!COMMANDS.has(executable))throw new Error('This command is not allowed inside the Mobius Locker.');
    if(!Array.isArray(args)||args.length>40||args.some(arg=>typeof arg!=='string'||arg.length>2000||arg.includes('\0')))throw new Error('Arguments must be up to 40 text values, each no longer than 2,000 characters.');
    const timeout=Math.max(1000,Math.min(MAX_TIMEOUT,Number(timeoutMs)||120000));
    const access=writeAccess===true?'read/write':'read-only';
    const approved=await approve('Approve isolated Mobius task','Run '+executable+' '+quoteDisplay(args)+' inside the private Locker?',[
      'Workspace: '+root,
      'Workspace access: '+access,
      'Network: disabled',
      'Container image: '+IMAGE,
      'The container has no Linux capabilities, a read-only root filesystem, resource limits and no host home-directory mounts.',
      'Only the selected project workspace is mounted. Review arguments before approving.'
    ].join('\n'));
    if(!approved)return {ok:false,cancelled:true};
    const mount='type=bind,src='+root+',dst=/workspace'+(writeAccess?'':',readonly');
    const dockerArgs=['run','--rm','--pull=never','--network=none','--read-only','--cap-drop=ALL','--security-opt=no-new-privileges','--pids-limit=128','--memory=1g','--cpus=2','--user=1000:1000','--tmpfs','/tmp:rw,noexec,nosuid,size=64m','--mount',mount,'--workdir','/workspace',IMAGE,executable,...args];
    try{
      const result=await execFileImpl('docker',dockerArgs,{cwd:root,timeout,maxBuffer:MAX_OUTPUT,windowsHide:true,env:{PATH:process.env.PATH||'',HOME:process.env.HOME||'',USERPROFILE:process.env.USERPROFILE||'',APPDATA:process.env.APPDATA||'',LOCALAPPDATA:process.env.LOCALAPPDATA||'',SystemRoot:process.env.SystemRoot||'',TEMP:process.env.TEMP||'',TMP:process.env.TMP||''}});
      return {ok:true,code:0,stdout:String(result.stdout||'').slice(-MAX_OUTPUT),stderr:String(result.stderr||'').slice(-MAX_OUTPUT),command:executable+' '+quoteDisplay(args),access,network:'disabled'};
    }catch(error){
      if(error.code==='ENOENT')throw new Error('Docker CLI is not installed or not on PATH.');
      return {ok:false,code:Number.isInteger(error.code)?error.code:null,stdout:String(error.stdout||'').slice(-MAX_OUTPUT),stderr:String(error.stderr||error.message||'').slice(-MAX_OUTPUT),command:executable+' '+quoteDisplay(args),access,network:'disabled',timedOut:error.killed===true};
    }
  }
  return Object.freeze({status,runTask});
}
module.exports={createMobiusLocker,COMMANDS,IMAGE};
