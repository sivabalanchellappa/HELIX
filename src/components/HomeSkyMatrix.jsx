import React,{useEffect,useMemo,useState} from 'react';
import './HomeSkyMatrix.css';

const SYNODIC_MONTH=29.530588853;
const NEW_MOON_EPOCH=Date.UTC(2000,0,6,18,14);
const LOGO_SRC=`${import.meta.env.BASE_URL}helix-logo.jpg`;

function moonDetails(date){
 const age=((date.getTime()-NEW_MOON_EPOCH)/86400000%SYNODIC_MONTH+SYNODIC_MONTH)%SYNODIC_MONTH;
 const phase=age/SYNODIC_MONTH;
 const illumination=(1-Math.cos(phase*2*Math.PI))/2;
 const names=['New moon','Waxing crescent','First quarter','Waxing gibbous','Full moon','Waning gibbous','Last quarter','Waning crescent'];
 return {name:names[Math.round(phase*8)%8],illumination:Math.round(illumination*100),phase};
}
function greetingFor(hour){
 if(hour>=5&&hour<12)return 'Good morning';
 if(hour>=12&&hour<17)return 'Good afternoon';
 if(hour>=17&&hour<21)return 'Good evening';
 return 'Good night';
}
function solarTime(date,lat,lon,isSunrise){
 const day=Math.floor((Date.UTC(date.getFullYear(),date.getMonth(),date.getDate())-Date.UTC(date.getFullYear(),0,0))/86400000);
 const lngHour=lon/15;
 const t=day+((isSunrise?6:18)-lngHour)/24;
 const M=.9856*t-3.289;
 let L=M+1.916*Math.sin(M*Math.PI/180)+.020*Math.sin(2*M*Math.PI/180)+282.634;
 L=(L+360)%360;
 let RA=Math.atan(.91764*Math.tan(L*Math.PI/180))*180/Math.PI;
 RA=(RA+360)%360;
 RA+=(Math.floor(L/90)*90-Math.floor(RA/90)*90);
 RA/=15;
 const sinDec=.39782*Math.sin(L*Math.PI/180);
 const cosDec=Math.cos(Math.asin(sinDec));
 const cosH=(Math.cos(90.833*Math.PI/180)-sinDec*Math.sin(lat*Math.PI/180))/(cosDec*Math.cos(lat*Math.PI/180));
 if(cosH>1||cosH< -1)return null;
 let H=(isSunrise?360-Math.acos(cosH)*180/Math.PI:Math.acos(cosH)*180/Math.PI)/15;
 const UT=(H+RA-.06571*t-6.622-lngHour+48)%24;
 const utcMidnight=Date.UTC(date.getFullYear(),date.getMonth(),date.getDate());
 const utcDate=new Date(utcMidnight+UT*3600000);
 return new Intl.DateTimeFormat(undefined,{hour:'numeric',minute:'2-digit',timeZone:Intl.DateTimeFormat().resolvedOptions().timeZone}).format(utcDate);
}
export default function HomeSkyMatrix({userName='there'}){
 const [now,setNow]=useState(()=>new Date());
 const [coords,setCoords]=useState(null);
 const [locationState,setLocationState]=useState('pending');
 const moon=useMemo(()=>moonDetails(now),[now]);
 useEffect(()=>{const timer=window.setInterval(()=>setNow(new Date()),30000);return()=>window.clearInterval(timer)},[]);
 useEffect(()=>{
  if(!navigator.geolocation){setLocationState('unavailable');return}
  navigator.geolocation.getCurrentPosition(
   p=>{setCoords({lat:p.coords.latitude,lon:p.coords.longitude});setLocationState('ready')},
   ()=>setLocationState('denied'),
   {enableHighAccuracy:false,timeout:8000,maximumAge:3600000}
  );
 },[]);
 const sun=useMemo(()=>coords?{rise:solarTime(now,coords.lat,coords.lon,true),set:solarTime(now,coords.lat,coords.lon,false)}:null,[coords,now]);
 const dots=Array.from({length:576},(_,i)=>{
  const row=Math.floor(i/24),col=i%24;
  const nx=(col-11.5)/11.5,ny=(row-11.5)/11.5;
  const radius=Math.sqrt(nx*nx+ny*ny);
  const wave=Math.sin((row+col)*.46+moon.phase*Math.PI*2);
  const isSun=row===5&&col===5;
  const isMoon=row===18&&col===18;
  const tone=isSun?'sun-dot':isMoon?'moon-dot':radius<.94&&wave>-.58?'lit':'dim';
  return <i key={i} className={tone} aria-label={isSun?'Sun':isMoon?'Moon':undefined} aria-hidden="true"/>;
 });
 return <section className="home-sky-matrix" aria-label="HELIX local time, sun and moon dashboard">
  <div className="sky-logo-watermark" aria-hidden="true"><img src={LOGO_SRC} alt=""/></div>
  <div className="sky-matrix-stage"><div className="sky-matrix-art">{dots}</div></div>
  <div className="sky-greeting">
   <div className="sky-time-greeting">{greetingFor(now.getHours())}</div>
   <h2>Hello, I'm Helix</h2>
   <p className="sky-invitation">How can I help you, <strong>{userName}</strong>?</p>
   <div className="sky-celestial-grid">
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">●</span><span><small>Sunrise</small><b>{sun?.rise|| (locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">●</span><span><small>Sunset</small><b>{sun?.set|| (locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon moon-symbol" aria-hidden="true">●</span><span><small>Moon phase</small><b>{moon.name}</b></span></div>
   </div>
   <p className="sky-date-line">{now.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})} · {now.toLocaleDateString([], {weekday:'long',month:'long',day:'numeric'})} · {moon.illumination}% illuminated</p>
  </div>
 </section>;
}
