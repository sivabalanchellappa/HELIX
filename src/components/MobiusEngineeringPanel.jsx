import React,{useCallback,useEffect,useState} from 'react';
import {FolderOpen,FileText,Save,Trash2,Terminal,Play,RefreshCw,AppWindow,ShieldCheck,LockKeyhole} from 'lucide-react';
import './MobiusEngineering.css';

const getBridge=()=>typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;

export default function MobiusEngineeringPanel({notify=()=>{}}){
 const [bridgeReady,setBridgeReady]=useState(false);
 const [status,setStatus]=useState(null);
 const [files,setFiles]=useState([]);
 const [path,setPath]=useState('.');
 const [filePath,setFilePath]=useState('');
 const [fileContent,setFileContent]=useState('');
 const [executable,setExecutable]=useState('npm');
 const [argsText,setArgsText]=useState('["run","build"]');
 const [commandOutput,setCommandOutput]=useState('');
 const [appName,setAppName]=useState('visual studio code');
 const [busy,setBusy]=useState(false);
 const [error,setError]=useState('');
 const [lockerStatus,setLockerStatus]=useState(null);
 const [lockerCommand,setLockerCommand]=useState('npm');
 const [lockerArgs,setLockerArgs]=useState('[\"run\",\"build\"]');
 const [lockerWrite,setLockerWrite]=useState(false);
 const [lockerOutput,setLockerOutput]=useState('');

 const refresh=useCallback(async()=>{
  const bridge=getBridge();
  if(!bridge?.mobiusEngineStatus){setBridgeReady(false);return}
  setBridgeReady(true);setBusy(true);setError('');
  try{const next=await bridge.mobiusEngineStatus();setStatus(next);if(next.workspace){const rows=await bridge.listWorkspaceFiles(path||'.');setFiles(rows)}if(bridge.mobiusLockerStatus){try{setLockerStatus(await bridge.mobiusLockerStatus())}catch(e){setLockerStatus({available:false,error:e.message})}}}
  catch(e){setError(e.message||'Could not read Mobius engine status.')}
  finally{setBusy(false)}
 },[path]);

 useEffect(()=>{void refresh()},[refresh]);

 const chooseWorkspace=async()=>{
  const bridge=getBridge();if(!bridge)return;
  setBusy(true);setError('');
  try{const result=await bridge.selectWorkspace();if(!result.cancelled){setPath('.');setStatus(await bridge.mobiusEngineStatus());setFiles(await bridge.listWorkspaceFiles('.'));notify('Mobius workspace selected.')}}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const listFolder=async()=>{
  const bridge=getBridge();if(!bridge)return;
  setBusy(true);setError('');
  try{setFiles(await bridge.listWorkspaceFiles(path||'.'))}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const read=async()=>{
  const bridge=getBridge();if(!bridge||!filePath.trim())return;
  setBusy(true);setError('');
  try{const result=await bridge.readWorkspaceFile(filePath);setFileContent(result.content);notify('File loaded into the editor.')}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const write=async()=>{
  const bridge=getBridge();if(!bridge||!filePath.trim())return;
  setBusy(true);setError('');
  try{const result=await bridge.writeWorkspaceFile(filePath,fileContent);if(result.cancelled)notify('File change cancelled.');else notify('File saved after desktop approval.');setFiles(await bridge.listWorkspaceFiles(path||'.'))}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const remove=async()=>{
  const bridge=getBridge();if(!bridge||!filePath.trim())return;
  setBusy(true);setError('');
  try{const result=await bridge.deleteWorkspaceFile(filePath);if(result.cancelled)notify('Deletion cancelled.');else notify('Item deleted after desktop approval.');setFiles(await bridge.listWorkspaceFiles(path||'.'))}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const run=async()=>{
  const bridge=getBridge();if(!bridge)return;
  setBusy(true);setError('');setCommandOutput('Awaiting desktop approval…');
  try{const args=JSON.parse(argsText);if(!Array.isArray(args))throw new Error('Arguments must be a JSON array of strings.');const result=await bridge.runTerminalCommand(executable,args);setCommandOutput([result.command,'Exit code: '+result.code,'',result.stdout,result.stderr].filter(Boolean).join('\n'));if(result.cancelled)setCommandOutput('Command cancelled.');}
  catch(e){setError(e.message);setCommandOutput('')}
  finally{setBusy(false)}
 };
 const launch=async()=>{
  const bridge=getBridge();if(!bridge)return;
  setBusy(true);setError('');
  try{const result=await bridge.launchApplication(appName);notify(result.cancelled?'Application launch cancelled.':'Application launch requested.')}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };
 const runInLocker=async()=>{
  const bridge=getBridge();if(!bridge?.mobiusLockerRun)return;
  setBusy(true);setError('');setLockerOutput('Awaiting native approval…');
  try{const args=JSON.parse(lockerArgs);if(!Array.isArray(args)||args.some(value=>typeof value!=='string'))throw new Error('Locker arguments must be a JSON array of strings.');const result=await bridge.mobiusLockerRun(lockerCommand,args,lockerWrite);setLockerOutput(result.cancelled?'Task cancelled.':[result.command,'Exit code: '+result.code,'Workspace access: '+result.access,'Network: '+result.network,'',result.stdout,result.stderr].filter(Boolean).join('\n'));}
  catch(e){setError(e.message);setLockerOutput('')}
  finally{setBusy(false)}
 };
 const refreshLocker=async()=>{const bridge=getBridge();if(!bridge?.mobiusLockerStatus)return;setBusy(true);try{setLockerStatus(await bridge.mobiusLockerStatus())}catch(e){setLockerStatus({available:false,error:e.message})}finally{setBusy(false)}};
 const openSelected=async()=>{
  const bridge=getBridge();if(!bridge||!filePath.trim())return;
  setBusy(true);setError('');
  try{await bridge.openWorkspacePath(filePath);notify('Opened in the operating system.')}catch(e){setError(e.message)}
  finally{setBusy(false)}
 };

 return <section className="mobius-engine-panel" aria-label="Mobius engineering workspace">
  <div className="mobius-engine-toolbar"><div><b>Workspace</b><span>{status?.workspace||'No project selected'}</span></div><div className="mobius-engine-toolbar-actions"><button className="mobius-engine-icon" onClick={refresh} disabled={busy} aria-label="Refresh engine status"><RefreshCw size={16}/></button><button onClick={chooseWorkspace} disabled={!bridgeReady||busy}><FolderOpen size={15}/> Select project</button></div></div>
  <div className="mobius-engine-grid">
   <section className="mobius-engine-card">
    <h3><FileText size={16}/> File engineer</h3>
    <label>Folder path (relative to workspace)<input value={path} onChange={e=>setPath(e.target.value)} placeholder="."/></label>
    <button className="mobius-engine-secondary" onClick={listFolder} disabled={!status?.workspace||busy}>List files</button>
    <div className="mobius-engine-file-list">{files.map(item=><button key={item.name} onClick={()=>setFilePath(path==='.'?item.name:path+'/'+item.name)}><span>{item.type==='directory'?'▸':'·'} {item.name}</span><small>{item.type}</small></button>)}</div>
    <label>File path<input value={filePath} onChange={e=>setFilePath(e.target.value)} placeholder="src/example.js"/></label>
    <div className="mobius-engine-actions"><button onClick={read} disabled={!status?.workspace||busy}>Read</button><button onClick={openSelected} disabled={!status?.workspace||busy}>Open</button><button onClick={remove} disabled={!status?.workspace||busy}><Trash2 size={14}/> Delete</button></div>
    <label>File content<textarea value={fileContent} onChange={e=>setFileContent(e.target.value)} rows={6} placeholder="Read a file or write new content…"/></label>
    <button className="mobius-engine-primary" onClick={write} disabled={!status?.workspace||busy}><Save size={14}/> Save file (approval required)</button>
   </section>
   <section className="mobius-engine-card">
    <h3><Terminal size={16}/> Terminal engineer</h3>
    <label>Executable<input value={executable} onChange={e=>setExecutable(e.target.value)} placeholder="npm"/></label>
    <label>Arguments (JSON array)<textarea value={argsText} onChange={e=>setArgsText(e.target.value)} rows={3} placeholder={'["run","build"]'}/></label>
    <button className="mobius-engine-primary" onClick={run} disabled={!status?.workspace||busy}><Play size={14}/> Run with approval</button>
    <pre className="mobius-engine-output">{commandOutput||'Command output will appear here.'}</pre>
    <h3><AppWindow size={16}/> Desktop engineer</h3>
    <label>Approved application<input value={appName} onChange={e=>setAppName(e.target.value)} placeholder="visual studio code"/></label>
    <button className="mobius-engine-secondary" onClick={launch} disabled={!bridgeReady||busy}>Launch application</button>
    <div className="mobius-engine-security"><ShieldCheck size={15}/> Local tools are restricted to the selected workspace. File writes, deletions, terminal commands and app launches require a native approval dialog.</div>
   </section>
  </div>
  <section className="mobius-engine-card mobius-locker-card" aria-label="Mobius private Locker">
   <div className="mobius-engine-toolbar"><div><h3><LockKeyhole size={16}/> Mobius Private Locker</h3><span>{lockerStatus?.available?'Docker runtime ready':lockerStatus?.error||'Checking isolated runtime…'}</span></div><button className="mobius-engine-icon" onClick={refreshLocker} disabled={busy} aria-label="Refresh Locker status"><RefreshCw size={16}/></button></div>
   <div className="mobius-engine-security"><ShieldCheck size={15}/> Isolated container · network disabled · no host credentials · read-only workspace by default. Every task requires native desktop approval.</div>
   <label>Allowed command<select value={lockerCommand} onChange={e=>setLockerCommand(e.target.value)}><option value="npm">npm</option><option value="npx">npx</option><option value="node">node</option><option value="git">git</option><option value="python3">python3</option><option value="pip3">pip3</option></select></label>
   <label>Arguments (JSON array)<textarea value={lockerArgs} onChange={e=>setLockerArgs(e.target.value)} rows={3} placeholder={'["run","build"]'}/></label>
   <label><input type="checkbox" checked={lockerWrite} onChange={e=>setLockerWrite(e.target.checked)}/> Allow this task to modify files in the selected workspace</label>
   <div className="mobius-engine-actions"><button className="mobius-engine-primary" onClick={runInLocker} disabled={!bridgeReady||!status?.workspace||busy||!lockerStatus?.available}><Play size={14}/> Run isolated task</button></div>
   <pre className="mobius-engine-output">{lockerOutput||'Locker output will appear here. Build the local image once using the documented Dockerfile.'}</pre>
   <small>Image: helix-mobius-sandbox:latest · CPU 2 · RAM 1 GB · 128 processes · 5-minute maximum</small>
  </section>
  {error&&<div className="mobius-engine-error" role="alert">{error}</div>}
 </section>;
}
