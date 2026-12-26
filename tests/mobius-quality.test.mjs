import test from 'node:test';
import assert from 'node:assert/strict';
import { reviewMobiusExecution } from '../server/src/ai.js';

async function withMockedGemini(t, payload) {
  const previous = {
    provider: process.env.AI_PROVIDER,
    key: process.env.GEMINI_API_KEY,
    model: process.env.GEMINI_MODEL,
    fetch: globalThis.fetch
  };
  process.env.AI_PROVIDER = 'gemini';
  process.env.GEMINI_API_KEY = 'test-key';
  process.env.GEMINI_MODEL = 'test-model';
  globalThis.fetch = async () => new Response(JSON.stringify({
    candidates: [{ content: { parts: [{ text: JSON.stringify(payload) }] } }]
  }), { status: 200, headers: { 'content-type': 'application/json' } });
  t.after(() => {
    if (previous.provider === undefined) delete process.env.AI_PROVIDER; else process.env.AI_PROVIDER = previous.provider;
    if (previous.key === undefined) delete process.env.GEMINI_API_KEY; else process.env.GEMINI_API_KEY = previous.key;
    if (previous.model === undefined) delete process.env.GEMINI_MODEL; else process.env.GEMINI_MODEL = previous.model;
    globalThis.fetch = previous.fetch;
  });
}

test('Quality Engineer verifies code changes only when a test or build command passed', async t => {
  await withMockedGemini(t, { score: 96, decision: 'verified', summary: 'The code and test evidence are consistent.', issues: [] });
  const review = await reviewMobiusExecution({
    request: 'Fix the application code',
    actions: [
      { tool: 'files.write', status: 'completed', result: { ok: true, path: 'src/app.js' } },
      { tool: 'terminal.run', status: 'completed', result: { ok: true, code: 0, command: 'npm test', stdout: 'passed' } }
    ]
  });
  assert.equal(review.decision, 'verified');
  assert.equal(review.verification.testCommandPassed, true);
});

test('Quality Engineer refuses to verify changed code without successful tests', async t => {
  await withMockedGemini(t, { score: 99, decision: 'verified', summary: 'Everything looks good.', issues: [] });
  const review = await reviewMobiusExecution({
    request: 'Refactor the application code',
    actions: [{ tool: 'files.write', status: 'completed', result: { ok: true, path: 'src/app.js' } }]
  });
  assert.equal(review.decision, 'needs_attention');
  assert.ok(review.issues.some(issue => issue.includes('no successful test')));
});

test('Quality Engineer never verifies failed terminal execution', async t => {
  await withMockedGemini(t, { score: 99, decision: 'verified', summary: 'All steps passed.', issues: [] });
  const review = await reviewMobiusExecution({
    request: 'Run the application build',
    actions: [{ tool: 'terminal.run', status: 'failed', result: { ok: false, code: 1, command: 'npm run build' } }]
  });
  assert.equal(review.decision, 'needs_attention');
});
