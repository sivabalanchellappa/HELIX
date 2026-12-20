import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../');
const REFERENCE_PROGRAM = path.join(ROOT, 'neuralese', 'examples', 'agentx_vector.nls');
const AGENTS = new Set(['Planner', 'Researcher', 'Analyst', 'Developer', 'Documentation', 'Supervisor']);
const MAX_DIMENSIONS = 4096;

export function getNeuraleseStatus() {
  const probe = spawnSync(process.env.NEURALESE_BIN || 'neuralese', ['--help'], {
    encoding: 'utf8', timeout: 2500, windowsHide: true
  });
  const compilerAvailable = !probe.error && probe.status === 0;
  const adapterId = String(process.env.NEURALESE_ADAPTER_ID || '').trim();
  const adapterUrl = String(process.env.NEURALESE_ADAPTER_URL || '').trim();
  return {
    language: {
      name: 'Neuralese',
      source: 'neuralese/examples/agentx_vector.nls',
      compilerAvailable,
      compiler: compilerAvailable ? 'available' : 'not-installed',
      command: 'neuralese run neuralese/examples/agentx_vector.nls'
    },
    communication: {
      protocol: 'HITLER-AI-NL/1',
      mode: adapterId && adapterUrl ? 'adapter-configured' : 'protocol-ready',
      adapterConfigured: Boolean(adapterId && adapterUrl),
      adapterId: adapterId || null,
      adapterEndpointConfigured: Boolean(adapterUrl),
      maxDimensions: MAX_DIMENSIONS,
      note: adapterId && adapterUrl
        ? 'A shared adapter ID and relay endpoint are configured. The adapter must enforce the same trained vector space for sender and receiver.'
        : 'Protocol and validation are ready; live latent exchange requires a compatible trained encoder/decoder adapter endpoint and shared adapter ID.'
    },
    safety: {
      humanApprovalRequired: true,
      crossAdapterRelay: false,
      rawVectorsWrittenToLogs: false
    }
  };
}

export function createNeuraleseEnvelope({ senderAgent, recipientAgent, adapterId, vector, taskId, approved }) {
  if (approved !== true) throw Object.assign(new Error('Human approval is required before Neuralese relay.'), { status: 403 });
  if (!AGENTS.has(senderAgent) || !AGENTS.has(recipientAgent) || senderAgent === recipientAgent) {
    throw Object.assign(new Error('A valid, distinct AGENTX sender and recipient are required.'), { status: 400 });
  }
  const configuredAdapter = String(process.env.NEURALESE_ADAPTER_ID || '').trim();
  const adapterUrl = String(process.env.NEURALESE_ADAPTER_URL || '').trim();
  const requestedAdapter = String(adapterId || '').trim();
  if (!configuredAdapter || !adapterUrl || requestedAdapter !== configuredAdapter) {
    throw Object.assign(new Error('Neuralese relay requires a compatible adapter endpoint and shared NEURALESE_ADAPTER_ID.'), { status: 503 });
  }
  if (!Array.isArray(vector) || vector.length < 1 || vector.length > MAX_DIMENSIONS ||
      !vector.every(value => typeof value === 'number' && Number.isFinite(value) && Math.abs(value) <= 1e6)) {
    throw Object.assign(new Error('Vector must contain 1–4096 finite numeric values within the supported range.'), { status: 400 });
  }
  const normalized = vector.map(value => Number(value));
  const digest = createHash('sha256').update(JSON.stringify(normalized)).digest('hex');
  const envelope = {
    protocol: 'HITLER-AI-NL/1',
    taskId: String(taskId || '').slice(0, 128),
    senderAgent,
    recipientAgent,
    adapterId: requestedAdapter,
    dimensions: normalized.length,
    vector: normalized,
    createdAt: new Date().toISOString(),
    integritySha256: digest
  };
  // Log only routing metadata and a digest; never emit the latent vector itself.
  console.info('[neuralese-relay]', JSON.stringify({
    protocol: envelope.protocol, taskId: envelope.taskId, senderAgent, recipientAgent,
    adapterId: requestedAdapter, dimensions: normalized.length, integritySha256: digest
  }));
  return envelope;
}

export function neuraleseCosineSimilarity(left, right) {
  if (!Array.isArray(left) || !Array.isArray(right) || left.length !== right.length || left.length === 0 ||
      !left.every(Number.isFinite) || !right.every(Number.isFinite)) {
    throw new TypeError('Cosine similarity requires equal-length, non-empty finite vectors.');
  }
  let dot = 0, a = 0, b = 0;
  for (let i = 0; i < left.length; i++) { dot += left[i] * right[i]; a += left[i] ** 2; b += right[i] ** 2; }
  return a === 0 || b === 0 ? 0 : dot / (Math.sqrt(a) * Math.sqrt(b));
}

export async function relayNeuraleseEnvelope(input) {
  const envelope = createNeuraleseEnvelope(input);
  const endpoint = String(process.env.NEURALESE_ADAPTER_URL || '').trim();
  if (!(endpoint.startsWith('https://') || endpoint.startsWith('http://'))) {
    throw Object.assign(new Error('NEURALESE_ADAPTER_URL must be an HTTP(S) endpoint.'), { status: 503 });
  }
  const headers = { 'Content-Type': 'application/json' };
  if (process.env.NEURALESE_ADAPTER_TOKEN) headers.Authorization = 'Bearer ' + process.env.NEURALESE_ADAPTER_TOKEN;
  const response = await fetch(endpoint, {
    method: 'POST', headers, body: JSON.stringify(envelope),
    signal: AbortSignal.timeout(Number(process.env.NEURALESE_TIMEOUT_MS || 10000))
  });
  const raw = await response.text();
  let result = {};
  try { result = raw ? JSON.parse(raw) : {}; }
  catch { throw Object.assign(new Error('Neuralese adapter returned invalid JSON.'), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(result.error || 'Neuralese adapter rejected the vector relay.'), { status: response.status >= 400 && response.status < 600 ? response.status : 502 });
  return { accepted: true, envelope: { ...envelope, vector: undefined }, adapter: result };
}
