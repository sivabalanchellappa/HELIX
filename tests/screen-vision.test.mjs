import test from 'node:test';
import assert from 'node:assert/strict';
import { analyzeScreen } from '../server/src/ai.js';

test('rejects missing or invalid screen images before calling a provider', async () => {
  await assert.rejects(() => analyzeScreen({ imageBase64: '' }), /valid screen image/);
  await assert.rejects(() => analyzeScreen({ imageBase64: 'not base64!' }), /valid screen image/);
  await assert.rejects(() => analyzeScreen({ imageBase64: 'aGVsbG8=', mimeType: 'image/gif' }), /JPEG, PNG, or WebP/);
});

test('sends an authenticated server-side Gemini multimodal request and returns its text', async t => {
  const previous = { key: process.env.GEMINI_API_KEY, localOnly: process.env.AI_LOCAL_ONLY, provider: process.env.AI_PROVIDER, fetch: global.fetch };
  process.env.GEMINI_API_KEY = 'test-key';
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'auto';
  let sent;
  global.fetch = async (url, options) => {
    sent = { url, body: JSON.parse(options.body) };
    return { ok: true, status: 200, text: async () => JSON.stringify({ candidates: [{ content: { parts: [{ text: 'The browser settings page is open.' }] } }] }) };
  };
  t.after(() => {
    if (previous.key === undefined) delete process.env.GEMINI_API_KEY; else process.env.GEMINI_API_KEY = previous.key;
    if (previous.localOnly === undefined) delete process.env.AI_LOCAL_ONLY; else process.env.AI_LOCAL_ONLY = previous.localOnly;
    if (previous.provider === undefined) delete process.env.AI_PROVIDER; else process.env.AI_PROVIDER = previous.provider;
    global.fetch = previous.fetch;
  });
  const answer = await analyzeScreen({ imageBase64: 'aGVsbG8=', mimeType: 'image/jpeg', prompt: 'What page is this?' });
  assert.equal(answer, 'The browser settings page is open.');
  assert.match(sent.url, /generativelanguage.googleapis.com/);
  assert.equal(sent.body.contents[0].parts[0].text, 'What page is this?');
  assert.equal(sent.body.contents[0].parts[1].inlineData.data, 'aGVsbG8=');
});
