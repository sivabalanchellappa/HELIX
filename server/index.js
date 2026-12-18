import 'dotenv/config';
import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import cors from 'cors';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, analyzeScreen } from './src/ai.js';
import { initializeApp, applicationDefault, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
if (!getApps().length) initializeApp({ credential: applicationDefault(), projectId: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744' });
const userRequestWindows = new Map();
const requireFirebaseUser = async (req,res,next) => {
  try {
    const token=(req.headers.authorization||'').replace(/^Bearer\s+/i,'');
    if(!token) return res.status(401).json({error:'Sign in is required.'});
    req.firebaseUser=await getAuth().verifyIdToken(token);
    const now=Date.now();
    const window=userRequestWindows.get(req.firebaseUser.uid);
    if(!window || now-window.startedAt >= 15*60*1000) {
      userRequestWindows.set(req.firebaseUser.uid,{startedAt:now,count:1});
    } else if(window.count >= 180) {
      return res.status(429).json({error:'Request limit reached. Wait a few minutes and try again.'});
    } else {
      window.count++;
    }
    next();
  } catch {
    return res.status(401).json({error:'Your session is invalid or expired. Please sign in again.'});
  }
};

const app = express();
const __dirname = path.dirname(fileURLToPath(import.meta.url));
app.use(cors({ origin: process.env.CLIENT_ORIGIN?.split(',') || true }));
app.use(express.json({ limit: '6mb' }));
app.get('/api/health', (_req,res) => res.json({ ok:true, service:'hitler-ai-mobile-api', provider:process.env.AI_PROVIDER || 'auto', model:process.env.ASTRA_MODEL || process.env.OLLAMA_MODEL || process.env.OPENROUTER_MODEL || process.env.GEMINI_MODEL || 'unconfigured' }));
app.post('/api/vision', requireFirebaseUser, async (req,res) => {
  try {
    const { imageBase64, mimeType, prompt } = req.body || {};
    const answer = await analyzeScreen({ imageBase64, mimeType, prompt });
    res.json({ answer, model: process.env.GEMINI_MODEL || process.env.OPENAI_MODEL || process.env.OPENROUTER_MODEL || process.env.ANTHROPIC_MODEL || 'configured-vision-model' });
  } catch(e) { console.error(e); res.status(e.status || 500).json({ error: e.message || 'Screen analysis failed.' }); }
});
app.post('/api/chat', requireFirebaseUser, async (req,res) => {
  try {
    const { messages=[], agent='Head', mode='balanced', prompt='' } = req.body || {};
    if (!prompt.trim()) return res.status(400).json({error:'A prompt is required.'});
    const answer = await chat({messages,agent,mode,prompt});
    res.json({answer,model:process.env.ASTRA_MODEL || process.env.OLLAMA_MODEL || process.env.OPENROUTER_MODEL || process.env.GEMINI_MODEL || 'local-model'});
  } catch(e) { console.error(e); res.status(e.status || 500).json({error:e.message || 'AI request failed.'}); }
});
app.post('/api/council', requireFirebaseUser, async (req,res) => {
  try {
    const { prompt='', mode='deep' } = req.body || {};
    if (!prompt.trim()) return res.status(400).json({error:'A prompt is required.'});
    res.json(await council(prompt,mode));
  } catch(e) { console.error(e); res.status(e.status || 500).json({error:e.message || 'Council request failed.'}); }
});
app.post('/api/agentx/plan', requireFirebaseUser, async (req,res) => {
  try {
    const { prompt = '', mode = 'deep' } = req.body || {};
    if (!String(prompt).trim()) return res.status(400).json({ error: 'A task objective is required.' });
    const plan = await planAgentX({ prompt, mode });
    res.json({ plan });
  } catch (error) { console.error(error); res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' }); }
});
app.post('/api/agentx/agent', requireFirebaseUser, async (req,res) => {
  try {
    const { agent, objective, task, plan, priorOutputs = {}, mode = 'balanced' } = req.body || {};
    if (!String(objective || '').trim() || !task) return res.status(400).json({ error: 'The approved objective and assigned task are required.' });
    const output = await runAgentXAgent({ agent, objective, task, plan, priorOutputs, mode });
    res.json({ agent, output });
  } catch (error) { console.error(error); res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' }); }
});
app.post('/api/agentx/review', requireFirebaseUser, async (req,res) => {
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