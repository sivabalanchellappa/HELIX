import React,{useRef,useState} from 'react';
import {Play,ShieldCheck,Square,AlertTriangle} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import './MobiusActionApproval.css';

const labels={
 'files.list':'List workspace files','files.read':'Read a file','files.mkdir':'Create a folder','files.write':'Create or edit a file','files.delete':'Delete a file or folder',
 'terminal.run':'Run terminal command','application.launch':'Launch application','path.open':'Open local path','url.open':'Open web URL',
 'desktop.click':'Mouse click','desktop.move':'Move pointer','desktop.scroll':'Scroll','desktop.key':'Press key','desktop.close-window':'Close active window',
 'freefall.observe':'Observe screen','freefall.task':'Run Freefall task','freefall.stop':'Stop Freefall'
};
const bridge=()=>typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
function previewArgs(args){const copy={...(args||{})};if(typeof copy.content==='string')copy.content=copy.content.slice(0,360)+(copy.content.length>360?'… [content preview]':'');return JSON.stringify(copy)}
function compact(value){
 if(typeof value==='string')return value.slice(0,1200);
 if(value&&typeof value==='object'){
  const copy={...value};
  if(typeof copy.content==='string')copy.content=copy.content.slice(0,9000)+(copy.content.length>9000?'… [truncated]':'');
  if(typeof copy.stdout==='string')copy.stdout=copy.stdout.slice(0,3000);
  if(typeof copy.stderr==='string')copy.stderr=copy.stderr.slice(0,1200);
  if(Array.isArray(copy.content))copy.content=copy.content.filter(x=>x.type==='text').map(x=>String(x.text||'').slice(0,1200));
  return copy;
 }
 return value;
}
async function execute(action){
 const b=bridge(),a=action.args||{};
 if(!b)throw new Error('The HELIX desktop application is required for this operation.');
 switch(action.tool){
  case 'files.list': return b.listWorkspaceFiles(a.path||'.');
  case 'files.read': return b.readWorkspaceFile(a.path);
  case 'files.mkdir': return b.createWorkspaceDirectory(a.path);
  case 'files.write': return b.writeWorkspaceFile(a.path,a.content);
  case 'files.delete': return b.deleteWorkspaceFile(a.path);
  case 'terminal.run': return b.runTerminalCommand(a.executable,a.args||[]);
  case 'application.launch': return b.launchApplication(a.name);
  case 'path.open': return b.openWorkspacePath(a.path);
  case 'url.open': return b.openUrl(a.url);
  case 'desktop.click': return b.click(a.button,a.count||1);
  case 'desktop.move': return b.movePointer(a.x,a.y);
  case 'desktop.scroll': return b.scroll(a.delta);
  case 'desktop.key': return b.pressKey(a.key);
  case 'desktop.close-window': return b.closeActiveWindow();
  case 'freefall.observe': return b.freefallObserve();
  case 'freefall.task': return b.freefallRunTask(a.text);
  case 'freefall.stop': return b.freefallStop();
  default: throw new Error('Mobius blocked an unknown tool: '+action.tool);
 }
}
const HISTORY_KEY='helix.mobius.history.v1';
function readHistory(){try{const value=JSON.parse(localStorage.getItem(HISTORY_KEY)||'[]');return Array.isArray(value)?value.slice(0,25):[]}catch{return []}}
function saveHistory(update){try{localStorage.setItem(HISTORY_KEY,JSON.stringify(update.slice(0,25)));window.dispatchEvent(new Event('helix:mobius-history'))}catch{}}
function summarizeResult(result){
 if(result?.cancelled)return 'Cancelled by user.';
 if(result?.ok===false)return 'The operation did not complete successfully.';
 if(result?.code!=null)return 'Exit code '+result.code+'. '+String(result.stdout||'').slice(0,500);
 if(typeof result?.content==='string')return 'Read '+result.path+' ('+result.bytes+' bytes).';
 if(result?.connected!=null)return result.connected?'Connected.':'Not connected.';
 return 'Completed.';
}

export default function MobiusActionApproval({plan,originalPrompt,getAuthToken,onComplete,onNextPlan,onCancel}){
 const [running,setRunning]=useState(false);
 const [current,setCurrent]=useState(-1);
 const [logs,setLogs]=useState([]);
 const [error,setError]=useState('');
 const [attempted,setAttempted]=useState(false);
 const [history,setHistory]=useState(readHistory);
 const cancelRequested=useRef(false);
 const approve=async()=>{
  if(running)return;
  setRunning(true);setAttempted(true);setError('');cancelRequested.current=false;
  const results=[];
  const runId=plan.historyId||(globalThis.crypto?.randomUUID?.()||String(Date.now()));
  const startedAt=Date.now();
  const record=(patch)=>setHistory(old=>{const next=old.some(item=>item.id===runId)?old.map(item=>item.id===runId?{...item,...patch}:item):[{id:runId,request:String(originalPrompt||'Mobius task').slice(0,180),status:'running',startedAt,steps:[],...patch},...old];saveHistory(next);return next.slice(0,25)});
  record({status:'running',steps:[]});
  try{
   for(let i=0;i<plan.actions.length;i++){
    if(cancelRequested.current)break;
    setCurrent(i);
    const action=plan.actions[i];
    let result=await execute(action);
    if(action.tool==='freefall.observe'){
     const frame=result?.content?.find(item=>item.type==='image'&&item.data&&item.mimeType);
     if(frame){
      try{
       const token=await getAuthToken?.();
       const vision=await fetch(apiUrl('/api/vision'),{method:'POST',headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},body:JSON.stringify({imageBase64:frame.data,mimeType:frame.mimeType,prompt:originalPrompt||'Describe the visible screen and the next useful step.'})});
       const rawVision=await vision.text();const visionData=rawVision?JSON.parse(rawVision):{};
       if(vision.ok&&visionData.answer)result={screenAnalysis:visionData.answer};
       else result={screenAnalysis:visionData.error||'Screen observation received, but visual analysis failed.'};
      }catch(e){result={screenAnalysis:e.message||'Screen observation received, but visual analysis failed.'};}
     }
    }
    results.push({tool:action.tool,result:compact(result),status:result?.cancelled?'cancelled':result?.ok===false?'failed':'completed'});
    setLogs([...results]);
    record({steps:[...results],progress:Math.round((results.length/plan.actions.length)*100)});
    if(result?.cancelled||cancelRequested.current)break;
    if(result?.ok===false&&action.tool!=='terminal.run')throw new Error(action.tool+' returned an unsuccessful result.');
   }
   const token=await getAuthToken?.();
   const priorResults=[...(plan.context?.priorResults||[]),...results];
   const completedTools=[...(plan.context?.completedTools||[]),...results.map(item=>item.tool)];
   const context={step:(plan.step||0)+1,priorResults,completedTools};
   const canContinue=!cancelRequested.current&&results.length&&results.every(item=>item.status==='completed'||(item.tool==='terminal.run'&&item.status==='failed'));
   if(canContinue&&(plan.step||0)<3){
    try{
     const b=bridge();let engineStatus=null;try{engineStatus=await b?.mobiusEngineStatus?.()}catch{}
     let freefallAvailable=false;try{freefallAvailable=!!(await b?.freefallStatus?.())?.connected}catch{}
     const nextResponse=await fetch(apiUrl('/api/mobius/plan'),{method:'POST',headers:{'Content-Type':'application/json',...(token?{Authorization:'Bearer '+token}:{})},body:JSON.stringify({prompt:originalPrompt,mode:'balanced',environment:{desktopAvailable:!!b?.available,workspaceAvailable:!!engineStatus?.workspace,freefallAvailable,platform:engineStatus?.platform||'web'},context})});
     const nextRaw=await nextResponse.text();const nextPlan=nextRaw?JSON.parse(nextRaw):{};
     if(nextResponse.ok&&nextPlan.kind==='actions'&&Array.isArray(nextPlan.actions)&&nextPlan.actions.length){onNextPlan?.({...nextPlan,originalPrompt,context,step:(plan.step||0)+1,historyId:runId});return;}
     // Continue to the evidence-based Quality Engineer review even when the planner has no further actions.
    }catch{/* Use the verified execution summary if follow-up planning is unavailable. */}
   }
   let qualityReview=null;
   if(token&&priorResults.length){
    try{
     const reviewResponse=await fetch(apiUrl('/api/mobius/plan'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},body:JSON.stringify({request:originalPrompt,actions:priorResults,mode:'review',reviewMode:'deep'})});
     const reviewRaw=await reviewResponse.text();const reviewData=reviewRaw?JSON.parse(reviewRaw):{};
     if(reviewResponse.ok&&reviewData.review)qualityReview=reviewData.review;
    }catch{/* Never turn an unavailable review into a success claim. */}
   }
   const report={request:originalPrompt,actions:priorResults.map(item=>({tool:item.tool,status:item.status,output:item.result})),qualityReview};
   let summary=results.map(item=>labels[item.tool]+': '+summarizeResult(item.result)).join('\n');
   if(token&&results.length){
    try{
     const response=await fetch(apiUrl('/api/chat'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},body:JSON.stringify({messages:[],agent:'AgentX',mode:'balanced',prompt:'Report the actual outcomes of this Mobius execution. Do not claim anything beyond these tool results. If a step was cancelled or failed, say so. User request: '+String(originalPrompt||'').slice(0,1500)+'\nTool results:\n'+JSON.stringify(report).slice(0,12000)})});
     const raw=await response.text();const data=raw?JSON.parse(raw):{};if(response.ok&&data.answer)summary=data.answer;
    }catch{/* Keep the deterministic result summary if AI summarization is unavailable. */}
   }
   if(qualityReview){
    const qualityLine='Quality Engineer ('+qualityReview.score+'/100, '+qualityReview.decision+'): '+qualityReview.summary+(qualityReview.issues?.length?'\n'+qualityReview.issues.map(issue=>'• '+issue).join('\n'):'');
    summary=(summary?summary+'\n\n':'')+qualityLine;
   }else{
    summary=(summary?summary+'\n\n':'')+'Quality Engineer review is unavailable; completion has not been independently verified.';
   }
   const finalStatus=cancelRequested.current||results.some(item=>item.status==='cancelled')?'cancelled':results.some(item=>item.status==='failed')?'needs_attention':'completed';
   record({status:finalStatus,steps:[...results],progress:finalStatus==='completed'?100:Math.round((results.length/plan.actions.length)*100),completedAt:Date.now(),summary:String(summary||'').slice(0,700)});
   onComplete(summary||'Mobius completed the approved actions.');
  }catch(e){const message=e.message||'Mobius could not complete the action plan.';setError(message);record({status:'failed',steps:[...results],completedAt:Date.now(),error:message});onComplete('Mobius could not complete the approved action plan: '+message);}
  finally{setCurrent(-1);setRunning(false);}
 };
 return <section className="mobius-action-approval" aria-label="Mobius action approval">
  <div className="mobius-action-title"><div><span className="mobius-action-kicker">AGENTX / ACTION PLAN</span><h3>Review before execution</h3></div><span className="mobius-action-count">{plan.actions.length} actions</span></div>
  <p className="mobius-action-message">{plan.message}</p>
  <ol className="mobius-action-list">{plan.actions.map((action,index)=><li key={index}><div><b>{labels[action.tool]||action.tool}</b><code>{previewArgs(action.args||{})}</code></div><span>{running&&current===index?'Running…':logs[index]?logs[index].status:'Awaiting approval'}</span></li>)}</ol>
  {logs.length>0&&<div className="mobius-action-log">{logs.map((item,index)=><div key={index}><b>{labels[item.tool]||item.tool}</b><pre>{JSON.stringify(item.result,null,2)}</pre></div>)}</div>}
  {error&&<div className="mobius-action-error"><AlertTriangle size={15}/>{error}</div>}
  <div className="mobius-action-safety"><ShieldCheck size={15}/> File changes, deletion, terminal commands and app launches will each request separate operating-system approval.</div>
  <div className="mobius-action-buttons">
   <button type="button" className="mobius-action-run" onClick={approve} disabled={running||attempted}><Play size={14}/>{running?'Executing…':attempted?'Execution attempted':'Approve & execute'}</button>
   <button type="button" className="mobius-action-cancel" onClick={()=>{if(running){cancelRequested.current=true;setError('Cancellation requested. The current approved step will finish, then remaining steps will stop.')}else onCancel?.()} }><Square size={13}/> {running?'Stop after current step':'Cancel'}</button>
  </div>
  <section className="mobius-history" aria-label="Recent Mobius task history"><div className="mobius-history-head"><b>Recent task history</b><span>Saved on this device · {history.length}/25</span></div>{history.length===0?<p>No Mobius runs saved yet.</p>:history.slice(0,5).map(item=><article key={item.id}><div><b>{item.request}</b><span className={'mobius-history-status '+item.status}>{item.status.replace('_',' ')}</span></div><div className="mobius-history-track"><i style={{width:(item.progress||0)+'%'}}/></div><small>{item.steps?.length||0} steps · {new Date(item.startedAt).toLocaleString()}</small></article>)}</section>
 </section>;
}
