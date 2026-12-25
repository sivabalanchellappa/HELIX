import React,{useCallback,useEffect,useRef,useState} from 'react';
import {Mic,MicOff,LoaderCircle} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import './MobiusCursor.css';

const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;

export default function MobiusControl({getAuthToken,notify=()=>{},onNavigate=()=>{}}){
 const [listening,setListening]=useState(false);
 const [speaking,setSpeaking]=useState(false);
 const [busy,setBusy]=useState(false);
 const [status,setStatus]=useState('READY');
 const [transcript,setTranscript]=useState('');
 const [reply,setReply]=useState('');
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
  utterance.voice=voices.find(v=>v.lang?.toLowerCase().startsWith('en')&&/female|samantha|zira|aria|jenny|google.*female/i.test(v.name))||voices.find(v=>v.lang?.toLowerCase().startsWith('en'))||null;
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
   const response=await fetch(apiUrl('/api/chat'),{
    method:'POST',
    headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},
    body:JSON.stringify({messages:[],agent:'AgentX',mode:'balanced',prompt:text})
   });
   const raw=await response.text();
   let data={};
   try{data=raw?JSON.parse(raw):{}}catch{throw new Error(`HELIX returned an invalid response (HTTP ${response.status}).`)}
   if(!response.ok)throw new Error(data.error||`AgentX request failed (HTTP ${response.status}).`);
   const answer=String(data.answer||'AgentX could not produce a response. Please try again.');
   setReply(answer);
   if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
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

 return <main className="mobius-cursor-view" aria-label="Mobius voice cursor">
  <div className="mobius-wordmark"><span>HELIX / AMBIENT INTELLIGENCE</span><h1>MOBIUS</h1></div>
  <div className={`mobius-cursor-stage ${listening?'listening':''} ${speaking?'speaking':''} ${busy?'thinking':''}`}>
   <div className="mobius-orbit orbit-a"/><div className="mobius-orbit orbit-b"/><div className="mobius-orbit orbit-c"/>
   <button type="button" className="mobius-cursor-button" onClick={toggle} aria-label={listening?'Stop Mobius listening':'Start Mobius listening'} aria-pressed={listening} disabled={busy}>
    <span className="mobius-cursor-glow"/>
    {busy?<LoaderCircle className="mobius-cursor-icon mobius-spin" size={76}/>:listening||speaking?<Mic className="mobius-cursor-icon" size={76}/>:<svg className="mobius-pointer-icon" viewBox="0 0 180 180" role="img" aria-label="Mobius cursor pointer"><path d="M43 28c-5-2-10 2-9 8l22 112c1 7 10 9 14 3l21-34 38-17c7-3 6-13-1-16L43 28Z" fill="#071629" stroke="#b6efff" strokeWidth="4" strokeLinejoin="round"/><path d="m65 54 49 28-27 12-14 23-8-63Z" fill="#102c48"/></svg>}
   </button>
   <div className="mobius-live-status"><i/>{busy?'THINKING':speaking?'SPEAKING':listening?'LISTENING':status}</div>
   <p className="mobius-guidance">{busy?'Working through your request…':speaking?'Mobius is replying.':listening?'I’m listening. Tell me what you want to accomplish.':'Tap the cursor to speak'}</p>
  </div>
  {(transcript||reply)&&<div className="mobius-caption" aria-live="polite">
   {transcript&&<p><span>YOU</span>{transcript}</p>}
   {reply&&<p><span>AGENTX</span>{reply}</p>}
  </div>}
  <div className="mobius-minimal-actions">
   <button type="button" onClick={toggle} aria-label={listening?'Stop listening':'Start listening'}>{listening?<MicOff size={16}/>:<Mic size={16}/>}<span>{listening?'Stop':'Speak'}</span></button>
   <span>Voice commands are processed through your signed-in HELIX AgentX.</span>
  </div>
 </main>;
}
