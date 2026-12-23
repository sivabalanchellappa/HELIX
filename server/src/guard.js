// Shared limits for the Vercel functions. Counts are per instance, so this is a brake, not a hard quota.
const windows = new Map();

export function allowRequest(uid, res) {
  const limit = Number(process.env.AI_REQUESTS_PER_MINUTE) || 20;
  const now = Date.now();
  let entry = windows.get(uid);
  if (!entry || now - entry.start >= 60000) entry = { start: now, count: 0 };
  entry.count += 1;
  windows.set(uid, entry);
  if (windows.size > 10000) windows.delete(windows.keys().next().value);
  if (entry.count <= limit) return true;
  res.status(429).json({ error: 'AI request limit reached. Please wait a minute and retry.' });
  return false;
}

export function validPrompt(value, max, res) {
  if (typeof value === 'string' && value.trim() && value.length <= max) return true;
  res.status(400).json({ error: `A prompt between 1 and ${max} characters is required.` });
  return false;
}
