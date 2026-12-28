import React,{useEffect,useMemo,useState} from 'react';
import {Moon,Sun} from 'lucide-react';
import './HomeSkyMatrix.css';

const SYNODIC_MONTH=29.530588853;
const NEW_MOON_EPOCH=Date.UTC(2000,0,6,18,14);
function moonDetails(date){
 const age=((date.getTime()-NEW_MOON_EPOCH)/86400000%SYNODIC_MONTH+SYNODIC_MONTH)%SYNODIC_MONTH;
 const phase=age/SYNODIC_MONTH;
 const illumination=(1-Math.cos(phase*2*Math.PI))/2;
 const names=['New moon','Waxing crescent','First quarter','Waxing gibbous','Full moon','Waning gibbous','Last quarter','Waning crescent'];
 return {name:names[Math.round(phase*8)%8],illumination:Math.round(illumination*100),age:age.toFixed(1),phase};
}
function moonAltitude(date,latitude,longitude){
 const jd=date.getTime()/86400000+2440587.5,d=jd-2451545,rad=Math.PI/180;
 const L=(218.316+13.176396*d)*rad,M=(134.963+13.064993*d)*rad,F=(93.272+13.229350*d)*rad;
 const lambda=L+6.289*rad*Math.sin(M),beta=5.128*rad*Math.sin(F),epsilon=(23.439-0.0000004*d)*rad;
 const sinDec=Math.sin(beta)*Math.cos(epsilon)+Math.cos(beta)*Math.sin(epsilon)*Math.sin(lambda);
 const dec=Math.asin(Math.max(-1,Math.min(1,sinDec)));
 const y=Math.sin(lambda)*Math.cos(epsilon)-Math.tan(beta)*Math.sin(epsilon),x=Math.cos(lambda),ra=Math.atan2(y,x);
 const T=d/36525,gst=(280.46061837+360.98564736629*d+0.000387933*T*T-T*T*T/38710000)*rad;
 const hourAngle=gst+longitude*rad-ra,lat=latitude*rad;
 return Math.asin(Math.sin(lat)*Math.sin(dec)+Math.cos(lat)*Math.cos(dec)*Math.cos(hourAngle))/rad;
}
function greetingFor(hour){if(hour<12)return 'Good morning';if(hour<17)return 'Good afternoon';if(hour<21)return 'Good evening';return 'Good night'}
function formatLocal(value){return new Intl.DateTimeFormat(undefined,{hour:'2-digit',minute:'2-digit',hour12:false}).format(new Date(value))}
function localMoment(date){return new Intl.DateTimeFormat(undefined,{hour:'2-digit',minute:'2-digit',weekday:'long',day:'2-digit',month:'short',hour12:false}).format(date)}
function moonDotLit(column,row,phase,radius){
 const x=column-4.5,y=row-4.5;
 if(x*x+y*y>radius*radius)return false;
 const terminator=Math.cos(phase*2*Math.PI)*radius;
 return phase<0.5?x>=terminator:x<=-terminator;
}
export default function HomeSkyMatrix(){
 const [now,setNow]=useState(()=>new Date()),[sun,setSun]=useState(null),[sunError,setSunError]=useState(''),[coordinates,setCoordinates]=useState(null);
 const moon=useMemo(()=>moonDetails(now),[now]);
 useEffect(()=>{const timer=window.setInterval(()=>setNow(new Date()),30000);return()=>window.clearInterval(timer)},[]);
 useEffect(()=>{
  let cancelled=false;
  if(!navigator.geolocation){setSunError('Location access is needed for local sun times.');return}
  navigator.geolocation.getCurrentPosition(async position=>{
   try{
    const {latitude,longitude}=position.coords;
    if(!cancelled)setCoordinates({latitude,longitude});
    const response=await fetch('https://api.sunrise-sunset.org/json?lat='+latitude+'&lng='+longitude+'&formatted=0',{cache:'no-store'});
    if(!response.ok)throw new Error('Local sun data is temporarily unavailable.');
    const data=await response.json();
    if(data.status!=='OK'||!data.results?.sunrise||!data.results?.sunset)throw new Error('Local sun data is temporarily unavailable.');
    if(!cancelled)setSun({sunrise:new Date(data.results.sunrise),sunset:new Date(data.results.sunset)});
   }catch(error){if(!cancelled)setSunError(error.message||'Could not load local sun times.')}
  },()=>{if(!cancelled)setSunError('Allow location access to calculate local sunrise and sunset.')},{enableHighAccuracy:false,timeout:9000,maximumAge:3600000});
  return()=>{cancelled=true};
 },[]);
 const daylight=sun?now>=sun.sunrise&&now<sun.sunset:null;
 const sunrisePassed=sun?now>=sun.sunrise:true;
 const moonAltitudeNow=coordinates?moonAltitude(now,coordinates.latitude,coordinates.longitude):null;
 const moonVisible=moonAltitudeNow!==null?moonAltitudeNow>0.5:daylight===false;
 const skyKind=daylight?'day-sky':moonVisible?'night-sky':'sky-loading';
 const dots=Array.from({length:100},(_,index)=>{
  const row=Math.floor(index/10),column=index%10;
  const inOrb=(column-4.5)**2+(row-4.5)**2<=4.35**2;
  const lit=daylight&&inOrb?true:!daylight&&moonVisible?moonDotLit(column,row,moon.phase,4.35):false;
  return <i key={index} className={'sky-dot'+(lit?(daylight?' sun-dot':' moon-dot'):'')}/>;
 });
 const greeting=greetingFor(now.getHours());
 return <section className="home-sky-matrix" aria-label="Local sky and time dashboard">
  <div className={'sky-matrix-frame '+skyKind}>
   <div className="sky-matrix-art" aria-label={daylight?'Sun represented in the local daytime sky':moonVisible?moon.name+' represented according to the local moon phase':'The sun and moon are below the local horizon or location data is unavailable'}>{dots}</div>
   <div className="sky-matrix-caption">{daylight?<Sun size={14}/>:moonVisible?<Moon size={14}/>:<span/>}<span>{daylight?'DAYLIGHT':moonVisible?moon.name.toUpperCase():'LOCAL SKY'}</span></div>
  </div>
  <div className="sky-status-grid">
   <article className="sky-status-card"><span className="sky-status-icon sun-icon"><Sun size={21}/></span><div><small>SUNRISE</small><b>{sun?formatLocal(sun.sunrise):'—'}</b><em>{sun?(daylight?'Daylight now':sunrisePassed?'Sunrise passed':'Sunrise ahead'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon sunset-icon"><Sun size={21}/></span><div><small>SUNSET</small><b>{sun?formatLocal(sun.sunset):'—'}</b><em>{sun?(daylight?'Sunset ahead':'Night-time'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon moon-icon"><Moon size={21}/></span><div><small>MOON STATUS</small><b>{moon.name}</b><em>{moon.illumination}% illuminated · {moon.age} day age{moonAltitudeNow!==null?' · '+Math.round(moonAltitudeNow)+'° altitude':''}</em></div></article>
  </div>
  <div className="sky-local-moment"><span>LOCAL MOMENT</span><b>{localMoment(now)}</b><small>{coordinates?'Location-based sky status':'Location permission required for sun visibility'}</small></div>
  <div className="sky-greeting"><h2>{greeting}</h2><p className="sky-helix-line">𝐻𝑒𝑙𝑖𝑥, ℎ𝑜𝑤 𝑐𝑎𝑛 𝐼 ℎ𝑒𝑙𝑝 𝑦𝑜𝑢?</p></div>
 </section>;
}
