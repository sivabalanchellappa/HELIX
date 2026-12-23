import test from 'node:test';
import assert from 'node:assert/strict';
import { availableSkills, availableModelStyleProfiles, buildSkillContext, getModelStyleProfile, selectSkills } from '../server/src/skills.js';
import { analyzeScreen, providerChain } from '../server/src/ai.js';

test('skill registry exposes all requested capability areas', () => {
  assert.deepEqual(availableSkills(), ['reasoning', 'coding', 'design', '3d', 'skydive']);
});

test('coding and reasoning requests select relevant guidance', () => {
  const selected = selectSkills('Reason through this coding bug and add regression tests');
  assert.ok(selected.includes('reasoning'));
  assert.ok(selected.includes('coding'));
});

test('design and 3D requests select visual implementation guidance', () => {
  const selected = selectSkills('Design a responsive 3D scene with Three.js materials and lighting');
  assert.ok(selected.includes('design'));
  assert.ok(selected.includes('3d'));
});

test('Skydive guidance includes explicit capture and control permission', () => {
  const context = buildSkillContext('Enable Skydive screen share and microphone voice control');
  assert.match(context, /SKYDIVE SKILL/);
  assert.match(context, /explicit user permission/);
});

test('unrelated requests do not load specialist skill modules', () => {
  assert.deepEqual(selectSkills('Tell me a short greeting'), []);
});


test('local model style profiles are selectable and describe distinct workflows', () => {
  assert.deepEqual(availableModelStyleProfiles().map(profile => profile.id), ['sonnet', 'opus', 'astra']);
  assert.match(getModelStyleProfile('sonnet').instructions, /FAST EXECUTION PROFILE/);
  assert.match(getModelStyleProfile('opus').instructions, /DEEP AGENT PROFILE/);
  assert.match(getModelStyleProfile('astra').instructions, /ADVANCED ANALYSIS PROFILE/);
});


test('local-only mode forces local inference even when a hosted provider is requested', () => {
  const previous = {
    localOnly: process.env.AI_LOCAL_ONLY,
    model: process.env.OLLAMA_MODEL,
    anthropic: process.env.ANTHROPIC_API_KEY
  };
  try {
    process.env.AI_LOCAL_ONLY = 'true';
    process.env.OLLAMA_MODEL = 'Qwen3-4B-GGUF';
    process.env.ANTHROPIC_API_KEY = 'test-only-placeholder';
    assert.deepEqual(providerChain('test', [{ role: 'user', content: 'write code' }], 'anthropic'), ['ollama']);
  } finally {
    if (previous.localOnly === undefined) delete process.env.AI_LOCAL_ONLY; else process.env.AI_LOCAL_ONLY = previous.localOnly;
    if (previous.model === undefined) delete process.env.OLLAMA_MODEL; else process.env.OLLAMA_MODEL = previous.model;
    if (previous.anthropic === undefined) delete process.env.ANTHROPIC_API_KEY; else process.env.ANTHROPIC_API_KEY = previous.anthropic;
  }
});


test('local-only Skydive vision refuses hosted APIs when no local vision model exists', async () => {
  const names = ['AI_LOCAL_ONLY', 'SCREEN_VISION_MODEL', 'GEMINI_API_KEY', 'OPENAI_API_KEY', 'ANTHROPIC_API_KEY'];
  const previous = Object.fromEntries(names.map(name => [name, process.env[name]]));
  try {
    process.env.AI_LOCAL_ONLY = 'true';
    delete process.env.SCREEN_VISION_MODEL;
    process.env.GEMINI_API_KEY = 'test-only-placeholder';
    process.env.OPENAI_API_KEY = 'test-only-placeholder';
    process.env.ANTHROPIC_API_KEY = 'test-only-placeholder';
    await assert.rejects(
      analyzeScreen({ imageBase64: 'aGVsbG8=', mimeType: 'image/jpeg' }),
      /Local-only mode is enabled, but no local vision model is configured/
    );
  } finally {
    for (const name of names) {
      if (previous[name] === undefined) delete process.env[name];
      else process.env[name] = previous[name];
    }
  }
});
