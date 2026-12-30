'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { createMobiusEngine, ALLOWED_COMMANDS } = require('../desktop/mobius-engine.cjs');

async function fixture(t, approval = 1) {
  const root = await fs.mkdtemp(path.join(os.tmpdir(), 'helix-mobius-'));
  t.after(() => fs.rm(root, { recursive: true, force: true }));
  const dialog = {
    showOpenDialog: async () => ({ canceled: false, filePaths: [root] }),
    showMessageBox: async () => ({ response: approval })
  };
  const shell = { openPath: async () => '', openExternal: async () => {} };
  const engine = createMobiusEngine({ dialog, shell });
  await engine.selectWorkspace();
  return { root, engine };
}

test('Mobius file tools stay inside the selected workspace', async t => {
  const { engine } = await fixture(t);
  await engine.createDirectory('src');
  const written = await engine.writeFile('src/hello.js', 'export const hello = true;');
  assert.equal(written.ok, true);
  const read = await engine.readFile('src/hello.js');
  assert.match(read.content, /hello = true/);
  const listing = await engine.listFiles('src');
  assert.deepEqual(listing.map(item => item.name), ['hello.js']);
  await assert.rejects(() => engine.readFile('../outside.txt'), /outside the selected workspace/);
});

test('Mobius delete is permission gated and removes only the chosen file', async t => {
  const { engine, root } = await fixture(t);
  await engine.writeFile('remove-me.txt', 'temporary');
  const result = await engine.deleteFile('remove-me.txt');
  assert.equal(result.ok, true);
  await assert.rejects(() => fs.stat(path.join(root, 'remove-me.txt')), { code: 'ENOENT' });
});

test('Mobius terminal refuses executables outside its allowlist', async t => {
  const { engine } = await fixture(t);
  await assert.rejects(() => engine.runCommand('bash', ['-lc', 'echo unsafe']), /not on Mobius approved executable list/);
});

test('Mobius only opens HTTP and HTTPS URLs', async t => {
  const { engine } = await fixture(t);
  await assert.rejects(() => engine.openUrl('file:///etc/passwd'), /Only HTTP and HTTPS/);
});

test('Mobius blocks deletion of the selected workspace root', async t => {
  const { engine } = await fixture(t);
  await assert.rejects(() => engine.deleteFile('.'), /workspace root is blocked/);
});

test('Mobius requires approval before reading sensitive environment files', async t => {
  const { engine, root } = await fixture(t, 0);
  await fs.writeFile(path.join(root, '.env'), 'API_SECRET=sample', 'utf8');
  const result = await engine.readFile('.env');
  assert.equal(result.cancelled, true);
  await fs.mkdir(path.join(root, 'config'), { recursive: true });
  await fs.writeFile(path.join(root, 'config', '.env.local'), 'TOKEN=sample', 'utf8');
  const nestedEnv = await engine.readFile('config/.env.local');
  assert.equal(nestedEnv.cancelled, true);
  await fs.writeFile(path.join(root, 'private.pem'), 'PRIVATE KEY', 'utf8');
  const privateKey = await engine.readFile('private.pem');
  assert.equal(privateKey.cancelled, true);
});

test('Mobius engineering toolchain covers common development ecosystems without enabling shells', () => {
  for (const command of ['git','npm','npx','pnpm','yarn','bun','deno','node','tsc','eslint','vitest','python3','pytest','ruff','uv','go','cargo','dotnet','gradle','mvn','ruby','php','swift','cmake','make']) {
    assert.equal(ALLOWED_COMMANDS.has(command), true, `${command} should be available for approved project workflows`);
  }
  for (const command of ['sh','bash','zsh','cmd','powershell','pwsh','sudo','su']) {
    assert.equal(ALLOWED_COMMANDS.has(command), false, `${command} must not be exposed as a general-purpose shell or privilege tool`);
  }
});
