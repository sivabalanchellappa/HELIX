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
    res.json({answer,model:getAIStatus().model});
  } catch(e) { console.error(e); res.status(e.status || 500).json({error:e.message || 'AI request failed.'}); }
});
app.post('/api/council', requireFirebaseUser, aiRateLimit, async (req,res) => {
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, analyzeScreen } from './src/ai.js';
import { getFirebaseAuth } from './src/firebaseAdmin.js';

const app = express();
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const allowedOrigins = (process.env.CLIENT_ORIGIN || '')
  .split(',')
  .map(value => value.trim())
  .filter(Boolean);

app.disable('x-powered-by');
app.use(cors({
  origin: allowedOrigins.length
    ? (origin, callback) => callback(null, !origin || allowedOrigins.includes(origin))
    : true,
  methods: ['GET', 'POST', 'OPTIONS'],
  allowedHeaders: ['Content-Type', 'Authorization']
}));
app.use(express.json({ limit: '6mb' }));

const userRequestWindows = new Map();
const requestLimit = Math.max(1, Number(process.env.AI_REQUESTS_PER_15_MIN || 180));
async function requireFirebaseUser(req, res, next) {
  try {
    const token = String(req.headers.authorization || '').replace(/^Bearer\s+/i, '');
    if (!token) return res.status(401).json({ error: 'Sign in is required.' });
    req.firebaseUser = await getFirebaseAuth().verifyIdToken(token);
    const now = Date.now();
    const window = userRequestWindows.get(req.firebaseUser.uid);
    if (!window || now - window.startedAt >= 15 * 60 * 1000) {
      userRequestWindows.set(req.firebaseUser.uid, { startedAt: now, count: 1 });
    } else if (window.count >= requestLimit) {
      return res.status(429).json({ error: 'Request limit reached. Wait a few minutes and try again.' });
    } else {
      window.count++;
    }
    next();
  } catch (error) {
    console.error('Firebase token verification failed:', error.message);
    return res.status(401).json({ error: 'Your session is invalid or expired. Please sign in again.' });
  }
}

function providerStatus() {
  const provider = String(process.env.AI_PROVIDER || 'auto').toLowerCase();
  const configured = provider === 'astra'
    ? Boolean(process.env.OPENAI_API_KEY)
    : provider === 'vertex'
      ? Boolean(process.env.GOOGLE_CLOUD_PROJECT)
      : provider === 'gemini'
        ? Boolean(process.env.GEMINI_API_KEY)
        : provider === 'openai'
          ? Boolean(process.env.OPENAI_API_KEY && process.env.OPENAI_MODEL)
          : provider === 'anthropic'
            ? Boolean(process.env.ANTHROPIC_API_KEY && process.env.ANTHROPIC_MODEL)
            : provider === 'openrouter'
              ? Boolean(process.env.OPENROUTER_API_KEY)
              : provider === 'ollama'
                ? Boolean(process.env.OLLAMA_MODEL)
                : Boolean(process.env.OPENROUTER_API_KEY || process.env.OLLAMA_MODEL || process.env.GEMINI_API_KEY || process.env.OPENAI_API_KEY);
  const model = provider === 'astra' ? (process.env.ASTRA_MODEL || 'gpt-6.3-astra')
    : provider === 'vertex' ? (process.env.VERTEX_MODEL || 'gemini-2.5-flash')
      : provider === 'gemini' ? (process.env.GEMINI_MODEL || 'gemini-2.5-flash')
        : provider === 'ollama' ? (process.env.OLLAMA_MODEL || 'unconfigured')
          : provider === 'openrouter' ? (process.env.OPENROUTER_MODEL || 'openrouter/free')
            : provider === 'openai' ? (process.env.OPENAI_MODEL || 'unconfigured')
              : provider === 'anthropic' ? (process.env.ANTHROPIC_MODEL || 'unconfigured') : 'automatic';
  const fallbackProvider = String(process.env.AI_FALLBACK_PROVIDER || '').toLowerCase();
  const fallbackConfigured = fallbackProvider === 'ollama' && Boolean(process.env.OLLAMA_MODEL);
  return { provider, model, configured, fallbackProvider: fallbackProvider || null, fallbackConfigured };
}

app.get('/api/health', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json({ ok: true, service: 'hitler-ai-api', version: process.env.npm_package_version || '1.0.0' });
});
app.get('/api/ai/status', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json({ ok: true, ...providerStatus(), authentication: 'firebase-token-required' });
});

app.post('/api/vision', requireFirebaseUser, async (req, res) => {
  try {
    const { imageBase64, mimeType, prompt } = req.body || {};
    const answer = await analyzeScreen({ imageBase64, mimeType, prompt });
    res.json({ answer, model: process.env.GEMINI_MODEL || process.env.OPENAI_MODEL || process.env.OPENROUTER_MODEL || process.env.ANTHROPIC_MODEL || 'configured-vision-model' });
  } catch (error) {
    console.error('Vision request failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Screen analysis failed.' });
  }
});
app.post('/api/chat', requireFirebaseUser, async (req, res) => {
  try {
    const { messages = [], agent = 'Head', mode = 'balanced', prompt = '' } = req.body || {};
    if (typeof prompt !== 'string' || !prompt.trim()) return res.status(400).json({ error: 'A prompt is required.' });
    if (prompt.length > 12000) return res.status(413).json({ error: 'Prompt is too long. Maximum is 12,000 characters.' });
    const answer = await chat({ messages, agent, mode, prompt: prompt.trim() });
    res.json({ answer, model: providerStatus().model });
  } catch (error) {
    console.error('Chat request failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AI request failed.' });
  }
});
app.post('/api/council', requireFirebaseUser, async (req, res) => {
  try {
    const { prompt = '', mode = 'deep' } = req.body || {};
    if (typeof prompt !== 'string' || !prompt.trim()) return res.status(400).json({ error: 'A prompt is required.' });
    if (prompt.length > 12000) return res.status(413).json({ error: 'Prompt is too long. Maximum is 12,000 characters.' });
    res.json(await council(prompt.trim(), mode));
  } catch (error) {
    console.error('Council request failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Council request failed.' });
  }
});
app.post('/api/agentx/plan', requireFirebaseUser, aiRateLimit, async (req,res) => {
app.post('/api/agentx/plan', requireFirebaseUser, async (req, res) => {
  try {
    const { prompt = '', mode = 'deep' } = req.body || {};
    if (!String(prompt).trim()) return res.status(400).json({ error: 'A task objective is required.' });
    const plan = await planAgentX({ prompt, mode });
    res.json({ plan });
  } catch (error) {
    console.error('AGENTX plan failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' });
  }
});
app.post('/api/agentx/agent', requireFirebaseUser, aiRateLimit, async (req,res) => {
app.post('/api/agentx/agent', requireFirebaseUser, async (req, res) => {
  try {
    const { agent, objective, task, plan, priorOutputs = {}, mode = 'balanced' } = req.body || {};
    if (!String(objective || '').trim() || !task) return res.status(400).json({ error: 'The approved objective and assigned task are required.' });
    const output = await runAgentXAgent({ agent, objective, task, plan, priorOutputs, mode });
    res.json({ agent, output });
  } catch (error) {
    console.error('AGENTX specialist failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' });
  }
});
app.post('/api/agentx/review', requireFirebaseUser, aiRateLimit, async (req,res) => {
app.post('/api/agentx/review', requireFirebaseUser, async (req, res) => {
  try {
    const { objective = '', plan, outputs, mode = 'deep' } = req.body || {};
    if (!String(objective).trim() || !plan || !outputs) return res.status(400).json({ error: 'The completed task and deliverables are required for review.' });
    const review = await reviewAgentX({ objective, plan, outputs, mode });
    res.json({ review });
  } catch (error) {
    console.error('AGENTX review failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' });
  }
});

const distPath = path.resolve(__dirname, '../dist');
app.use(express.static(distPath));
app.get('*', (_req, res) => res.sendFile(path.join(distPath, 'index.html')));

const port = Number(process.env.PORT || 8787);
app.listen(port, '0.0.0.0', () => console.log(`HITLER AI API listening on port ${port}`));
