import test from 'node:test';
import assert from 'node:assert/strict';
import { createNeuraleseEnvelope, neuraleseCosineSimilarity } from '../server/src/neuralese.js';

test('Neuralese relay requires explicit human approval', () => {
  process.env.NEURALESE_ADAPTER_ID = 'shared-test-v1';
  process.env.NEURALESE_ADAPTER_URL = 'http://127.0.0.1:9999/relay';
  assert.throws(() => createNeuraleseEnvelope({
    senderAgent: 'Researcher', recipientAgent: 'Analyst',
    adapterId: 'shared-test-v1', vector: [0.1, 0.2], approved: false
  }), /Human approval/);
});

test('Neuralese relay validates shared adapter and emits a digest', () => {
  process.env.NEURALESE_ADAPTER_ID = 'shared-test-v1';
  process.env.NEURALESE_ADAPTER_URL = 'http://127.0.0.1:9999/relay';
  const envelope = createNeuraleseEnvelope({
    senderAgent: 'Researcher', recipientAgent: 'Analyst',
    adapterId: 'shared-test-v1', taskId: 'task-1', vector: [0.1, 0.2], approved: true
  });
  assert.equal(envelope.protocol, 'HITLER-AI-NL/1');
  assert.equal(envelope.dimensions, 2);
  assert.match(envelope.integritySha256, /^[a-f0-9]{64}$/);
  assert.deepEqual(envelope.vector, [0.1, 0.2]);
  assert.throws(() => createNeuraleseEnvelope({
    senderAgent: 'Researcher', recipientAgent: 'Analyst',
    adapterId: 'other-space', vector: [0.1], approved: true
  }), /shared NEURALESE_ADAPTER_ID/);
});

test('Neuralese cosine similarity validates dimensions', () => {
  assert.equal(neuraleseCosineSimilarity([1, 0], [1, 0]), 1);
  assert.equal(neuraleseCosineSimilarity([1, 0], [0, 1]), 0);
  assert.throws(() => neuraleseCosineSimilarity([1], [1, 2]), /equal-length/);
});
