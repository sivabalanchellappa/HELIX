import { allowRequest } from '../../server/src/guard.js';
import { runAgentXAgent } from '../../server/src/ai.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    const allowedAgents = ['Researcher', 'Analyst', 'Developer', 'Documentation'];
    if (typeof body.objective !== 'string' || !body.objective.trim() || body.objective.length > 4000 || !body.task || typeof body.task !== 'object') return res.status(400).json({ error: 'A valid objective and assigned task are required.' });
    if (body.approved !== true) return res.status(403).json({ error: 'Approve the execution plan before running specialist agents.' });
    if (!allowedAgents.includes(body.agent) || body.task.agent !== body.agent) return res.status(400).json({ error: 'The assigned specialist does not match the requested agent.' });
    if (body.mode != null && !['fast', 'balanced', 'deep'].includes(body.mode)) return res.status(400).json({ error: 'Unsupported reasoning mode.' });
    if (!body.plan || typeof body.plan !== 'object' || Array.isArray(body.plan)) return res.status(400).json({ error: 'A structured execution plan is required.' });
    const output = await runAgentXAgent({ agent: body.agent, objective: body.objective, task: body.task, plan: body.plan, priorOutputs: body.priorOutputs || {}, mode: body.mode || 'balanced' });
    return res.status(200).json({ agent: body.agent, output });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'AGENTX specialist failed.' });
  }
}
