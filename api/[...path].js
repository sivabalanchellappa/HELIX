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
    if (typeof body.prompt !== 'string' || !body.prompt.trim() || body.prompt.length > 4000) return res.status(400).json({ error: 'A task objective between 1 and 4,000 characters is required.' });
    if (body.mode != null && !['fast', 'balanced', 'deep'].includes(body.mode)) return res.status(400).json({ error: 'Unsupported reasoning mode.' });
    res.json({ plan: await planAgentX({ prompt: body.prompt, mode: body.mode }) });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' }); }
});

app.post('/api/agentx/agent', requireUser, async (req, res) => {
  try {
    const body = req.body || {};
    const allowedAgents = ['Researcher', 'Analyst', 'Developer', 'Documentation'];
    if (typeof body.objective !== 'string' || !body.objective.trim() || body.objective.length > 4000 || !body.task || typeof body.task !== 'object') return res.status(400).json({ error: 'A valid objective and assigned task are required.' });
    if (body.approved !== true) return res.status(403).json({ error: 'Approve the execution plan before running specialist agents.' });
    if (!allowedAgents.includes(body.agent) || body.task.agent !== body.agent) return res.status(400).json({ error: 'The assigned specialist does not match the requested agent.' });
    if (body.mode != null && !['fast', 'balanced', 'deep'].includes(body.mode)) return res.status(400).json({ error: 'Unsupported reasoning mode.' });
    if (body.plan == null || typeof body.plan !== 'object' || Array.isArray(body.plan)) return res.status(400).json({ error: 'A structured execution plan is required.' });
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
    if (typeof body.objective !== 'string' || !body.objective.trim() || body.objective.length > 4000 || !body.plan || typeof body.plan !== 'object' || !body.outputs || typeof body.outputs !== 'object' || Array.isArray(body.outputs)) return res.status(400).json({ error: 'A valid completed task, plan and deliverables are required for review.' });
    res.json({ review: await reviewAgentX({ objective: body.objective, plan: body.plan, outputs: body.outputs, mode: body.mode }) });
  } catch (error) { res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' }); }
});

export default app;
