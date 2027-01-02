import React,{useEffect,useMemo,useState} from 'react';
import './HomeSkyMatrix.css';

const SYNODIC_MONTH=29.530588853;
const NEW_MOON_EPOCH=Date.UTC(2000,0,6,18,14);
const LOGO_SRC=`${import.meta.env.BASE_URL}helix-logo.jpg`;

function moonDetails(date){
 const age=((date.getTime()-NEW_MOON_EPOCH)/86400000%SYNODIC_MONTH+SYNODIC_MONTH)%SYNODIC_MONTH;
 const phase=age/SYNODIC_MONTH,illumination=(1-Math.cos(phase*2*Math.PI))/2;
 const names=['New moon','Waxing crescent','First quarter','Waxing gibbous','Full moon','Waning gibbous','Last quarter','Waning crescent'];
 return {name:names[Math.round(phase*8)%8],illumination:Math.round(illumination*100),phase};
}
function greetingFor(hour){if(hour>=5&&hour<12)return 'Good morning';if(hour>=12&&hour<17)return 'Good afternoon';if(hour>=17&&hour<21)return 'Good evening';return 'Good night';}
function solarTime(date,lat,lon,isSunrise){
 const day=Math.floor((Date.UTC(date.getFullYear(),date.getMonth(),date.getDate())-Date.UTC(date.getFullYear(),0,0))/86400000);
 const lngHour=lon/15,t=day+((isSunrise?6:18)-lngHour)/24,M=.9856*t-3.289;
 let L=M+1.916*Math.sin(M*Math.PI/180)+.020*Math.sin(2*M*Math.PI/180)+282.634;L=(L+360)%360;
 let RA=Math.atan(.91764*Math.tan(L*Math.PI/180))*180/Math.PI;RA=(RA+360)%360;RA+=(Math.floor(L/90)*90-Math.floor(RA/90)*90);RA/=15;
 const sinDec=.39782*Math.sin(L*Math.PI/180),cosDec=Math.cos(Math.asin(sinDec));
 const cosH=(Math.cos(90.833*Math.PI/180)-sinDec*Math.sin(lat*Math.PI/180))/(cosDec*Math.cos(lat*Math.PI/180));
 if(cosH>1||cosH< -1)return null;
 const H=(isSunrise?360-Math.acos(cosH)*180/Math.PI:Math.acos(cosH)*180/Math.PI)/15;
 const UT=(H+RA-.06571*t-6.622-lngHour+48)%24;
 const utcDate=new Date(Date.UTC(date.getFullYear(),date.getMonth(),date.getDate())+UT*3600000);
 return {minute:utcDate.getHours()*60+utcDate.getMinutes(),label:new Intl.DateTimeFormat(undefined,{hour:'numeric',minute:'2-digit'}).format(utcDate)};
}
function moonAboveHorizon(date,lat,lon,illumination){
 if(illumination<5)return false;
 const jd=date.getTime()/86400000+2440587.5,d=jd-2451543.5,rad=Math.PI/180;
 const N=(125.1228-.0529538083*d)*rad,i=5.1454*rad,w=(318.0634+.1643573223*d)*rad,M=(115.3654+13.0649929509*d)*rad;
 const E=M+.0549*Math.sin(M)*(1+.0549*Math.cos(M));
 const xv=60.2666*(Math.cos(E)-.0549),yv=60.2666*Math.sqrt(1-.0549*.0549)*Math.sin(E);
 const v=Math.atan2(yv,xv),r=Math.hypot(xv,yv),vw=v+w;
 const x=r*(Math.cos(N)*Math.cos(vw)-Math.sin(N)*Math.sin(vw)*Math.cos(i));
 const y=r*(Math.sin(N)*Math.cos(vw)+Math.cos(N)*Math.sin(vw)*Math.cos(i));
 const z=r*Math.sin(vw)*Math.sin(i),eclipticLon=Math.atan2(y,x),eclipticLat=Math.atan2(z,Math.hypot(x,y));
 const obliquity=(23.4393-3.563e-7*d)*rad;
 const ra=Math.atan2(Math.sin(eclipticLon)*Math.cos(obliquity)-Math.tan(eclipticLat)*Math.sin(obliquity),Math.cos(eclipticLon));
 const dec=Math.asin(Math.sin(eclipticLat)*Math.cos(obliquity)+Math.cos(eclipticLat)*Math.sin(obliquity)*Math.sin(eclipticLon));
 const gmst=((18.697374558+24.06570982441908*(jd-2451545))%24+24)%24;
 const localSidereal=(gmst+lon/15+24)%24,hourAngle=(localSidereal-ra/rad/15)*15*rad;
 const observerLat=lat*rad;
 const altitude=Math.asin(Math.sin(observerLat)*Math.sin(dec)+Math.cos(observerLat)*Math.cos(dec)*Math.cos(hourAngle))/rad;
 return altitude>-.5;
}
function dotTone(row,col,celestial,phase){
 const center=11.5,x=col-center,y=row-center,r=Math.hypot(x,y),base='matrix-field';
 if(celestial==='sun'){
  if(r<3.8)return 'sun-core';
  if(r<6.4)return 'sun-glow';
  if(r<9.5&&((row*7+col*11)%5!==0))return 'sun-halo';
  return base;
 }
 if(celestial==='moon'){
  const radius=7.1,inside=r<radius,waxing=phase<.5;
  const cycle=waxing?phase*2:(phase-.5)*2;
  const terminator=radius*(1-2*cycle);
  const lit=inside&&(waxing?x>=terminator:x<=terminator);
  if(lit)return r<3.1?'moon-core':'moon-lit';
  if(inside)return 'moon-shadow';
  if(r<9.5)return 'moon-halo';
 }
 return base;
}
export default function HomeSkyMatrix({userName='there',compact=false}){
 const [now,setNow]=useState(()=>new Date()),[coords,setCoords]=useState(null),[locationState,setLocationState]=useState('pending');
 const moon=useMemo(()=>moonDetails(now),[now]);
 useEffect(()=>{const timer=window.setInterval(()=>setNow(new Date()),30000);return()=>window.clearInterval(timer)},[]);
 useEffect(()=>{if(!navigator.geolocation){setLocationState('unavailable');return}navigator.geolocation.getCurrentPosition(p=>{setCoords({lat:p.coords.latitude,lon:p.coords.longitude});setLocationState('ready')},()=>setLocationState('denied'),{enableHighAccuracy:false,timeout:8000,maximumAge:3600000})},[]);
 const sun=useMemo(()=>coords?{rise:solarTime(now,coords.lat,coords.lon,true),set:solarTime(now,coords.lat,coords.lon,false)}:null,[coords,now]);
 const localMinute=now.getHours()*60+now.getMinutes();
 const isDay=sun?.rise&&sun?.set?localMinute>=sun.rise.minute&&localMinute<sun.set.minute:now.getHours()>=6&&now.getHours()<18;
 const moonVisible=coords?moonAboveHorizon(now,coords.lat,coords.lon,moon.illumination):moon.illumination>=12&&now.getHours()>=18;
 const celestial=isDay?'sun':moonVisible?'moon':'none';
 const dots=useMemo(()=>Array.from({length:24*24},(_,i)=>{const row=Math.floor(i/24),col=i%24;return <i key={i} className={dotTone(row,col,celestial,moon.phase)} aria-hidden="true"/>}),[celestial,moon.phase]);
 return <section className={`home-sky-matrix ${compact?'is-compact':''} ${celestial==='sun'?'is-day':celestial==='moon'?'is-night':'is-quiet'}`} aria-label="HELIX local sky and celestial visibility">
  <div className="sky-logo-watermark" aria-hidden="true"><img src={LOGO_SRC} alt=""/></div>
  <div className="sky-matrix-stage"><div className="sky-matrix-frame">
   <div className="sky-matrix-art" role="img" aria-label={celestial==='sun'?'Yellow sun rendered in the 24 by 24 Matrix':celestial==='moon'?'White moon rendered in the 24 by 24 Matrix':'Night sky Matrix with no visible celestial body'}>{dots}</div>
   <span className="sky-matrix-caption">{celestial==='sun'?'SUN · DAYLIGHT':celestial==='moon'?'MOON · VISIBLE':'SKY · HORIZON'}</span>
  </div></div>
  <div className="sky-greeting">
   <div className="sky-time-greeting">{greetingFor(now.getHours())}</div><h2>Hello, I'm Helix</h2>
   <p className="sky-invitation">How can I help you, <strong>{userName}</strong>?</p>
   <div className="sky-celestial-grid">
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">☼</span><span><small>Sunrise</small><b>{sun?.rise?.label||(locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon sun-symbol" aria-hidden="true">☀</span><span><small>Sunset</small><b>{sun?.set?.label||(locationState==='denied'?'Location off':'Locating…')}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon moon-symbol" aria-hidden="true">☾</span><span><small>Moon visibility</small><b>{coords?(moonVisible?'Visible now':'Below horizon'):'Checking location…'}</b></span></div>
    <div className="sky-celestial-item"><span className="sky-celestial-icon moon-symbol" aria-hidden="true">◐</span><span><small>Moon phase</small><b>{moon.name} · {moon.illumination}%</b></span></div>
   </div>
   <p className="sky-date-line">{now.toLocaleTimeString([], {hour:'2-digit',minute:'2-digit'})} · {now.toLocaleDateString([], {weekday:'long',month:'long',day:'numeric'})} · {locationState==='ready'?'Local sky':'Local time'}</p>
  </div>
 </section>;
}
