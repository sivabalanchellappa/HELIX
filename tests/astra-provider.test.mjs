import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';

test('routes explicitly to GPT-6.3 Astra through the Responses API without exposing its key', async t => {
  const previous = {
    key: process.env.OPENAI_API_KEY,
    localOnly: process.env.AI_LOCAL_ONLY,
    provider: process.env.AI_PROVIDER,
    model: process.env.ASTRA_MODEL,
    effort: process.env.ASTRA_REASONING_EFFORT,
    fetch: global.fetch
  };
  process.env.OPENAI_API_KEY = 'test-secret';
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'astra';
  process.env.ASTRA_MODEL = 'gpt-6.3-astra';
  process.env.ASTRA_REASONING_EFFORT = 'high';
  let sent;
  global.fetch = async (url, options) => {
    sent = { url, headers: options.headers, body: JSON.parse(options.body) };
    return {
      ok: true,
      status: 200,
      text: async () => JSON.stringify({
        output_text: 'Astra provider is connected.'
      })
    };
  };
  t.after(() => {
    for (const [name, value] of Object.entries({
      OPENAI_API_KEY: previous.key,
      AI_LOCAL_ONLY: previous.localOnly,
      AI_PROVIDER: previous.provider,
      ASTRA_MODEL: previous.model,
      ASTRA_REASONING_EFFORT: previous.effort
    })) {
      if (value === undefined) delete process.env[name];
      else process.env[name] = value;
    }
    global.fetch = previous.fetch;
  });

  const answer = await chat({
    messages: [{ role: 'assistant', content: 'Previous answer' }],
    agent: 'Head',
    mode: 'deep',
    prompt: 'Review this architecture.'
  });

  assert.equal(answer, 'Astra provider is connected.');
  assert.equal(sent.url, 'https://api.openai.com/v1/responses');
  assert.equal(sent.headers.Authorization, 'Bearer test-secret');
  assert.equal(sent.body.model, 'gpt-6.3-astra');
  assert.deepEqual(sent.body.reasoning, { effort: 'high' });
  assert.ok(sent.body.input.at(-1).content.startsWith('Review this architecture.'));
  assert.match(sent.body.input.at(-1).content, /FAST EXECUTION PROFILE/);
  assert.equal(JSON.stringify(sent.body).includes('test-secret'), false);
});

test('rejects unsupported Astra reasoning effort by safely falling back to medium', async t => {
  const previous = {
    key: process.env.OPENAI_API_KEY,
    localOnly: process.env.AI_LOCAL_ONLY,
    provider: process.env.AI_PROVIDER,
    effort: process.env.ASTRA_REASONING_EFFORT,
    fetch: global.fetch
  };
  process.env.OPENAI_API_KEY = 'test-secret';
  process.env.AI_LOCAL_ONLY = 'false';
  process.env.AI_PROVIDER = 'astra';
  process.env.ASTRA_REASONING_EFFORT = 'none';
  let body;
  global.fetch = async (_url, options) => {
    body = JSON.parse(options.body);
    return { ok: true, status: 200, text: async () => JSON.stringify({ output_text: 'ok' }) };
  };
  t.after(() => {
    if (previous.key === undefined) delete process.env.OPENAI_API_KEY; else process.env.OPENAI_API_KEY = previous.key;
    if (previous.localOnly === undefined) delete process.env.AI_LOCAL_ONLY; else process.env.AI_LOCAL_ONLY = previous.localOnly;
    if (previous.provider === undefined) delete process.env.AI_PROVIDER; else process.env.AI_PROVIDER = previous.provider;
    if (previous.effort === undefined) delete process.env.ASTRA_REASONING_EFFORT; else process.env.ASTRA_REASONING_EFFORT = previous.effort;
    global.fetch = previous.fetch;
  });
  await chat({ prompt: 'Hello' });
  assert.deepEqual(body.reasoning, { effort: 'medium' });
});
