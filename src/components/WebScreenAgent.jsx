import React,{useEffect,useRef,useState} from 'react';
import {Eye,MonitorUp,RefreshCw,ScreenShare,ShieldCheck,Square,UploadCloud} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import './WebScreenAgent.css';

export default function WebScreenAgent({getAuthToken}){
 const videoRef=useRef(null),streamRef=useRef(null);
 const [sharing,setSharing]=useState(false),[busy,setBusy]=useState(false),[prompt,setPrompt]=useState('Describe the screen, identify the current page and suggest the next useful step.'),[answer,setAnswer]=useState('Share a browser tab, window, or screen, then request an analysis.'),[error,setError]=useState('');
 const stopShare=()=>{
  streamRef.current?.getTracks().forEach(track=>track.stop());
  streamRef.current=null;
  if(videoRef.current)videoRef.current.srcObject=null;
  setSharing(false);
 };
 useEffect(()=>()=>{streamRef.current?.getTracks().forEach(track=>track.stop())},[]);
 const startShare=async()=>{
  setError('');
  try{
   if(!navigator.mediaDevices?.getDisplayMedia)throw new Error('Screen sharing is unavailable in this browser. Use the latest Chrome or Edge over HTTPS.');
   const stream=await navigator.mediaDevices.getDisplayMedia({video:{frameRate:{ideal:8,max:12}},audio:false});
   streamRef.current=stream;
   const track=stream.getVideoTracks()[0];
   track.addEventListener('ended',()=>{streamRef.current=null;setSharing(false);if(videoRef.current)videoRef.current.srcObject=null},{once:true});
   if(videoRef.current){videoRef.current.srcObject=stream;await videoRef.current.play()}
   setSharing(true);
   setAnswer('Screen shared. Nothing is uploaded until you press Analyze shared screen.');
  }catch(e){setError(e.message||'Could not start screen sharing.')}
 };
 useEffect(()=>{
  const onAnalyze=()=>{if(sharing)analyze();else setError('Press Share screen first. Browser permission must be granted by you.')};
  const onStop=()=>stopShare();
  window.addEventListener('hitler:analyze-screen',onAnalyze);
  window.addEventListener('hitler:stop-screen-share',onStop);
  return()=>{window.removeEventListener('hitler:analyze-screen',onAnalyze);window.removeEventListener('hitler:stop-screen-share',onStop)};
 },[sharing,prompt,getAuthToken]);
 const analyze=async()=>{
  if(!sharing||!videoRef.current)return;
  setBusy(true);setError('');setAnswer('Capturing one frame and sending it for visual analysis…');
  try{
   const video=videoRef.current;
   if(video.readyState<2)throw new Error('The shared screen is not ready yet. Wait a moment and retry.');
   const scale=Math.min(1,1280/video.videoWidth);
   const canvas=document.createElement('canvas');
   canvas.width=Math.max(1,Math.round(video.videoWidth*scale));
   canvas.height=Math.max(1,Math.round(video.videoHeight*scale));
   const ctx=canvas.getContext('2d',{alpha:false});
   ctx.drawImage(video,0,0,canvas.width,canvas.height);
   const dataUrl=canvas.toDataURL('image/jpeg',0.76);
   const imageBase64=dataUrl.split(',')[1];
   const token=await getAuthToken?.();
   if(!token)throw new Error('Sign in again to use secure screen analysis.');
   const response=await fetch(apiUrl('/api/vision'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({imageBase64,mimeType:'image/jpeg',prompt})});
   const raw=await response.text();let data;
   try{data=raw?JSON.parse(raw):{}}catch{throw new Error(`The vision API returned an invalid response (HTTP ${response.status}).`)}
   if(!response.ok)throw new Error(data.error||`Screen analysis failed (HTTP ${response.status}).`);
   setAnswer(data.answer||'No analysis was returned.');
  }catch(e){setError(e.message||'Screen analysis failed.');setAnswer('Please check your connection and try again.')}
  finally{setBusy(false)}
 };
 return <section className="skydive-panel web-screen-panel">
  <div className="skydive-panel-head"><div><span className="section-kicker">03 / BROWSER SCREEN VISION</span><h2>See what I see</h2></div><span className={`skydive-chip ${sharing?'web-screen-live':''}`}><i/> {sharing?'SCREEN SHARED':'USER CONTROLLED'}</span></div>
  <p className="web-screen-description">Share a tab, app window, or screen using your browser's permission prompt. HITLER AI analyzes a single frame only when you ask.</p>
  <div className="web-screen-preview">
   <video ref={videoRef} autoPlay muted playsInline style={{display:sharing?'block':'none'}}/>{!sharing&&<div><MonitorUp size={34}/><b>No screen shared</b><small>Choose what to share. You can stop sharing at any time.</small></div>}
  </div>
  <div className="web-screen-actions">
   {!sharing?<button className="skydive-primary" onClick={startShare}><ScreenShare size={15}/> Share screen</button>:<><button className="skydive-secondary" onClick={analyze} disabled={busy}><Eye size={15}/>{busy?'Analyzing…':'Analyze shared screen'}</button><button className="skydive-stop" onClick={stopShare}><Square size={14}/> Stop sharing</button></>}
  </div>
  <label className="web-screen-label" htmlFor="web-screen-prompt">WHAT SHOULD JARVIS LOOK FOR?</label>
  <textarea id="web-screen-prompt" className="web-screen-prompt" value={prompt} onChange={e=>setPrompt(e.target.value)} maxLength={1200}/>
  {error&&<div className="skydive-error">{error}</div>}
  <div className="web-screen-answer"><div><Eye size={14}/> VISUAL ANALYSIS</div><p>{answer}</p></div>
  <div className="web-screen-privacy"><ShieldCheck size={16}/><span>Privacy: screen sharing starts only after your browser permission. No video is continuously uploaded. Only the still frame you request is sent to your configured AI provider through the authenticated HITLER AI server. Stop sharing when finished.</span></div>
 </section>;
}
