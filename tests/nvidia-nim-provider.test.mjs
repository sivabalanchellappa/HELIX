import test from 'node:test';
import assert from 'node:assert/strict';
import { chat, getAIStatus } from '../server/src/ai.js';

test('routes chat to NVIDIA NIM and keeps the API key out of the request body', async t => {
  const previous = {
    key: process.env.NVIDIA_API_KEY,
    provider: process.env.AI_PROVIDER,
    model: process.env.NVIDIA_MODEL,
    base: process.env.NVIDIA_BASE_URL,
    fetch: global.fetch
  };
  process.env.NVIDIA_API_KEY = 'nvidia-test-secret';
  process.env.AI_PROVIDER = 'nvidia';
  process.env.NVIDIA_MODEL = 'nvidia/nemotron-3.5-lightning-30b-a3b';
  process.env.NVIDIA_BASE_URL = 'https://integrate.api.nvidia.com/v1/';
  let sent;
  global.fetch = async (url, options) => {
    sent = { url, headers: options.headers, body: JSON.parse(options.body) };
    return {
      ok: true,
      status: 200,
      text: async () => JSON.stringify({ choices: [{ message: { role: 'assistant', content: 'NVIDIA NIM is connected.' } }] })
    };
  };
  t.after(() => {
    for (const [name, value] of Object.entries({
      NVIDIA_API_KEY: previous.key,
      AI_PROVIDER: previous.provider,
      NVIDIA_MODEL: previous.model,
      NVIDIA_BASE_URL: previous.base
    })) {
      if (value === undefined) delete process.env[name];
      else process.env[name] = value;
    }
    global.fetch = previous.fetch;
  });

  assert.deepEqual(getAIStatus(), {
    provider: 'nvidia',
    model: 'nvidia/nemotron-3.5-lightning-30b-a3b',
    configured: true
  });
  const answer = await chat({
    messages: [{ role: 'assistant', content: 'Earlier context' }],
    agent: 'Head',
    mode: 'balanced',
    prompt: 'Explain the HELIX provider architecture.'
  });

  assert.equal(answer, 'NVIDIA NIM is connected.');
  assert.equal(sent.url, 'https://integrate.api.nvidia.com/v1/chat/completions');
  assert.equal(sent.headers.Authorization, 'Bearer nvidia-test-secret');
  assert.equal(sent.body.model, 'nvidia/nemotron-3.5-lightning-30b-a3b');
  assert.equal(sent.body.stream, false);
  assert.equal(sent.body.messages.at(-1).content, 'Explain the HELIX provider architecture.');
  assert.equal(JSON.stringify(sent.body).includes('nvidia-test-secret'), false);
});
