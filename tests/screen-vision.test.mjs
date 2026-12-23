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


test('uses a dedicated OpenRouter vision model instead of the text-only free alias', async t => {
  const keys = ['AI_LOCAL_ONLY','AI_PROVIDER','SCREEN_VISION_PROVIDER','SCREEN_VISION_MODEL','OPENROUTER_API_KEY','OPENROUTER_MODEL','GEMINI_API_KEY','OPENAI_API_KEY','OPENAI_MODEL','ANTHROPIC_API_KEY','ANTHROPIC_MODEL'];
  const previous = Object.fromEntries(keys.map(key => [key, process.env[key]]));
  const previousFetch = global.fetch;
  for (const key of keys) delete process.env[key];
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'auto';
  process.env.SCREEN_VISION_PROVIDER = 'auto';
  process.env.OPENROUTER_API_KEY = 'test-key';
  process.env.OPENROUTER_MODEL = 'openrouter/free';
  process.env.SCREEN_VISION_MODEL = 'test/vision-capable-model';
  let sent;
  global.fetch = async (url, options) => {
    sent = { url, body: JSON.parse(options.body) };
    return { ok: true, status: 200, text: async () => JSON.stringify({ choices: [{ message: { content: 'The screenshot shows a browser tab.' } }] }) };
  };
  t.after(() => {
    for (const key of keys) {
      if (previous[key] === undefined) delete process.env[key];
      else process.env[key] = previous[key];
    }
    global.fetch = previousFetch;
  });
  const answer = await analyzeScreen({ imageBase64: 'aGVsbG8=', mimeType: 'image/jpeg', prompt: 'Describe this screen.' });
  assert.equal(answer, 'The screenshot shows a browser tab.');
  assert.equal(sent.body.model, 'test/vision-capable-model');
  assert.match(sent.url, /openrouter.ai/);
});

test('does not treat the generic openrouter/free text alias as a verified vision model', async t => {
  const keys = ['AI_LOCAL_ONLY','AI_PROVIDER','SCREEN_VISION_PROVIDER','SCREEN_VISION_MODEL','OPENROUTER_VISION_MODEL','OPENROUTER_API_KEY','OPENROUTER_MODEL','GEMINI_API_KEY','OPENAI_API_KEY','OPENAI_MODEL','ANTHROPIC_API_KEY','ANTHROPIC_MODEL'];
  const previous = Object.fromEntries(keys.map(key => [key, process.env[key]]));
  const previousFetch = global.fetch;
  for (const key of keys) delete process.env[key];
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'auto';
  process.env.SCREEN_VISION_PROVIDER = 'auto';
  process.env.OPENROUTER_API_KEY = 'test-key';
  process.env.OPENROUTER_MODEL = 'openrouter/free';
  let called = false;
  global.fetch = async () => { called = true; throw new Error('Provider must not be called'); };
  t.after(() => {
    for (const key of keys) {
      if (previous[key] === undefined) delete process.env[key];
      else process.env[key] = previous[key];
    }
    global.fetch = previousFetch;
  });
  await assert.rejects(() => analyzeScreen({ imageBase64: 'aGVsbG8=', mimeType: 'image/jpeg' }), /No vision-capable AI provider is configured/);
  assert.equal(called, false);
});
