// Vercel catch-all API function for the authenticated HITLER AI workspace.
import 'dotenv/config';
import express from 'express';
import { chat, council, planAgentX, runAgentXAgent, reviewAgentX } from '../server/src/ai.js';
import { initializeApp, applicationDefault, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';

if (!getApps().length) {
  initializeApp({
    credential: applicationDefault(),
    projectId: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744'
  });
}

async function requireUser(req, res, next) {
  try {
    const token = (req.headers.authorization || '').replace(/^Bearer\s+/i, '');
    if (!token) return res.status(401).json({ error: 'Sign in is required.' });
    req.firebaseUser = await getAuth().verifyIdToken(token);
    return next();
  } catch {
    return res.status(401).json({ error: 'Your session is invalid or expired. Please sign in again.' });
  }
}

const app = express();
app.use(express.json({ limit: '1mb' }));
app.get('/api/health', (_req, res) => res.json({ ok: true, service: 'hitler-ai-api' }));

app.post('/api/chat', requireUser, async (req, res) => {
  try {
    const body = req.body || {};
    if (!body.prompt?.trim()) return res.status(400).json({ error: 'A prompt is required.' });
    res.json({ answer: await chat({ ...body, messages: body.messages || [] }) });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AI request failed.' }); }
});

app.post('/api/council', requireUser, async (req, res) => {
  try {
    if (!req.body?.prompt?.trim()) return res.status(400).json({ error: 'A prompt is required.' });
    res.json(await council(req.body.prompt, req.body.mode));
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'Council request failed.' }); }
});

app.post('/api/agentx/plan', requireUser, async (req, res) => {
  try {
    const body = req.body || {};
    if (!String(body.prompt || '').trim()) return res.status(400).json({ error: 'A task objective is required.' });
    res.json({ plan: await planAgentX({ prompt: body.prompt, mode: body.mode }) });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' }); }
});

app.post('/api/agentx/agent', requireUser, async (req, res) => {
  try {
    const body = req.body || {};
    if (!String(body.objective || '').trim() || !body.task) return res.status(400).json({ error: 'The approved objective and assigned task are required.' });
    const output = await runAgentXAgent({
      agent: body.agent, objective: body.objective, task: body.task, plan: body.plan,
      priorOutputs: body.priorOutputs || {}, mode: body.mode
    });
    res.json({ agent: body.agent, output });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' }); }
});

app.post('/api/agentx/review', requireUser, async (req, res) => {
  try {
    const body = req.body || {};
    if (!String(body.objective || '').trim() || !body.plan || !body.outputs) return res.status(400).json({ error: 'The completed task and deliverables are required for review.' });
    res.json({ review: await reviewAgentX({ objective: body.objective, plan: body.plan, outputs: body.outputs, mode: body.mode }) });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' }); }
});

export default app;
