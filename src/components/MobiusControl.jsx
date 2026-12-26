import React,{useCallback,useEffect,useRef,useState} from 'react';
import {Mic,MicOff} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import {loadMobiusTasks,saveMobiusTask,deleteMobiusTask} from '../lib/mobiusMemory';
import {extractMobiusWakeCommand} from '../lib/mobiusVoice';
import MobiusActionApproval from './MobiusActionApproval';
import MobiusEngineeringPanel from './MobiusEngineeringPanel';
import './MobiusCursor.css';

const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;

export default function MobiusControl({getAuthToken,notify=()=>{},onNavigate=()=>{}}){
 const [listening,setListening]=useState(false);
 const [speaking,setSpeaking]=useState(false);
 const [busy,setBusy]=useState(false);
 const [status,setStatus]=useState('READY');
 const [transcript,setTranscript]=useState('');
 const [reply,setReply]=useState('');
 const [pendingPlan,setPendingPlan]=useState(null);
 const [handsFree,setHandsFree]=useState(false);
 const [tasks,setTasks]=useState([]);
 const taskIdRef=useRef(null);
 const taskRecordRef=useRef(null);
 const handsFreeRef=useRef(false);
 const recordTask=useCallback(async patch=>{
  const id=taskIdRef.current;if(!id)return;
  const prior=taskRecordRef.current||{};
  const next={...prior,...patch,id,updatedAt:Date.now()};
  taskRecordRef.current=next;
  setTasks(current=>[next,...current.filter(item=>item.id!==id)].slice(0,50));
  await saveMobiusTask(next);
 },[]);
 useEffect(()=>{let active=true;loadMobiusTasks().then(items=>{if(active)setTasks(items)});return()=>{active=false}},[]);
 const resumeAfterPlanRef=useRef(false);
 const recognitionRef=useRef(null);
 const listeningRef=useRef(false);
 const processingRef=useRef(false);
 const busyRef=useRef(false);
 const restartTimerRef=useRef(null);
 const submitRef=useRef(null);

 const restart=useCallback(()=>{
  if(!listeningRef.current||processingRef.current||!recognitionRef.current)return;
  clearTimeout(restartTimerRef.current);
  restartTimerRef.current=window.setTimeout(()=>{try{recognitionRef.current?.start()}catch{}},500);
 },[]);

 const stop=useCallback(()=>{
  listeningRef.current=false;
  clearTimeout(restartTimerRef.current);
  try{recognitionRef.current?.stop()}catch{}
  setListening(false);
  setStatus('READY');
 },[]);

 const speak=useCallback(text=>{
  if(!('speechSynthesis'in window)||typeof SpeechSynthesisUtterance==='undefined'){
   processingRef.current=false;
   setSpeaking(false);
   setStatus('READY');
   if(listeningRef.current)restart();
   return;
  }
  window.speechSynthesis.cancel();
  const utterance=new SpeechSynthesisUtterance(text);
  utterance.lang='en-IN';
  utterance.rate=1;
  utterance.pitch=1;
  const voices=window.speechSynthesis.getVoices();
  utterance.voice=voices.find(v=>v.lang?.toLowerCase().startsWith('en')&&/male|daniel|david|guy|mark|alex|google.*male/i.test(v.name))||voices.find(v=>v.lang?.toLowerCase().startsWith('en'))||null;
  utterance.onstart=()=>{setSpeaking(true);setStatus('SPEAKING')};
  utterance.onend=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restart();else setStatus('READY')};
  utterance.onerror=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restart();else setStatus('READY')};
  window.speechSynthesis.speak(utterance);
 },[restart]);

 const submit=useCallback(async(raw,fromVoice=true)=>{
  const text=String(raw||'').trim();
  if(!text||busyRef.current)return;
  const q=text.toLowerCase();
  if(/^(stop listening|stop mobius|stop)$/i.test(q)){
   stop();setReply('Listening has stopped. Tap the cursor whenever you are ready.');processingRef.current=false;return;
  }
  const id='mobius_'+Date.now().toString(36)+'_'+Math.random().toString(36).slice(2,8);
  taskIdRef.current=id;
  const newTask={id,title:text.slice(0,120),prompt:text,status:'planning',reply:'',createdAt:Date.now(),updatedAt:Date.now(),platform:(typeof navigator!=='undefined'&&navigator.userAgent.includes('Android'))?'android':(typeof navigator!=='undefined'&&navigator.platform)||'web'};
  taskRecordRef.current=newTask;
  setTasks(current=>[newTask,...current.filter(item=>item.id!==id)].slice(0,50));
  void saveMobiusTask(newTask);
  const desktop=typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
  let desktopAction=null;
  let desktopAnswer='';
  if(q==='click'||q==='left click'){desktopAction=()=>desktop?.click?.('left',1);desktopAnswer='Clicked once.'}
  else if(q==='double click'||q==='double-click'){desktopAction=()=>desktop?.click?.('left',2);desktopAnswer='Double-click completed.'}
  else if(q==='right click'){desktopAction=()=>desktop?.click?.('right',1);desktopAnswer='Right-click completed.'}
  else if(q==='scroll up'){desktopAction=()=>desktop?.scroll?.(600);desktopAnswer='Scrolled up.'}
  else if(q==='scroll down'){desktopAction=()=>desktop?.scroll?.(-600);desktopAnswer='Scrolled down.'}
  else if(q==='move cursor to center'||q==='move pointer to center'){desktopAction=()=>desktop?.movePointer?.(.5,.5);desktopAnswer='Moved the pointer to the center of the screen.'}
  else if(q==='move cursor to top left'||q==='move pointer to top left'){desktopAction=()=>desktop?.movePointer?.(.05,.05);desktopAnswer='Moved the pointer to the top-left corner.'}
  else if(q==='move cursor to bottom right'||q==='move pointer to bottom right'){desktopAction=()=>desktop?.movePointer?.(.95,.95);desktopAnswer='Moved the pointer to the bottom-right corner.'}
  else {
   const point=q.match(/^(?:move|put) (?:the )?(?:cursor|pointer) to (\d{1,3})\s*%?,\s*(\d{1,3})\s*%?$/);
   if(point){const x=Math.max(0,Math.min(100,Number(point[1])))/100;const y=Math.max(0,Math.min(100,Number(point[2])))/100;desktopAction=()=>desktop?.movePointer?.(x,y);desktopAnswer=`Moved the pointer to ${Math.round(x*100)}%, ${Math.round(y*100)}%.`}
   const key=q.match(/^press (enter|escape|tab|space|backspace|delete|home|end|page up|page down|up|down|left|right)$/);
   if(!desktopAction&&key){const aliases={'escape':'ESC','page up':'PAGEUP','page down':'PAGEDOWN'};const code=aliases[key[1]]||key[1].toUpperCase();desktopAction=()=>desktop?.pressKey?.(code);desktopAnswer=`Pressed ${key[1]}.`}
  }
  if(q==='close active window'||q==='close the active window'){desktopAction=()=>desktop?.closeActiveWindow?.();desktopAnswer='The active-window close request was sent to the desktop confirmation dialog.'}
  if(desktopAction){
   setBusy(true);busyRef.current=true;setStatus('EXECUTING');
   try{
    if(!desktop?.available)throw new Error('Computer control is available only in the HELIX Windows desktop app.');
    const result=await desktopAction();
    const answer=result?.cancelled?'The desktop action was cancelled.':desktopAnswer;
    setReply(answer);await recordTask({status:result?.cancelled?'cancelled':'completed',reply:answer});if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }catch(error){
    const message=error.message||'The desktop action could not be completed.';
    setReply(message);setStatus('ERROR');processingRef.current=false;await recordTask({status:'failed',reply:message});if(fromVoice)speak(message);
   }finally{busyRef.current=false;setBusy(false);if(!fromVoice&&listeningRef.current)restart()}
   return;
  }
  const destinations=[['work studio','Work Studio'],['discover','Discover'],['remote desktop','Remote Desktop'],['global shield','Global Shield'],['agentx','AGENTX']];
  const destination=destinations.find(([phrase])=>q===`open ${phrase}`||q===`go to ${phrase}`);
  if(destination){
   onNavigate(destination[1]);
   const answer=`Opening ${destination[1]}.`;
   setReply(answer);void recordTask({status:'completed',reply:answer});
   if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   return;
  }
  busyRef.current=true;setBusy(true);setStatus('THINKING');setReply('');
  try{
   const token=await getAuthToken?.();
   if(!token)throw new Error('Your HELIX sign-in session has expired. Please sign in again.');
   const desktop=typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
   let engineStatus=null;
   if(desktop?.mobiusEngineStatus){try{engineStatus=await desktop.mobiusEngineStatus()}catch{}}
   let freefallAvailable=false;
   if(desktop?.freefallStatus&&/screen|computer|desktop|browser|freefall/i.test(text)){try{freefallAvailable=!!(await desktop.freefallStatus()).connected}catch{}}
   const response=await fetch(apiUrl('/api/mobius/plan'),{
    method:'POST',
    headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},
    body:JSON.stringify({mode:'balanced',prompt:text,environment:{
     desktopAvailable:!!desktop?.available,
     workspaceAvailable:!!engineStatus?.workspace,
     freefallAvailable,
     platform:engineStatus?.platform||'web'
    }})
   });
   const raw=await response.text();
   let data={};
   try{data=raw?JSON.parse(raw):{}}catch{throw new Error('HELIX returned an invalid Mobius plan (HTTP '+response.status+').')}
   if(!response.ok)throw new Error(data.error||'Mobius planning failed (HTTP '+response.status+').');
   if(data.kind==='actions'&&Array.isArray(data.actions)&&data.actions.length){
    setPendingPlan({...data,originalPrompt:text});
    setReply('Action plan prepared. Review the steps below before execution.');
    await recordTask({status:'awaiting_approval',reply:'Action plan prepared for your approval.'});
    if(fromVoice){resumeAfterPlanRef.current=!!listeningRef.current;listeningRef.current=false;setListening(false);speak('I prepared '+data.actions.length+' actions. Review and approve them before I execute.')}
    else{processingRef.current=false;setStatus('READY')}
   }else{
    const answer=String(data.message||'Mobius could not produce a response. Please try again.');
    setReply(answer);
    await recordTask({status:'completed',reply:answer});
    if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }
  }catch(error){
   const message=error.message||'Mobius could not complete that request.';
   setReply(message);setStatus('ERROR');processingRef.current=false;
   await recordTask({status:'failed',reply:message});
   if(fromVoice)speak(message);
  }finally{
   busyRef.current=false;setBusy(false);
   if(!fromVoice&&listeningRef.current)restart();
  }
 },[getAuthToken,onNavigate,speak,stop,restart,recordTask]);

 submitRef.current=submit;

 const start=useCallback(()=>{
  if(!Speech){setStatus('VOICE NOT SUPPORTED');notify('Voice recognition is not available in this browser. Try Chrome or the HELIX desktop app.');return}
  if(listeningRef.current)return;
  try{
   const recognition=new Speech();
   recognition.lang='en-IN';
   recognition.continuous=true;
   recognition.interimResults=true;
   recognition.maxAlternatives=1;
   recognition.onstart=()=>{setListening(true);setStatus('LISTENING')};
   recognition.onresult=event=>{
    let finalText='';
    let interim='';
    for(let i=event.resultIndex;i<event.results.length;i++){
     const phrase=String(event.results[i][0]?.transcript||'').trim();
     if(event.results[i].isFinal&&phrase)finalText+=(finalText?' ':'')+phrase;
     else if(phrase)interim=phrase;
    }
    if(interim&&!finalText)setTranscript(interim);
    if(finalText){
     if(handsFreeRef.current){
      const wake=finalText.match(/^(?:hey|okay|ok|hello)\s+mobius[\s,:-]*(.*)$/i);
      if(!wake){setTranscript('Say “Hey Mobius” to give a command.');return;}
      finalText=wake[1].trim();
      if(!finalText){setTranscript('Hey Mobius');speak('I’m listening. What can I do?');return;}
     }
     setTranscript(finalText);
     processingRef.current=true;
     try{recognition.stop()}catch{}
     void submitRef.current?.(finalText,true);
    }
   };
   recognition.onerror=event=>{
    if(event.error==='not-allowed'||event.error==='service-not-allowed'){
     listeningRef.current=false;setListening(false);setStatus('MICROPHONE PERMISSION REQUIRED');
     notify('Allow microphone access for HELIX, then tap the cursor again.');
    }else if(event.error!=='no-speech'&&event.error!=='aborted')setStatus('RECONNECTING VOICE');
   };
   recognition.onend=()=>{if(listeningRef.current&&!processingRef.current)restart();else if(!listeningRef.current){setListening(false);setStatus('READY')}};
   recognitionRef.current=recognition;
   listeningRef.current=true;
   recognition.start();
   setListening(true);setStatus('LISTENING');setReply('');
  }catch(error){
   listeningRef.current=false;setListening(false);setStatus('MICROPHONE UNAVAILABLE');
   notify(error.message||'Could not start the microphone.');
  }
 },[notify,restart,speak]);

 const finishPlan=summary=>{
  setPendingPlan(null);setReply(summary);processingRef.current=false;setStatus('READY');
  void recordTask({status:'completed',reply:summary});
  if(resumeAfterPlanRef.current){resumeAfterPlanRef.current=false;listeningRef.current=true;setListening(true);speak(summary)}
 };
 const continuePlan=nextPlan=>{
  setPendingPlan(nextPlan);setReply('The next engineering step is ready for your approval.');setStatus('READY');
  void recordTask({status:'awaiting_approval',reply:'Next engineering step awaits approval.'});
  if(resumeAfterPlanRef.current)speak('The next step is ready. Review and approve it when you are ready.');
 };
 const cancelPlan=()=>{
  setPendingPlan(null);setReply('The action plan was cancelled.');processingRef.current=false;setStatus('READY');
  void recordTask({status:'cancelled',reply:'The action plan was cancelled.'});
  if(resumeAfterPlanRef.current){resumeAfterPlanRef.current=false;listeningRef.current=true;setListening(true);speak('The action plan was cancelled.')}
 };
 const toggle=()=>listeningRef.current?stop():start();
 const toggleHandsFree=()=>{
  const next=!handsFreeRef.current;handsFreeRef.current=next;setHandsFree(next);
  if(next){start();notify('Hands-free mode enabled. Say “Hey Mobius” before each command.');}
  else{stop();notify('Hands-free mode disabled.');}
 };

 useEffect(()=>{
  const onKeyDown=event=>{if(event.key==='Escape'&&listeningRef.current)stop()};
  window.addEventListener('keydown',onKeyDown);
  return ()=>{
   window.removeEventListener('keydown',onKeyDown);
   listeningRef.current=false;
   clearTimeout(restartTimerRef.current);
   try{recognitionRef.current?.stop()}catch{}
   window.speechSynthesis?.cancel?.();
  };
 },[stop]);

 return <section className="mobius-cursor-view" aria-label="Mobius voice cursor">
  <div className="mobius-wordmark"><span>HELIX / AMBIENT INTELLIGENCE</span><h1>MOBIUS</h1></div>
  <div className={`mobius-cursor-stage ${listening?'listening':''} ${speaking?'speaking':''} ${busy?'thinking':''}`}>
   <div className="mobius-orbit orbit-a"/><div className="mobius-orbit orbit-b"/><div className="mobius-orbit orbit-c"/>
   <button type="button" className="mobius-cursor-button" onClick={toggle} aria-label={listening?'Stop Mobius listening':'Start Mobius listening'} aria-pressed={listening} disabled={busy}>
    <span className="mobius-cursor-glow"/>
    <video className="mobius-source-animation" src="/mobius-core.mp4" autoPlay loop muted playsInline preload="auto" aria-hidden="true"/>
   </button>
   <div className="mobius-live-status"><i/>{busy?'THINKING':speaking?'SPEAKING':listening?'LISTENING':status}</div>
   <p className="mobius-guidance">{busy?'Working through your request…':speaking?'Mobius is replying.':listening?'I’m listening. Tell me what you want to accomplish.':'Tap the cursor to speak'}</p>
  </div>
  {(transcript||reply)&&<div className="mobius-caption" aria-live="polite">
   {transcript&&<p><span>YOU</span>{transcript}</p>}
   {reply&&<p><span>AGENTX</span>{reply}</p>}
  </div>}
  {pendingPlan&&<MobiusActionApproval plan={pendingPlan} originalPrompt={pendingPlan.originalPrompt} getAuthToken={getAuthToken} onComplete={finishPlan} onNextPlan={continuePlan} onCancel={cancelPlan}/>}
  <div className="mobius-minimal-actions">
   <button type="button" onClick={toggle} aria-label={listening?'Stop listening':'Start listening'}>{listening?<MicOff size={16}/>:<Mic size={16}/>}<span>{listening?'Stop':'Speak'}</span></button>
   <button type="button" className={handsFree?'hands-free-active':''} onClick={toggleHandsFree} aria-pressed={handsFree}><span>{handsFree?'Hands-free ON':'Hands-free mode'}</span></button>
   <span>Hands-free listens only while enabled. Say “Hey Mobius” before a command.</span>
  </div>
  <section className="mobius-task-memory" aria-label="Mobius task memory">
   <div className="mobius-memory-heading"><div><span>PERSONAL TASK MEMORY</span><h2>Recent work</h2><p>Private to your signed-in HELIX account, with an on-device fallback.</p></div><span>{tasks.length} saved</span></div>
   {tasks.length===0?<p className="mobius-memory-empty">Your Mobius tasks will appear here as you work.</p>:<div className="mobius-memory-list">{tasks.slice(0,12).map(task=><article className="mobius-memory-item" key={task.id}><div><strong>{task.title}</strong><p>{task.reply||task.prompt}</p><small>{new Date(task.updatedAt).toLocaleString()} · {task.status.replace('_',' ')}</small></div><button type="button" onClick={()=>{setTasks(current=>current.filter(item=>item.id!==task.id));void deleteMobiusTask(task.id)}} aria-label={'Delete task '+task.title}>×</button></article>)}</div>}
  </section>
  <MobiusEngineeringPanel notify={notify}/>
 </section>;
}
