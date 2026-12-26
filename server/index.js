import 'dotenv/config';
import express from 'express';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import cors from 'cors';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX, analyzeScreen, planMobiusRequest, reviewMobiusExecution } from './src/ai.js';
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
const latestRuntimeByUser = new Map();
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
    : provider === 'nvidia'
      ? Boolean(process.env.NVIDIA_API_KEY)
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
                  : Boolean(process.env.NVIDIA_API_KEY || process.env.OPENROUTER_API_KEY || (process.env.OLLAMA_MODEL && (process.env.OLLAMA_API_KEY || !String(process.env.OLLAMA_BASE_URL || 'http://127.0.0.1:11434/v1').toLowerCase().startsWith('https://'))) || process.env.GEMINI_API_KEY || process.env.OPENAI_API_KEY);
  const model = provider === 'astra' ? (process.env.ASTRA_MODEL || 'gpt-6.3-astra')
    : provider === 'nvidia' ? (process.env.NVIDIA_MODEL || 'nvidia/nemotron-3.5-lightning-30b-a3b')
      : provider === 'vertex' ? (process.env.VERTEX_MODEL || 'gemini-2.5-flash')
        : provider === 'gemini' ? (process.env.GEMINI_MODEL || 'gemini-2.5-flash')
          : provider === 'ollama' ? (process.env.OLLAMA_MODEL || 'unconfigured')
            : provider === 'openrouter' ? (process.env.OPENROUTER_MODEL || 'openrouter/free')
              : provider === 'openai' ? (process.env.OPENAI_MODEL || 'unconfigured')
                : provider === 'anthropic' ? (process.env.ANTHROPIC_MODEL || 'unconfigured') : 'automatic';
  const fallbackProvider = String(process.env.AI_FALLBACK_PROVIDER || '').toLowerCase();
  const fallbackConfigured = (fallbackProvider === 'ollama' && Boolean(process.env.OLLAMA_MODEL) &&
    (Boolean(process.env.OLLAMA_API_KEY) || !String(process.env.OLLAMA_BASE_URL || 'http://127.0.0.1:11434/v1').toLowerCase().startsWith('https://'))) ||
    (fallbackProvider === 'nvidia' && Boolean(process.env.NVIDIA_API_KEY));
  const requestedVisionProvider = String(process.env.SCREEN_VISION_PROVIDER || provider).toLowerCase();
  const visionProvider = requestedVisionProvider === 'auto'
    ? (provider === 'vertex' ? 'vertex' : process.env.GEMINI_API_KEY ? 'gemini' : process.env.OPENAI_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.OPENAI_VISION_MODEL || process.env.OPENAI_MODEL) ? 'openai' : process.env.OPENROUTER_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.OPENROUTER_VISION_MODEL || (process.env.OPENROUTER_MODEL && process.env.OPENROUTER_MODEL !== 'openrouter/free')) ? 'openrouter' : process.env.ANTHROPIC_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.ANTHROPIC_VISION_MODEL || process.env.ANTHROPIC_MODEL) ? 'anthropic' : 'none')
    : requestedVisionProvider;
  const visionModel = visionProvider === 'vertex' ? (process.env.SCREEN_VISION_MODEL || process.env.VERTEX_MODEL || 'gemini-2.5-flash')
    : visionProvider === 'gemini' ? (process.env.SCREEN_VISION_MODEL || process.env.GEMINI_VISION_MODEL || process.env.GEMINI_MODEL || 'gemini-2.5-flash')
      : visionProvider === 'openai' ? (process.env.SCREEN_VISION_MODEL || process.env.OPENAI_VISION_MODEL || process.env.OPENAI_MODEL || null)
        : visionProvider === 'openrouter' ? (process.env.SCREEN_VISION_MODEL || process.env.OPENROUTER_VISION_MODEL || (process.env.OPENROUTER_MODEL !== 'openrouter/free' ? process.env.OPENROUTER_MODEL : null))
          : visionProvider === 'anthropic' ? (process.env.SCREEN_VISION_MODEL || process.env.ANTHROPIC_VISION_MODEL || process.env.ANTHROPIC_MODEL || null) : null;
  const visionConfigured = visionProvider === 'vertex' ? Boolean(process.env.GOOGLE_CLOUD_PROJECT)
    : visionProvider === 'gemini' ? Boolean(process.env.GEMINI_API_KEY)
      : visionProvider === 'openai' ? Boolean(process.env.OPENAI_API_KEY && visionModel)
        : visionProvider === 'openrouter' ? Boolean(process.env.OPENROUTER_API_KEY && visionModel)
          : visionProvider === 'anthropic' ? Boolean(process.env.ANTHROPIC_API_KEY && visionModel) : false;
  return { provider, model, configured, fallbackProvider: fallbackProvider || null, fallbackConfigured, visionProvider, visionModel, visionConfigured };
}

app.get('/api/health', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json({ ok: true, service: 'helix-api', version: process.env.npm_package_version || '1.0.0' });
});
app.get('/api/ai/status', (_req, res) => {
  res.set('Cache-Control', 'no-store');
  res.json({ ok: true, ...providerStatus(), authentication: 'firebase-token-required' });
});

app.get('/api/ai/runtime', requireFirebaseUser, (req, res) => {
  res.set('Cache-Control', 'no-store');
  const latest = latestRuntimeByUser.get(req.firebaseUser.uid) || null;
  res.json({
    ok: true,
    configuration: providerStatus(),
    latestRequest: latest,
    telemetryScope: 'authenticated_user_process_memory',
    note: 'Model is the configured route ID. A provider may resolve aliases such as openrouter/free to a different upstream model.'
  });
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
    let runtime = null;
    const answer = await chat({
      messages, agent, mode, prompt: prompt.trim(),
      onRuntime: details => {
        runtime = { ...details, observedAt: new Date().toISOString() };
        latestRuntimeByUser.set(req.firebaseUser.uid, runtime);
      }
    });
    res.json({ answer, model: runtime?.model || providerStatus().model, runtime });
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
      platform: String(environment.platform || 'unknown').slice(0, 30)
    } });
    return res.json({ plan });
  } catch (error) {
    console.error('Mobius planning failed:', error);
    return res.status(error.status || 500).json({ error: error.message || 'Mobius planning failed.' });
  }
});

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
app.listen(port, '0.0.0.0', () => console.log(`HELIX API listening on port ${port}`));
