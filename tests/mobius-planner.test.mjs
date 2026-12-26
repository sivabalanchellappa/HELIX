import test from 'node:test';
import assert from 'node:assert/strict';
import { isMobiusExecutionIntent } from '../server/src/ai.js';

test('Mobius routes engineering and device requests through AGENTX planning', () => {
  for (const request of [
    'Create a React component',
    'Edit the README',
    'Run npm test',
    'Build the desktop app',
    'Debug the login error',
    'Open the project folder',
    'Move the cursor to the center',
    'Delete the generated file'
  ]) assert.equal(isMobiusExecutionIntent(request), true, request);
});

test('ordinary conversation and summaries do not require an execution plan', () => {
  for (const request of [
    'Summarize the text I pasted',
    'Explain what a compiler does',
    'Give me three creative ideas',
    'What is the difference between TCP and UDP?'
  ]) assert.equal(isMobiusExecutionIntent(request), false, request);
});
