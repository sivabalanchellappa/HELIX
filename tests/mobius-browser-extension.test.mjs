import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';

const root = new URL('../extensions/mobius/', import.meta.url);
const read = name => readFile(new URL(name, root), 'utf8');

test('Mobius extension uses Manifest V3 and asks for per-site optional permissions', async () => {
  const manifest = JSON.parse(await read('manifest.json'));
  assert.equal(manifest.manifest_version, 3);
  assert.deepEqual(manifest.optional_host_permissions, ['https://*/*', 'http://*/*']);
  assert.equal(manifest.host_permissions, undefined);
  assert.ok(manifest.permissions.includes('scripting'));
  assert.ok(manifest.content_scripts.some(entry => entry.matches.includes('https://helix-ai.vercel.app/*')));
});

test('Mobius extension trusts only HELIX origins for page-to-extension messages', async () => {
  const background = await read('background.js');
  const bridge = await read('content.js');
  assert.match(background, /https:\/\/helix-ai\.vercel\.app/);
  assert.match(background, /HELIX_ORIGINS\.has\(origin\)/);
  assert.match(bridge, /event\.source!==window/);
  assert.match(bridge, /event\.origin!==location\.origin/);
  assert.match(bridge, /helix-mobius-page/);
});

test('browser command surface is bounded and never submits a form', async () => {
  const background = await read('background.js');
  const content = await read('content.js');
  for (const action of ['open-url', 'move', 'scroll', 'click-text', 'type-text']) {
    assert.ok(background.includes(action), 'missing validation for ' + action);
  }
  assert.match(background, /send\|submit\|delete\|remove\|purchase/);
  assert.match(content, /will not submit the form/i);
  assert.match(content, /Mobius will not activate high-impact controls/);
  assert.doesNotMatch(content, /\.submit\s*\(/);
});

test('popup requires a user gesture to request the active site origin', async () => {
  const popup = await read('popup.js');
  assert.match(popup, /chrome\.permissions\.request/);
  assert.match(popup, /addEventListener\("click"/);
});
