import { getNeuraleseStatus } from '../../server/src/neuralese.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'GET') return res.status(405).json({ error: 'Method not allowed. Use GET.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  res.setHeader('Cache-Control', 'no-store');
  return res.status(200).json(getNeuraleseStatus());
}
