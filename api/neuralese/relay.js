import { createNeuraleseEnvelope } from '../../server/src/neuralese.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  try {
    const envelope = createNeuraleseEnvelope({ ...(req.body || {}) });
    return res.status(200).json({ delivered: true, envelope });
  } catch (error) {
    return res.status(error.status || 400).json({ error: error.message || 'Neuralese relay failed.' });
  }
}
