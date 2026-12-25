import React,{useCallback,useEffect,useRef,useState} from 'react';
import {Mic,MicOff,Volume2,VolumeX,ArrowUpRight,ShieldCheck,Command,LoaderCircle} from 'lucide-react';
import FreefallBridge from './FreefallBridge';
import {apiUrl} from '../lib/apiBase';
import './MobiusControl.css';

const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;

export default function MobiusControl({getAuthToken,notify=()=>{},onNavigate=()=>{}}){
 const [listening,setListening]=useState(false),[speaking,setSpeaking]=useState(false),[busy,setBusy]=useState(false),[muted,setMuted]=useState(false);
 const [command,setCommand]=useState(''),[transcript,setTranscript]=useState(''),[reply,setReply]=useState(''),[status,setStatus]=useState('READY');
 const recognitionRef=useRef(null),submitCommandRef=useRef(null),listeningRef=useRef(false),processingRef=useRef(false),busyRef=useRef(false),restartTimerRef=useRef(null);
 useEffect(()=>{busyRef.current=busy},[busy]);
 const restartRecognition=useCallback(()=>{
   if(!listeningRef.current||processingRef.current||!recognitionRef.current)return;
   clearTimeout(restartTimerRef.current);
   restartTimerRef.current=window.setTimeout(()=>{try{recognitionRef.current?.start()}catch{}},450);
 },[]);
 const stopListening=useCallback(()=>{
   listeningRef.current=false;clearTimeout(restartTimerRef.current);
   try{recognitionRef.current?.stop()}catch{}
   setListening(false);setStatus('READY');
 },[]);
 const startListening=useCallback(()=>{
   if(!Speech){setStatus('MICROPHONE NOT SUPPORTED');notify('Voice recognition is unavailable in this browser. Try Chrome or the HELIX desktop app.');return}
   if(listeningRef.current)return;
   try{
     const recognition=new Speech();recognition.lang='en-IN';recognition.continuous=true;recognition.interimResults=true;recognition.maxAlternatives=1;
     recognition.onstart=()=>{setListening(true);setStatus('LISTENING');};
     recognition.onresult=event=>{
       let finalText='';
       for(let i=event.resultIndex;i<event.results.length;i++){
         const phrase=String(event.results[i][0]?.transcript||'').trim();
         if(event.results[i].isFinal&&phrase)finalText+=((finalText?' ':'')+phrase);
         else if(phrase)setTranscript(phrase);
       }
       if(finalText){setTranscript(finalText);setCommand(finalText);processingRef.current=true;try{recognition.stop()}catch{};void submitCommandRef.current?.(finalText,true);}
     };
     recognition.onerror=event=>{
       if(event.error==='not-allowed'||event.error==='service-not-allowed'){listeningRef.current=false;setListening(false);setStatus('MICROPHONE PERMISSION REQUIRED');notify('Allow microphone access for HELIX, then tap the cursor to listen.');}
       else if(event.error!=='no-speech'&&event.error!=='aborted')setStatus('RECONNECTING MICROPHONE');
     };
     recognition.onend=()=>{if(listeningRef.current&&!processingRef.current)restartRecognition();else if(!listeningRef.current){setListening(false);setStatus('READY')}};
     recognitionRef.current=recognition;listeningRef.current=true;recognition.start();setListening(true);setStatus('LISTENING');
   }catch(error){listeningRef.current=false;setListening(false);setStatus('MICROPHONE UNAVAILABLE');notify(error.message||'Could not start microphone.');}
 },[notify,restartRecognition]);
 const speak=useCallback(text=>{
   if(muted||!('speechSynthesis'in window)||typeof SpeechSynthesisUtterance==='undefined'){processingRef.current=false;setSpeaking(false);if(listeningRef.current)restartRecognition();return}
   window.speechSynthesis.cancel();const utterance=new SpeechSynthesisUtterance(text);utterance.lang='en-IN';utterance.rate=1;utterance.pitch=1;
   const voices=window.speechSynthesis.getVoices();utterance.voice=voices.find(v=>v.lang?.toLowerCase().startsWith('en')&&/female|samantha|zira|aria|jenny|google.*female/i.test(v.name))||voices.find(v=>v.lang?.toLowerCase().startsWith('en'))||null;
   utterance.onstart=()=>{setSpeaking(true);setStatus('SPEAKING')};
   utterance.onend=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restartRecognition();else setStatus('READY')};
   utterance.onerror=()=>{setSpeaking(false);processingRef.current=false;if(listeningRef.current)restartRecognition();else setStatus('READY')};
   window.speechSynthesis.speak(utterance);
 },[muted,restartRecognition]);
 const submitCommand=useCallback(async(raw=command,fromVoice=false)=>{
   const text=String(raw||'').trim();if(!text||busyRef.current)return;
   const q=text.toLowerCase();
   if(/^(stop listening|stop mobius|mute voice)$/.test(q)){if(q==='mute voice')setMuted(true);stopListening();setReply(q==='mute voice'?'Voice output muted.':'Listening stopped.');processingRef.current=false;return}
   if(/^(unmute voice)$/.test(q)){setMuted(false);setReply('Voice output enabled.');processingRef.current=false;return}
   const destinations=[['work studio','Work Studio'],['discover','Discover'],['remote desktop','Remote Desktop'],['global shield','Global Shield'],['agentx','AGENTX']];
   const destination=destinations.find(([phrase])=>q===`open ${phrase}`||q===`go to ${phrase}`);
   if(destination){onNavigate(destination[1]);const answer=`Opening ${destination[1]}.`;setReply(answer);if(fromVoice)speak(answer);else processingRef.current=false;return}
   setBusy(true);busyRef.current=true;setStatus('THINKING');setReply('');
   try{
     const token=await getAuthToken?.();if(!token)throw new Error('Your HELIX sign-in session has expired. Sign in again and retry.');
     const response=await fetch(apiUrl('/api/chat'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({messages:[],agent:'AgentX',mode:'balanced',prompt:text})});
     const rawBody=await response.text();let data={};try{data=rawBody?JSON.parse(rawBody):{}}catch{throw new Error(`HELIX returned an invalid response (HTTP ${response.status}).`)}
     if(!response.ok)throw new Error(data.error||`AgentX request failed (HTTP ${response.status}).`);
     const answer=String(data.answer||'AgentX returned an empty response.');setReply(answer);if(fromVoice)speak(answer);else{processingRef.current=false;setStatus('READY')}
   }catch(error){const message=error.message||'AgentX could not complete the request.';setReply(message);processingRef.current=false;setStatus('ERROR');if(fromVoice)speak(message)}
   finally{setBusy(false);busyRef.current=false;if(!fromVoice&&listeningRef.current)restartRecognition()}
 },[command,getAuthToken,onNavigate,stopListening,speak,restartRecognition]);
 submitCommandRef.current=submitCommand;
 useEffect(()=>()=>{listeningRef.current=false;clearTimeout(restartTimerRef.current);try{recognitionRef.current?.stop()}catch{};window.speechSynthesis?.cancel?.()},[]);
 const toggleListening=()=>listeningRef.current?stopListening():startListening();
 const desktop=typeof window!=='undefined'?(window.helixDesktop||window.hitlerDesktop):null;
 return <section className="mobius-console" aria-label="Mobius voice cursor">
   <div className="mobius-console-top"><div><span className="mobius-overline">HELIX / AMBIENT CONTROL</span><h1>MOBIUS</h1><p>Your voice-first cursor for connected workflows.</p></div><span className={desktop?.available?'mobius-connection connected':'mobius-connection'}><i/>{desktop?.available?'DESKTOP LINK AVAILABLE':'VOICE LINK'}</span></div>
   <div className={`mobius-stage ${listening?'is-listening':''} ${speaking?'is-speaking':''} ${busy?'is-thinking':''}`}>
     <div className="mobius-nebula nebula-one"/><div className="mobius-nebula nebula-two"/><div className="mobius-stars"/>
     <button type="button" className="mobius-cursor" onClick={toggleListening} aria-label={listening?'Stop Mobius listening':'Start Mobius listening'} aria-pressed={listening}>
       <span className="mobius-cursor-aura"/><span className="mobius-cursor-aura aura-inner"/>
       <svg viewBox="0 0 180 180" role="img" aria-label="Mobius pointer"><path d="M43 28c-5-2-10 2-9 8l22 112c1 7 10 9 14 3l21-34 38-17c7-3 6-13-1-16L43 28Z" fill="#061326" stroke="#a9e8ff" strokeWidth="4" strokeLinejoin="round"/><path d="m65 54 49 28-27 12-14 23-8-63Z" fill="#0b1b33" opacity=".72"/></svg>
     </button>
     <div className="mobius-stage-status"><span className="mobius-status-dot"/>{busy?'THINKING':speaking?'SPEAKING':listening?'LISTENING':status!=='READY'?status:'TAP THE CURSOR TO SPEAK'}</div>
     <div className="mobius-stage-hint">{listening?'I’m listening. Tell me what you want to do.':speaking?'Mobius is replying.':busy?'Working on your request…':'One cursor. One conversation. Your connected tools.'}</div>
   </div>
   <div className="mobius-command-bar"><label htmlFor="mobius-command">COMMAND</label><div><input id="mobius-command" value={command} onChange={event=>setCommand(event.target.value)} onKeyDown={event=>{if(event.key==='Enter')submitCommand(command,false)}} placeholder="Tell Mobius what you want to accomplish…" disabled={busy}/><button type="button" onClick={()=>submitCommand(command,false)} disabled={busy||!command.trim()}>{busy?<LoaderCircle className="spin" size={17}/>:<ArrowUpRight size={18}/>}<span>Send</span></button></div></div>
   <div className="mobius-conversation" aria-live="polite"><div><span>YOU</span><p>{transcript||'Your voice command will appear here.'}</p></div><div><span>AGENTX · MOBIUS</span><p>{reply||'Your assistant response will appear here.'}</p></div></div>
   <div className="mobius-controls"><button type="button" onClick={()=>setMuted(value=>!value)}>{muted?<VolumeX size={15}/>:<Volume2 size={15}/>} {muted?'Unmute voice':'Mute voice'}</button><button type="button" onClick={()=>{setCommand('');setTranscript('');setReply('');setStatus('READY')}}><Command size={15}/> Clear session</button><span><ShieldCheck size={14}/> Actions require connected tools and permissions</span></div>
   <details className="mobius-automation"><summary>Connected desktop automation <span>{desktop?.freefallAvailable?'DESKTOP COMPANION':'NOT CONNECTED'}</span></summary>
     {desktop?.freefallAvailable?<FreefallBridge notify={notify}/>:<p>Install and open the HELIX desktop companion to connect the local automation bridge. This browser session can listen and reply, but cannot move the operating-system cursor or control other apps by itself.</p>}
   </details>
   <p className="mobius-privacy">Microphone access starts only when you tap the cursor. You can stop listening at any time. Mobius sends spoken commands to the authenticated HELIX AgentX endpoint; device actions remain limited to connected, approved integrations.</p>
 </section>;
}
