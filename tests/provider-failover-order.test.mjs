import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

const names = [
  'AI_PROVIDER', 'NVIDIA_API_KEY', 'NVIDIA_MODEL', 'NVIDIA_BASE_URL',
  'GEMINI_API_KEY', 'GEMINI_MODEL', 'OPENAI_API_KEY', 'OPENAI_MODEL',
  'OPENAI_BASE_URL', 'OLLAMA_API_KEY', 'OLLAMA_MODEL', 'OLLAMA_BASE_URL'
];

async function withProviders(t, fetchMock) {
  const previous = Object.fromEntries(names.map(name => [name, process.env[name]]));
  const originalFetch = global.fetch;
  Object.assign(process.env, {
    AI_PROVIDER: 'auto',
    NVIDIA_API_KEY: 'test-nvidia',
    NVIDIA_MODEL: 'test-nvidia-model',
    NVIDIA_BASE_URL: 'https://integrate.api.nvidia.com/v1',
    GEMINI_API_KEY: 'test-gemini',
    GEMINI_MODEL: 'gemini-test',
    OPENAI_API_KEY: 'test-openai',
    OPENAI_MODEL: 'openai-test',
    OLLAMA_API_KEY: 'test-qwen',
    OLLAMA_MODEL: 'qwen-test',
    OLLAMA_BASE_URL: 'https://phone-tunnel.example/v1'
  });
  global.fetch = fetchMock;
  t.after(() => {
    for (const [name, value] of Object.entries(previous)) {
      if (value === undefined) delete process.env[name];
      else process.env[name] = value;
    }
    global.fetch = originalFetch;
  });
}

function response(status, payload) {
  return { ok: status >= 200 && status < 300, status, text: async () => JSON.stringify(payload) };
}

test('automatic routing tries NVIDIA first and falls back to Gemini', async t => {
  const calls = [];
  await withProviders(t, async url => {
    calls.push(String(url));
    if (String(url).includes('integrate.api.nvidia.com')) return response(503, { error: { message: 'temporarily unavailable' } });
    if (String(url).includes('generativelanguage.googleapis.com')) {
      return response(200, { candidates: [{ content: { parts: [{ text: 'Gemini fallback worked.' }] } }] });
    }
    throw new Error('Unexpected provider request: ' + url);
  });
  const answer = await chat({ prompt: 'Check provider failover.', agent: 'Head', mode: 'fast' });
  assert.equal(answer, 'Gemini fallback worked.');
  assert.equal(calls.length, 2);
  assert.match(calls[0], /integrate\.api\.nvidia\.com/);
  assert.match(calls[1], /generativelanguage\.googleapis\.com/);
});

test('automatic routing reaches phone-hosted Qwen only after NVIDIA, Gemini and OpenAI fail', async t => {
  const calls = [];
  await withProviders(t, async (url, options) => {
    const target = String(url);
    calls.push(target);
    if (target.includes('integrate.api.nvidia.com')) return response(503, { error: { message: 'NVIDIA unavailable' } });
    if (target.includes('generativelanguage.googleapis.com')) return response(503, { error: { message: 'Gemini unavailable' } });
    if (target.includes('api.openai.com')) return response(503, { error: { message: 'OpenAI unavailable' } });
    if (target.includes('phone-tunnel.example')) {
      assert.equal(options.headers.Authorization, 'Bearer test-qwen');
      return response(200, { model: 'qwen-test', choices: [{ message: { content: 'Qwen emergency fallback worked.' } }] });
    }
    throw new Error('Unexpected provider request: ' + target);
  });
  const answer = await chat({ prompt: 'Use the final fallback.', agent: 'Head', mode: 'fast' });
  assert.equal(answer, 'Qwen emergency fallback worked.');
  assert.equal(calls.length, 4);
  assert.match(calls[0], /integrate\.api\.nvidia\.com/);
  assert.match(calls[1], /generativelanguage\.googleapis\.com/);
  assert.match(calls[2], /api\.openai\.com/);
  assert.match(calls[3], /phone-tunnel\.example/);
});
