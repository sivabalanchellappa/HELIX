import React,{useCallback,useEffect,useRef,useState} from 'react';
import {Mic,MicOff} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import MobiusActionApproval from './MobiusActionApproval';
import MobiusEngineeringPanel from './MobiusEngineeringPanel';
import './MobiusCursor.css';

const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;
const MOBIUS_CORE_SRC = `${import.meta.env.BASE_URL}mobius-core.jpg`;
const MOBIUS_VIDEO_SRC = `${import.meta.env.BASE_URL}mobius.mp4`;

export default function MobiusControl({getAuthToken,notify=()=>{},onNavigate=()=>{},autoStart=false}){
 const [listening,setListening]=useState(false);
 const [speaking,setSpeaking]=useState(false);
 const [videoFailed,setVideoFailed]=useState(false);
 const [busy,setBusy]=useState(false);
 const [status,setStatus]=useState('READY');
 const [transcript,setTranscript]=useState('');
 const [reply,setReply]=useState('');
 const [pendingPlan,setPendingPlan]=useState(null);
 const [taskHistory,setTaskHistory]=useState(()=>{try{return JSON.parse(localStorage.getItem('helix.mobius.history.v1')||'[]').slice(0,25)}catch{return []}});
 const resumeAfterPlanRef=useRef(false);
 const recognitionRef=useRef(null);
 const listeningRef=useRef(false);
 const processingRef=useRef(false);
 const busyRef=useRef(false);
 const restartTimerRef=useRef(null);
 const submitRef=useRef(null);

 useEffect(()=>{const refreshHistory=()=>{try{setTaskHistory(JSON.parse(localStorage.getItem('helix.mobius.history.v1')||'[]').slice(0,25))}catch{setTaskHistory([])}};window.addEventListener('helix:mobius-history',refreshHistory);return()=>window.removeEventListener('helix:mobius-history',refreshHistory)},[]);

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
    setReply(answer);if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }catch(error){
    const message=error.message||'The desktop action could not be completed.';
    setReply(message);setStatus('ERROR');processingRef.current=false;if(fromVoice)speak(message);
   }finally{busyRef.current=false;setBusy(false);if(!fromVoice&&listeningRef.current)restart()}
   return;
  }
  const destinations=[['work studio','Work Studio'],['discover','Discover'],['remote desktop','Remote Desktop'],['global shield','Global Shield'],['agentx','AGENTX']];
  const destination=destinations.find(([phrase])=>q===`open ${phrase}`||q===`go to ${phrase}`);
  if(destination){
   onNavigate(destination[1]);
   const answer=`Opening ${destination[1]}.`;
   setReply(answer);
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
    if(fromVoice){resumeAfterPlanRef.current=!!listeningRef.current;listeningRef.current=false;setListening(false);speak('I prepared '+data.actions.length+' actions. Review and approve them before I execute.')}
    else{processingRef.current=false;setStatus('READY')}
   }else{
    const answer=String(data.message||'Mobius could not produce a response. Please try again.');
    setReply(answer);
    if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }
  }catch(error){
   const message=error.message||'Mobius could not complete that request.';
   setReply(message);setStatus('ERROR');processingRef.current=false;
   if(fromVoice)speak(message);
  }finally{
   busyRef.current=false;setBusy(false);
   if(!fromVoice&&listeningRef.current)restart();
  }
 },[getAuthToken,onNavigate,speak,stop,restart]);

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
 },[notify,restart]);

 useEffect(()=>{if(!autoStart)return;const timer=window.setTimeout(()=>start(),350);return()=>window.clearTimeout(timer)},[autoStart,start]);

 const finishPlan=summary=>{
  setPendingPlan(null);setReply(summary);processingRef.current=false;setStatus('READY');
  if(resumeAfterPlanRef.current){resumeAfterPlanRef.current=false;listeningRef.current=true;setListening(true);speak(summary)}
 };
 const continuePlan=nextPlan=>{
  setPendingPlan(nextPlan);setReply('The next engineering step is ready for your approval.');setStatus('READY');
  if(resumeAfterPlanRef.current)speak('The next step is ready. Review and approve it when you are ready.');
 };
 const cancelPlan=()=>{
  setPendingPlan(null);setReply('The action plan was cancelled.');processingRef.current=false;setStatus('READY');
  if(resumeAfterPlanRef.current){resumeAfterPlanRef.current=false;listeningRef.current=true;setListening(true);speak('The action plan was cancelled.')}
 };
 const toggle=()=>listeningRef.current?stop():start();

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
    <span className="mobius-cursor-glow"/><span className="mobius-nebula-dust" aria-hidden="true"/><span className="mobius-cosmic-core" aria-hidden="true"/>
    {!videoFailed?<video className="mobius-core-video" autoPlay muted loop playsInline preload="auto" poster={MOBIUS_CORE_SRC} aria-hidden="true" onError={()=>setVideoFailed(true)}><source src={MOBIUS_VIDEO_SRC} type="video/mp4"/></video>:<img className="mobius-core-image" src={MOBIUS_CORE_SRC} loading="eager" decoding="async" alt="" onError={event=>{event.currentTarget.style.display="none"}}/>}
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
   <span>Voice commands are processed through your signed-in HELIX AgentX.</span>
  </div>
  <section className="mobius-task-history" aria-label="Mobius task history"><div className="mobius-task-history-heading"><div><span>LOCAL ACTIVITY</span><h2>Task history</h2></div><small>{taskHistory.length}/25 saved runs</small></div>{taskHistory.length===0?<p>Your approved Mobius runs will appear here.</p>:taskHistory.slice(0,8).map(item=><article key={item.id}><div><b>{item.request}</b><span className={'mobius-history-status '+item.status}>{String(item.status||'running').replace('_',' ')}</span></div><div className="mobius-history-track"><i style={{width:(item.progress||0)+'%'}}/></div><small>{item.steps?.length||0} steps · {new Date(item.startedAt).toLocaleString()}</small></article>)}</section>
  <MobiusEngineeringPanel notify={notify}/>
 </section>;
}
