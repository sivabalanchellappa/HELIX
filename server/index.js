import 'dotenv/config';
import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import cors from 'cors';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, getAIStatus } from './src/ai.js';
import { initializeApp, applicationDefault, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
if (!getApps().length) initializeApp({ credential: applicationDefault(), projectId: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744' });
const requireFirebaseUser = async (req,res,next) => { try { const token=(req.headers.authorization||'').replace(/^Bearer\s+/i,''); if(!token) return res.status(401).json({error:'Sign in is required.'}); req.firebaseUser=await getAuth().verifyIdToken(token); next(); } catch { return res.status(401).json({error:'Your session is invalid or expired. Please sign in again.'}); } };

const app = express();
const __dirname = path.dirname(fileURLToPath(import.meta.url));
app.use(cors({ origin: process.env.CLIENT_ORIGIN?.split(',') || true }));
app.use(express.json({ limit: '1mb' }));
app.get('/api/health', (_req,res) => res.json({ ok:true, service:'hitler-ai-api', ai:getAIStatus() }));
app.get('/api/ai/status', (_req,res) => {
  const status = getAIStatus();
  res.json({ ...status, ready: status.configured });
});
const requestWindows = new Map();
function aiRateLimit(req,res,next) {
  const key = req.firebaseUser?.uid || req.ip;
  const now = Date.now();
  const entry = requestWindows.get(key) || { start: now, count: 0 };
  if (now - entry.start >= 60_000) { entry.start = now; entry.count = 0; }
  entry.count += 1;
  requestWindows.set(key, entry);
  if (requestWindows.size > 5000) {
    for (const [id, value] of requestWindows) if (now - value.start > 120_000) requestWindows.delete(id);
  }
  if (entry.count > Number(process.env.AI_REQUESTS_PER_MINUTE || 20)) return res.status(429).json({ error:'AI request limit reached. Please wait a minute and retry.' });
  next();
}
app.post('/api/chat', requireFirebaseUser, aiRateLimit, async (req,res) => {
  try {
    const { messages=[], agent='Head', mode='balanced', prompt='' } = req.body || {};
    if (typeof prompt !== 'string' || !prompt.trim() || prompt.length > 20000) return res.status(400).json({error:'A prompt between 1 and 20,000 characters is required.'});
    const answer = await chat({messages,agent,mode,prompt});
    res.json({answer,model:process.env.GEMINI_MODEL || 'gemini-2.5-flash'});
  } catch(e) { console.error(e); res.status(e.status || 500).json({error:e.message || 'AI request failed.'}); }
});
app.post('/api/council', requireFirebaseUser, aiRateLimit, async (req,res) => {
  try {
    const { prompt='', mode='deep' } = req.body || {};
    if (!prompt.trim()) return res.status(400).json({error:'A prompt is required.'});
    res.json(await council(prompt,mode));
  } catch(e) { console.error(e); res.status(e.status || 500).json({error:e.message || 'Council request failed.'}); }
});
app.post('/api/agentx/plan', requireFirebaseUser, aiRateLimit, async (req,res) => {
  try {
    const { prompt = '', mode = 'deep' } = req.body || {};
    if (!String(prompt).trim()) return res.status(400).json({ error: 'A task objective is required.' });
    const plan = await planAgentX({ prompt, mode });
    res.json({ plan });
  } catch (error) { console.error(error); res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' }); }
});
app.post('/api/agentx/agent', requireFirebaseUser, aiRateLimit, async (req,res) => {
  try {
    const { agent, objective, task, plan, priorOutputs = {}, mode = 'balanced' } = req.body || {};
    if (!String(objective || '').trim() || !task) return res.status(400).json({ error: 'The approved objective and assigned task are required.' });
    const output = await runAgentXAgent({ agent, objective, task, plan, priorOutputs, mode });
    res.json({ agent, output });
  } catch (error) { console.error(error); res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' }); }
});
app.post('/api/agentx/review', requireFirebaseUser, aiRateLimit, async (req,res) => {
  try {
    const { objective = '', plan, outputs, mode = 'deep' } = req.body || {};
    if (!String(objective).trim() || !plan || !outputs) return res.status(400).json({ error: 'The completed task and deliverables are required for review.' });
    const review = await reviewAgentX({ objective, plan, outputs, mode });
    res.json({ review });
  } catch (error) { console.error(error); res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' }); }
});
app.use(express.static(path.resolve(__dirname, '../dist')));
app.get('*', (_req, res) => res.sendFile(path.resolve(__dirname, '../dist/index.html')));
if (process.env.NODE_ENV === 'production') {
  const dist = new URL('../dist/', import.meta.url);
  app.use(express.static(dist.pathname));
  app.get('*', (_req,res) => res.sendFile(new URL('../dist/index.html', import.meta.url).pathname));
}
const port=Number(process.env.PORT || 8787);
app.listen(port,()=>console.log(`Hitler AI API listening on ${port}`));