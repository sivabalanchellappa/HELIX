import { planMobiusRequest, reviewMobiusExecution } from '../../server/src/ai.js';
import { authenticateApiRequest } from '../../server/src/firebaseAdmin.js';

export default async function handler(req, res) {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Method not allowed. Use POST.' });
  const user = await authenticateApiRequest(req, res);
  if (!user) return;
  try {
    const body = req.body || {};
    if (body.mode === 'review') {
      if (typeof body.request !== 'string' || !body.request.trim() || body.request.length > 4000) {
        return res.status(400).json({ error: 'A task request between 1 and 4,000 characters is required.' });
      }
      if (!Array.isArray(body.actions) || body.actions.length < 1 || body.actions.length > 24) {
        return res.status(400).json({ error: 'Between 1 and 24 execution results are required for review.' });
      }
      const review = await reviewMobiusExecution({
        request: body.request,
        actions: body.actions,
        mode: ['fast', 'balanced', 'deep'].includes(body.reviewMode) ? body.reviewMode : 'deep'
      });
      return res.status(200).json({ review });
    }
    if (typeof body.prompt !== 'string' || !body.prompt.trim() || body.prompt.length > 4000) {
      return res.status(400).json({ error: 'A Mobius request between 1 and 4,000 characters is required.' });
    }
    const environment = body.environment && typeof body.environment === 'object' ? body.environment : {};
    const plan = await planMobiusRequest({
      prompt: body.prompt,
      mode: ['fast','balanced','deep'].includes(body.mode) ? body.mode : 'balanced',
      context: body.context && typeof body.context === 'object' ? body.context : {},
      environment: {
        desktopAvailable: environment.desktopAvailable === true,
        workspaceAvailable: environment.workspaceAvailable === true,
        freefallAvailable: environment.freefallAvailable === true,
        platform: typeof environment.platform === 'string' ? environment.platform.slice(0, 30) : 'unknown'
      }
    });
    return res.status(200).json(plan);
  } catch (error) {
    return res.status(error.status || 500).json({ error: error.message || 'Mobius could not plan the request.' });
  }
}
