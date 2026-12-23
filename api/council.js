import { allowRequest, validPrompt } from '../server/src/guard.js';
import { council } from '../server/src/ai.js';
import { authenticateApiRequest } from '../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    if (!validPrompt(body.prompt, 12000, res)) return;
    return res.status(200).json(await council(body.prompt, body.mode || 'deep'));
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'Council request failed.' });
  }
}
