import React,{useCallback,useEffect,useState} from 'react';
import {Eye,LoaderCircle,Play,RefreshCw,ShieldCheck,Square,Wifi,WifiOff} from 'lucide-react';

function printable(result){
 const content=result?.content;
 if(Array.isArray(content)){const text=content.filter(item=>item.type==='text').map(item=>item.text).join('\n');return text||(content.some(item=>item.type==='image')?'Screen frame received; preview shown above.':JSON.stringify(result,null,2));}
 return JSON.stringify(result,null,2);
}

export default function FreefallBridge({notify=()=>{}}){
 const desktop=typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
 const [status,setStatus]=useState(null),[loading,setLoading]=useState(false),[task,setTask]=useState(''),[output,setOutput]=useState('Freefall has not been checked yet.'),[preview,setPreview]=useState('');
 const check=useCallback(async()=>{
  if(!desktop?.freefallAvailable){setStatus({connected:false,message:'Open HELIX in its Electron desktop app to connect to the local Freefall service.'});return}
  setLoading(true);try{const result=await desktop.freefallStatus();setStatus(result);setOutput(result.connected?'Connected to Freefall MCP. Screen capture remains controlled by Freefall permissions.':'Freefall is not connected.');}
  catch(error){setStatus({connected:false,message:error.message});setOutput(error.message)}finally{setLoading(false)}
 },[desktop]);
 useEffect(()=>{check()},[check]);
 const run=async()=>{if(!task.trim())return;setLoading(true);setPreview('');setOutput('Sending the task to Freefall in dry-run mode…');try{const result=await desktop.freefallRunTask(task);setOutput(printable(result));notify('Freefall dry-run task submitted.');}catch(error){setOutput(error.message)}finally{setLoading(false)}};
 const observe=async()=>{setLoading(true);setPreview('');setOutput('Requesting a screen observation…');try{const result=await desktop.freefallObserve();const frame=result?.content?.find(item=>item.type==='image'&&item.data&&item.mimeType);if(frame)setPreview(`data:${frame.mimeType};base64,${frame.data}`);setOutput(printable(result));}catch(error){setOutput(error.message)}finally{setLoading(false)}};
 const stop=async()=>{setLoading(true);setPreview('');try{const result=await desktop.freefallStop();setOutput(printable(result));}catch(error){setOutput(error.message)}finally{setLoading(false)}};
 return <div className="mobius-panel freefall-panel">
  <div className="mobius-panel-head"><div><span className="section-kicker">04 / FREEFALL COMPUTER AGENT</span><h2>Voice, screen & desktop agent</h2></div><span className="mobius-chip">{status?.connected?<Wifi size={13}/>:<WifiOff size={13}/>} {status?.connected?'CONNECTED':'OFFLINE'}</span></div>
  <p className="freefall-copy">Freefall supplies the desktop screen agent, model planner and safety gate. HITLER AI connects through its local MCP interface.</p>
  <div className={`freefall-status ${status?.connected?'is-connected':''}`}><span>{status?.connected?'Freefall MCP is reachable.':status?.message||'Checking Freefall…'}</span><button className="mobius-icon-btn" onClick={check} disabled={loading} title="Check Freefall"><RefreshCw size={14}/></button></div>
  <div className="freefall-actions"><button className="mobius-secondary" onClick={observe} disabled={loading||!status?.connected||!status?.capabilities?.observe}><Eye size={15}/> Observe screen</button><button className="mobius-stop" onClick={stop} disabled={loading||!status?.connected||!status?.capabilities?.stop}><Square size={14}/> Stop Freefall</button></div>
  <label className="freefall-label" htmlFor="freefall-task">Task to preview</label>
  <textarea id="freefall-task" className="freefall-task" value={task} onChange={e=>setTask(e.target.value)} maxLength={2000} placeholder="Example: Find the browser settings page and show me where downloads are configured."/>
  <button className="mobius-primary" onClick={run} disabled={loading||!status?.connected||!status?.capabilities?.runTask||!task.trim()}><Play size={15}/> Preview task (dry-run)</button>
  {preview&&<img className="freefall-preview" src={preview} alt="Latest Freefall screen observation"/>}
  <pre className="freefall-output">{loading?'Working…':output}</pre>
  <div className="freefall-safety"><ShieldCheck size={16}/><span>HITLER AI always sends <b>dry-run</b> tasks. It cannot enable Drive mode or bypass Freefall's confirmation prompts. Screen frames and task text are sent to the model provider configured in Freefall.</span></div>
 </div>;
}
