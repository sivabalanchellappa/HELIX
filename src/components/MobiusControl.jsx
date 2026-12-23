import React,{useCallback,useEffect,useRef,useState} from 'react';
import {Camera,CameraOff,Hand,Mic,MicOff,MousePointer2,PenLine,Play,Square,Trash2,Volume2,VolumeX,Wifi,WifiOff} from 'lucide-react';
import './MobiusControl.css';
import WebScreenAgent from './WebScreenAgent';
import FreefallBridge from './FreefallBridge';
import {apiUrl} from '../lib/apiBase';

const WASM='https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/wasm';
const MODEL='https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task';
const Speech=typeof window!=='undefined'?(window.SpeechRecognition||window.webkitSpeechRecognition):null;

export default function MobiusControl({getAuthToken,notify=()=>{}}){
 const videoRef=useRef(null),overlayRef=useRef(null),boardRef=useRef(null),streamRef=useRef(null),landmarkerRef=useRef(null),rafRef=useRef(0),lastClickRef=useRef(0),lastPointRef=useRef(null),recognitionRef=useRef(null),drawingRef=useRef(false),desktopMouseRef=useRef(false),lastDesktopMoveRef=useRef(0),desktopControlRef=useRef(false),desktopMoveBusyRef=useRef(false);
 const [voiceAgent,setVoiceAgent]=useState('Jarvis');
 const [camera,setCamera]=useState(false),[loading,setLoading]=useState(false),[cameraError,setCameraError]=useState(''),[tracking,setTracking]=useState(false),[gesture,setGesture]=useState('Show your hand to the camera'),[drawing,setDrawing]=useState(false),[voice,setVoice]=useState(false),[speaking,setSpeaking]=useState(false),[transcript,setTranscript]=useState(''),[reply,setReply]=useState(''),[busy,setBusy]=useState(false),[muted,setMuted]=useState(false),[mode,setMode]=useState('pointer'),[desktopControl,setDesktopControl]=useState(false);
 useEffect(()=>{drawingRef.current=drawing},[drawing]);
 useEffect(()=>{desktopControlRef.current=desktopControl},[desktopControl]);
 useEffect(()=>{if(camera&&videoRef.current&&streamRef.current){videoRef.current.srcObject=streamRef.current;videoRef.current.play().catch(()=>{})}},[camera]);
 const stopCamera=useCallback(()=>{if(desktopMouseRef.current){window.hitlerDesktop?.mouseUp?.().catch(()=>{});desktopMouseRef.current=false}cancelAnimationFrame(rafRef.current);streamRef.current?.getTracks().forEach(t=>t.stop());streamRef.current=null;setCamera(false);setTracking(false);if(videoRef.current)videoRef.current.srcObject=null;landmarkerRef.current?.close?.();landmarkerRef.current=null},[]);
 useEffect(()=>()=>{stopCamera();recognitionRef.current?.stop?.();window.speechSynthesis?.cancel?.()},[stopCamera]);
 const speak=useCallback((text)=>{if(muted)return false;if(!('speechSynthesis'in window)||typeof SpeechSynthesisUtterance==='undefined'){setCameraError('Voice output is not supported by this browser. The text response is still available on screen.');return false}window.speechSynthesis.cancel();const u=new SpeechSynthesisUtterance(text);u.rate=1.02;u.pitch=1.0;u.onstart=()=>setSpeaking(true);u.onend=()=>setSpeaking(false);u.onerror=()=>setSpeaking(false);window.speechSynthesis.speak(u);return true},[muted]);
 const clearBoard=()=>{const c=boardRef.current;if(c){const ctx=c.getContext('2d');ctx.clearRect(0,0,c.width,c.height)}lastPointRef.current=null};
 const drawCursor=(x,y,pressed=false)=>{const c=overlayRef.current;if(!c)return;const ctx=c.getContext('2d');ctx.clearRect(0,0,c.width,c.height);ctx.beginPath();const rect=c.getBoundingClientRect();ctx.arc(x*rect.width,y*rect.height,9,0,Math.PI*2);ctx.fillStyle=pressed?'#ff775e':'#78d9ff';ctx.fill();ctx.strokeStyle='#fff';ctx.lineWidth=2;ctx.stroke()};
 const drawLine=(x,y)=>{const c=boardRef.current;if(!c)return;const ctx=c.getContext('2d');const p=lastPointRef.current;ctx.strokeStyle='#ff775e';ctx.lineWidth=4;ctx.lineCap='round';ctx.beginPath();if(p){const rect=c.getBoundingClientRect();ctx.moveTo(p.x*rect.width,p.y*rect.height);ctx.lineTo(x*rect.width,y*rect.height)}else {const rect=c.getBoundingClientRect();ctx.moveTo(x*rect.width,y*rect.height)}ctx.stroke();lastPointRef.current={x,y}};
 const handleGesture=useCallback((landmarks)=>{
   if(!landmarks?.length)return;const h=landmarks[0],index=h[8],thumb=h[4],pinch=Math.hypot(index.x-thumb.x,index.y-thumb.y)<.055;
   const x=Math.max(0,Math.min(1,1-index.x)),y=Math.max(0,Math.min(1,index.y));drawCursor(x,y,pinch);
   setGesture(pinch?'Pinch · click / draw':drawingRef.current?'Index finger · drawing':'Index finger · pointer');
   const native=window.hitlerDesktop;
   if(desktopControlRef.current&&native?.available){
     if(Date.now()-lastDesktopMoveRef.current>120&&!desktopMoveBusyRef.current){lastDesktopMoveRef.current=Date.now();desktopMoveBusyRef.current=true;native.movePointer(x,y).catch(()=>{}).finally(()=>{desktopMoveBusyRef.current=false})}
     if(drawingRef.current){
       if(pinch&&!desktopMouseRef.current){desktopMouseRef.current=true;native.mouseDown().catch(()=>{})}
       if(!pinch&&desktopMouseRef.current){desktopMouseRef.current=false;native.mouseUp().catch(()=>{})}
     }else if(pinch&&Date.now()-lastClickRef.current>650){lastClickRef.current=Date.now();native.click('left',1).catch(()=>{})}
   }
   if(drawingRef.current){if(pinch)drawLine(x,y);else lastPointRef.current=null}
   else if(pinch&&Date.now()-lastClickRef.current>650){lastClickRef.current=Date.now();const c=boardRef.current;if(c){const rect=c.getBoundingClientRect();const px=x*rect.width,py=y*rect.height;const ev=new PointerEvent('pointerdown',{bubbles:true,clientX:rect.left+px,clientY:rect.top+py,pointerType:'mouse'});c.dispatchEvent(ev);c.dispatchEvent(new PointerEvent('pointerup',{bubbles:true,clientX:rect.left+px,clientY:rect.top+py,pointerType:'mouse'}))}}
 },[]);
 const startCamera=async()=>{
   setCameraError('');setLoading(true);
   try{
     if(!navigator.mediaDevices?.getUserMedia)throw new Error('Camera access requires HTTPS and a supported browser.');
     const stream=await navigator.mediaDevices.getUserMedia({video:{facingMode:'user',width:{ideal:640},height:{ideal:480}},audio:false});streamRef.current=stream;
     if(videoRef.current){videoRef.current.srcObject=stream;await videoRef.current.play()}
     const {FilesetResolver,HandLandmarker}=await import('https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@0.10.14/+esm');
     const files=await FilesetResolver.forVisionTasks(WASM);
     landmarkerRef.current=await HandLandmarker.createFromOptions(files,{baseOptions:{modelAssetPath:MODEL,delegate:'GPU'},runningMode:'VIDEO',numHands:1});
     setCamera(true);setTracking(true);
     const loop=()=>{if(videoRef.current?.readyState>=2&&landmarkerRef.current){const out=landmarkerRef.current.detectForVideo(videoRef.current,performance.now());if(out.landmarks?.length)handleGesture(out.landmarks);else{setGesture('Show one hand · palm facing camera');drawCursor(-2,-2)}}rafRef.current=requestAnimationFrame(loop)};loop();
   }catch(e){stopCamera();setCameraError(e.message||'Could not start camera. Check permission and try again.')}finally{setLoading(false)}
 };
 const runCommand=useCallback(async(text)=>{
   const q=text.toLowerCase().trim();setTranscript(text);let targetAgent=voiceAgent;
   const wake=/^(?:hey\\s+|ok\\s+|okay\\s+|hello\\s+)?(agent\\s*x|agentx|mobius|hitler|ultron|vision|jarvis|friday|edith)\\b[,.! ]*(.*)$/i.exec(q);
   if(wake){
     const spokenName=wake[1].replace(/\\s+/g,'').toLowerCase();
     const inlineCommand=(wake[2]||'').trim();
     if(spokenName==='agentx'){window.dispatchEvent(new CustomEvent('hitler:navigate',{detail:'AGENTX'}));setReply('AGENTX activated. Tell me the task you want planned and executed.');speak('AGENTX activated. What should I work on?');return;}
     if(spokenName==='mobius'){setReply('Mobius voice interface activated. I’m listening.');speak('Mobius activated. How can I help?');if(!inlineCommand)return;}
     if(spokenName==='hitler'){window.dispatchEvent(new CustomEvent('hitler:navigate',{detail:'AI Council'}));setReply('HITLER AI is listening.');speak('HITLER AI is listening.');if(!inlineCommand)return;}
     const canonical={ultron:'Ultron',vision:'Vision',jarvis:'Jarvis',friday:'Friday',edith:'Edith',mobius:'Jarvis',hitler:'Head'}[spokenName]||'Jarvis';
     targetAgent=canonical;setVoiceAgent(canonical);
     if(!inlineCommand){setReply(`${canonical} activated. I’m listening.`);speak(`${canonical} activated. How can I help?`);return;}
     text=inlineCommand;
   }
   if(!wake&&(q==='jarvis'||q==='hey jarvis')){setReply('I’m listening. Tap Push to talk again and tell me what you need.');speak('I’m listening. What can I do for you?');return;}
   if(/\b(draw|drawing) mode\b/.test(q)){setDrawing(true);setMode('draw');speak('Drawing mode enabled. Pinch and move your finger to draw.');return}
   if(/\b(pointer|cursor) mode\b/.test(q)){setDrawing(false);setMode('pointer');lastPointRef.current=null;speak('Pointer mode enabled.');return}
   if(/\b(clear|erase) (the )?(canvas|board|drawing)\b/.test(q)){clearBoard();speak('Canvas cleared.');return}
   if(/\b(stop|pause) camera\b/.test(q)){stopCamera();speak('Camera stopped.');return}
   if(/\b(mute|silence)\b/.test(q)){setMuted(true);return}
   if(/\bunmute\b/.test(q)){setMuted(false);speak('Voice output enabled.');return}
   if(/\b(enable|start) desktop control\b/.test(q)){if(!window.hitlerDesktop?.available){setReply('Open the Windows HITLER AI desktop companion to enable system mouse control.');return}setDesktopControl(true);speak('Windows desktop control enabled.');return}
   if(/\b(analy[sz]e|inspect|look at)\s+(my |the )?(shared )?screen\b/.test(q)){window.dispatchEvent(new Event('hitler:analyze-screen'));speak('I will analyze the shared screen.');return}
   if(/\b(stop|end) (sharing|screen share)\b/.test(q)){window.dispatchEvent(new Event('hitler:stop-screen-share'));speak('Stopping screen share.');return}
   if(/\b(share|start sharing) (my |the )?screen\b/.test(q)){setReply('Tap Share screen in the Browser Screen Vision panel. Your browser requires a direct tap to grant screen-sharing permission.');speak('Please tap Share screen first.');return}
   if(/\b(disable|stop) desktop control\b/.test(q)){setDesktopControl(false);if(desktopMouseRef.current){window.hitlerDesktop?.mouseUp?.().catch(()=>{});desktopMouseRef.current=false}speak('Desktop control disabled.');return}
   if(/\bclose (the )?(active )?window\b/.test(q)){if(!desktopControlRef.current||!window.hitlerDesktop?.available){setReply('This command requires the Windows desktop companion.');return}const result=await window.hitlerDesktop.closeActiveWindow();speak(result?.cancelled?'Cancelled.':'Close request sent.');return}
   if(/\bscroll up\b/.test(q)){if(!desktopControlRef.current){setReply('Enable Windows desktop control first.');return}window.hitlerDesktop?.scroll?.(600).catch(()=>{});speak('Scrolling up.');return}
   if(/\bscroll down\b/.test(q)){if(!desktopControlRef.current){setReply('Enable Windows desktop control first.');return}window.hitlerDesktop?.scroll?.(-600).catch(()=>{});speak('Scrolling down.');return}
   const keyMatch=q.match(/^press (enter|escape|tab|space|backspace|up|down|left|right|delete|home|end)$/);
   if(keyMatch&&desktopControlRef.current&&window.hitlerDesktop?.available){window.hitlerDesktop.pressKey(keyMatch[1]==='escape'?'ESC':keyMatch[1].toUpperCase()).catch(()=>{});speak('Key pressed.');return}
   if(!getAuthToken){setReply('Sign in to use the connected AI voice assistant.');return}
   setBusy(true);setReply('');
   try{
     const token=await getAuthToken();
     if(!token)throw new Error('Your sign-in session is missing or expired. Sign in again, then retry the voice assistant.');
     const res=await fetch(apiUrl('/api/chat'),{method:'POST',headers:{'Content-Type':'application/json',Authorization:`Bearer ${token}`},body:JSON.stringify({messages:[],agent:targetAgent,mode:'balanced',prompt:text})});
     const raw=await res.text();let data;try{data=raw?JSON.parse(raw):{}}catch{throw new Error(`The AI backend returned an invalid response (HTTP ${res.status}). Check the configured API base URL and backend logs.`)}
     if(!res.ok){if(res.status===503&&/No AI provider is configured/i.test(data.error||''))throw new Error('The selected AI backend has no usable provider credentials. Check the Render service environment and verify the Qwen tunnel is online.');throw new Error(data.error||`Jarvis request failed (HTTP ${res.status}).`)}
     const answer=data.answer||'The AI backend returned an empty answer.';setReply(answer);speak(answer);
   }catch(e){setReply(e.message||'Jarvis request failed.');}
   finally{setBusy(false)}
 },[getAuthToken,speak,stopCamera,voiceAgent]);
 const startVoice=()=>{
   if(!Speech){setCameraError('Speech recognition is not supported in this browser. Try Chrome on Android or desktop.');return}
   try{const rec=new Speech();rec.lang='en-US';rec.continuous=false;rec.interimResults=true;recognitionRef.current=rec;rec.onresult=e=>{const result=Array.from(e.results).map(r=>r[0].transcript).join('');setTranscript(result);if(e.results[e.results.length-1].isFinal)runCommand(result)};rec.onerror=e=>{setVoice(false);setCameraError(`Voice input: ${e.error}`)};rec.onend=()=>setVoice(false);rec.start();setVoice(true);setCameraError('')}catch(e){setCameraError(e.message)}
 };
 const resizeCanvas=()=>{for(const ref of [boardRef,overlayRef]){const c=ref.current;if(!c)continue;const r=c.getBoundingClientRect();const d=window.devicePixelRatio||1;c.width=Math.max(1,Math.round(r.width*d));c.height=Math.max(1,Math.round(r.height*d));c.getContext('2d').setTransform(d,0,0,d,0,0)}};
 useEffect(()=>{resizeCanvas();window.addEventListener('resize',resizeCanvas);return()=>window.removeEventListener('resize',resizeCanvas)},[]);
 return <section className="mobius-page">
  <div className="mobius-heading"><div><span className="section-kicker">HANDS-FREE COMPUTER INTERFACE · EXPERIMENTAL</span><h1>MOBIUS <span>CONTROL</span></h1><p>Talk naturally. Move your hand. Control this workspace with camera gestures.</p></div><div className="mobius-hero-orb" aria-hidden="true"><div className="hero-orbit orbit-a"/><div className="hero-orbit orbit-b"/><div className="hero-orbit orbit-c"/><div className="hero-orb-core"><span>H</span></div></div><div className="mobius-live"><i className={tracking?'live-dot':''}/>{tracking?'VISION ACTIVE':'STANDBY'}</div></div>
  <div className="mobius-grid">
   <div className="mobius-panel vision-panel"><div className="mobius-panel-head"><div><span className="section-kicker">01 / COMPUTER VISION</span><h2>Motion tracking</h2></div><span className="mobius-chip"><Hand size={13}/> ONE-HAND TRACKING</span></div>
    <div className="camera-stage">{camera?<><video ref={videoRef} playsInline muted/><canvas ref={overlayRef}/></>:<div className="camera-placeholder"><Camera size={34}/><b>Camera is off</b><small>Enable camera to track your index finger and pinch gestures.</small></div>}</div>
    <div className="gesture-status"><span className="live-dot"/>{gesture}</div>
    <div className="mobius-actions">{!camera?<button className="mobius-primary" onClick={startCamera} disabled={loading}>{loading?'Loading vision model…':<><Camera size={16}/> Enable camera</>}</button>:<button className="mobius-secondary" onClick={stopCamera}><CameraOff size={16}/> Stop camera</button>}<button className={drawing?'mobius-primary':'mobius-secondary'} onClick={()=>{setDrawing(v=>!v);setMode(drawing?'pointer':'draw');lastPointRef.current=null}}><PenLine size={16}/>{drawing?'Drawing on':'Draw mode'}</button>{window.hitlerDesktop?.available&&<button className={desktopControl?'mobius-primary':'mobius-secondary'} onClick={()=>{setDesktopControl(v=>{if(v&&desktopMouseRef.current){window.hitlerDesktop.mouseUp().catch(()=>{});desktopMouseRef.current=false}return !v})}}><MousePointer2 size={16}/>{desktopControl?'Desktop control ON':'Control Windows PC'}</button>}</div>
    <p className="mobius-note">Camera frames are processed locally in this browser. Windows cursor actions are sent only when you explicitly enable desktop control.</p>
   </div>
   <div className="mobius-panel voice-panel"><div className="mobius-panel-head"><div><span className="section-kicker">02 / VOICE COMMAND</span><h2>Talk to Mobius</h2></div><span className="mobius-chip"><Wifi size={13}/> AI LINK</span></div>
    <div className="voice-orb-wrap"><div className={voice||speaking?'voice-orb active':'voice-orb'}><div className="voice-orb-core"><Mic size={29}/></div></div><span>{voice?'LISTENING':speaking?'SPEAKING':busy?'THINKING':'READY WHEN YOU ARE'}</span></div>
    <button className={voice?'mobius-stop':'mobius-primary'} onClick={()=>voice?recognitionRef.current?.stop():startVoice()} disabled={busy}>{voice?<><Square size={15}/> Stop listening</>:<><Mic size={16}/> Push to talk</>}</button>
    <div className="voice-transcript"><label>YOU SAID</label><p>{transcript||'Your voice command will appear here.'}</p></div>
    <div className="voice-transcript ai-reply"><label>MOBIUS RESPONSE</label><p>{busy?'Thinking…':reply||'AI responses will appear here.'}</p></div>
    <button className="mute-toggle" onClick={()=>setMuted(v=>!v)}>{muted?<VolumeX size={14}/>:<Volume2 size={14}/>} {muted?'Voice output muted':'Voice output enabled'}</button>
   </div>
  </div>
  {window.hitlerDesktop?.freefallAvailable?<FreefallBridge notify={notify}/>:<WebScreenAgent getAuthToken={getAuthToken}/>}
  <div className="mobius-panel workspace-panel"><div className="mobius-panel-head"><div><span className="section-kicker">03 / GESTURE WORKSPACE</span><h2>Pointer & drawing canvas</h2></div><div className="canvas-tools"><span className="mobius-chip"><MousePointer2 size={13}/>{mode.toUpperCase()}</span><button className="mobius-icon-btn" onClick={clearBoard} title="Clear canvas"><Trash2 size={15}/></button></div></div>
   <div className="gesture-board"><canvas ref={boardRef} onPointerDown={e=>{const r=e.currentTarget.getBoundingClientRect();const x=(e.clientX-r.left)/r.width,y=(e.clientY-r.top)/r.height;if(!drawing){const ctx=e.currentTarget.getContext('2d');ctx.fillStyle='#78d9ff';ctx.beginPath();ctx.arc(x*r.width,y*r.height,7,0,Math.PI*2);ctx.fill();return}lastPointRef.current={x,y}}} /></div>
   <div className="gesture-legend"><span><i className="legend-dot pointer-dot"/> Point with index finger to move pointer</span><span><i className="legend-dot pinch-dot"/> Pinch thumb + index to click or draw</span><span><i className="legend-dot voice-dot"/> Say “draw mode” or “pointer mode”</span></div>
  </div>
  {cameraError&&<div className="mobius-error">{cameraError}</div>}
  <div className="mobius-safety"><b>Permission & safety boundary</b><span>This web version can draw and click only inside its own canvas. A Vercel webpage cannot directly move the operating-system cursor, close other apps, or control Android system UI. Those require a separately installed desktop companion or an Android Accessibility Service with explicit user permission.</span></div>
 </section>
}