import test from 'node:test';
import assert from 'node:assert/strict';
import { chat } from '../server/src/ai.js';
import { skillPrompt } from '../server/src/skills.js';
import { allowRequest } from '../server/src/guard.js';

test('picks skills by name or prompt', () => {
  assert.match(skillPrompt('3d'), /Three\.js/);
  assert.match(skillPrompt('auto', 'debug this React function'), /Skill: coding/);
  assert.equal(skillPrompt('none', 'debug code'), '');
});

test('routes a Claude choice to the chosen model with the skill', async t => {
  const previous = { ...process.env };
  const originalFetch = global.fetch;
  t.after(() => { process.env = previous; global.fetch = originalFetch; });
  process.env.AI_PROVIDER = 'vertex';
  process.env.ANTHROPIC_API_KEY = 'test-key';
  let sent;
  global.fetch = async (_url, options) => {
    sent = JSON.parse(options.body);
    return { ok: true, status: 200, text: async () => JSON.stringify({ content: [{ type: 'text', text: 'ok' }] }) };
  };
  assert.equal(await chat({ prompt: 'hello', model: 'claude-opus', skill: 'design', mode: 'deep' }), 'ok');
  assert.equal(sent.model, 'claude-opus-5-6');
  assert.equal(sent.output_config.effort, 'high');
  assert.match(sent.system, /UI\/UX/);
});

test('limits requests per user', () => {
  const res = { status() { return this; }, json() {} };
  for (let i = 0; i < 20; i++) assert.equal(allowRequest('u1', res), true);
  assert.equal(allowRequest('u1', res), false);
});
