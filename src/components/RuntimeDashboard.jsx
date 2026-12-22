import React,{useCallback,useEffect,useState} from 'react';
import {Activity,RefreshCw,ShieldCheck,AlertCircle,Clock3,GitBranch,Layers3} from 'lucide-react';
import {apiUrl} from '../lib/apiBase';

function Metric({label,value,detail}) {
  return <div className="panel settings-panel" style={{minWidth:0}}>
    <div className="section-kicker">{label}</div>
    <h3 style={{overflowWrap:'anywhere'}}>{value ?? 'Not reported'}</h3>
    {detail&&<p>{detail}</p>}
  </div>;
}

export default function RuntimeDashboard({getAuthToken,notify}) {
  const [data,setData]=useState(null);
  const [loading,setLoading]=useState(false);
  const [error,setError]=useState('');
  const refresh=useCallback(async()=>{
    setLoading(true);setError('');
    try {
      const token=await getAuthToken?.();
      if(!token) throw new Error('Sign in again to inspect authenticated runtime telemetry.');
      const response=await fetch(apiUrl('/api/ai/runtime'),{headers:{Authorization:`Bearer ${token}`}});
      const raw=await response.text();
      let result={};
      try{result=raw?JSON.parse(raw):{}}catch{throw new Error(`Runtime endpoint returned invalid JSON (HTTP ${response.status}).`)}
      if(!response.ok) throw new Error(result.error||`Runtime request failed (HTTP ${response.status}).`);
      setData(result);
    } catch(e) {
      setError(e.message||'Unable to load runtime telemetry.');
      notify?.(e.message||'Unable to load runtime telemetry.');
    } finally {setLoading(false)}
  },[getAuthToken,notify]);
  useEffect(()=>{refresh()},[refresh]);
  const config=data?.configuration||{};
  const latest=data?.latestRequest;
  const date=latest?.observedAt?new Date(latest.observedAt).toLocaleString():null;
  return <section className="page-content">
    <div className="page-header"><div className="page-icon"><Activity size={21}/></div><div><span className="section-kicker">LIVE BACKEND TELEMETRY</span><h1>Runtime Intelligence</h1><p>Verified routing details captured by the backend after a successful chat request.</p></div><button className="subtle-btn" onClick={refresh} disabled={loading}><RefreshCw size={14}/>{loading?'Refreshing…':'Refresh'}</button></div>
    {error&&<div className="error-panel"><AlertCircle size={16}/> {error}</div>}
    <div className="settings-grid">
      <Metric label="Routing mode" value={config.provider||'Unknown'} detail="Configured provider selection mode"/>
      <Metric label="Configured route model" value={config.model||'Unknown'} detail="Deployment configuration; may be an alias"/>
      <Metric label="Last successful provider" value={latest?.provider||'No chat observed yet'} detail={latest?.fallbackUsed?'Fallback provider served this request':'Actual provider selected for latest successful request'}/>
      <Metric label="Provider-reported model" value={latest?.model||'Not yet observed'} detail={latest?.modelSource==='provider_response'?'Reported by the upstream response':'Configured model route; upstream ID unavailable'}/>
      <Metric label="Context window" value={latest?.contextWindow?latest.contextWindow.toLocaleString()+' tokens':'Not configured'} detail="Only shown when explicitly exposed by deployment configuration"/>
      <Metric label="Fallback routing" value={config.fallbackConfigured?'Configured':'Not configured'} detail={config.fallbackProvider||'No explicit fallback provider'}/>
    </div>
    <div className="panel settings-panel" style={{marginTop:18}}>
      <div className="section-kicker">LATEST CHAT REQUEST</div>
      {latest?<><div className="status-line"><span className="live-dot"/> PROVIDER RESPONSE CAPTURED <span>{latest.fallbackUsed?'FALLBACK':'PRIMARY'}</span></div>
        <div style={{display:'grid',gridTemplateColumns:'repeat(auto-fit,minmax(180px,1fr))',gap:14,marginTop:16}}>
          <div><small className="section-kicker">ATTEMPTED PROVIDERS</small><p>{(latest.attemptedProviders||[]).join(' → ')||'Not reported'}</p></div>
          <div><small className="section-kicker">REQUESTED MODE</small><p>{latest.routingMode||'Unknown'}</p></div>
          <div><small className="section-kicker">MODEL ID SOURCE</small><p>{latest.modelSource||'Unknown'}</p></div>
          <div><small className="section-kicker">OBSERVED AT</small><p>{date||'Unknown'}</p></div>
        </div>
      </>:<p>No successful chat request has been recorded for this signed-in account in the current backend process. Send a chat message, then refresh this page.</p>}
    </div>
    <div className="notice" style={{marginTop:14}}><ShieldCheck size={16}/> Secrets and provider URLs are never returned. Telemetry is scoped to your signed-in account and held in backend process memory; it resets when the service restarts. Model aliases may resolve to a different upstream model ID.</div>
  </section>;
}
