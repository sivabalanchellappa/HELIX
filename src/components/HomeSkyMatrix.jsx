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
function matrixTone(row,col,phase,isDay){
 const size=36,c=(size-1)/2,x=col-c,y=row-c;
 const radius=Math.hypot(x,y);
 const angle=Math.atan2(y,x);
 const wrap=a=>Math.abs(Math.atan2(Math.sin(a),Math.cos(a)));
 const sunCore=radius<4.2;
 const corona=radius>=4.2&&radius<7.2;
 const rayAngle=Math.PI*2/24;
 const rayDistance=wrap(angle-Math.round(angle/rayAngle)*rayAngle);
 const rays=radius>=6.5&&radius<15.8&&rayDistance<.052+Math.max(0,Math.sin(angle*7))*.012;
 const orbit=(a,b,rotation,thickness=.052)=>{
  const rx=x*Math.cos(rotation)+y*Math.sin(rotation);
  const ry=-x*Math.sin(rotation)+y*Math.cos(rotation);
  return Math.abs(Math.hypot(rx/a,ry/b)-1)<thickness;
 };
 const rings=orbit(15.2,8.2,.12)||orbit(13.5,5.4,1.02)||orbit(14.6,6.2,-.88);
 const moonAngle=phase*Math.PI*2-Math.PI/2;
 const mx= c+Math.cos(moonAngle)*13.2;
 const my= c+Math.sin(moonAngle)*7.1;
 const moonRadius=Math.hypot(col-mx,row-my);
 const moonDisk=moonRadius<2.25;
 const moonCutout=Math.hypot(col-(mx+1.15),row-(my-.1))<1.95;
 const moon=moonDisk&&!moonCutout;
 const moonOrbit=orbit(13.2,7.1,.0,.09);
 const sparkle=(radius>15&&((row*13+col*7)%29===0));
 if(sunCore)return isDay?'sun-core':'sun-rest';
 if(corona)return isDay?'sun-corona':'sun-rest';
 if(rays)return isDay?'sun-ray':'sun-ray-rest';
 if(moon)return isDay?'moon-rest':'moon-active';
 if(rings)return 'orbit-dot';
 if(moonOrbit&&Math.abs(wrap(angle-moonAngle))<.16)return isDay?'orbit-dot':'moon-trail';
 if(sparkle)return 'star-dot';
 return radius<17&&((row+col)%3===0)?'field-dot':'';
}
export default function HomeSkyMatrix({userName='there'}){
 const [now,setNow]=useState(()=>new Date());
 const [coords,setCoords]=useState(null);
 const [locationState,setLocationState]=useState('pending');
 const moon=useMemo(()=>moonDetails(now),[now]);
 const isDay=now.getHours()>=6&&now.getHours()<18;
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
 const dots=useMemo(()=>Array.from({length:24*24},(_,i)=>{
  const row=Math.floor(i/24),col=i%24;
  const tone=matrixTone(row,col,moon.phase,isDay);
  return <i key={i} className={tone||undefined} aria-hidden="true"/>;
 }),[moon.phase,isDay]);
 return <section className={`home-sky-matrix ${isDay?'is-day':'is-night'}`} aria-label="HELIX local time, sun and moon dashboard">
  <div className="sky-logo-watermark" aria-hidden="true"><img src={LOGO_SRC} alt=""/></div>
  <div className="sky-matrix-stage">
   <div className="sky-matrix-frame">
    <div className="sky-matrix-art" role="img" aria-label={isDay?'Golden sun and orbital Matrix dot, daytime visibility':'Golden sun and orbital Matrix dot with visible crescent moon, nighttime visibility'}>{dots}</div>
    <span className="sky-matrix-caption">{isDay?'SUN · DAYLIGHT':'MOON · NIGHT'}</span>
   </div>
  </div>
  <div className="sky-greeting">
   <div className="sky-time-greeting">{greetingFor(now.getHours())}</div>
   <h2>Hello, I'm Helix</h2>
   <p className="sky-invitation">How can I help you, <strong>{userName}</strong>?</p>
   <div className="sky-celestial-grid">
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">☼</span><span><small>Sunrise</small><b>{sun?.rise|| (locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">☀</span><span><small>Sunset</small><b>{sun?.set|| (locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon moon-symbol" aria-hidden="true">☾</span><span><small>Moon phase</small><b>{moon.name}</b></span></div>
   </div>
   <p className="sky-date-line">{now.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})} · {now.toLocaleDateString([], {weekday:'long',month:'long',day:'numeric'})} · {moon.illumination}% illuminated</p>
  </div>
 </section>;
}
