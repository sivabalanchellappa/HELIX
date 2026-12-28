import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Activity, ArrowDown, ArrowRight, Bot, Code2, Check, CheckCircle2, Circle, ClipboardCheck, Clock3, FileText, FlaskConical, GitBranch, Loader2, Pause, Play, Plus, RefreshCw, ShieldCheck, Sparkles, Trash2, Workflow, X, XCircle, Compass, Monitor, Shield, Layers3 } from 'lucide-react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { deleteAgentTask, loadAgentTasks, saveAgentTask } from '../lib/agentxWorkspace';
import { apiUrl } from '../lib/apiBase';

const STAGES = [
  { id: 'research', agent: 'Researcher', title: 'Research & evidence', icon: FlaskConical, color: '#7dd3fc' },
  { id: 'analysis', agent: 'Analyst', title: 'Analysis & strategy', icon: Activity, color: '#c4b5fd' },
  { id: 'development', agent: 'Developer', title: 'Implementation & code', icon: GitBranch, color: '#86efac' },
  { id: 'documentation', agent: 'Documentation', title: 'Final deliverable', icon: FileText, color: '#fda4af' }
];
const EMPTY_STATUSES = { Planner: 'queued', Researcher: 'queued', Analyst: 'queued', Developer: 'queued', Documentation: 'queued', Supervisor: 'queued' };
const localKey = uid => 'hitler-ai-agentx-' + (uid || 'guest');

async function callAgentX(path, payload, getAuthToken) {
  const token = await getAuthToken?.();
  if (!token) throw new Error('Your HELIX sign-in session is unavailable. Sign in again and retry.');
  const options = {
    method: 'POST',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    cache: 'no-store',
    body: JSON.stringify(payload)
  };
  let response;
  try {
    response = await fetch(apiUrl(path), options);
  } catch (primaryError) {
    // If the configured API host is unreachable (for example, a stale Render
    // base URL or a CORS rejection), retry the same authenticated request
    // against the Vercel same-origin function route.
    let configuredIsSameOrigin = false;
    try { configuredIsSameOrigin = new URL(apiUrl(path), window.location.origin).origin === window.location.origin; } catch {}
    if (configuredIsSameOrigin) {
      throw new Error('AGENTX could not reach the HELIX API. Check your network connection and API availability, then retry.');
    }
    try {
      response = await fetch(path, options);
    } catch {
      throw new Error('AGENTX cannot reach either the configured API server or the HELIX API route. Check the API base URL, CORS allowed origins, and server health.');
    }
  }
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; }
  catch { throw new Error('AGENTX received an invalid API response (HTTP ' + response.status + '). Check the backend function logs.'); }
  if (!response.ok) throw new Error(data.error || 'AGENTX request failed (HTTP ' + response.status + ').');
  return data;
}

function timeLabel(value) {
  if (!value) return 'Just now';
  try { return new Date(value).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }); }
  catch { return 'Recent'; }
}

export default function AgentX({ user, getAuthToken, notify, onNavigate = () => {}, initialSection = 'studio', onSectionChange = () => {} }) {
  const [objective, setObjective] = useState('');
  const [mode, setMode] = useState('fast');
  const [tasks, setTasks] = useState([]);
  const [activeId, setActiveId] = useState(null);
  const [creating, setCreating] = useState(false);
  const [running, setRunning] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(true);
  const [tab, setTab] = useState('plan');
  const [workspaceSection, setWorkspaceSection] = useState(initialSection);
  useEffect(() => { setWorkspaceSection(initialSection); }, [initialSection]);
  useEffect(() => { onSectionChange(workspaceSection); }, [workspaceSection, onSectionChange]);
  const [localError, setLocalError] = useState('');
  const [neuraleseStatus, setNeuraleseStatus] = useState(null);
  const pauseRequested = useRef(false);
  const activeTask = useMemo(() => tasks.find(task => task.id === activeId) || null, [tasks, activeId]);
  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const token = await getAuthToken?.();
        if (!token) return;
        const response = await fetch(apiUrl('/api/neuralese/status'), { headers: { Authorization: 'Bearer ' + token } });
        const data = await response.json().catch(() => ({}));
        if (response.ok && !cancelled) setNeuraleseStatus(data);
      } catch {}
    })();
    return () => { cancelled = true; };
  }, [getAuthToken]);


  const persist = useCallback(async nextTask => {
    // Keep local persistence based on the latest state, not the render closure
    // captured when a multi-stage workflow started.
    setTasks(current => {
      const merged = [nextTask, ...current.filter(task => task.id !== nextTask.id)].slice(0, 30);
      try { localStorage.setItem(localKey(user?.uid), JSON.stringify(merged)); } catch {}
      return merged;
    });
    // Firestore is a background sync; never block the visible planner on it.
    if (user?.uid) {
      void saveAgentTask(user.uid, nextTask).catch(error => {
        notify?.('Cloud sync issue: ' + error.message);
      });
    }
  }, [user?.uid, notify]);

  useEffect(() => {
    let cancelled = false;
    setLoadingHistory(true);
    const local = (() => { try { return JSON.parse(localStorage.getItem(localKey(user?.uid)) || '[]'); } catch { return []; } })();
    setTasks(local);
    if (local[0]?.id) setActiveId(local[0].id);
    (async () => {
      if (user?.uid) {
        try {
          const cloud = await loadAgentTasks(user.uid);
          if (!cancelled && cloud.length) {
            // A plan may be created while this initial cloud read is still in flight.
            // Merge against the latest state instead of replacing it, so a stale
            // history response cannot erase the newly-created local plan.
            const cloudById = new Map(cloud.map(task => [task.id, task]));
            const localById = new Map(local.map(task => [task.id, task]));
            setTasks(current => {
              const merged = new Map(cloudById);
              localById.forEach((task, id) => merged.set(id, { ...merged.get(id), ...task, id }));
              current.forEach(task => merged.set(task.id, { ...merged.get(task.id), ...task, id: task.id }));
              return [...merged.values()]
                .sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0))
                .slice(0, 30);
            });
            setActiveId(current => current || local[0]?.id || cloud[0]?.id || null);
          }
        } catch (error) {
          if (!cancelled) setLocalError('Cloud task history could not be loaded: ' + error.message);
        }
      }
      if (!cancelled) setLoadingHistory(false);
    })();
    return () => { cancelled = true; };
  }, [user?.uid]);

  const updateTask = useCallback(async (id, patch) => {
    const current = tasks.find(task => task.id === id);
    if (!current) return null;
    const next = { ...current, ...patch, updatedAt: Date.now() };
    await persist(next);
    return next;
  }, [tasks, persist]);

  const createPlan = async () => {
    if (!objective.trim() || creating || running) return;
    setCreating(true);
    setLocalError('');
    try {
      const response = await callAgentX('/api/agentx/plan', { prompt: objective.trim(), mode }, getAuthToken);
      const now = Date.now();
      const rawPlan = response.plan;
      if (!rawPlan || typeof rawPlan !== 'object' || Array.isArray(rawPlan)) {
        throw new Error('AGENTX did not return a structured execution plan. Please retry; no workflow was started.');
      }
      // Normalize every planner response to the four stages the execution engine runs.
      // This keeps the plan UI and the approved execution sequence in sync even if a
      // provider omits or renames one of the specialist tasks.
      const plannedTasks = Array.isArray(rawPlan.tasks) ? rawPlan.tasks : [];
      const plan = {
        ...rawPlan,
        objective: rawPlan.objective || objective.trim(),
        successCriteria: Array.isArray(rawPlan.successCriteria) ? rawPlan.successCriteria.filter(item => typeof item === 'string') : [],
        risks: Array.isArray(rawPlan.risks) ? rawPlan.risks.filter(item => typeof item === 'string') : [],
        tasks: STAGES.map(stage => {
          const match = plannedTasks.find(item => item && String(item.agent || '').toLowerCase() === stage.agent.toLowerCase());
          return {
            ...stage,
            title: typeof match?.title === 'string' && match.title.trim() ? match.title.trim() : stage.title,
            description: typeof match?.description === 'string' && match.description.trim() ? match.description.trim() : stage.title
          };
        })
      };
      const task = {
        id: globalThis.crypto?.randomUUID?.() || ('task-' + now),
        title: plan.title || objective.trim().slice(0, 60),
        objective: objective.trim(),
        mode,
        status: 'awaiting_approval',
        plan,
        outputs: {},
        agentStatuses: { ...EMPTY_STATUSES, Planner: 'complete' },
        approved: false,
        activeAgent: 'Planner',
        review: null,
        error: '',
        createdAt: now,
        updatedAt: now,
        completedAt: null
      };
      await persist(task);
      setActiveId(task.id);
      setTab('plan');
      setObjective('');
    } catch (error) {
      setLocalError(error.message);
    } finally { setCreating(false); }
  };

  const runWorkflow = async suppliedTask => {
    let current = suppliedTask || activeTask;
    if (!current || running) return;
    if (!current.approved) {
      setLocalError('Review and approve the plan before starting execution.');
      return;
    }
    pauseRequested.current = false;
    setRunning(true);
    setLocalError('');
    try {
      current = { ...current, status: 'running', error: '', activeAgent: current.activeAgent || 'Researcher', updatedAt: Date.now() };
      await persist(current);
      for (const stage of STAGES) {
        if (current.outputs?.[stage.agent]) continue;
        if (pauseRequested.current) break;
        current = {
          ...current,
          activeAgent: stage.agent,
          agentStatuses: { ...current.agentStatuses, [stage.agent]: 'running' },
          status: 'running',
          updatedAt: Date.now()
        };
        await persist(current);
        const result = await callAgentX('/api/agentx/agent', {
          agent: stage.agent,
          objective: current.objective,
          task: current.plan.tasks.find(item => item.agent === stage.agent) || stage,
          plan: current.plan,
          priorOutputs: current.outputs || {},
          mode: current.mode,
          approved: current.approved === true
        }, getAuthToken);
        current = {
          ...current,
          outputs: { ...current.outputs, [stage.agent]: result.output },
          agentStatuses: { ...current.agentStatuses, [stage.agent]: 'complete' },
          activeAgent: stage.agent,
          updatedAt: Date.now(),
          error: ''
        };
        await persist(current);
        if (pauseRequested.current) break;
      }
      if (pauseRequested.current) {
        current = { ...current, status: 'paused', updatedAt: Date.now() };
        await persist(current);
        setTab('activity');
        return;
      }
      current = { ...current, activeAgent: 'Supervisor', agentStatuses: { ...current.agentStatuses, Supervisor: 'running' }, updatedAt: Date.now() };
      await persist(current);
      const reviewResponse = await callAgentX('/api/agentx/review', {
        objective: current.objective,
        plan: current.plan,
        outputs: current.outputs,
        mode: current.mode
      }, getAuthToken);
      const review = reviewResponse.review;
      current = {
        ...current,
        review,
        status: review.decision === 'approved' ? 'completed' : 'review_required',
        agentStatuses: { ...current.agentStatuses, Supervisor: review.decision === 'approved' ? 'complete' : 'needs_revision' },
        activeAgent: 'Supervisor',
        completedAt: review.decision === 'approved' ? Date.now() : null,
        updatedAt: Date.now(),
        error: ''
      };
      await persist(current);
      setTab('results');
    } catch (error) {
      current = { ...current, status: 'paused', error: error.message, activeAgent: current.activeAgent, updatedAt: Date.now() };
      await persist(current);
      setLocalError(error.message);
    } finally { setRunning(false); }
  };

  const pause = async () => {
    pauseRequested.current = true;
    if (!running && activeTask) await updateTask(activeTask.id, { status: 'paused' });
  };

  const approveAndRun = async () => {
    if (!activeTask) return;
    const approved = { ...activeTask, approved: true, status: 'running', updatedAt: Date.now() };
    await persist(approved);
    await runWorkflow(approved);
  };

  const reviseAndRun = async () => {
    if (!activeTask) return;
    const targets = activeTask.review?.revisionTargets?.length ? activeTask.review.revisionTargets : STAGES.map(stage => stage.agent);
    const outputs = { ...(activeTask.outputs || {}) };
    const statuses = { ...activeTask.agentStatuses };
    targets.forEach(agent => { delete outputs[agent]; statuses[agent] = 'queued'; });
    statuses.Supervisor = 'queued';
    const revised = { ...activeTask, outputs, agentStatuses: statuses, review: null, status: 'running', error: '', completedAt: null, updatedAt: Date.now() };
    await persist(revised);
    await runWorkflow(revised);
  };

  const selectTask = task => { setActiveId(task.id); setTab(task.status === 'completed' || task.status === 'review_required' ? 'results' : 'plan'); setLocalError(''); };
  const removeTask = async (task, event) => {
    event?.stopPropagation();
    setTasks(current => current.filter(item => item.id !== task.id));
    if (activeId === task.id) setActiveId(tasks.find(item => item.id !== task.id)?.id || null);
    try { localStorage.setItem(localKey(user?.uid), JSON.stringify(tasks.filter(item => item.id !== task.id))); } catch {}
    if (user?.uid) {
      try { await deleteAgentTask(user.uid, task.id); } catch (error) { notify?.('Task removed locally; cloud delete failed: ' + error.message); }
    }
  };

  const progress = activeTask ? STAGES.filter(stage => activeTask.outputs?.[stage.agent]).length : 0;
  const isBusy = running || creating;

  return <section className="agentx-shell">
    <div className="agentx-hero">
      <div className="agentx-hero-copy">
        <div className="agentx-eyebrow"><span className="agentx-pulse" /> AGENTX WORKSPACE</div>
        <h1>AGENT<span>X</span></h1>
        <p>Collaborative planning. Specialist execution. Supervisor-verified delivery.</p>

      </div>
      <div className="agentx-orbit" aria-hidden="true"><div className="agentx-orbit-ring one"/><div className="agentx-orbit-ring two"/><div className="agentx-orbit-core"><Bot size={36}/></div><i/><b/><em/></div>
    </div>

    <nav className="agentx-tools" aria-label="AGENTX work areas">
      <button className={workspaceSection==='studio'?'active':''} type="button" onClick={() => setWorkspaceSection('studio')}><Layers3 size={18}/><span><b>Work Studio</b><small>Projects, coding and workflows</small></span><ArrowRight size={15}/></button>
      <button className={workspaceSection==='helixcode'?'active':''} type="button" onClick={() => setWorkspaceSection('helixcode')}><Code2 size={18}/><span><b>HELIX Code</b><small>Build, edit and test software</small></span><ArrowRight size={15}/></button>
      <button className={workspaceSection==='firm'?'active':''} type="button" onClick={() => setWorkspaceSection('firm')}><Activity size={18}/><span><b>Firm Supervision</b><small>Unified business operations</small></span><ArrowRight size={15}/></button>
      <button className={workspaceSection==='discover'?'active':''} type="button" onClick={() => setWorkspaceSection('discover')}><Compass size={18}/><span><b>Discover</b><small>Tools, skills and integrations</small></span><ArrowRight size={15}/></button>
      <button className={workspaceSection==='desktop'?'active':''} type="button" onClick={() => setWorkspaceSection('desktop')}><Monitor size={18}/><span><b>Remote Desktop</b><small>Authorized computer workspace</small></span><ArrowRight size={15}/></button>
      <button className={workspaceSection==='shield'?'active':''} type="button" onClick={() => setWorkspaceSection('shield')}><Shield size={18}/><span><b>Global Shield</b><small>Security and permissions</small></span><ArrowRight size={15}/></button>
    </nav>

    {workspaceSection === 'firm' ? <section className="agentx-firm">
      <div className="agentx-intro-row"><div><span className="agentx-kicker">BUSINESS COMMAND CENTRE</span><h2>Firm Supervision</h2><p>Bring your website, social channels, customer conversations, commerce and fulfilment into one supervised operations view.</p></div><div className="agentx-security-note"><ShieldCheck size={17}/><span>Permission-first operations<br/><b>Connect accounts before live monitoring</b></span></div></div>
      <div className="agentx-firm-stats"><article><small>CONNECTED CHANNELS</small><strong>0 / 8</strong><span>Awaiting account connections</span></article><article><small>OPEN BUSINESS ISSUES</small><strong>—</strong><span>Live data not connected</span></article><article><small>ORDERS & DELIVERY</small><strong>—</strong><span>Commerce integration required</span></article><article><small>DAILY OPERATIONS</small><strong>Not synced</strong><span>Connect sources to build reports</span></article></div>
      <div className="agentx-firm-heading"><div><span className="agentx-kicker">CONNECTED BUSINESS ECOSYSTEM</span><h3>Channels and accounts</h3></div><button className="agentx-secondary" onClick={()=>onNavigate('Plugins')}>Manage integrations <ArrowRight size={14}/></button></div>
      <div className="agentx-connect-grid">{[['Website','Site health, uptime, SEO, forms and maintenance'],['Instagram','Content, engagement, comments and campaign insights'],['Facebook','Pages, messages, ads and audience activity'],['WhatsApp','Customer conversations and support queues'],['X / Twitter','Mentions, replies, brand sentiment and updates'],['YouTube','Channel analytics, comments and publishing'],['Orders & payments','Order status, payment exceptions and refunds'],['Delivery & fulfilment','Dispatch, tracking, delays and delivery issues']].map(([name,desc])=><article className="agentx-connect-card" key={name}><div><b>{name}</b><span className="agentx-disconnected">NOT CONNECTED</span></div><p>{desc}</p><button onClick={()=>onNavigate('Plugins')}>Connect source <ArrowRight size={13}/></button></article>)}</div>
      <div className="agentx-firm-heading"><div><span className="agentx-kicker">AUTOMATION CONTROL ROOM</span><h3>Recent jobs and work</h3></div><button className="agentx-secondary" onClick={()=>setWorkspaceSection('studio')}>Open Work Studio <ArrowRight size={14}/></button></div>
      <div className="agentx-ops-grid">{tasks.slice(0,6).map(task=><article className="agentx-ops-card" key={task.id}><Workflow size={17}/><b>{task.title}</b><p>{task.objective}</p><small>{String(task.status || 'queued').replaceAll('_',' ')} · {timeLabel(task.updatedAt)}</small><button className="agentx-secondary" onClick={()=>{setActiveId(task.id);setWorkspaceSection('studio');setTab(task.status==='completed'||task.status==='review_required'?'results':'plan')}}>Open job <ArrowRight size={13}/></button></article>)}{tasks.length===0&&<article className="agentx-ops-card"><Workflow size={17}/><b>No automation jobs yet</b><p>Create a supervised task in Work Studio. Its plan, agent activity and deliverables will appear here.</p><button className="agentx-secondary" onClick={()=>setWorkspaceSection('studio')}>Create first job <ArrowRight size={13}/></button></article>}</div>
      <div className="agentx-firm-heading"><div><span className="agentx-kicker">OPERATIONS CONTROL</span><h3>Daily business workflow</h3></div></div>
      <div className="agentx-ops-grid">{[['Daily briefing','Revenue, traffic, engagement, customer demand and priority changes.'],['Issues & maintenance','Website errors, broken links, service incidents and assigned fixes.'],['Promotion & development','Campaign calendar, content approvals, product launches and growth tasks.'],['Customer support','Unified enquiries, response ownership, escalations and follow-up.'],['Orders & delivery','Order exceptions, dispatch progress, delivery delays and returns.'],['Automation jobs','Scheduled reports, alerts and approved repeatable workflows.']].map(([name,desc])=><article className="agentx-ops-card" key={name}><Activity size={17}/><b>{name}</b><p>{desc}</p><small>Available after relevant sources are connected</small></article>)}</div>
      <p className="agentx-firm-note">No channel is being monitored yet. Connect each official account through an authorized integration; AGENTX will then be able to show supported data, alerts and approval-gated actions. It will not claim live status from disconnected accounts.</p>
    </section> : workspaceSection === 'discover' ? <section className="agentx-area-panel"><span className="agentx-kicker">DISCOVER</span><h2>Find capabilities for your work</h2><p>Explore connected apps, reusable workflows and specialist skills for your business and engineering tasks.</p><div className="agentx-ops-grid">{[['Integrations','Connect GitHub, design tools, cloud services and business channels.'],['Workflow library','Start from repeatable research, development and reporting processes.'],['Specialist agents','Coordinate planning, research, analysis, development and quality review.']].map(([name,desc])=><article className="agentx-ops-card" key={name}><Compass size={17}/><b>{name}</b><p>{desc}</p><button className="agentx-secondary" onClick={()=>onNavigate(name==='Integrations'?'Plugins':'Work Studio')}>Explore <ArrowRight size={13}/></button></article>)}</div></section> : workspaceSection === 'desktop' ? <section className="agentx-area-panel"><span className="agentx-kicker">REMOTE DESKTOP</span><h2>Authorized computer workspace</h2><p>Connect a supported HELIX desktop session to inspect and operate the computer with explicit user approval.</p><div className="agentx-security-note"><ShieldCheck size={17}/><span>Device access is permission-gated<br/><b>No computer is connected by this screen alone</b></span></div><button className="agentx-primary" onClick={()=>onNavigate('Remote Desktop')}>Open remote desktop controls <ArrowRight size={14}/></button></section> : workspaceSection === 'shield' ? <section className="agentx-area-panel"><span className="agentx-kicker">GLOBAL SHIELD</span><h2>Security oversight</h2><p>Review account connections, access permissions, service health, security alerts and defensive maintenance.</p><div className="agentx-ops-grid">{[['Access & permissions','Review connected accounts and device grants.'],['Threat & anomaly review','Triage suspicious activity from connected security sources.'],['Defensive maintenance','Track updates, backups and configuration checks.']].map(([name,desc])=><article className="agentx-ops-card" key={name}><ShieldCheck size={17}/><b>{name}</b><p>{desc}</p></article>)}</div><p className="agentx-firm-note">Security status remains unverified until relevant sources are connected and checked.</p></section> : workspaceSection === 'helixcode' ? <section className="agentx-engineering">
      <div className="agentx-intro-row"><div><span className="agentx-kicker">AGENTX / HELIX CODE</span><h2>HELIX Code</h2><p>Plan software features, architecture, debugging, migrations, tests and technical documentation with the Developer agent and the full AGENTX team.</p></div><div className="agentx-engineering-actions"><div className="agentx-security-note"><Code2 size={17}/><span>Developer workflow<br/><b>Plan → Build → Test → Review</b></span></div><button type="button" className="agentx-secondary" onClick={()=>setWorkspaceSection('studio')}>Back to Work Studio</button></div></div>
      <div className="agentx-engineering-grid">
       <article className="agentx-engineering-card"><Code2 size={20}/><b>Software development</b><p>Feature implementation, API design, frontend and backend engineering, refactoring and code review.</p></article>
       <article className="agentx-engineering-card"><GitBranch size={20}/><b>Debug & migration</b><p>Trace errors, explain root causes, modernize codebases and plan safe migrations.</p></article>
       <article className="agentx-engineering-card"><FlaskConical size={20}/><b>Quality engineering</b><p>Test strategy, unit and integration tests, automation plans and release verification.</p></article>
       <article className="agentx-engineering-card"><ShieldCheck size={20}/><b>Secure engineering</b><p>Threat modelling, dependency review and defensive coding practices.</p></article>
      </div>
      <div className="agentx-engineering-languages"><span className="agentx-kicker">BROAD LANGUAGE & STACK COVERAGE</span><div>{['JavaScript','TypeScript','Python','Java','C','C++','C#','Go','Rust','PHP','Ruby','Swift','Kotlin','Dart','SQL','HTML','CSS','Bash','PowerShell','R','MATLAB','Scala','Elixir','Haskell'].map(language=><span key={language}>{language}</span>)}</div><small>Coverage depends on the selected model, repository context and connected tools. Every generated change should be tested in its target environment.</small></div>
      <div className="agentx-create glass-surface"><label htmlFor="agentx-engineering-objective">ENGINEERING TASK</label><textarea id="agentx-engineering-objective" rows="4" maxLength="4000" value={objective} onChange={event=>setObjective(event.target.value)} placeholder="Describe the application, programming language, bug, feature, architecture or engineering task…"/><div className="agentx-create-footer"><div className="agentx-mode"><span>REASONING DEPTH</span><select aria-label="Engineering reasoning depth" value={mode} onChange={event=>setMode(event.target.value)}><option value="fast">Fast</option><option value="balanced">Balanced</option><option value="deep">Deep analysis</option></select><small>{objective.length}/4000</small></div><button className="agentx-primary" disabled={!objective.trim()||isBusy} onClick={()=>{setWorkspaceSection('studio');createPlan()}}><Code2 size={16}/> Plan engineering work <ArrowRight size={15}/></button></div></div>
    </section> : <>
    <div className="agentx-engineering-launch"><div><span className="agentx-kicker">HELIX CODE</span><h3>HELIX Code</h3><p>Developer-focused coding, debugging, architecture, migrations and test planning across supported languages.</p></div><button type="button" className="agentx-primary" onClick={()=>setWorkspaceSection('helixcode')}><Code2 size={16}/> Open HELIX Code <ArrowRight size={15}/></button></div>
    <div className="agentx-intro-row">
      <div><span className="agentx-kicker">NEW MISSION</span><h2>What should the team accomplish?</h2><p>Describe the outcome. AGENTX will draft a plan for your approval before any specialist work begins.</p></div>
      <div className="agentx-security-note"><ShieldCheck size={17}/><span>Approval gate enabled<br/><b>No external actions run automatically</b></span></div>
    </div>

    <div className="agentx-create glass-surface">
      <label htmlFor="agentx-objective">TASK OBJECTIVE</label>
      <textarea id="agentx-objective" rows="3" maxLength="4000" value={objective} onChange={event => setObjective(event.target.value)} placeholder="Example: Research a multi-agent architecture, compare suitable frameworks, design the implementation and prepare a final technical report..." />
      <div className="agentx-create-footer">
        <div className="agentx-mode"><span>REASONING DEPTH</span><select aria-label="Reasoning depth" value={mode} onChange={event => setMode(event.target.value)}><option value="fast">Fast</option><option value="balanced">Balanced</option><option value="deep">Deep analysis</option></select><small>{objective.length}/4000</small></div>
        <button className="agentx-primary" disabled={!objective.trim() || isBusy} onClick={createPlan}>{creating ? <Loader2 className="spin" size={16}/> : <Sparkles size={16}/>} Generate execution plan <ArrowRight size={15}/></button>
      </div>
    </div>

    {localError && <div className="agentx-alert"><XCircle size={17}/><span>{localError}</span><button onClick={() => setLocalError('')} aria-label="Dismiss error"><X size={15}/></button></div>}

    <div className="agentx-workspace-grid">
      <aside className="agentx-history glass-surface">
        <div className="agentx-panel-heading"><div><span className="agentx-kicker">WORKSPACE</span><h3>Task history</h3></div><span className="agentx-count">{tasks.length}</span></div>
        {loadingHistory ? <div className="agentx-empty-small"><Loader2 className="spin" size={18}/> Syncing tasks…</div> : tasks.length === 0 ? <div className="agentx-empty-small">Your planned workflows will appear here.</div> :
          <div className="agentx-history-list">{tasks.map(task => <div role="button" tabIndex={0} key={task.id} className={'agentx-history-item ' + (task.id === activeId ? 'selected' : '')} onClick={() => selectTask(task)} onKeyDown={event => { if (event.key === 'Enter' || event.key === ' ') selectTask(task); }}>
            <span className="agentx-history-icon"><Workflow size={16}/></span><span className="agentx-history-text"><b>{task.title}</b><small>{timeLabel(task.updatedAt)}</small><em className={'status-' + task.status}>{String(task.status || '').replaceAll('_', ' ')}</em></span><button className="agentx-delete" title="Delete task" aria-label={'Delete ' + task.title} onClick={event => removeTask(task, event)}><Trash2 size={13}/></button>
          </div>)}</div>}
        <div className="agentx-history-foot"><span><span className="agentx-pulse"/> YOUR PRIVATE TASK SPACE</span></div>
      </aside>

      <div className="agentx-main-panel">
        {!activeTask ? <div className="agentx-empty glass-surface"><div className="agentx-empty-icon"><Workflow size={30}/></div><h3>Ready when you are.</h3><p>Generate your first plan to see the Planner, four specialist agents and Supervisor work together.</p><div className="agentx-empty-steps"><span>01 / PLAN</span><ArrowRight size={13}/><span>02 / APPROVE</span><ArrowRight size={13}/><span>03 / EXECUTE</span><ArrowRight size={13}/><span>04 / REVIEW</span></div></div> :
          <>
            <div className="agentx-active-head glass-surface"><div><span className="agentx-kicker">ACTIVE WORKFLOW / {activeTask.mode?.toUpperCase()}</span><h2>{activeTask.title}</h2><p>{activeTask.objective}</p></div><span className={'agentx-status status-' + activeTask.status}>{String(activeTask.status || '').replaceAll('_', ' ')}</span></div>
            <div className="agentx-tabs"><button className={tab === 'plan' ? 'active' : ''} onClick={() => setTab('plan')}>Execution plan</button><button className={tab === 'activity' ? 'active' : ''} onClick={() => setTab('activity')}>Agent monitor</button><button className={tab === 'results' ? 'active' : ''} onClick={() => setTab('results')}>Deliverables</button></div>
            {tab === 'plan' && <div className="agentx-plan-panel glass-surface">
              <div className="agentx-panel-heading"><div><span className="agentx-kicker">PLANNER / HEAD</span><h3>Proposed execution strategy</h3></div><span className="agentx-plan-badge"><ClipboardCheck size={14}/> HUMAN APPROVAL REQUIRED</span></div>
              <p className="agentx-plan-objective">{activeTask.plan?.objective || activeTask.objective}</p>
              <div className="agentx-criteria"><div><b>Success criteria</b>{(activeTask.plan?.successCriteria || []).map((item,index)=><span key={index}><Check size={13}/>{item}</span>)}</div><div><b>Risks & limitations</b>{(activeTask.plan?.risks || []).map((item,index)=><span key={index}><ShieldCheck size={13}/>{item}</span>)}</div></div>
              <div className="agentx-timeline">{STAGES.map((stage,index)=>{const task=activeTask.plan?.tasks?.find(item=>item.agent===stage.agent);const Icon=stage.icon;return <div className="agentx-stage" key={stage.agent}><div className="agentx-stage-top"><span className="agentx-stage-number">0{index+1}</span><span className="agentx-stage-icon" style={{'--stage':stage.color}}><Icon size={17}/></span><div><b>{task?.title || stage.title}</b><small>{stage.agent}</small></div><span className={'agentx-stage-status status-' + (activeTask.agentStatuses?.[stage.agent] || 'queued')}>{activeTask.agentStatuses?.[stage.agent] || 'queued'}</span></div><p>{task?.description || stage.title}</p></div>})}</div>
              <div className="agentx-approval-row">{activeTask.approved ? <span className="agentx-approved"><CheckCircle2 size={16}/> Plan approved</span> : <span className="agentx-awaiting"><Clock3 size={16}/> Awaiting your approval</span>}
                {!activeTask.approved && <button className="agentx-primary" disabled={isBusy} onClick={approveAndRun}><CheckCircle2 size={16}/> Approve plan & execute <ArrowRight size={15}/></button>}
                {activeTask.approved && activeTask.status !== 'completed' && activeTask.status !== 'review_required' && <button className="agentx-primary" disabled={isBusy} onClick={() => runWorkflow(activeTask)}><Play size={15}/> {activeTask.status === 'paused' ? 'Resume workflow' : 'Continue workflow'}</button>}
              </div>
            </div>}
            {tab === 'activity' && <div className="agentx-monitor glass-surface">
              <div className="agentx-panel-heading"><div><span className="agentx-kicker">LIVE ORCHESTRATION</span><h3>Agent activity monitor</h3></div><span className="agentx-progress-label">{progress}/4 stages complete</span></div>
              <div className="agentx-progress"><span style={{width: (progress / 4 * 100) + '%'}}/></div>
              <div className="agentx-monitor-list"><div className="agentx-monitor-row"><span className="agentx-monitor-avatar">P</span><div><b>Planner / Head</b><small>Task decomposition and dependency mapping</small></div><span className="status-complete">complete</span></div>
                {STAGES.map(stage=>{const Icon=stage.icon;const status=activeTask.agentStatuses?.[stage.agent] || 'queued';return <div className="agentx-monitor-row" key={stage.agent}><span className="agentx-monitor-avatar" style={{'--stage':stage.color}}><Icon size={16}/></span><div><b>{stage.agent}</b><small>{stage.title}</small></div><span className={'status-' + status}>{status.replaceAll('_',' ')}</span></div>})}
                <div className="agentx-monitor-row"><span className="agentx-monitor-avatar supervisor"><ShieldCheck size={16}/></span><div><b>Supervisor</b><small>Quality validation and revision routing</small></div><span className={'status-' + (activeTask.agentStatuses?.Supervisor || 'queued')}>{activeTask.agentStatuses?.Supervisor || 'queued'}</span></div></div>
              {running ? <button className="agentx-secondary" onClick={pause}><Pause size={15}/> Pause after current agent</button> : activeTask.approved && activeTask.status !== 'completed' && <button className="agentx-primary" onClick={() => runWorkflow(activeTask)}><Play size={15}/> Resume execution</button>}
            </div>}
            {tab === 'results' && <div className="agentx-results">
              {activeTask.review && <div className="agentx-review glass-surface"><div className="agentx-review-score"><span>SUPERVISOR SCORE</span><strong>{activeTask.review.score}<small>/100</small></strong></div><div className="agentx-review-copy"><span className="agentx-kicker">QUALITY GATE / SUPERVISOR</span><h3>{activeTask.review.decision === 'approved' ? 'Deliverable approved' : 'Revision recommended'}</h3><p>{activeTask.review.summary}</p>{activeTask.review.issues?.length > 0 && <ul>{activeTask.review.issues.map((issue,index)=><li key={index}>{issue}</li>)}</ul>}</div></div>}
              {STAGES.filter(stage => activeTask.outputs?.[stage.agent]).map(stage=><article className="agentx-output glass-surface" key={stage.agent}><header><span className="agentx-output-agent" style={{'--stage':stage.color}}><Bot size={15}/>{stage.agent}</span><button className="agentx-copy" onClick={() => { navigator.clipboard?.writeText(activeTask.outputs[stage.agent]); notify?.('Copied ' + stage.agent + ' deliverable.'); }}>Copy output</button></header><div className="agentx-markdown"><ReactMarkdown remarkPlugins={[remarkGfm]}>{activeTask.outputs[stage.agent]}</ReactMarkdown></div></article>)}
              {!activeTask.review && <div className="agentx-empty-small">The Supervisor review appears when all four specialist stages finish.</div>}
              {activeTask.status === 'review_required' && <button className="agentx-primary" disabled={isBusy} onClick={reviseAndRun}><RefreshCw size={15}/> Revise flagged work & review again</button>}
              {activeTask.status === 'completed' && <div className="agentx-complete-note"><CheckCircle2 size={16}/> Supervisor approved this workflow. Review the deliverables above before using them.</div>}
            </div>}
          </>
        }
      </div>
    </div>
    </>}
  </section>;
}
