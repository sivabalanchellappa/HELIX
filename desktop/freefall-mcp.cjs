const DEFAULT_URL = 'http://127.0.0.1:8766/mcp';
const PROTOCOL_VERSION = '2025-03-26';
let requestId = 0;

function parseResponse(raw) {
  const text = String(raw || '').trim();
  if (!text) return {};
  if (text.includes('data:')) {
    const payload = text.split(/\r?\n/).filter(line => line.startsWith('data:')).map(line => line.slice(5).trim()).join('\n');
    if (payload) return JSON.parse(payload);
  }
  return JSON.parse(text);
}

async function createSession() {
  const endpoint = process.env.FREEFALL_MCP_URL || DEFAULT_URL;
  const headers = { 'content-type': 'application/json', accept: 'application/json, text/event-stream' };
  const token = process.env.FREEFALL_MCP_TOKEN;
  if (token) headers.authorization = `Bearer ${token}`;

  const request = async (method, params = {}, notification = false) => {
    const id = ++requestId;
    const response = await fetch(endpoint, {
      method: 'POST', headers,
      body: JSON.stringify({ jsonrpc: '2.0', ...(notification ? {} : { id }), method, params })
    });
    if (!response.ok && response.status !== 202) {
      if (response.status === 401 || response.status === 403) throw new Error('Freefall rejected the MCP token. Check FREEFALL_MCP_TOKEN in the desktop environment.');
      throw new Error(`Freefall MCP returned HTTP ${response.status}. Is ${endpoint} running?`);
    }
    const sessionId = response.headers.get('mcp-session-id');
    if (sessionId) headers['mcp-session-id'] = sessionId;
    if (notification || response.status === 202) return {};
    const message = parseResponse(await response.text());
    if (message.error) throw new Error(message.error.message || 'Freefall MCP request failed.');
    return message.result || {};
  };

  const initialized = await request('initialize', {
    protocolVersion: PROTOCOL_VERSION,
    capabilities: {},
    clientInfo: { name: 'hitler-ai-skydive', version: '1.0.0' }
  });
  headers['mcp-protocol-version'] = initialized.protocolVersion || PROTOCOL_VERSION;
  await request('notifications/initialized', {}, true);
  return { request };
}

async function listTools() {
  const session = await createSession();
  const result = await session.request('tools/list');
  return result.tools || [];
}

async function callTool(name, args = {}) {
  const session = await createSession();
  const result = await session.request('tools/call', { name, arguments: args });
  if (result.isError) {
    const message = (result.content || []).filter(item => item.type === 'text').map(item => item.text).join('\n');
    throw new Error(message || `Freefall tool ${name} failed.`);
  }
  return result;
}

async function status() {
  const tools = await listTools();
  const available = new Set(tools.map(tool => tool.name));
  return {
    connected: true,
    tools: tools.map(({ name, description }) => ({ name, description: description || '' })),
    capabilities: {
      observe: available.has('freefall_observe'),
      runTask: available.has('freefall_run_task'),
      stop: available.has('freefall_stop')
    }
  };
}

async function observe() {
  return callTool('freefall_observe');
}

async function runTask(text) {
  const task = String(text || '').trim();
  if (!task || task.length > 2000) throw new Error('Task must contain 1–2,000 characters.');
  // Keep HITLER AI's integration non-actuating. Freefall's own app controls any live mode.
  return callTool('freefall_run_task', { text: task, mode: 'dry-run' });
}

async function stop() {
  return callTool('freefall_stop');
}

module.exports = { status, observe, runTask, stop };
