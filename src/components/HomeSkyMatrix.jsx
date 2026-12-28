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
 const jd=date.getTime()/86400000+2440587.5;
 const d=jd-2451545;
 const rad=Math.PI/180;
 const L=(218.316+13.176396*d)*rad;
 const M=(134.963+13.064993*d)*rad;
 const F=(93.272+13.229350*d)*rad;
 const lambda=L+6.289*rad*Math.sin(M);
 const beta=5.128*rad*Math.sin(F);
 const epsilon=(23.439-0.0000004*d)*rad;
 const sinDec=Math.sin(beta)*Math.cos(epsilon)+Math.cos(beta)*Math.sin(epsilon)*Math.sin(lambda);
 const dec=Math.asin(Math.max(-1,Math.min(1,sinDec)));
 const y=Math.sin(lambda)*Math.cos(epsilon)-Math.tan(beta)*Math.sin(epsilon);
 const x=Math.cos(lambda);
 const ra=Math.atan2(y,x);
 const T=d/36525;
 const gst=(280.46061837+360.98564736629*d+0.000387933*T*T-T*T*T/38710000)*rad;
 const hourAngle=gst+longitude*rad-ra;
 const lat=latitude*rad;
 const altitude=Math.asin(Math.sin(lat)*Math.sin(dec)+Math.cos(lat)*Math.cos(dec)*Math.cos(hourAngle));
 return altitude/rad;
}
function greetingFor(hour){if(hour<12)return 'Good morning';if(hour<17)return 'Good afternoon';if(hour<21)return 'Good evening';return 'Good night'}
function formatLocal(value){return new Intl.DateTimeFormat(undefined,{hour:'2-digit',minute:'2-digit',hour12:false}).format(new Date(value))}
function localMoment(date){return new Intl.DateTimeFormat(undefined,{hour:'2-digit',minute:'2-digit',weekday:'long',day:'2-digit',month:'short',hour12:false}).format(date)}
export default function HomeSkyMatrix(){
 const [now,setNow]=useState(()=>new Date());
 const [sun,setSun]=useState(null);
 const [sunError,setSunError]=useState('');
 const [coordinates,setCoordinates]=useState(null);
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
 const sunProgress=sun&&daylight?Math.max(0,Math.min(1,(now-sun.sunrise)/(sun.sunset-sun.sunrise))):0;
 const nightProgress=sun&&!daylight?(now>=sun.sunset?(now-sun.sunset)/(24*3600000-(sun.sunset-sun.sunrise)):(now.getTime()+24*3600000-sun.sunset.getTime())/(24*3600000-(sun.sunset-sun.sunrise))):0;
 const focusColumn=Math.max(0,Math.min(11,Math.round((daylight?sunProgress:nightProgress)*11)));
 const greeting=greetingFor(now.getHours());
 const moonAltitudeNow=coordinates?moonAltitude(now,coordinates.latitude,coordinates.longitude):null;
 const moonVisible=moonAltitudeNow!==null?moonAltitudeNow>0.5:daylight===false;
 const focusKind=daylight?'sun':moonVisible?'moon':null;
 const focusIndex=(daylight?5:6)*12+focusColumn;
 return <section className="home-sky-matrix" aria-label="Local sky and time dashboard">
  <div className={'sky-matrix-frame '+(daylight?'day-sky':moonVisible?'night-sky':'sky-loading')}>
   <div className="sky-matrix-art" aria-label={daylight?'Sun visible in the local daytime sky':moonVisible?'Moon currently above the local horizon':'The sun and moon are below the local horizon or location data is unavailable'}>
    {Array.from({length:144},(_,i)=><i key={i} className={'sky-dot'+(i===focusIndex&&focusKind?' '+focusKind+'-dot':'')} />)}
    <div className="sky-matrix-orb" aria-hidden="true" style={{left:((focusColumn+.5)/12*100)+'%',top:((daylight?5.5:moonVisible?6.5:5.5)/12*100)+'%'}}>{daylight?<Sun size={30} strokeWidth={1.8}/>:moonVisible?<Moon size={30} strokeWidth={1.8}/>:<span>•</span>}</div>
   </div>
  </div>
  <div className="sky-status-grid">
   <article className="sky-status-card"><span className="sky-status-icon sun-icon"><Sun size={21}/></span><div><small>SUNRISE</small><b>{sun?formatLocal(sun.sunrise):'—'}</b><em>{sun?(daylight?'Daylight now':sunrisePassed?'Sunrise passed':'Sunrise ahead'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon sunset-icon"><Sun size={21}/></span><div><small>SUNSET</small><b>{sun?formatLocal(sun.sunset):'—'}</b><em>{sun?(daylight?'Sunset ahead':'Night-time'):sunError||'Checking local sky…'}</em></div></article>
   <article className="sky-status-card"><span className="sky-status-icon moon-icon"><Moon size={21}/></span><div><small>MOON STATUS</small><b>{moon.name}</b><em>{moon.illumination}% illuminated · {moon.age} day age</em></div></article>
  </div>
  <div className="sky-local-moment"><span>LOCAL MOMENT</span><b>{localMoment(now)}</b><small>{coordinates?'Location-based sky status':'Location permission required for sun visibility'}</small></div>
  <div className="sky-greeting"><h2>{greeting}</h2><p className="sky-helix-line">𝐻𝑒𝑙𝑖𝑥, ℎ𝑜𝑤 𝑐𝑎𝑛 𝐼 ℎ𝑒𝑙𝑝 𝑦𝑜𝑢?</p></div>
 </section>;
}
