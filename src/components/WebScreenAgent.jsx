import React,{useEffect,useRef,useState} from 'react';
import {AlertCircle,Eye,ImagePlus,MonitorUp,ScreenShare,ShieldCheck,Square,UploadCloud} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';
import './WebScreenAgent.css';

const MAX_IMAGE_BYTES=12*1024*1024;
const MAX_IMAGE_EDGE=1600;

export default function WebScreenAgent({getAuthToken}){
 const videoRef=useRef(null),streamRef=useRef(null),fileInputRef=useRef(null);
 const [sharing,setSharing]=useState(false),[busy,setBusy]=useState(false),[prompt,setPrompt]=useState('Describe the screen, identify the current page and suggest the next useful step.'),[answer,setAnswer]=useState('Share a screen or upload a screenshot, then request a visual analysis.'),[error,setError]=useState('');
 const canShareScreen=typeof window!=='undefined'&&window.isSecureContext&&Boolean(navigator.mediaDevices?.getDisplayMedia);

 const stopShare=()=>{
  streamRef.current?.getTracks().forEach(track=>track.stop());
  streamRef.current=null;
  if(videoRef.current)videoRef.current.srcObject=null;
  setSharing(false);
 };
 useEffect(()=>()=>{streamRef.current?.getTracks().forEach(track=>track.stop())},[]);

 const submitImage=async(imageBase64,mimeType='image/jpeg',sourceLabel='shared screen')=>{
  if(!imageBase64||imageBase64.length>5_500_000)throw new Error('The compressed screenshot is still too large for the vision endpoint. Crop it or choose a smaller screenshot.');
  if(!getAuthToken)throw new Error('Sign in to use secure visual analysis.');
  const token=await getAuthToken();
  if(!token)throw new Error('Your sign-in session is missing or expired. Sign in again, then retry.');
  const response=await fetch(apiUrl('/api/vision'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({imageBase64,mimeType,prompt})});
  const raw=await response.text();let data;
  try{data=raw?JSON.parse(raw):{}}catch{throw new Error(`The vision backend returned invalid JSON (HTTP ${response.status}). Check the configured API base URL and backend logs.`)}
  if(!response.ok){
   if(response.status===503&&/No vision-capable AI provider/i.test(data.error||''))throw new Error('No vision-capable provider is configured. Your current Qwen text endpoint cannot analyze images by itself. Configure a server-side vision model (for example Gemini or a vision-capable OpenRouter model).');
   throw new Error(data.error||`Visual analysis failed (HTTP ${response.status}).`);
  }
  setAnswer(data.answer||'The vision provider returned no analysis.');
 };

 const startShare=async()=>{
  setError('');
  try{
   if(!canShareScreen)throw new Error('This browser/device does not expose screen sharing. Upload a screenshot instead, or use desktop Chrome/Edge over HTTPS.');
   const stream=await navigator.mediaDevices.getDisplayMedia({video:{frameRate:{ideal:5,max:8}},audio:false});
   streamRef.current=stream;
   const track=stream.getVideoTracks()[0];
   track.addEventListener('ended',()=>{streamRef.current=null;setSharing(false);if(videoRef.current)videoRef.current.srcObject=null},{once:true});
   if(videoRef.current){videoRef.current.srcObject=stream;await videoRef.current.play()}
   setSharing(true);
   setAnswer('Screen shared. Nothing is uploaded until you press Analyze shared screen.');
  }catch(e){setError(e.name==='NotAllowedError'?'Screen sharing was cancelled or blocked. Grant permission in the browser prompt, or upload a screenshot.':e.message||'Could not start screen sharing.');}
 };

 const captureScreenFrame=async()=>{
  if(!sharing||!videoRef.current)throw new Error('Share a screen first.');
  const video=videoRef.current;
  if(video.readyState<2||!video.videoWidth||!video.videoHeight)throw new Error('The shared screen is not ready yet. Wait a moment and retry.');
  const scale=Math.min(1,MAX_IMAGE_EDGE/video.videoWidth);
  const canvas=document.createElement('canvas');
  canvas.width=Math.max(1,Math.round(video.videoWidth*scale));
  canvas.height=Math.max(1,Math.round(video.videoHeight*scale));
  const ctx=canvas.getContext('2d',{alpha:false});
  if(!ctx)throw new Error('This browser could not prepare the screen image.');
  ctx.drawImage(video,0,0,canvas.width,canvas.height);
  return canvas.toDataURL('image/jpeg',0.78).split(',')[1];
 };

 const analyze=async()=>{
  if(busy)return;
  setBusy(true);setError('');setAnswer('Capturing one frame and sending it for visual analysis…');
  try{await submitImage(await captureScreenFrame(),'image/jpeg','shared screen')}
  catch(e){setError(e.message||'Screen analysis failed.');setAnswer('Please check the message above and retry.')}
  finally{setBusy(false)}
 };

 const handleScreenshot=async(event)=>{
  const file=event.target.files?.[0];
  event.target.value='';
  if(!file)return;
  if(!file.type.startsWith('image/')){setError('Choose a PNG, JPEG, or other supported image file.');return}
  if(file.size>MAX_IMAGE_BYTES){setError('This screenshot is larger than 12 MB. Choose a smaller image.');return}
  setBusy(true);setError('');setAnswer('Preparing your screenshot for visual analysis…');
  let objectUrl;
  try{
   objectUrl=URL.createObjectURL(file);
   const image=await new Promise((resolve,reject)=>{const img=new Image();img.onload=()=>resolve(img);img.onerror=()=>reject(new Error('The selected image could not be opened.'));img.src=objectUrl});
   const scale=Math.min(1,MAX_IMAGE_EDGE/Math.max(image.naturalWidth,image.naturalHeight));
   const canvas=document.createElement('canvas');
   canvas.width=Math.max(1,Math.round(image.naturalWidth*scale));
   canvas.height=Math.max(1,Math.round(image.naturalHeight*scale));
   const ctx=canvas.getContext('2d',{alpha:false});
   if(!ctx)throw new Error('This browser could not prepare the selected image.');
   ctx.drawImage(image,0,0,canvas.width,canvas.height);
   const dataUrl=canvas.toDataURL('image/jpeg',0.78);
   await submitImage(dataUrl.split(',')[1],'image/jpeg',file.name);
  }catch(e){setError(e.message||'Screenshot analysis failed.');setAnswer('Please check the message above and retry.')}
  finally{if(objectUrl)URL.revokeObjectURL(objectUrl);setBusy(false)}
 };

 useEffect(()=>{
  const onAnalyze=()=>{if(sharing)analyze();else setError('Share a screen or upload a screenshot first.')};
  const onStop=()=>stopShare();
  window.addEventListener('hitler:analyze-screen',onAnalyze);
  window.addEventListener('hitler:stop-screen-share',onStop);
  return()=>{window.removeEventListener('hitler:analyze-screen',onAnalyze);window.removeEventListener('hitler:stop-screen-share',onStop)};
 },[sharing,prompt,getAuthToken,busy]);

 return <section className="skydive-panel web-screen-panel">
  <div className="skydive-panel-head"><div><span className="section-kicker">03 / BROWSER SCREEN VISION</span><h2>See what I see</h2></div><span className={`skydive-chip ${sharing?'web-screen-live':''}`}><i/> {sharing?'SCREEN SHARED':'USER CONTROLLED'}</span></div>
  <p className="web-screen-description">Share a screen where supported, or upload a screenshot. Only the single image you submit is sent to the authenticated vision endpoint.</p>
  <div className="web-screen-preview">
   <video ref={videoRef} autoPlay muted playsInline style={{display:sharing?'block':'none'}}/>
   {!sharing&&<div><MonitorUp size={34}/><b>No screen shared</b><small>{canShareScreen?'Choose a tab, window, or screen. You can stop sharing at any time.':'Screen sharing is not supported in this browser/device. Upload a screenshot to continue.'}</small></div>}
  </div>
  <div className="web-screen-actions">
   {sharing?<><button className="skydive-secondary" onClick={analyze} disabled={busy}><Eye size={15}/>{busy?'Analyzing…':'Analyze shared screen'}</button><button className="skydive-stop" onClick={stopShare}><Square size={14}/> Stop sharing</button></>:canShareScreen?<button className="skydive-primary" onClick={startShare} disabled={busy}><ScreenShare size={15}/> Share screen</button>:null}
   <button className={sharing?'skydive-secondary':'skydive-primary'} onClick={()=>fileInputRef.current?.click()} disabled={busy}><ImagePlus size={15}/> Upload screenshot</button>
   <input ref={fileInputRef} type="file" accept="image/*" hidden onChange={handleScreenshot}/>
  </div>
  <label className="web-screen-label" htmlFor="web-screen-prompt">WHAT SHOULD JARVIS LOOK FOR?</label>
  <textarea id="web-screen-prompt" className="web-screen-prompt" value={prompt} onChange={e=>setPrompt(e.target.value)} maxLength={1200} disabled={busy}/>
  {error&&<div className="skydive-error" role="alert"><AlertCircle size={15}/>{error}</div>}
  <div className="web-screen-answer"><div><Eye size={14}/> VISUAL ANALYSIS</div><p>{answer}</p></div>
  <div className="web-screen-privacy"><ShieldCheck size={16}/><span>Privacy: screen capture starts only after your permission. No video is continuously uploaded. The selected still image is sent over HTTPS to HITLER AI. Images are resized in your browser before upload. Stop sharing when finished.</span></div>
  <div className="web-screen-privacy"><UploadCloud size={16}/><span>Vision requires a server-configured image-capable model. A text-only Qwen endpoint can answer voice/chat requests but cannot inspect screenshots without a separate vision model.</span></div>
 </section>;
}
