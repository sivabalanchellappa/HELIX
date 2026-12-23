import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

test('uses Ollama when explicitly selected in hosted-provider mode', async t => {
  const names = ['AI_LOCAL_ONLY', 'AI_PROVIDER', 'OPENAI_API_KEY', 'AI_FALLBACK_PROVIDER', 'OLLAMA_MODEL', 'OLLAMA_BASE_URL', 'AI_REQUEST_TIMEOUT_MS'];
  const previous = Object.fromEntries(names.map(name => [name, process.env[name]]));
  const originalFetch = global.fetch;
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'ollama';
  delete process.env.OPENAI_API_KEY;
  process.env.AI_FALLBACK_PROVIDER = 'ollama';
  process.env.OLLAMA_MODEL = 'qwen-local';
  process.env.OLLAMA_BASE_URL = 'http://127.0.0.1:11434/v1';
  global.fetch = async (url, options) => {
    assert.equal(url, 'http://127.0.0.1:11434/v1/chat/completions');
    const body = JSON.parse(options.body);
    assert.equal(body.model, 'qwen-local');
    assert.ok(body.messages.at(-1).content.startsWith('Test local fallback'));
    assert.match(body.messages.at(-1).content, /FAST EXECUTION PROFILE/);
    return { ok: true, status: 200, text: async () => JSON.stringify({ choices: [{ message: { content: 'Qwen fallback response' } }] }) };
  };
  t.after(() => {
    for (const name of names) {
      if (previous[name] === undefined) delete process.env[name];
      else process.env[name] = previous[name];
    }
    global.fetch = originalFetch;
  });

  const answer = await chat({ prompt: 'Test local fallback' });
  assert.equal(answer, 'Qwen fallback response');
});

test('does not route away from Astra when the Astra key exists', async t => {
  const names = ['AI_LOCAL_ONLY', 'AI_PROVIDER', 'OPENAI_API_KEY', 'AI_FALLBACK_PROVIDER', 'OLLAMA_MODEL', 'ASTRA_MODEL'];
  const previous = Object.fromEntries(names.map(name => [name, process.env[name]]));
  const originalFetch = global.fetch;
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'astra';
  process.env.OPENAI_API_KEY = 'test-astra-key';
  process.env.AI_FALLBACK_PROVIDER = 'ollama';
  process.env.OLLAMA_MODEL = 'qwen-local';
  process.env.ASTRA_MODEL = 'gpt-6.3-astra';
  global.fetch = async (url, options) => {
    assert.equal(url, 'https://api.openai.com/v1/responses');
    assert.equal(JSON.parse(options.body).model, 'gpt-6.3-astra');
    return { ok: true, status: 200, text: async () => JSON.stringify({ output_text: 'Astra benchmark path' }) };
  };
  t.after(() => {
    for (const name of names) {
      if (previous[name] === undefined) delete process.env[name];
      else process.env[name] = previous[name];
    }
    global.fetch = originalFetch;
  });

  const answer = await chat({ prompt: 'Astra regression check' });
  assert.equal(answer, 'Astra benchmark path');
});
