import { allowRequest } from '../../server/src/guard.js';
import { reviewAgentX } from '../../server/src/ai.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    if (typeof body.objective !== 'string' || !body.objective.trim() || body.objective.length > 4000 || !body.plan || typeof body.plan !== 'object' || !body.outputs || typeof body.outputs !== 'object' || Array.isArray(body.outputs)) return res.status(400).json({ error: 'A valid completed task, plan and deliverables are required for review.' });
    return res.status(200).json({ review: await reviewAgentX({ objective: body.objective, plan: body.plan, outputs: body.outputs, mode: body.mode || 'deep' }) });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'AGENTX review failed.' });
  }
}
