import { reviewMobiusExecution } from '../../server/src/ai.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  try {
    const body = req.body || {};
    if (typeof body.request !== 'string' || !body.request.trim() || body.request.length > 4000) {
      return res.status(400).json({ error: 'A task request between 1 and 4,000 characters is required.' });
    }
    if (!Array.isArray(body.actions) || body.actions.length < 1 || body.actions.length > 24) {
      return res.status(400).json({ error: 'Between 1 and 24 execution results are required for review.' });
    }
    const review = await reviewMobiusExecution({
      request: body.request,
      actions: body.actions,
      mode: ['fast', 'balanced', 'deep'].includes(body.mode) ? body.mode : 'deep'
    });
    return res.status(200).json({ review });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'Mobius quality review failed.' });
  }
}
