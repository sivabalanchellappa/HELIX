import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

test('routes explicitly to NVIDIA NIM through the OpenAI-compatible chat completions API', async t => {
  const previous = {
    key: process.env.NVIDIA_API_KEY,
    provider: process.env.AI_PROVIDER,
    model: process.env.NVIDIA_MODEL,
    baseUrl: process.env.NVIDIA_BASE_URL,
    fetch: global.fetch
  };
  process.env.NVIDIA_API_KEY = 'nvidia-test-secret';
  process.env.AI_PROVIDER = 'nvidia';
  process.env.NVIDIA_MODEL = 'nvidia/nemotron-3.5-lightning-30b-a3b';
  process.env.NVIDIA_BASE_URL = 'https://integrate.api.nvidia.com/v1';
  let sent;
  global.fetch = async (url, options) => {
    sent = { url, headers: options.headers, body: JSON.parse(options.body) };
    return {
      ok: true,
      status: 200,
      text: async () => JSON.stringify({
        model: 'nvidia/nemotron-3.5-lightning-30b-a3b',
        choices: [{ message: { content: 'NVIDIA NIM provider is connected.' } }]
      })
    };
  };
  t.after(() => {
    for (const [name, value] of Object.entries({
      NVIDIA_API_KEY: previous.key,
      AI_PROVIDER: previous.provider,
      NVIDIA_MODEL: previous.model,
      NVIDIA_BASE_URL: previous.baseUrl
    })) {
      if (value === undefined) delete process.env[name];
      else process.env[name] = value;
    }
    global.fetch = previous.fetch;
  });

  const answer = await chat({ prompt: 'Write a small JavaScript function.' });
  assert.equal(answer, 'NVIDIA NIM provider is connected.');
  assert.equal(sent.url, 'https://integrate.api.nvidia.com/v1/chat/completions');
  assert.equal(sent.headers.Authorization, 'Bearer nvidia-test-secret');
  assert.equal(sent.body.model, 'nvidia/nemotron-3.5-lightning-30b-a3b');
  assert.equal(sent.body.stream, false);
  assert.equal(JSON.stringify(sent.body).includes('nvidia-test-secret'), false);
});

test('NVIDIA NIM is included in automatic routing only when its key is configured', async t => {
  const previous = {
    key: process.env.NVIDIA_API_KEY,
    provider: process.env.AI_PROVIDER,
    fetch: global.fetch
  };
  process.env.NVIDIA_API_KEY = 'nvidia-test-secret';
  process.env.AI_PROVIDER = 'auto';
  let called = false;
  global.fetch = async (url, options) => {
    called = String(url).includes('integrate.api.nvidia.com');
    return { ok: true, status: 200, text: async () => JSON.stringify({ choices: [{ message: { content: 'auto route ok' } }] }) };
  };
  t.after(() => {
    if (previous.key === undefined) delete process.env.NVIDIA_API_KEY; else process.env.NVIDIA_API_KEY = previous.key;
    if (previous.provider === undefined) delete process.env.AI_PROVIDER; else process.env.AI_PROVIDER = previous.provider;
    global.fetch = previous.fetch;
  });
  const answer = await chat({ prompt: 'Please debug this code.' });
  assert.equal(answer, 'auto route ok');
  assert.equal(called, true);
});
