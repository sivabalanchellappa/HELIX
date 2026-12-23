import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

test('routes Gemini chat through the authenticated API header and reports the resolved model', async t => {
  const previous = {
    key: process.env.GEMINI_API_KEY,
    model: process.env.GEMINI_MODEL,
    provider: process.env.AI_PROVIDER,
    timeout: process.env.AI_REQUEST_TIMEOUT_MS,
    fetch: global.fetch
  };
  process.env.GEMINI_API_KEY = 'gemini-test-secret';
  process.env.GEMINI_MODEL = 'gemini-3.5-flash-lite';
  process.env.AI_PROVIDER = 'gemini';

  let request;
  global.fetch = async (url, options) => {
    request = { url, headers: options.headers, body: JSON.parse(options.body), timeout: options.signal };
    return {
      ok: true,
      status: 200,
      text: async () => JSON.stringify({
        modelVersion: 'gemini-3.5-flash-lite',
        candidates: [{ content: { parts: [{ text: 'Gemini integration is working.' }] } }]
      })
    };
  };

  t.after(() => {
    for (const [name, value] of Object.entries({
      GEMINI_API_KEY: previous.key,
      GEMINI_MODEL: previous.model,
      AI_PROVIDER: previous.provider,
      AI_REQUEST_TIMEOUT_MS: previous.timeout
    })) {
      if (value === undefined) delete process.env[name];
      else process.env[name] = value;
    }
    global.fetch = previous.fetch;
  });

  let runtime;
  const answer = await chat({
    messages: [{ role: 'user', content: 'Earlier context' }],
    agent: 'Head',
    mode: 'balanced',
    prompt: 'Verify Gemini connectivity.',
    onRuntime: details => { runtime = details; }
  });

  assert.equal(answer, 'Gemini integration is working.');
  assert.equal(request.url, 'https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent');
  assert.equal(request.headers['x-goog-api-key'], 'gemini-test-secret');
  assert.equal(request.url.includes('gemini-test-secret'), false);
  assert.equal(JSON.stringify(request.body).includes('gemini-test-secret'), false);
  assert.equal(request.body.contents.at(-1).parts[0].text, 'Verify Gemini connectivity.');
  assert.equal(runtime.provider, 'gemini');
  assert.equal(runtime.model, 'gemini-3.5-flash-lite');
});
