import React,{useEffect,useMemo,useState} from 'react';
import './HomeSkyMatrix.css';

const SYNODIC_MONTH=29.530588853;
const NEW_MOON_EPOCH=Date.UTC(2000,0,6,18,14);
function moonDetails(date){
 const age=((date.getTime()-NEW_MOON_EPOCH)/86400000%SYNODIC_MONTH+SYNODIC_MONTH)%SYNODIC_MONTH;
 const phase=age/SYNODIC_MONTH;
 const illumination=(1-Math.cos(phase*2*Math.PI))/2;
 const names=['New moon','Waxing crescent','First quarter','Waxing gibbous','Full moon','Waning gibbous','Last quarter','Waning crescent'];
 const index=Math.round(phase*8)%8;
 return {name:names[index],illumination:Math.round(illumination*100),phase};
}
export default function HomeSkyMatrix(){
 const [now,setNow]=useState(()=>new Date());
 const moon=useMemo(()=>moonDetails(now),[now]);
 useEffect(()=>{const timer=window.setInterval(()=>setNow(new Date()),60000);return()=>window.clearInterval(timer)},[]);
 const dots=Array.from({length:24*24},(_,i)=>{
  const row=Math.floor(i/24),col=i%24;
  const nx=(col-11.5)/11.5,ny=(row-11.5)/11.5;
  const radius=Math.sqrt(nx*nx+ny*ny);
  const wave=Math.sin((row+col)*.46+moon.phase*Math.PI*2);
  const lit=radius<.94&&wave>-.58;
  return <i key={i} className={lit?'lit':'dim'} aria-hidden="true"/>;
 });
 return <section className="home-sky-matrix" aria-label="HELIX 24 by 24 matrix and lunar phase">
  <div className="sky-matrix-art" aria-hidden="true">{dots}</div>
  <div className="sky-greeting"><div className="sky-moon-line"><span className="sky-moon-symbol">{moon.illumination>=48?'◐':'☾'}</span><span>{moon.name}</span></div><p className="sky-helix-line">HELIX · {moon.illumination}% illumination</p><time>{now.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})} · {now.toLocaleDateString([], {weekday:'long',month:'short',day:'numeric'})}</time></div>
 </section>;
}
