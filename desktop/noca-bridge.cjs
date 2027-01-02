'use strict';

const { spawn } = require('node:child_process');
const { randomUUID } = require('node:crypto');

const MAX_OUTPUT = 64000;
const TASK_TIMEOUT_MS = 10 * 60 * 1000;
const NAME_RE = /^[a-z0-9](?:[a-z0-9-]{0,17}[a-z0-9])?$/;

function boundedText(value, label, max) {
  if (typeof value !== 'string' || !value.trim() || value.length > max) {
    throw new Error(label + ' must contain 1–' + max + ' characters.');
  }
  return value.trim();
}

function createNocaBridge({ dialog, getParentWindow = () => null, spawnImpl = spawn, env = process.env }) {
  const executable = env.NOCA_CLI_PATH || 'noca';

  function confirm(title, message, detail) {
    return dialog.showMessageBox(getParentWindow(), {
      type: 'warning', title, message, detail,
      buttons: ['Cancel', 'Approve'], defaultId: 0, cancelId: 0, noLink: true
    }).then(result => result.response === 1);
  }

  function run(args, timeoutMs = 30000) {
    if (!Array.isArray(args) || args.some(arg => typeof arg !== 'string' || arg.length > 4000)) {
      return Promise.reject(new Error('Invalid NOCA CLI arguments.'));
    }
    return new Promise((resolve, reject) => {
      const child = spawnImpl(executable, args, {
        shell: false, windowsHide: true, env: { ...env, NO_COLOR: '1' },
        stdio: ['ignore', 'pipe', 'pipe']
      });
      let stdout = '', stderr = '', settled = false;
      const timer = setTimeout(() => { child.kill('SIGTERM'); }, timeoutMs);
      const collect = (current, chunk) => (current + chunk.toString()).slice(-MAX_OUTPUT);
      child.stdout.on('data', chunk => { stdout = collect(stdout, chunk); });
      child.stderr.on('data', chunk => { stderr = collect(stderr, chunk); });
      child.once('error', error => {
        if (settled) return;
        settled = true; clearTimeout(timer);
        reject(new Error(error.code === 'ENOENT'
          ? 'NOCA CLI was not found. Install NVIDIA NOCA and ensure noca is on PATH, or set NOCA_CLI_PATH in the desktop launch environment.'
          : 'Could not start NOCA: ' + error.message));
      });
      child.once('close', (code, signal) => {
        if (settled) return;
        settled = true; clearTimeout(timer);
        resolve({ ok: code === 0, code, signal, stdout, stderr, command: [executable, ...args].join(' ') });
      });
    });
  }

  async function status() {
    const [version, gateway, sandboxes] = await Promise.all([
      run(['version']), run(['gateway', 'status']), run(['sandbox', 'list'])
    ]);
    return {
      installed: version.ok,
      version: version.ok ? version.stdout.trim().slice(0, 300) : null,
      gateway: { ok: gateway.ok, output: gateway.stdout || gateway.stderr },
      sandboxes: { ok: sandboxes.ok, output: sandboxes.stdout || sandboxes.stderr },
      ready: version.ok && gateway.ok && /\\bconnected\\b/i.test(gateway.stdout) && !/not connected/i.test(gateway.stdout)
    };
  }

  async function startTask({ target, query }) {
    const sandbox = boundedText(target, 'Sandbox name', 19).toLowerCase();
    if (!NAME_RE.test(sandbox)) throw new Error('Sandbox name must be RFC1123-style lowercase letters, numbers and hyphens (max 19 characters).');
    const prompt = boundedText(query, 'Task', 2000);
    const taskId = 'helix-' + randomUUID().slice(0, 12);
    const approved = await confirm(
      'Approve NOCA computer-use task',
      'Start task in sandbox "' + sandbox + '"?',
      'NOCA will use its linked target machine. Review the task carefully. The target can interact with desktop applications, browser sessions and terminal services.'
    );
    if (!approved) return { ok: false, cancelled: true, taskId };
    const result = await run(['task', 'start', sandbox, '--task-id', taskId, '--query', prompt], TASK_TIMEOUT_MS);
    return { ...result, taskId, target: sandbox };
  }

  async function taskStatus({ target, taskId }) {
    const sandbox = boundedText(target, 'Sandbox name', 19).toLowerCase();
    const id = boundedText(taskId, 'Task ID', 80);
    if (!NAME_RE.test(sandbox) || !/^helix-[a-f0-9-]{8,40}$/.test(id)) throw new Error('Invalid sandbox or HELIX task identifier.');
    return run(['task', 'status', sandbox, '--task-id', id]);
  }

  async function taskEvents({ target, taskId, after = 0, limit = 50 }) {
    const sandbox = boundedText(target, 'Sandbox name', 19).toLowerCase();
    const id = boundedText(taskId, 'Task ID', 80);
    const sequence = Math.max(0, Math.min(1000000000, Number(after) || 0));
    const count = Math.max(1, Math.min(100, Number(limit) || 50));
    if (!NAME_RE.test(sandbox) || !/^helix-[a-f0-9-]{8,40}$/.test(id)) throw new Error('Invalid sandbox or HELIX task identifier.');
    return run(['task', 'events', sandbox, '--task-id', id, '--after', String(sequence), '--limit', String(count)]);
  }

  async function stopTask({ target, taskId }) {
    const sandbox = boundedText(target, 'Sandbox name', 19).toLowerCase();
    const id = boundedText(taskId, 'Task ID', 80);
    if (!NAME_RE.test(sandbox) || !/^helix-[a-f0-9-]{8,40}$/.test(id)) throw new Error('Invalid sandbox or HELIX task identifier.');
    const approved = await confirm('Stop NOCA task?', 'Stop task "' + id + '"?', 'This requests a cooperative stop from the NOCA agent runtime.');
    if (!approved) return { ok: false, cancelled: true };
    return run(['task', 'stop', sandbox, '--task-id', id]);
  }

  return Object.freeze({ status, startTask, taskStatus, taskEvents, stopTask });
}

module.exports = { createNocaBridge, NAME_RE };
