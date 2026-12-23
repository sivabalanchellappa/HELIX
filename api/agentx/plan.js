import { allowRequest } from '../../server/src/guard.js';
import { planAgentX } from '../../server/src/ai.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    if (typeof body.prompt !== 'string' || !body.prompt.trim() || body.prompt.length > 4000) return res.status(400).json({ error: 'A task objective between 1 and 4,000 characters is required.' });
    if (body.mode != null && !['fast', 'balanced', 'deep'].includes(body.mode)) return res.status(400).json({ error: 'Unsupported reasoning mode.' });
    return res.status(200).json({ plan: await planAgentX({ prompt: body.prompt, mode: body.mode || 'deep' }) });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'AGENTX planning failed.' });
  }
}
