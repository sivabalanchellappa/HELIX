import React,{useCallback,useEffect,useRef,useState} from 'react';
import {createPortal} from 'react-dom';

import {apiFetch} from '../lib/apiBase';
import MobiusActionApproval from './MobiusActionApproval';
import MobiusEngineeringPanel from './MobiusEngineeringPanel';
import './MobiusCursor.css';

const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;
const MOBIUS_CORE_SRC = `${import.meta.env.BASE_URL}mobius-core.jpg`;
const MOBIUS_VIDEO_SRC = `${import.meta.env.BASE_URL}mobius.mp4`;

const isAndroidChrome=()=>typeof navigator!=='undefined'&&/Android/i.test(navigator.userAgent)&&/Chrome\//i.test(navigator.userAgent);
const androidCompanionMessage='Chrome on Android cannot load desktop Chrome extensions. Mobius voice and the floating cursor can still work inside HELIX. For device-level actions, open the HELIX Android app and enable Helix Mobius Control in Android Settings → Accessibility.';

function sendMobiusBrowserCommand(command,timeoutMs=1800){
 return new Promise(resolve=>{
  if(isAndroidChrome()){resolve({ok:false,error:androidCompanionMessage});return}
  if(typeof window==='undefined'||typeof window.postMessage!=='function'){resolve({ok:false,error:'Browser extension bridge is unavailable in this environment.'});return}
  const requestId='mobius-'+Date.now()+'-'+Math.random().toString(36).slice(2);
  let settled=false;
  const finish=result=>{if(settled)return;settled=true;window.clearTimeout(timer);window.removeEventListener('message',onMessage);resolve(result||{ok:false,error:'Mobius extension returned no result.'})};
  const onMessage=event=>{
   if(event.source!==window||event.origin!==window.location.origin)return;
   const data=event.data;
   if(data?.source==='helix-mobius-extension'&&data.type==='RESULT'&&data.requestId===requestId)finish(data.result);
  };
  const timer=window.setTimeout(()=>finish({ok:false,error:'Mobius browser extension did not respond. Install and enable the HELIX Mobius extension, then reload this tab.'}),timeoutMs);
  window.addEventListener('message',onMessage);
  window.postMessage({source:'helix-mobius-page',type:'COMMAND',requestId,command},window.location.origin);
 });
}

export default function MobiusControl({getAuthToken,notify=()=>{},onNavigate=()=>{},autoStart=false,activationRequest=0,displayName='there',cursorOnly=false,voiceProfile='male'}){
 const [listening,setListening]=useState(false);
 const [speaking,setSpeaking]=useState(false);
 const [videoFailed,setVideoFailed]=useState(false);
 const [busy,setBusy]=useState(false);
 const [status,setStatus]=useState('READY');
 const [transcript,setTranscript]=useState('');
 const [reply,setReply]=useState('');
 const [pendingPlan,setPendingPlan]=useState(null);
 const resumeAfterPlanRef=useRef(false);
 const recognitionRef=useRef(null);
 const listeningRef=useRef(false);
 const processingRef=useRef(false);
 const busyRef=useRef(false);
 const restartTimerRef=useRef(null);
 const submitRef=useRef(null);
 const [cursorPosition,setCursorPosition]=useState(()=>{try{return JSON.parse(localStorage.getItem('helix.mobius.cursor-position.v1')||'null')}catch{return null}});
 const cursorDragRef=useRef(null),cursorStageRef=useRef(null),cursorFrameRef=useRef(null),cursorMovedRef=useRef(false);
 const beginCursorDrag=event=>{if(event.button!==undefined&&event.button!==0)return;cursorMovedRef.current=false;cursorDragRef.current={x:event.clientX,y:event.clientY,left:cursorPosition?.left??Math.max(8,window.innerWidth-88),top:cursorPosition?.top??Math.max(70,window.innerHeight-100),dx:0,dy:0};cursorStageRef.current?.style.setProperty('--mobius-drag-transform','translate3d(0,0,0)');event.currentTarget.setPointerCapture?.(event.pointerId)};
 const moveCursorDrag=event=>{const drag=cursorDragRef.current;if(!drag)return;const dx=event.clientX-drag.x,dy=event.clientY-drag.y;if(Math.abs(dx)+Math.abs(dy)>3)cursorMovedRef.current=true;if(!cursorMovedRef.current)return;drag.dx=dx;drag.dy=dy;if(cursorFrameRef.current!==null)return;cursorFrameRef.current=requestAnimationFrame(()=>{cursorFrameRef.current=null;cursorStageRef.current?.style.setProperty('--mobius-drag-transform','translate3d('+drag.dx+'px,'+drag.dy+'px,0)')})};
 const endCursorDrag=()=>{const drag=cursorDragRef.current;if(!drag)return;if(cursorFrameRef.current!==null){cancelAnimationFrame(cursorFrameRef.current);cursorFrameRef.current=null}if(cursorMovedRef.current){const next={left:Math.max(8,Math.min(window.innerWidth-78,drag.left+drag.dx)),top:Math.max(70,Math.min(window.innerHeight-78,drag.top+drag.dy))};setCursorPosition(next);try{localStorage.setItem('helix.mobius.cursor-position.v1',JSON.stringify(next))}catch{}}cursorStageRef.current?.style.setProperty('--mobius-drag-transform','translate3d(0,0,0)');cursorDragRef.current=null};


 const restart=useCallback(()=>{
  if(!listeningRef.current||processingRef.current||!recognitionRef.current)return;
  clearTimeout(restartTimerRef.current);
  restartTimerRef.current=window.setTimeout(()=>{try{recognitionRef.current?.start()}catch{}},260);
 },[]);

 const stop=useCallback(()=>{
  listeningRef.current=false;
  clearTimeout(restartTimerRef.current);
  try{recognitionRef.current?.stop()}catch{}
  setListening(false);
  setStatus('READY');
 },[]);

 const toFriendlySpeech=useCallback(value=>{
  return String(value??'')
   .replace(/```[\s\S]*?```/g,' code example omitted ')
   .replace(/!\[([^\]]*)\]\([^)]*\)/g,'$1')
   .replace(/\[([^\]]+)\]\([^)]*\)/g,'$1')
   .replace(/<[^>]*>/g,' ')
   .replace(/^\s{0,3}#{1,6}\s*/gm,'')
   .replace(/^\s*[-*+]\s+/gm,'')
   .replace(/^\s*\d+[.)]\s+/gm,'')
   .replace(/https?:\/\/\S+/g,' link ')
   .replace(/([*_~`])/g,'')
   .replace(/[#+=|\\<>^]/g,' ')
   .replace(/&amp;/gi,' and ')
   .replace(/&nbsp;/gi,' ')
   .replace(/\s+/g,' ')
   .trim();
 },[]);

 const speak=useCallback((text,onComplete)=>{
  if(!('speechSynthesis'in window)||typeof SpeechSynthesisUtterance==='undefined'){
   processingRef.current=false;
   setSpeaking(false);
   setStatus('READY');
   if(listeningRef.current)restart();
   onComplete?.();
   return;
  }
  window.speechSynthesis.cancel();
  const spokenText=toFriendlySpeech(text);\n  if(!spokenText){processingRef.current=false;setSpeaking(false);if(listeningRef.current)restart();onComplete?.();return;}\n  const utterance=new SpeechSynthesisUtterance(spokenText);
  utterance.lang='en-IN';
  utterance.rate=1.1;
  utterance.pitch=1;
  const voices=window.speechSynthesis.getVoices();
  const hints=voiceProfile==='female'?/female|samantha|zira|aria|jenny|susan|karen|google.*female/i:voiceProfile==='male'?/male|daniel|david|guy|mark|alex|google.*male/i:null;
  utterance.voice=(hints?voices.find(v=>v.lang?.toLowerCase().startsWith('en')&&hints.test(v.name)):null)||voices.find(v=>v.lang?.toLowerCase().startsWith('en'))||null;
  utterance.onstart=()=>{setSpeaking(true);setStatus('SPEAKING')};
  utterance.onend=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restart();else setStatus('READY');onComplete?.()};
  utterance.onerror=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restart();else setStatus('READY');onComplete?.()};
  window.speechSynthesis.speak(utterance);
 },[restart,voiceProfile,toFriendlySpeech]);

 const submit=useCallback(async(raw,fromVoice=true)=>{
  const text=String(raw||'').trim();
  if(!text||busyRef.current)return;
  const q=text.toLowerCase();
  const websiteMatch=q.match(/^(?:open|go to|launch) (youtube|youtube music|whatsapp|instagram)$/i);
  if(websiteMatch){
   const name=websiteMatch[1].toLowerCase();
   const target=name==='youtube music'?'https://music.youtube.com/':name==='youtube'?'https://www.youtube.com/':name==='whatsapp'?'https://web.whatsapp.com/':'https://www.instagram.com/';
   setBusy(true);busyRef.current=true;setStatus('EXECUTING');
   try{
    if(isAndroidChrome()){const opened=window.open(target,'_blank','noopener,noreferrer');if(!opened)window.location.assign(target);}else{const result=await sendMobiusBrowserCommand({type:'open-url',url:target});if(!result.ok)throw new Error(result.error||'Could not open the requested website.');}
    const answer=isAndroidChrome()?'Opening '+(name==='youtube music'?'YouTube Music':name[0].toUpperCase()+name.slice(1))+' in a new tab. Android Chrome does not support the desktop Mobius extension; use the HELIX Android app for supported device-level controls.':'Opening '+(name==='youtube music'?'YouTube Music':name[0].toUpperCase()+name.slice(1))+' in a new tab. Enable Mobius for that site from the extension menu to control it.';
    setReply(answer);if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }catch(error){const message=error.message||'Could not open that website.';setReply(message);setStatus('ERROR');processingRef.current=false;if(fromVoice)speak(message)}
   finally{busyRef.current=false;setBusy(false)}
   return;
  }
  if(/^(?:turn off|disable|deactivate|close) mobius(?: cursor)?$/i.test(q)){stop();setReply('Mobius cursor deactivated.');setStatus('READY');return;}
  if(/^(stop listening|stop mobius|stop)$/i.test(q)){
   stop();setReply('Listening has stopped. Tap the cursor whenever you are ready.');processingRef.current=false;return;
  }
  const desktop=typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
  const browserCommand=(()=>{const scroll=q.match(/^(?:browser )?scroll (up|down)$/);if(scroll)return {type:'scroll',direction:scroll[1]};const point=q.match(/^(?:browser )?(?:move|put) (?:the )?(?:cursor|pointer) to (center|top left|top right|bottom left|bottom right)$/);if(point){const positions={'center':[.5,.5],'top left':[.05,.05],'top right':[.95,.05],'bottom left':[.05,.95],'bottom right':[.95,.95]};return {type:'move',x:positions[point[1]][0],y:positions[point[1]][1]}}const click=q.match(/^(?:browser )?click (?:the )?(?:button|link) (?:named |labelled |labeled )?(.+)$/)||q.match(/^browser click (.+)$/);if(click)return {type:'click-text',text:click[1].trim()};const type=q.match(/^(?:browser )?type (.+)$/);if(type)return {type:'type-text',text:type[1]};return null})();
  if(browserCommand&&!desktop?.available){
   setBusy(true);busyRef.current=true;setStatus('EXECUTING');
   try{
    if(isAndroidChrome()){
     const action=browserCommand.type==='scroll'?(browserCommand.direction==='up'?'scroll_up':'scroll_down'):null;
     if(!action)throw new Error('This browser action needs desktop extension support. Android companion currently supports user-approved device scroll actions and Android system navigation only.');
     const requestId='mobius-'+Date.now()+'-'+Math.random().toString(36).slice(2,10);
     window.location.href='helix://mobius/action?action='+encodeURIComponent(action)+'&requestId='+encodeURIComponent(requestId);
     const answer='Request sent to the HELIX Android app. Review and approve it there; Mobius never performs device actions without your confirmation.';
     setReply(answer);if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
    }else{
     const result=await sendMobiusBrowserCommand(browserCommand);if(!result.ok)throw new Error(result.error||'Browser action failed.');
     const answer=result.message||'Browser action completed.';setReply(answer);if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
    }
   }
   catch(error){const message=error.message||'Browser action failed.';setReply(message);setStatus('ERROR');processingRef.current=false;if(fromVoice)speak(message)}
   finally{busyRef.current=false;setBusy(false)}
   return;
  }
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
   const response=await apiFetch('/api/mobius/plan',{
    method:'POST',
    headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},
    body:JSON.stringify({mode:'fast',prompt:text,responseStyle:{tone:'friendly',length:'short',language:'simple',speakFormatting:false,avoidReadingMarkdownSymbols:true},environment:{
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

 useEffect(()=>{if(!activationRequest)return;const greeting="I'm Mobius. How can I help you, "+displayName+'?';setReply(greeting);speak(greeting,()=>start());},[activationRequest,displayName,speak,start]);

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

 if(cursorOnly)return typeof document!=='undefined'?createPortal(<div className="mobius-cursor-view mobius-cursor-only" aria-label="Mobius cursor">
  <div ref={cursorStageRef} className={`mobius-cursor-stage ${listening?'listening':''} ${speaking?'speaking':''} ${busy?'thinking':''} ${videoFailed?'video-failed':''}`} style={{left:cursorPosition?.left??"calc(100vw - 94px)",top:cursorPosition?.top??"calc(100dvh - 104px)",right:"auto",bottom:"auto",transform:"var(--mobius-drag-transform, translate3d(0,0,0))"}}>
   <button type="button" className="mobius-cursor-button" onPointerDown={beginCursorDrag} onPointerMove={moveCursorDrag} onPointerUp={endCursorDrag} onPointerCancel={endCursorDrag} onClick={event=>{if(cursorMovedRef.current){event.preventDefault();cursorMovedRef.current=false;return}toggle()}} aria-label={listening?'Mobius listening. Tap to stop listening':busy?'Mobius is processing your request':speaking?'Mobius is replying':'Activate Mobius voice'} title={listening?'Listening':busy?'Automating your request':speaking?'Replying':'Tap to activate Mobius'} data-state={busy?'automation':speaking?'replying':listening?'listening':'ready'} aria-pressed={listening} disabled={busy}>
    <span className="mobius-cursor-glow"/><span className="mobius-nebula-dust" aria-hidden="true"/><span className="mobius-cosmic-core" aria-hidden="true"/><span className="mobius-core-fallback" aria-hidden="true">M</span>
    <img className="mobius-core-image" src={MOBIUS_CORE_SRC} alt="" decoding="async" onError={event=>{event.currentTarget.style.display='none'}}/><video className="mobius-core-video" autoPlay muted loop playsInline preload="metadata" poster={MOBIUS_CORE_SRC} aria-hidden="true" onError={()=>setVideoFailed(true)}><source src={MOBIUS_VIDEO_SRC} type="video/mp4"/></video>
   </button>
   {isAndroidChrome()&&<div className="mobius-android-companion-notice" role="status"><b>ANDROID COMPANION MODE</b><span>Desktop extension not supported in Android Chrome.</span><small>Use the HELIX Android app for supported device controls. The companion is not connected to this browser tab.</small></div>}
   {(busy||reply||transcript)&&<div className="mobius-cursor-activity" role="status" aria-live="polite"><div className="mobius-cursor-activity-head"><span><i className="mobius-live-indicator"/> MOBIUS / LIVE INTELLIGENCE</span><b>{status}</b></div><div className={`mobius-audio-spectrum ${listening?"is-listening":speaking?"is-speaking":busy?"is-thinking":""}`} aria-hidden="true">{Array.from({length:24},(_,i)=><i key={i} style={{"--bar":(i*7%11)+5}}/>)}</div>{transcript&&<p><small>VOICE INPUT</small>{transcript}</p>}{reply&&<p><small>HELIX RESPONSE</small>{reply}</p>}</div>}
  </div>
  {pendingPlan&&<MobiusActionApproval plan={pendingPlan} originalPrompt={pendingPlan.originalPrompt} getAuthToken={getAuthToken} onComplete={finishPlan} onNextPlan={continuePlan} onCancel={cancelPlan}/>}
 </div>,document.body):null;
 return <section className="mobius-cursor-view" aria-label="Mobius voice cursor">
  <div className="mobius-wordmark"><span>HELIX / AMBIENT INTELLIGENCE</span><h1>MOBIUS</h1></div>
  <div className={`mobius-cursor-stage ${listening?'listening':''} ${speaking?'speaking':''} ${busy?'thinking':''}`}>
   <div className="mobius-orbit orbit-a"/><div className="mobius-orbit orbit-b"/><div className="mobius-orbit orbit-c"/>
   <button type="button" className="mobius-cursor-button" onClick={toggle} aria-label={listening?'Stop Mobius listening':'Start Mobius listening'} aria-pressed={listening} disabled={busy}>
    <span className="mobius-cursor-glow"/><span className="mobius-nebula-dust" aria-hidden="true"/><span className="mobius-cosmic-core" aria-hidden="true"/>
    <img className="mobius-core-image" src={MOBIUS_CORE_SRC} loading="eager" decoding="async" alt="" onError={event=>{event.currentTarget.style.display="none"}}/><video className="mobius-core-video" autoPlay muted loop playsInline preload="metadata" poster={MOBIUS_CORE_SRC} aria-hidden="true" onError={()=>setVideoFailed(true)}><source src={MOBIUS_VIDEO_SRC} type="video/mp4"/></video>
   </button>
  </div>
  {pendingPlan&&<MobiusActionApproval plan={pendingPlan} originalPrompt={pendingPlan.originalPrompt} getAuthToken={getAuthToken} onComplete={finishPlan} onNextPlan={continuePlan} onCancel={cancelPlan}/>}
  <MobiusEngineeringPanel notify={notify}/>
 </section>;
}
