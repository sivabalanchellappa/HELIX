import { allowRequest } from '../server/src/guard.js';
import { analyzeScreen } from '../server/src/ai.js';
import { authenticateApiRequest } from '../server/src/firebaseAdmin.js';

export const config = { api: { bodyParser: { sizeLimit: '6mb' } } };

export default async function handler(req, res) {
  res.setHeader('Cache-Control', 'no-store');
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    const answer = await analyzeScreen({
      imageBase64: body.imageBase64,
      mimeType: body.mimeType,
      prompt: body.prompt
    });
    return res.status(200).json({ answer, model: process.env.GEMINI_MODEL || process.env.OPENAI_MODEL || process.env.OPENROUTER_MODEL || process.env.ANTHROPIC_MODEL || 'configured-vision-model' });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'Screen analysis failed.' });
  }
}
