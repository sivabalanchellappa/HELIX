import 'dotenv/config';
import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import cors from 'cors';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, analyzeScreen, planMobiusRequest, reviewMobiusExecution, getAIStatus } from './src/ai.js';
import { getFirebaseAuth } from './src/firebaseAdmin.js';
import { createMediaMultipart, completeMediaMultipart, createMediaDownloadUrl, deleteMediaAttachment, abortMediaMultipart } from './src/mediaStorage.js';
import { getNeuraleseStatus, relayNeuraleseEnvelope } from './src/neuralese.js';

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
  methods: ['GET', 'POST', 'DELETE', 'OPTIONS'],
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
    if (userRequestWindows.size > 10000) {
      for (const [uid, value] of userRequestWindows) {
        if (now - value.startedAt >= 15 * 60 * 1000) userRequestWindows.delete(uid);
      }
    }
    next();
  } catch (error) {
    console.error('Firebase token verification failed:', error.message);
    return res.status(401).json({ error: 'Your session is invalid or expired. Please sign in again.' });
  }
}

app.post('/api/media/multipart', requireFirebaseUser, async (req, res) => {
  try {
    const upload = await createMediaMultipart({ uid: req.firebaseUser.uid, ...(req.body || {}) });
    res.status(201).json(upload);
  } catch (error) {
    console.error('Media multipart initialization failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Could not initialize the file upload.' });
  }
});

app.post('/api/media/multipart/complete', requireFirebaseUser, async (req, res) => {
  try {
    const attachment = await completeMediaMultipart({ uid: req.firebaseUser.uid, ...(req.body || {}) });
    res.status(201).json({ attachment });
  } catch (error) {
    console.error('Media multipart completion failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Could not complete the file upload.' });
  }
});

app.post('/api/media/multipart/abort', requireFirebaseUser, async (req, res) => {
  try {
    res.json(await abortMediaMultipart({ uid: req.firebaseUser.uid, ...(req.body || {}) }));
  } catch (error) {
    res.status(error.status || 500).json({ error: error.message || 'Could not abort the upload.' });
  }
});

app.post('/api/media/download', requireFirebaseUser, async (req, res) => {
  try {
    res.set('Cache-Control', 'no-store');
    res.json(await createMediaDownloadUrl({ uid: req.firebaseUser.uid, id: req.body?.id }));
  } catch (error) {
    res.status(error.status || 500).json({ error: error.message || 'Could not prepare the attachment download.' });
  }
});

app.delete('/api/media/:id', requireFirebaseUser, async (req, res) => {
  try {
    res.json(await deleteMediaAttachment({ uid: req.firebaseUser.uid, id: req.params.id }));
  } catch (error) {
    console.error('Media deletion failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Could not delete the attachment.' });
  }
});

app.get('/api/neuralese/status', requireFirebaseUser, (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json(getNeuraleseStatus());
});

app.post('/api/neuralese/relay', requireFirebaseUser, async (req, res) => {
  try {
    res.json(await relayNeuraleseEnvelope({ ...(req.body || {}) }));
  } catch (error) {
    res.status(error.status || 400).json({ error: error.message || 'Neuralese relay failed.' });
  }
});

app.get('/api/health', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json({ ok: true, service: 'helix-api', version: process.env.npm_package_version || '1.0.0', ai: getAIStatus() });
});

app.get('/api/ai/status', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  const status = getAIStatus();
  res.json({ ...status, ready: status.configured });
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
    if (prompt.length > 20000) return res.status(413).json({ error: 'Prompt is too long. Maximum is 20,000 characters.' });
    const answer = await chat({ messages, agent, mode, prompt: prompt.trim() });
    res.json({ answer, model: getAIStatus().model });
  } catch (error) {
    console.error('Chat request failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AI request failed.' });
  }
});

app.post('/api/mobius/plan', requireFirebaseUser, async (req, res) => {
  try {
    const { prompt = '', mode = 'balanced', environment = {}, context = {}, request = '', actions = [], reviewMode = 'deep' } = req.body || {};
    if (mode === 'review') {
      if (typeof request !== 'string' || !request.trim() || request.length > 4000) return res.status(400).json({ error: 'A task request between 1 and 4,000 characters is required.' });
      if (!Array.isArray(actions) || actions.length < 1 || actions.length > 24) return res.status(400).json({ error: 'Between 1 and 24 execution results are required for review.' });
      return res.json({ review: await reviewMobiusExecution({ request: request.trim(), actions, mode: reviewMode }) });
    }
    if (typeof prompt !== 'string' || !prompt.trim() || prompt.length > 4000) return res.status(400).json({ error: 'A Mobius request between 1 and 4,000 characters is required.' });
    const plan = await planMobiusRequest({ prompt: prompt.trim(), mode, context, environment: {
      desktopAvailable: environment.desktopAvailable === true,
      workspaceAvailable: environment.workspaceAvailable === true,
      freefallAvailable: environment.freefallAvailable === true,
      platform: typeof environment.platform === 'string' ? environment.platform.slice(0, 30) : 'unknown'
    } });
    res.json(plan);
  } catch (error) {
    console.error('Mobius planning failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'Mobius could not plan the request.' });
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

app.post('/api/agentx/plan', requireFirebaseUser, async (req, res) => {
  try {
    const { prompt = '', mode = 'deep' } = req.body || {};
    if (typeof prompt !== 'string' || !prompt.trim() || prompt.length > 20000) {
      return res.status(400).json({ error: 'A task objective between 1 and 20,000 characters is required.' });
    }
    res.json({ plan: await planAgentX({ prompt: prompt.trim(), mode }) });
  } catch (error) {
    console.error('AGENTX plan failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' });
  }
});

app.post('/api/agentx/agent', requireFirebaseUser, async (req, res) => {
  try {
    const { agent, objective, task, plan, priorOutputs = {}, mode = 'balanced' } = req.body || {};
    if (typeof objective !== 'string' || !objective.trim() || !task) {
      return res.status(400).json({ error: 'The approved objective and assigned task are required.' });
    }
    res.json({ agent, output: await runAgentXAgent({ agent, objective, task, plan, priorOutputs, mode }) });
  } catch (error) {
    console.error('AGENTX specialist failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' });
  }
});

app.post('/api/agentx/review', requireFirebaseUser, async (req, res) => {
  try {
    const { objective = '', plan, outputs, mode = 'deep' } = req.body || {};
    if (typeof objective !== 'string' || !objective.trim() || !plan || !outputs) {
      return res.status(400).json({ error: 'The completed task and deliverables are required for review.' });
    }
    res.json({ review: await reviewAgentX({ objective, plan, outputs, mode }) });
  } catch (error) {
    console.error('AGENTX review failed:', error);
    res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' });
  }
});

const distPath = path.resolve(__dirname, '../dist');
app.use(express.static(distPath));
app.get('*', (_req, res) => res.sendFile(path.join(distPath, 'index.html')));

const port = Number(process.env.PORT || 8787);
app.listen(port, '0.0.0.0', () => console.log(`HELIX API listening on port ${port}`));
