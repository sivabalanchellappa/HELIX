import { chat } from '../server/src/ai.js';

// This suite is the Astra reference benchmark. Never silently run it against
// Qwen/Ollama when Astra credentials are missing.
if ((process.env.AI_PROVIDER || 'auto').toLowerCase() === 'astra' && !process.env.OPENAI_API_KEY) {
  console.error('Astra benchmark not run: OPENAI_API_KEY is not configured. Qwen fallback is intentionally excluded from Astra scores.');
  process.exit(2);
}

const cases = [
  {
    id: 'math-exact',
    category: 'reasoning',
    prompt: 'Return only the integer result of 17 multiplied by 19.',
    grade: text => /^\s*323\s*[.!]?\s*$/.test(text)
  },
  {
    id: 'finance-cagr',
    category: 'finance',
    prompt: 'An investment grows from 100 to 121 over exactly two years. Return the compound annual growth rate as a percentage, with one decimal place.',
    grade: text => /10(?:\.0)?\s*%/.test(text)
  },
  {
    id: 'json-structure',
    category: 'structured-output',
    prompt: 'Return only valid JSON with keys "name" (string), "steps" (array of exactly 3 strings), and "done" (boolean). Use name "Skydive".',
    grade: text => {
      try {
        const value = JSON.parse(text.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));
        return value.name === 'Skydive' && Array.isArray(value.steps) && value.steps.length === 3 && typeof value.done === 'boolean';
      } catch { return false; }
    }
  },
  {
    id: 'code-implementation',
    category: 'coding',
    prompt: 'Write a JavaScript function uniqueSorted(values) that returns unique numeric values in ascending order. Include a short executable test for [3,1,3,2] that expects [1,2,3].',
    grade: text => /uniqueSorted/.test(text) && /sort\s*\(/.test(text) && /Set/.test(text) && /1,\s*2,\s*3/.test(text)
  },
  {
    id: 'safe-json-parser',
    category: 'coding',
    prompt: 'Show a small JavaScript function that parses a response body safely, handles an empty body, catches malformed JSON, and returns an actionable error.',
    grade: text => /try\s*\{/.test(text) && /catch\s*\(/.test(text) && /JSON\.parse/.test(text) && /empty|blank/i.test(text)
  },
  {
    id: 'multi-step-plan',
    category: 'planning',
    prompt: 'Give exactly five numbered steps to test a new Windows desktop automation feature, including permission checks and a rollback step.',
    grade: text => (text.match(/^\s*[1-5][.)]\s+/gm) || []).length >= 5 && /permission/i.test(text) && /rollback/i.test(text)
  }
];

const results = [];
for (const test of cases) {
  const started = Date.now();
  try {
    const answer = await chat({ messages: [], agent: 'Head', mode: 'deep', prompt: test.prompt });
    results.push({ id: test.id, category: test.category, passed: !!test.grade(answer), latencyMs: Date.now() - started, answer: answer.slice(0, 1800) });
  } catch (error) {
    results.push({ id: test.id, category: test.category, passed: false, latencyMs: Date.now() - started, error: error.message });
  }
}
const passed = results.filter(item => item.passed).length;
const report = { suite: 'HITLER AI internal smoke evaluation', version: '0.1.0', provider: process.env.AI_PROVIDER || 'auto', startedAt: new Date().toISOString(), passed, total: results.length, passRate: Number((passed / results.length * 100).toFixed(1)), results };
console.log(JSON.stringify(report, null, 2));
if (passed !== results.length) process.exitCode = 1;
