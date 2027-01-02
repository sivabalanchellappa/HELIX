'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { EventEmitter } = require('node:events');
const { PassThrough } = require('node:stream');
const { createNocaBridge } = require('../desktop/noca-bridge.cjs');

function fakeSpawn(calls, output = 'ok') {
  return (executable, args, options) => {
    calls.push({ executable, args, options });
    const child = new EventEmitter();
    child.stdout = new PassThrough();
    child.stderr = new PassThrough();
    child.kill = () => {};
    process.nextTick(() => {
      child.stdout.end(output);
      child.stderr.end('');
      child.emit('close', 0, null);
    });
    return child;
  };
}

test('NOCA task start requires native approval and uses fixed CLI arguments', async () => {
  const calls = [];
  const bridge = createNocaBridge({
    dialog: { showMessageBox: async () => ({ response: 1 }) },
    spawnImpl: fakeSpawn(calls),
    env: { NOCA_CLI_PATH: '/usr/local/bin/noca' }
  });
  const result = await bridge.startTask({ target: 'helix-target', query: 'Open the calculator' });
  assert.equal(result.ok, true);
  assert.match(result.taskId, /^helix-[a-f0-9-]+$/);
  assert.deepEqual(calls[0].args.slice(0, 3), ['task', 'start', 'helix-target']);
  assert.equal(calls[0].options.shell, false);
  assert.equal(calls[0].executable, '/usr/local/bin/noca');
});

test('NOCA task start does not execute when approval is cancelled', async () => {
  const calls = [];
  const bridge = createNocaBridge({
    dialog: { showMessageBox: async () => ({ response: 0 }) },
    spawnImpl: fakeSpawn(calls),
    env: {}
  });
  const result = await bridge.startTask({ target: 'helix-target', query: 'Open calculator' });
  assert.equal(result.cancelled, true);
  assert.equal(calls.length, 0);
});

test('NOCA rejects invalid target names before invoking the CLI', async () => {
  const calls = [];
  const bridge = createNocaBridge({
    dialog: { showMessageBox: async () => ({ response: 1 }) },
    spawnImpl: fakeSpawn(calls),
    env: {}
  });
  await assert.rejects(
    bridge.startTask({ target: '../other', query: 'Open calculator' }),
    /Sandbox name/
  );
  assert.equal(calls.length, 0);
});

test('NOCA task stop requires a second native approval', async () => {
  const calls = [];
  const bridge = createNocaBridge({
    dialog: { showMessageBox: async () => ({ response: 0 }) },
    spawnImpl: fakeSpawn(calls),
    env: {}
  });
  const result = await bridge.stopTask({ target: 'helix-target', taskId: 'helix-12345678-abcd' });
  assert.equal(result.cancelled, true);
  assert.equal(calls.length, 0);
});
