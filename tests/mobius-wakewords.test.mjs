import test from 'node:test';
import assert from 'node:assert/strict';
import { parseWakeWord, SUPPORTED_WAKE_WORDS } from '../src/lib/wakeWords.js';

test('supports all eight requested wake words', () => {
  assert.deepEqual(SUPPORTED_WAKE_WORDS, ['AgentX','Mobius','Hitler','Ultron','Vision','Jarvis','Friday','Edith']);
  for (const name of SUPPORTED_WAKE_WORDS) {
    const match = parseWakeWord(name);
    assert.equal(match?.name, name, name);
    assert.equal(match?.command, '', name);
  }
});

test('accepts common spoken prefixes and Agent X spacing', () => {
  assert.deepEqual(parseWakeWord('Hey Agent X open settings'), {
    name: 'AgentX', command: 'open settings', matchedAlias: 'agent x'
  });
  assert.equal(parseWakeWord('Okay Mobius start screen sharing')?.command, 'start screen sharing');
});

test('preserves commands spoken after wake words', () => {
  assert.equal(parseWakeWord('Jarvis, open calendar')?.command, 'open calendar');
  assert.equal(parseWakeWord('Hitler research this topic')?.name, 'Hitler');
  assert.equal(parseWakeWord('Vision inspect my screen')?.command, 'inspect my screen');
});

test('does not treat an unrelated phrase as a wake word', () => {
  assert.equal(parseWakeWord('please open the calendar'), null);
  assert.equal(parseWakeWord(''), null);
});
