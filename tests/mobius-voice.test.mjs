import test from 'node:test';
import assert from 'node:assert/strict';
import { extractMobiusWakeCommand } from '../src/lib/mobiusVoice.js';

test('Mobius wake phrase accepts common activation forms', () => {
  assert.deepEqual(extractMobiusWakeCommand('Hey Mobius, open my project'), { activated: true, command: 'open my project' });
  assert.deepEqual(extractMobiusWakeCommand('Okay Mobius run the tests'), { activated: true, command: 'run the tests' });
  assert.deepEqual(extractMobiusWakeCommand('hello mobius: summarize this'), { activated: true, command: 'summarize this' });
});

test('Mobius wake phrase ignores unrelated ambient speech', () => {
  assert.equal(extractMobiusWakeCommand('please open my project'), null);
  assert.equal(extractMobiusWakeCommand('Mobius is a good assistant'), null);
});

test('Mobius wake phrase supports activation without a command', () => {
  assert.deepEqual(extractMobiusWakeCommand('Hey Mobius'), { activated: true, command: '' });
});
