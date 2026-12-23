import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

const envKeys = [
  'AI_LOCAL_ONLY', 'AI_PROVIDER', 'OPENROUTER_API_KEY', 'OPENROUTER_MODEL',
  'OLLAMA_API_KEY', 'OLLAMA_BASE_URL', 'OLLAMA_MODEL',
  'OLLAMA_CONTEXT_WINDOW', 'GEMINI_API_KEY', 'OPENAI_API_KEY',
  'OPENAI_MODEL', 'ANTHROPIC_API_KEY', 'ANTHROPIC_MODEL'
];

function withRuntimeEnv(values, run) {
  const previous = Object.fromEntries(envKeys.map(key => [key, process.env[key]]));
  const originalFetch = globalThis.fetch;
  for (const key of envKeys) delete process.env[key];
  Object.assign(process.env, values);
  return Promise.resolve().then(run).finally(() => {
    for (const key of envKeys) {
      if (previous[key] === undefined) delete process.env[key];
      else process.env[key] = previous[key];
    }
    globalThis.fetch = originalFetch;
  });
}

test('chat reports the provider that successfully served the request', async () => {
  await withRuntimeEnv({
    AI_LOCAL_ONLY: 'false',
    AI_PROVIDER: 'auto',
    OPENROUTER_API_KEY: 'test-only',
    OPENROUTER_MODEL: 'openrouter/free'
  }, async () => {
    globalThis.fetch = async () => new Response(JSON.stringify({
      choices: [{ message: { content: 'telemetry test answer' } }],
      model: 'provider-resolved-model'
    }), { status: 200, headers: { 'Content-Type': 'application/json' } });
    let runtime = null;
    const answer = await chat({ prompt: 'Hello', onRuntime: value => { runtime = value; } });
    assert.equal(answer, 'telemetry test answer');
    assert.equal(runtime.provider, 'openrouter');
    assert.equal(runtime.model, 'provider-resolved-model');
    assert.equal(runtime.configuredModel, 'openrouter/free');
    assert.equal(runtime.modelSource, 'provider_response');
    assert.equal(runtime.fallbackUsed, false);
    assert.deepEqual(runtime.attemptedProviders, ['openrouter']);
  });
});

test('chat reports fallback provider and configured context window after primary failure', async () => {
  await withRuntimeEnv({
    AI_LOCAL_ONLY: 'false',
    AI_PROVIDER: 'auto',
    OPENROUTER_API_KEY: 'test-only',
    OPENROUTER_MODEL: 'openrouter/free',
    OLLAMA_API_KEY: 'test-only',
    OLLAMA_BASE_URL: 'https://qwen.example.invalid/v1',
    OLLAMA_MODEL: 'qwen3',
    OLLAMA_CONTEXT_WINDOW: '2048'
  }, async () => {
    globalThis.fetch = async url => {
      if (String(url).includes('openrouter.ai')) {
        return new Response(JSON.stringify({ error: { message: 'simulated primary outage' } }), {
          status: 503, headers: { 'Content-Type': 'application/json' }
        });
      }
      return new Response(JSON.stringify({
        model: 'qwen3',
        choices: [{ message: { content: 'fallback answer' } }]
      }), { status: 200, headers: { 'Content-Type': 'application/json' } });
    };
    let runtime = null;
    const answer = await chat({ prompt: 'Hello', onRuntime: value => { runtime = value; } });
    assert.equal(answer, 'fallback answer');
    assert.equal(runtime.provider, 'ollama');
    assert.equal(runtime.model, 'qwen3');
    assert.equal(runtime.fallbackUsed, true);
    assert.deepEqual(runtime.attemptedProviders, ['openrouter', 'ollama']);
    assert.equal(runtime.contextWindow, 2048);
    assert.equal(runtime.contextWindowSource, 'deployment_configuration');
  });
});
