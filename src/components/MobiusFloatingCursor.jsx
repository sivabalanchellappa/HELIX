import React,{Suspense,lazy,useRef,useState} from 'react';
import {X,Mic} from 'lucide-react';
import './MobiusFloatingCursor.css';

const MobiusControl=lazy(()=>import('./MobiusControl'));
const CORE_IMAGE=`${import.meta.env.BASE_URL}mobius-core.jpg`;
const CORE_VIDEO=`${import.meta.env.BASE_URL}mobius.mp4`;

export default function MobiusFloatingCursor({getAuthToken,notify=()=>{},onNavigate=()=>{}}){
 const [open,setOpen]=useState(false);
 const [position,setPosition]=useState(()=>{try{return JSON.parse(localStorage.getItem('helix.mobius.cursor-position.v1')||'null')}catch{return null}});
 const drag=useRef(null);
 const moved=useRef(false);
 const beginDrag=event=>{
  if(event.button!==undefined&&event.button!==0)return;
  moved.current=false;
  drag.current={x:event.clientX,y:event.clientY,left:position?.left??Math.max(12,window.innerWidth-104),top:position?.top??Math.max(90,window.innerHeight-190),next:position};
  event.currentTarget.setPointerCapture?.(event.pointerId);
 };
 const moveDrag=event=>{
  if(!drag.current)return;
  const dx=event.clientX-drag.current.x,dy=event.clientY-drag.current.y;
  if(Math.abs(dx)+Math.abs(dy)>5)moved.current=true;
  if(!moved.current)return;
  const next={left:Math.max(8,Math.min(window.innerWidth-76,drag.current.left+dx)),top:Math.max(70,Math.min(window.innerHeight-78,drag.current.top+dy))};
  drag.current.next=next;setPosition(next);
 };
 const endDrag=()=>{
  if(drag.current&&moved.current&&drag.current.next){try{localStorage.setItem('helix.mobius.cursor-position.v1',JSON.stringify(drag.current.next))}catch{}}
  drag.current=null;
 };
 const openPanel=()=>{if(!moved.current)setOpen(true);moved.current=false};
 const closePanel=()=>setOpen(false);
 React.useEffect(()=>{if(!open)return;const onKeyDown=event=>{if(event.key==='Escape')closePanel()};window.addEventListener('keydown',onKeyDown);return()=>window.removeEventListener('keydown',onKeyDown)},[open]);
 return <>
  {!open&&<button type="button" className="mobius-floating-trigger" style={position?{left:position.left,top:position.top}:undefined} aria-label="Open Mobius voice cursor" title="Mobius — speak or give an automation command" onPointerDown={beginDrag} onPointerMove={moveDrag} onPointerUp={endDrag} onPointerCancel={endDrag} onClick={openPanel}>
   <span className="mobius-floating-aura"/><video className="mobius-floating-video" autoPlay muted loop playsInline preload="metadata" poster={CORE_IMAGE}><source src={CORE_VIDEO} type="video/mp4"/></video><img className="mobius-floating-image" src={CORE_IMAGE} alt="" draggable="false"/><span className="mobius-floating-mic"><Mic size={13}/></span>
  </button>}
  {open&&<div className="mobius-floating-overlay" role="dialog" aria-modal="true" aria-label="Mobius assistant">
   <button type="button" className="mobius-floating-close" onClick={closePanel} aria-label="Close Mobius"><X size={18}/></button>
   <Suspense fallback={<div className="mobius-floating-loading">Starting Mobius…</div>}>
    <MobiusControl getAuthToken={getAuthToken} notify={notify} autoStart onNavigate={page=>{closePanel();onNavigate(page)}}/>
   </Suspense>
  </div>}
 </>;
}
