const test = require('node:test');
const assert = require('node:assert/strict');
const freefall = require('../desktop/freefall-mcp.cjs');

test('Freefall bridge lists tools through an MCP session', async t => {
  const originalFetch = global.fetch;
  const calls = [];
  global.fetch = async (_url, options) => {
    const body = JSON.parse(options.body); calls.push(body);
    const result = body.method === 'tools/list'
      ? { tools: [{ name: 'freefall_observe' }, { name: 'freefall_run_task' }, { name: 'freefall_stop' }] }
      : { protocolVersion: '2025-03-26', capabilities: {}, serverInfo: { name: 'fake-freefall' } };
    return { ok: true, status: 200, headers: { get: () => null }, text: async () => JSON.stringify({ jsonrpc: '2.0', id: body.id, result }) };
  };
  t.after(() => { global.fetch = originalFetch; });
  const status = await freefall.status();
  assert.equal(status.connected, true);
  assert.equal(status.capabilities.runTask, true);
  assert.ok(calls.some(call => call.method === 'notifications/initialized'));
});

test('Freefall tasks are always sent in dry-run mode', async t => {
  const originalFetch = global.fetch;
  let taskCall;
  global.fetch = async (_url, options) => {
    const body = JSON.parse(options.body);
    if (body.method === 'tools/call') taskCall = body.params;
    return { ok: true, status: 200, headers: { get: () => null }, text: async () => JSON.stringify({ jsonrpc: '2.0', id: body.id, result: { content: [{ type: 'text', text: 'preview' }] } }) };
  };
  t.after(() => { global.fetch = originalFetch; });
  await freefall.runTask('Show me the downloads settings');
  assert.equal(taskCall.name, 'freefall_run_task');
  assert.equal(taskCall.arguments.mode, 'dry-run');
  assert.equal(taskCall.arguments.text, 'Show me the downloads settings');
  await assert.rejects(() => freefall.runTask(' '), /1–2,000/);
});
