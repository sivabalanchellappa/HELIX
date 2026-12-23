import { chat } from '../server/src/ai.js';
import { authenticateApiRequest } from '../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  try {
    const body = req.body || {};
    if (typeof body.prompt !== 'string' || !body.prompt.trim()) return res.status(400).json({ error: 'A prompt is required.' });
    const answer = await chat({ messages: Array.isArray(body.messages) ? body.messages : [], agent: body.agent || 'Head', mode: body.mode || 'balanced', prompt: body.prompt, skillProfile: ['sonnet','opus','astra'].includes(body.skillProfile) ? body.skillProfile : 'sonnet' });
    return res.status(200).json({ answer, model: (process.env.AI_LOCAL_ONLY || 'true').toLowerCase() !== 'false' ? (process.env.OLLAMA_MODEL || 'Qwen3-4B-GGUF') : (process.env.AI_PROVIDER === 'anthropic' ? process.env.ANTHROPIC_MODEL : process.env.ASTRA_MODEL || process.env.OLLAMA_MODEL || process.env.OPENROUTER_MODEL || process.env.GEMINI_MODEL || 'configured-model') });
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'AI request failed.' });
  }
}
