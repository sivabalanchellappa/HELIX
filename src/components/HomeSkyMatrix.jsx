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
 return {name:names[index],illumination:Math.round(illumination*100),age:age.toFixed(1)};
}
function greetingFor(hour){if(hour<12)return 'Good morning';if(hour<17)return 'Good afternoon';if(hour<21)return 'Good evening';return 'Good night'}
function formatLocal(value){return new Intl.DateTimeFormat(undefined,{hour:'numeric',minute:'2-digit'}).format(new Date(value))}
export default function HomeSkyMatrix(){
 const [now,setNow]=useState(()=>new Date());
 const [sun,setSun]=useState(null);
 const [sunError,setSunError]=useState('');
 const moon=useMemo(()=>moonDetails(now),[now]);
 useEffect(()=>{const timer=window.setInterval(()=>setNow(new Date()),60000);return()=>window.clearInterval(timer)},[]);
 useEffect(()=>{
  let cancelled=false;
  if(!navigator.geolocation){setSunError('Location is unavailable in this browser.');return}
  navigator.geolocation.getCurrentPosition(async position=>{
   try{
    const {latitude,longitude}=position.coords;
    const response=await fetch('https://api.sunrise-sunset.org/json?lat='+latitude+'&lng='+longitude+'&formatted=0',{cache:'no-store'});
    if(!response.ok)throw new Error('Sunrise data is unavailable.');
    const data=await response.json();
    if(data.status!=='OK'||!data.results?.sunrise||!data.results?.sunset)throw new Error('Sunrise data is unavailable.');
    if(!cancelled)setSun({sunrise:new Date(data.results.sunrise),sunset:new Date(data.results.sunset)});
   }catch(error){if(!cancelled)setSunError(error.message||'Could not load sun status.')}
  },()=>{if(!cancelled)setSunError('Allow location access to calculate local sunrise and sunset.')},{enableHighAccuracy:false,timeout:9000,maximumAge:3600000});
  return()=>{cancelled=true};
 },[]);
 const daylight=sun?now>=sun.sunrise&&now<sun.sunset:null;
 const greeting=greetingFor(now.getHours());
 return <section className="home-sky-matrix" aria-label="Local sky and time dashboard">
  <div className="sky-matrix-art" aria-hidden="true">{Array.from({length:49},(_,i)=>{const row=Math.floor(i/7),col=i%7;const distance=Math.abs(row-3)+Math.abs(col-3);return <i key={i} style={{opacity:Math.max(.12,1-distance*.13),transform:'scale('+(distance<3?1:.72)+')'}}/>})}</div>
  <div className="sky-greeting"><span className="sky-greeting-kicker">YOUR LOCAL MOMENT</span><h2>{greeting}</h2><p className="sky-helix-line">𝐻𝑒𝑙𝑖𝑥, ℎ𝑜𝑤 𝑐𝑎𝑛 𝐼 ℎ𝑒𝑙𝑝 𝑦𝑜𝑢?</p><time>{now.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})} · {now.toLocaleDateString([], {weekday:'long',month:'short',day:'numeric'})}</time></div>
  <div className="sky-status-grid">
   <article className="sky-status-card"><span className="sky-status-icon sun-icon">☀</span><div><small>SUNRISE</small><b>{sun?formatLocal(sun.sunrise):'—'}</b><em>{sun?(daylight?'Daylight now':'After sunrise'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon sunset-icon">◒</span><div><small>SUNSET</small><b>{sun?formatLocal(sun.sunset):'—'}</b><em>{sun?(daylight?'Sunset ahead':'Night-time'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon moon-icon">☾</span><div><small>MOON STATUS</small><b>{moon.name}</b><em>{moon.illumination}% illuminated · {moon.age} day age</em></div></article>
  </div>
 </section>;
}
