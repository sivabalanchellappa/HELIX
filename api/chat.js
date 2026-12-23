import { allowRequest, validPrompt } from '../server/src/guard.js';
import { chat, modelName } from '../server/src/ai.js';
import { authenticateApiRequest } from '../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  if (!allowRequest(user.uid, res)) return;
  try {
    const body = req.body || {};
    if (!validPrompt(body.prompt, 20000, res)) return;
    const answer = await chat({ messages: Array.isArray(body.messages) ? body.messages : [], agent: body.agent || 'Head', mode: body.mode || 'balanced', prompt: body.prompt, skill: body.skill, model: body.model });
    return res.status(200).json({ answer, model: modelName(body.model) || process.env.ASTRA_MODEL || process.env.OLLAMA_MODEL || process.env.OPENROUTER_MODEL || process.env.GEMINI_MODEL || 'local-model' });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'AI request failed.' });
  }
}
