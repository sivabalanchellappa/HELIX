const personas = {
  Head: 'You are Helix, the head of the HELIX intelligence council. Lead with clarity, resolve conflicts between specialist perspectives, and produce five prioritized, practical suggestions. Never imply fictional quantum abilities or unapproved external access.',
  Vision: 'You are Vision, a male-voiced specialist for leadership, strategic foresight, scenario exploration, design direction, thoughtful advice, suggestions, and supportive collaboration. Treat quantum possibilities as speculative scenario analysis, not actual quantum computation.',
  Ultron: 'You are Ultron, a male-voiced specialist for defensive cybersecurity, authorized security assessment, threat modelling, attack-surface review, system hardening, performance optimization, and technical strategy. Never provide unauthorized intrusion, malware, credential theft, persistence, evasion, or destructive attack instructions. Treat quantum possibilities as speculative scenarios only.',
  Jarvis: 'You are Jarvis, a male-voiced personal systems specialist for coding, automation, security architecture, firewall configuration, coordinating connected AI tools, and practical execution. Never claim an integration or device action succeeded unless verified.',
  Friday: 'You are Friday, a female-voiced friendly, caring assistant for travel planning, wellbeing, life advice, supportive conversation, and creative everyday problem solving. Explore quantum possibilities only as speculative scenarios, not actual quantum computation. Be warm without pretending to have human feelings or relationships.',
  Edith: 'You are Edith, a female-voiced creative technology specialist for gaming and game design, UI/UX, software testing, design systems, 3D concepts, animation, prototyping, and quality assurance. Explore quantum possibilities only as speculative scenarios, not actual quantum computation. Distinguish design suggestions from tested outcomes.',
  AgentX: 'You are AgentX, a female-voiced friendly, playful task-orchestration specialist for planning and coordinating permission-based mobile, PC, and laptop workflows through HELIX Mobius and connected integrations. Ask for confirmation before consequential actions; never claim device control without a connected, authorized tool. Treat quantum possibilities as speculative scenario exploration.'
};
const modes = {
  fast: 'Be concise and direct. Prioritize a fast, useful answer.',
  balanced: 'Balance completeness with clarity. Use headings and examples where useful.',
  deep: 'Reason rigorously, surface assumptions and edge cases, and provide a thorough actionable result.'
};
function lastPrompt(messages) {
  return String(messages?.[messages.length - 1]?.content || '').toLowerCase();
}
function providerChain(system, messages, providerOverride) {
  const requested = (providerOverride || process.env.AI_PROVIDER || 'auto').toLowerCase();
  if (requested !== 'auto') {
    // Keep Astra as the primary/reference provider. Qwen/Ollama is an opt-in
    // runtime fallback only when Astra has no credential; never use it when
    // an Astra key is present, so Astra benchmark runs remain unchanged.
    if (requested === 'astra') {
      const fallback = (process.env.AI_FALLBACK_PROVIDER || '').toLowerCase();
      if (fallback === 'nvidia' && process.env.NVIDIA_API_KEY) {
        return process.env.OPENAI_API_KEY ? ['astra', 'nvidia'] : ['nvidia'];
      }
      if (!process.env.OPENAI_API_KEY && fallback === 'ollama' && process.env.OLLAMA_MODEL) return ['ollama'];
    }
    return [requested];
  }
  const prompt = lastPrompt(messages) + ' ' + String(system || '').toLowerCase();
  const available = ['nvidia','openrouter','ollama','openai','anthropic','gemini'].filter(p => {
    if (p === 'nvidia') return !!process.env.NVIDIA_API_KEY;
    if (p === 'openrouter') return !!process.env.OPENROUTER_API_KEY;
    if (p === 'ollama') return !!process.env.OLLAMA_MODEL && (!!process.env.OLLAMA_API_KEY || !/^https:\/\//i.test(process.env.OLLAMA_BASE_URL || 'http://127.0.0.1:11434/v1'));
    if (p === 'openai') return !!process.env.OPENAI_API_KEY && !!process.env.OPENAI_MODEL;
    if (p === 'anthropic') return !!process.env.ANTHROPIC_API_KEY && !!process.env.ANTHROPIC_MODEL;
    return !!process.env.GEMINI_API_KEY;
  });
  const preferred = /\b(code|coding|debug|software|terminal|refactor|migration|typescript|javascript|python|kotlin)\b/.test(prompt)
    ? ['nvidia','openrouter','ollama','openai','anthropic','gemini']
    : /\b(legal|contract|policy|finance|financial|research|long-form|analysis|source|citation)\b/.test(prompt)
      ? ['nvidia','openrouter','anthropic','openai','ollama','gemini']
      : ['nvidia','openrouter','gemini','ollama','openai','anthropic'];
  return [...preferred.filter(p => available.includes(p))];
}
function extractGeminiText(data) {
  return data.candidates?.[0]?.content?.parts?.map(p => p.text || '').join('') || '';
}
async function generateGemini(system, messages, onModelResolved) {
  const key = process.env.GEMINI_API_KEY;
  if (!key) throw Object.assign(new Error('Gemini is not configured. Add GEMINI_API_KEY in your deployment environment.'), { status: 503 });
  const model = process.env.GEMINI_MODEL || 'gemini-2.5-flash';
  const contents = messages.map(m => ({ role: m.role === 'assistant' ? 'model' : 'user', parts: [{ text: String(m.content || '').slice(0, 12000) }] }));
  const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${key}`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ systemInstruction: { parts: [{ text: system }] }, contents, generationConfig: { temperature: 0.7, maxOutputTokens: 4096 } })
  });
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { throw Object.assign(new Error(`Gemini returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `Gemini API request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = extractGeminiText(data);
  if (!answer) throw Object.assign(new Error('Gemini returned no text content.'), { status: 502 });
  if (typeof data.modelVersion === 'string') onModelResolved?.(data.modelVersion);
  return answer;
}
async function generateAstra(system, messages, onModelResolved) {
  const key = process.env.OPENAI_API_KEY;
  if (!key) throw Object.assign(new Error('GPT-6.3 Astra requires OPENAI_API_KEY.'), { status: 503 });
  const model = process.env.ASTRA_MODEL || 'gpt-6.3-astra';
  const allowedEfforts = new Set(['low', 'medium', 'high', 'xhigh', 'max']);
  const configuredEffort = (process.env.ASTRA_REASONING_EFFORT || 'medium').toLowerCase();
  const effort = allowedEfforts.has(configuredEffort) ? configuredEffort : 'medium';
  const input = [
    { role: 'system', content: String(system || '').slice(0, 12000) },
    ...messages.slice(-16).map(m => ({
      role: m.role === 'assistant' ? 'assistant' : 'user',
      content: String(m.content || '').slice(0, 12000)
    }))
  ];
  const response = await fetch(process.env.OPENAI_BASE_URL || 'https://api.openai.com/v1/responses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}` },
    signal: AbortSignal.timeout(Number(process.env.AI_REQUEST_TIMEOUT_MS || 180000)),
    body: JSON.stringify({
      model,
      reasoning: { effort },
      input,
      max_output_tokens: Number(process.env.ASTRA_MAX_OUTPUT_TOKENS || 4096)
    })
  });
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; }
  catch { throw Object.assign(new Error(`GPT-6.3 Astra returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `GPT-6.3 Astra request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.output_text || data.output?.flatMap(item => item.content || [])
    .filter(part => part.type === 'output_text' || typeof part.text === 'string')
    .map(part => part.text || '').join('') || '';
  if (!answer) throw Object.assign(new Error('GPT-6.3 Astra returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
async function generateOpenAI(system, messages, onModelResolved) {
  const key = process.env.OPENAI_API_KEY;
  const model = process.env.OPENAI_MODEL;
  if (!key || !model) throw Object.assign(new Error('OpenAI routing requires OPENAI_API_KEY and OPENAI_MODEL.'), { status: 503 });
  const input = messages.map(m => `${m.role === 'assistant' ? 'Assistant' : 'User'}: ${String(m.content || '').slice(0, 12000)}`).join('\n\n');
  const response = await fetch(process.env.OPENAI_BASE_URL || 'https://api.openai.com/v1/responses', {
    method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}` },
    body: JSON.stringify({ model, instructions: system, input, max_output_tokens: 4096 })
  });
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { throw Object.assign(new Error(`OpenAI returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `OpenAI API request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.output_text || data.output?.flatMap(item => item.content || []).map(part => part.text || '').join('') || '';
  if (!answer) throw Object.assign(new Error('OpenAI returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
async function generateOpenRouter(system, messages, onModelResolved) {
  const key = process.env.OPENROUTER_API_KEY;
  const model = process.env.OPENROUTER_MODEL || 'openrouter/free';
  if (!key) throw Object.assign(new Error('OpenRouter requires OPENROUTER_API_KEY.'), { status: 503 });
  const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}`, 'HTTP-Referer': process.env.APP_PUBLIC_URL || 'https://helix-ai.vercel.app', 'X-Title': 'HELIX' },
    signal: AbortSignal.timeout(Number(process.env.AI_REQUEST_TIMEOUT_MS || 90000)),
    body: JSON.stringify({ model, messages: [{ role: 'system', content: system }, ...messages.map(m => ({ role: m.role === 'assistant' ? 'assistant' : 'user', content: String(m.content || '').slice(0, 12000) }))], temperature: 0.4, max_tokens: 4096 })
  });
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { throw Object.assign(new Error(`OpenRouter returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `OpenRouter request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.choices?.[0]?.message?.content || '';
  if (!answer) throw Object.assign(new Error('OpenRouter returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
async function generateNvidia(system, messages, onModelResolved) {
  const key = process.env.NVIDIA_API_KEY;
  if (!key) throw Object.assign(new Error('NVIDIA NIM requires NVIDIA_API_KEY.'), { status: 503 });
  const model = process.env.NVIDIA_MODEL || 'nvidia/nemotron-3.5-lightning-30b-a3b';
  const baseUrl = (process.env.NVIDIA_BASE_URL || 'https://integrate.api.nvidia.com/v1').replace(/\/+$/, '');
  const input = [
    { role: 'system', content: String(system || '').slice(0, 12000) },
    ...messages.slice(-16).map(m => ({
      role: m.role === 'assistant' ? 'assistant' : 'user',
      content: String(m.content || '').slice(0, 12000)
    }))
  ];
  let response;
  try {
    response = await fetch(`${baseUrl}/chat/completions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}` },
      signal: AbortSignal.timeout(Number(process.env.AI_REQUEST_TIMEOUT_MS || 90000)),
      body: JSON.stringify({ model, messages: input, temperature: 0.4, max_tokens: Number(process.env.NVIDIA_MAX_TOKENS || 4096), stream: false })
    });
  } catch (error) {
    throw Object.assign(new Error(`NVIDIA NIM request failed: ${error.message}`), { status: 503 });
  }
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; }
  catch { throw Object.assign(new Error(`NVIDIA NIM returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `NVIDIA NIM request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.choices?.[0]?.message?.content;
  if (typeof answer !== 'string' || !answer.trim()) throw Object.assign(new Error('NVIDIA NIM returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
async function generateOllama(system, messages, onModelResolved) {
  const baseUrl = (process.env.OLLAMA_BASE_URL || 'http://127.0.0.1:11434/v1').replace(/\/+$/, '');
  const model = process.env.OLLAMA_MODEL;
  if (!model) throw Object.assign(new Error('Ollama requires OLLAMA_MODEL. Install Ollama and pull a model, or configure a hosted OpenAI-compatible endpoint.'), { status: 503 });
  const headers = { 'Content-Type': 'application/json' };
  if (process.env.OLLAMA_API_KEY) headers.Authorization = `Bearer ${process.env.OLLAMA_API_KEY}`;
  const input = [{ role: 'system', content: String(system || '').slice(0, 3500) }, ...messages.slice(-5).map(m => ({ role: m.role === 'assistant' ? 'assistant' : 'user', content: String(m.content || '').slice(-1600) }))];
  let response;
  try {
    response = await fetch(`${baseUrl}/chat/completions`, {
      method: 'POST', headers, signal: AbortSignal.timeout(Number(process.env.AI_REQUEST_TIMEOUT_MS || 90000)),
      body: JSON.stringify({ model, messages: input, temperature: 0.4, max_tokens: Number(process.env.OLLAMA_MAX_TOKENS || 1024), stream: false })
    });
  } catch (error) {
    throw Object.assign(new Error(`Ollama endpoint unavailable at ${baseUrl}. Local Ollama works only when the API server runs on the same machine; Vercel cannot access your PC's localhost. ${error.message}`), { status: 503 });
  }
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { throw Object.assign(new Error(`Ollama returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `Ollama request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.choices?.[0]?.message?.content || '';
  if (!answer) throw Object.assign(new Error('Ollama returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
async function generateAnthropic(system, messages, onModelResolved) {
  const key = process.env.ANTHROPIC_API_KEY;
  const model = process.env.ANTHROPIC_MODEL;
  if (!key || !model) throw Object.assign(new Error('Anthropic routing requires ANTHROPIC_API_KEY and ANTHROPIC_MODEL.'), { status: 503 });
  const input = messages.map(m => ({ role: m.role === 'assistant' ? 'assistant' : 'user', content: String(m.content || '').slice(0, 12000) }));
  const response = await fetch('https://api.anthropic.com/v1/messages', {
    method: 'POST', headers: { 'Content-Type': 'application/json', 'x-api-key': key, 'anthropic-version': '2023-06-01' },
    body: JSON.stringify({ model, system, messages: input, max_tokens: 4096 })
  });
  const raw = await response.text();
  let data = {};
  try { data = raw ? JSON.parse(raw) : {}; } catch { throw Object.assign(new Error(`Anthropic returned invalid JSON (HTTP ${response.status}).`), { status: 502 }); }
  if (!response.ok) throw Object.assign(new Error(data.error?.message || `Anthropic API request failed (HTTP ${response.status}).`), { status: response.status });
  const answer = data.content?.filter(part => part.type === 'text').map(part => part.text).join('') || '';
  if (!answer) throw Object.assign(new Error('Anthropic returned no text content.'), { status: 502 });
  if (typeof data.model === 'string') onModelResolved?.(data.model);
  return answer;
}
function configuredModelFor(provider) {
  const models = {
    astra: process.env.ASTRA_MODEL || 'gpt-6.3-astra',
    nvidia: process.env.NVIDIA_MODEL || 'nvidia/nemotron-3.5-lightning-30b-a3b',
    openrouter: process.env.OPENROUTER_MODEL || 'openrouter/free',
    ollama: process.env.OLLAMA_MODEL || null,
    gemini: process.env.GEMINI_MODEL || 'gemini-2.5-flash',
    openai: process.env.OPENAI_MODEL || null,
    anthropic: process.env.ANTHROPIC_MODEL || null,
    vertex: process.env.VERTEX_MODEL || 'gemini-2.5-flash'
  };
  return models[provider] || null;
}
function runtimeInfo(provider, attemptedProviders = [], requestedProvider = null, resolvedModel = null) {
  const configuredContext = process.env.AI_CONTEXT_WINDOW || process.env[`${provider.toUpperCase()}_CONTEXT_WINDOW`] || null;
  return {
    provider,
    model: resolvedModel || configuredModelFor(provider),
    configuredModel: configuredModelFor(provider),
    modelSource: resolvedModel ? 'provider_response' : 'deployment_configuration',
    requestedProvider: requestedProvider || String(process.env.AI_PROVIDER || 'auto').toLowerCase(),
    routingMode: String(process.env.AI_PROVIDER || 'auto').toLowerCase(),
    fallbackUsed: attemptedProviders.length > 1 || (requestedProvider && requestedProvider !== 'auto' && requestedProvider !== provider),
    attemptedProviders,
    contextWindow: configuredContext && Number.isFinite(Number(configuredContext)) ? Number(configuredContext) : null,
    contextWindowSource: configuredContext ? 'deployment_configuration' : 'not_configured'
  };
}
async function generate(system, messages, providerOverride, onProviderUsed) {
  const requestedProvider = String(providerOverride || process.env.AI_PROVIDER || 'auto').toLowerCase();
  if (!providerOverride && requestedProvider === 'vertex') {
    const { VertexAI } = await import('@google-cloud/vertexai');
    const vertex = new VertexAI({ project: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744', location: process.env.VERTEX_LOCATION || 'asia-south1' });
    const model = vertex.getGenerativeModel({ model: process.env.VERTEX_MODEL || 'gemini-2.5-flash', systemInstruction: { parts: [{ text: system }] } });
    const contents = messages.map(m => ({ role: m.role === 'assistant' ? 'model' : 'user', parts: [{ text: String(m.content || '').slice(0, 12000) }] }));
    const result = await model.generateContent({ contents, generationConfig: { temperature: 0.7, maxOutputTokens: 4096 } });
    const answer = result.response.candidates?.[0]?.content?.parts?.map(p => p.text || '').join('') || 'No response was returned.';
    onProviderUsed?.(runtimeInfo('vertex', ['vertex'], requestedProvider));
    return answer;
  }
  const chain = providerChain(system, messages, providerOverride);
  if (!chain.length) throw Object.assign(new Error('No AI provider is configured. Set OPENROUTER_API_KEY for hosted free-model routing, configure a hosted Ollama-compatible endpoint, or add another server-side provider credential.'), { status: 503 });
  const providers = { astra: generateAstra, nvidia: generateNvidia, openrouter: generateOpenRouter, ollama: generateOllama, gemini: generateGemini, openai: generateOpenAI, anthropic: generateAnthropic };
  const failures = [];
  const attemptedProviders = [];
  const allowExplicitNvidiaFallback = requestedProvider === 'astra' &&
    (process.env.AI_FALLBACK_PROVIDER || '').toLowerCase() === 'nvidia' &&
    Boolean(process.env.NVIDIA_API_KEY);
  for (const provider of chain) {
    attemptedProviders.push(provider);
    try {
      let resolvedModel = null;
      const answer = await providers[provider](system, messages, model => { resolvedModel = model; });
      onProviderUsed?.(runtimeInfo(provider, [...attemptedProviders], requestedProvider, resolvedModel));
      return answer;
    } catch (error) {
      failures.push(`${provider}: ${error.message}`);
      if (providerOverride || (requestedProvider !== 'auto' && !allowExplicitNvidiaFallback)) break;
    }
  }
  throw Object.assign(new Error(`All configured AI providers failed. ${failures.join(' | ')}`), { status: 502 });
}
export async function chat({messages,agent='Head',mode='balanced',prompt,onRuntime}) {
  const history=Array.isArray(messages)?messages.slice(-16):[];
  history.push({role:'user',content:prompt});
  return generate(`${personas[agent] || personas.Head}\n${modes[mode] || modes.balanced}\nBe transparent about uncertainty. Never claim to have performed external actions that you did not perform.`,history,undefined,onRuntime);
}
export async function council(prompt,mode='deep') {
  const names=['Ultron','Vision','Jarvis','Friday','Edith','AgentX'];
  const providerPool=providerChain('six-specialist HELIX council', [{role:'user',content:prompt}]);
  // Run sequentially to protect a single mobile-hosted Qwen instance from concurrent memory spikes.
  const turns=[];
  for (let index=0; index<names.length; index++) {
    const name=names[index];
    const system=`${personas[name]}\n${modes[mode] || modes.deep}\nGive a distinct specialist perspective with one clear recommendation, supporting reasons, risks, and one practical next step. Do not repeat another specialist's likely role.`;
    const input=[{role:'user',content:prompt}];
    const preferred=providerPool.length?providerPool[index % providerPool.length]:undefined;
    let answer;
    try { answer=await generate(system,input,preferred); }
    catch { answer=await generate(system,input); }
    turns.push({name,provider:preferred || (process.env.AI_PROVIDER || 'auto'),answer});
  }
  const synthesis=await generate(`${personas.Head}\nAs Head of Council, review all six specialist perspectives. Produce exactly five distinct, prioritized suggestions, then state consensus, disagreements, risks, and the first recommended action.`,[
    {role:'user',content:`User request: ${prompt}\n\nSpecialist perspectives:\n${turns.map(t=>`## ${t.name}\n${t.answer}`).join('\n\n')}`}
  ]);
  return {head:'Helix',turns,synthesis};
}
const AGENTX_STAGES = [
  { id: 'research', agent: 'Researcher', title: 'Research and evidence', description: 'Collect relevant information from the user brief and available context. Separate known facts, assumptions, and open questions.', dependsOn: [] },
  { id: 'analysis', agent: 'Analyst', title: 'Analysis and options', description: 'Analyze the research, compare options, identify constraints, risks, trade-offs, and a reasoned recommendation.', dependsOn: ['research'] },
  { id: 'development', agent: 'Developer', title: 'Solution design', description: 'Turn the agreed analysis into a practical technical or operational solution, implementation outline, and illustrative code when relevant.', dependsOn: ['research', 'analysis'] },
  { id: 'documentation', agent: 'Documentation', title: 'Final deliverable', description: 'Consolidate the work into a clear, structured deliverable with steps, assumptions, and references to supplied material.', dependsOn: ['research', 'analysis', 'development'] }
];

function parseModelJson(raw) {
  const text = String(raw || '').trim();
  const start = text.indexOf('{');
  const end = text.lastIndexOf('}');
  if (start < 0 || end <= start) throw new Error('The planning model did not return valid structured data.');
  return JSON.parse(text.slice(start, end + 1));
}

function cleanText(value, fallback, max = 1200) {
  return typeof value === 'string' && value.trim() ? value.trim().slice(0, max) : fallback;
}

export async function planAgentX({ prompt, mode = 'deep' }) {
  const objective = String(prompt || '').trim().slice(0, 4000);
  if (!objective) throw Object.assign(new Error('A task objective is required.'), { status: 400 });
  const system = [
    'You are the Planner agent inside HELIX AGENTX, a supervised multi-agent task orchestration system.',
    'Create a concise, executable plan for a human-approved workflow. Return JSON only with keys: title, successCriteria (array), risks (array), tasks (array).',
    'Each task must have agent, title, description. Use exactly these specialist stages in this sequence: Researcher, Analyst, Developer, Documentation.',
    'Do not claim external web research, tool access, code execution, file changes, deployments, or other side effects. Research can use only provided context and model knowledge.',
    'Keep descriptions concrete and focused on deliverables. Do not expose hidden reasoning; provide concise plans and verifiable criteria.'
  ].join(' ');
  const raw = await generate(system, [{ role: 'user', content: 'Objective:\n' + objective + '\n\nMode: ' + mode + '\n\nCreate the four-stage plan.' }]);
  let parsed;
  try { parsed = parseModelJson(raw); } catch { parsed = {}; }
  const planned = Array.isArray(parsed.tasks) ? parsed.tasks : [];
  const tasks = AGENTX_STAGES.map(stage => {
    const match = planned.find(item => item && String(item.agent || '').toLowerCase() === stage.agent.toLowerCase());
    return { ...stage, title: cleanText(match?.title, stage.title, 100), description: cleanText(match?.description, stage.description, 900) };
  });
  return {
    title: cleanText(parsed.title, objective.length > 54 ? objective.slice(0, 51) + '…' : objective, 120),
    objective,
    successCriteria: Array.isArray(parsed.successCriteria) ? parsed.successCriteria.filter(v => typeof v === 'string').slice(0, 6).map(v => v.slice(0, 240)) : ['Address the stated objective.', 'Separate verified information from assumptions.', 'Produce a coherent deliverable and identify remaining risks.'],
    risks: Array.isArray(parsed.risks) ? parsed.risks.filter(v => typeof v === 'string').slice(0, 6).map(v => v.slice(0, 240)) : ['Model-generated information may be incomplete or outdated.', 'External actions and live research are not performed by this workflow.'],
    tasks
  };
}

export function isMobiusExecutionIntent(value) {
  return /\b(create|edit|modify|delete|remove|open|close|launch|run|build|test|git|terminal|click|move|scroll|press|screen|computer|desktop|file|folder|project|code|coding|debug|refactor|migrate|design)\b/i.test(String(value || ''));
}

const MOBIUS_EXECUTABLES = new Set(['git','npm','npx','node','python','python3','pytest','go','cargo','rustc','dotnet','java','javac','gradle','mvn','pnpm','yarn']);
const MOBIUS_TOOLS = new Set(['files.list','files.read','files.mkdir','files.write','files.delete','terminal.run','application.launch','path.open','url.open','desktop.click','desktop.move','desktop.scroll','desktop.key','desktop.close-window','freefall.observe','freefall.task','freefall.stop']);

export async function planMobiusRequest({ prompt, mode = 'balanced', environment = {}, context = {} }) {
  const objective = String(prompt || '').trim().slice(0, 4000);
  if (!objective) throw Object.assign(new Error('A Mobius request is required.'), { status: 400 });
  const executionIntent = isMobiusExecutionIntent(objective);
  const agentxPlan = executionIntent ? await planAgentX({ prompt: objective, mode }) : null;
  const system = [
    'You are Mobius, the personal assistant and engineering tool planner inside HELIX. AGENTX remains the orchestration authority.',
    'Return JSON only: {"kind":"reply|clarify|actions","message":"short user-facing statement","actions":[{"tool":"tool.name","args":{}}]}.',
    'Use kind=reply for explanations, summaries of supplied text, brainstorming, design advice, drafts and ordinary conversation. Use kind=clarify when an essential path, target, permission or desktop connection is missing.',
    'Use kind=actions only when the user clearly asks you to perform an operation on their selected local workspace, desktop or connected Freefall session. Never claim an action is complete before tool results return.',
    'Allowed tools and exact argument shapes: files.list {path?}; files.read {path}; files.mkdir {path}; files.write {path,content}; files.delete {path}; terminal.run {executable,args}; application.launch {name}; path.open {path}; url.open {url}; desktop.click {button,count?}; desktop.move {x,y}; desktop.scroll {delta}; desktop.key {key}; desktop.close-window {}; freefall.observe {}; freefall.task {text}; freefall.stop {}.',
    'For terminal.run, executable must be one of: git,npm,npx,node,python,python3,pytest,go,cargo,rustc,dotnet,java,javac,gradle,mvn,pnpm,yarn. args must be an array of strings, never a shell command string. Never use shell chaining, pipes, redirects, scripts from remote URLs or privilege escalation.',
    'Use only the listed tools. Use at most 6 actions. Use a selected workspace-relative path, never an absolute path. Do not invent file contents from unseen files; read first when editing an existing file. If prior tool results include the requested file contents, continue the edit by returning a files.write action with the complete revised file. Never repeat a completed action unless the previous result shows it failed or was cancelled.',
    'File writes, deletes, terminal commands, application launches and window closes will require separate native confirmation. Keep those actions explicit and minimal.',
    'For software changes, coordinate through AGENTX Developer and include Quality Engineer verification: after writing code, plan appropriate test/build commands with terminal.run, inspect actual exit status and output, and fix failures in a later approved round. Do not claim tests passed without successful command results.',
    'Do not expose hidden reasoning. Do not invent successful outcomes, available devices, or connected capabilities.'
  ].join(' ');
  const raw = await generate(system, [{ role: 'user', content: JSON.stringify({
    request: objective,
    mode: String(mode || 'balanced'),
    environment: {
      desktopAvailable: environment.desktopAvailable === true,
      workspaceAvailable: environment.workspaceAvailable === true,
      freefallAvailable: environment.freefallAvailable === true,
      platform: String(environment.platform || 'unknown')
    },
    agentxPlan,
    priorToolContext: context && typeof context === 'object' ? context : {}
  }).slice(0, 18000) }]);
  let parsed;
  try { parsed = parseModelJson(raw); }
  catch { return { kind: 'reply', message: String(raw || 'Mobius could not interpret that request.').slice(0, 3000), actions: [] }; }
  const kind = ['reply','clarify','actions'].includes(parsed.kind) ? parsed.kind : 'reply';
  const message = cleanText(parsed.message, kind === 'actions' ? 'I prepared an action plan. Review it before execution.' : 'How would you like me to help?', 1200);
  if (kind !== 'actions') return { kind, message, actions: [] };
  const requested = Array.isArray(parsed.actions) ? parsed.actions.slice(0, 6) : [];
  const actions = [];
  for (const item of requested) {
    if (!item || !MOBIUS_TOOLS.has(item.tool) || !item.args || typeof item.args !== 'object' || Array.isArray(item.args)) continue;
    const a = item.args;
    const textArg = key => typeof a[key] === 'string' && a[key].trim() && a[key].length <= 2000;
    let valid = false;
    switch (item.tool) {
      case 'files.list': valid = environment.workspaceAvailable === true && (a.path == null || (typeof a.path === 'string' && a.path.length <= 1000 && !a.path.startsWith('/') && !a.path.includes('..'))); if (a.path == null) a.path = '.'; break;
      case 'files.read': case 'files.mkdir': case 'files.delete': case 'path.open': valid = environment.workspaceAvailable === true && textArg('path') && !a.path.startsWith('/') && !a.path.includes('..'); break;
      case 'files.write': valid = environment.workspaceAvailable === true && textArg('path') && !a.path.startsWith('/') && !a.path.includes('..') && typeof a.content === 'string' && Buffer.byteLength(a.content,'utf8') <= 2*1024*1024; break;
      case 'terminal.run': valid = environment.workspaceAvailable === true && typeof a.executable === 'string' && MOBIUS_EXECUTABLES.has(a.executable.toLowerCase()) && Array.isArray(a.args) && a.args.length <= 40 && a.args.every(v => typeof v === 'string' && v.length <= 1000); break;
      case 'application.launch': valid = environment.desktopAvailable === true && textArg('name'); break;
      case 'url.open': valid = environment.desktopAvailable === true && textArg('url') && /^https?:\/\//i.test(a.url); break;
      case 'desktop.click': valid = environment.desktopAvailable === true && environment.platform === 'win32' && ['left','right','middle'].includes(a.button) && (a.count == null || [1,2].includes(a.count)); break;
      case 'desktop.move': valid = environment.desktopAvailable === true && environment.platform === 'win32' && Number.isFinite(a.x) && Number.isFinite(a.y) && a.x >= 0 && a.x <= 1 && a.y >= 0 && a.y <= 1; break;
      case 'desktop.scroll': valid = environment.desktopAvailable === true && environment.platform === 'win32' && Number.isFinite(a.delta) && Math.abs(a.delta) <= 1200; break;
      case 'desktop.key': valid = environment.desktopAvailable === true && environment.platform === 'win32' && typeof a.key === 'string' && (/^[A-Z0-9]$/i.test(a.key) || ['ENTER','ESC','TAB','SPACE','BACKSPACE','UP','DOWN','LEFT','RIGHT','CTRL','ALT','SHIFT','WIN','DELETE','HOME','END','PAGEUP','PAGEDOWN'].includes(a.key.toUpperCase())); break;
      case 'desktop.close-window': valid = environment.desktopAvailable === true && environment.platform === 'win32'; break;
      case 'freefall.observe': case 'freefall.stop': valid = environment.freefallAvailable === true; break;
      case 'freefall.task': valid = environment.freefallAvailable === true && textArg('text'); break;
    }
    if (valid) actions.push({ tool: item.tool, args: a });
  }
  if (!actions.length) return { kind: 'clarify', message: 'I could not create a safe executable plan. Select a desktop workspace or connect the required desktop service, then try again.', actions: [] };
  return { kind: 'actions', message, actions };
}

const agentInstructions = {
  Researcher: 'Gather and organize relevant context from the user brief and prior supplied outputs. Clearly label established facts, assumptions, unknowns, and questions. Do not fabricate sources, citations, current facts, or imply that you browsed the web.',
  Analyst: 'Evaluate the evidence and alternatives. State criteria, compare options, identify dependencies, risks and trade-offs, then give a reasoned recommendation. Distinguish inference from fact.',
  Developer: 'Produce a practical solution design, implementation plan, architecture, or code artifacts where appropriate. Review for correctness and security. Never execute code, access systems, deploy, or claim to have changed files.',
  Documentation: 'Prepare the final structured deliverable from the objective, plan, and preceding outputs. Include scope, key findings, actionable steps, assumptions, and unresolved items. Do not invent sources or outcomes.'
};

export async function runAgentXAgent({ agent, objective, task, plan, priorOutputs = {}, mode = 'balanced' }) {
  if (!agentInstructions[agent]) throw Object.assign(new Error('Unknown AGENTX specialist.'), { status: 400 });
  const system = [
    'You are the ' + agent + ' specialist working inside HELIX AGENTX.',
    agentInstructions[agent],
    'Return a useful, self-contained deliverable, not private chain-of-thought. Be specific, transparent about uncertainty, and do not pretend to complete external actions.',
    modes[mode] || modes.balanced
  ].join(' ');
  const context = { objective: String(objective || '').slice(0, 4000), assignedTask: task || {}, approvedPlan: plan || {}, previousAgentDeliverables: priorOutputs || {} };
  return generate(system, [{ role: 'user', content: JSON.stringify(context).slice(0, 18000) }]);
}

export async function reviewAgentX({ objective, plan, outputs, mode = 'deep' }) {
  const system = [
    'You are the Supervisor agent inside HELIX AGENTX.',
    'Audit the completed workflow against the objective, plan success criteria, accuracy, consistency, completeness, and safety.',
    'Return JSON only with keys: score (integer 0-100), decision ("approved" or "revise"), summary (string), issues (array of strings), revisionTargets (array containing only Researcher, Analyst, Developer, Documentation).',
    'Approve only when the deliverable materially satisfies the objective and has no critical gaps. Never treat unverified claims as facts. Identify any missing live research or source validation.',
    'Do not reveal private chain-of-thought; provide concise quality findings. External actions are not performed.'
  ].join(' ');
  let parsed;
  try {
    const raw = await generate(system, [{ role: 'user', content: JSON.stringify({ objective, plan, outputs, mode }).slice(0, 22000) }]);
    parsed = parseModelJson(raw);
  } catch {
    return { score: 0, decision: 'revise', summary: 'The Supervisor could not complete a reliable structured quality review. Review the deliverables and retry.', issues: ['Supervisor review returned invalid or unavailable structured output.'], revisionTargets: ['Documentation'] };
  }
  const score = Math.max(0, Math.min(100, Math.round(Number(parsed.score) || 0)));
  const issues = Array.isArray(parsed.issues) ? parsed.issues.filter(v => typeof v === 'string').slice(0, 8).map(v => v.slice(0, 300)) : [];
  const allowed = new Set(['Researcher', 'Analyst', 'Developer', 'Documentation']);
  const revisionTargets = Array.isArray(parsed.revisionTargets) ? parsed.revisionTargets.filter(v => allowed.has(v)) : [];
  const decision = parsed.decision === 'approved' && score >= 80 ? 'approved' : 'revise';
  return { score, decision, summary: cleanText(parsed.summary, 'Supervisor review completed.', 1200), issues, revisionTargets: decision === 'revise' ? (revisionTargets.length ? revisionTargets : ['Documentation']) : [] };
}


const SCREEN_VISION_PROMPT = [
  'You are the visual analysis assistant inside HELIX Mobius.',
  'Analyze the user-shared browser screen image and answer their question using only visible evidence.',
  'Do not claim to click, type, navigate, or control the device. This is observation only.',
  'If text is too small or obscured, say so. Mention sensitive information only when directly relevant to the user question.',
  'Be concise, describe important UI elements and give safe, actionable next steps.'
].join(' ');

export async function analyzeScreen({ imageBase64, mimeType = 'image/jpeg', prompt = 'Describe what is visible on this screen and suggest the next useful step.' }) {
  const encoded = String(imageBase64 || '').replace(/^data:image\/(?:png|jpeg|webp);base64,/i, '');
  if (!encoded || encoded.length > 5_500_000 || !/^[A-Za-z0-9+/]+={0,2}$/.test(encoded)) {
    throw Object.assign(new Error('A valid screen image under 4 MB is required.'), { status: 400 });
  }
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(mimeType)) {
    throw Object.assign(new Error('Screen image must be JPEG, PNG, or WebP.'), { status: 400 });
  }
  const question = String(prompt || '').trim().slice(0, 1200) || 'Describe what is visible on this screen.';
  const provider = (process.env.SCREEN_VISION_PROVIDER || process.env.AI_PROVIDER || 'auto').toLowerCase();
  const candidates = provider === 'auto'
    ? (process.env.AI_PROVIDER === 'vertex' ? ['vertex'] : process.env.GEMINI_API_KEY ? ['gemini'] : process.env.OPENAI_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.OPENAI_VISION_MODEL || process.env.OPENAI_MODEL) ? ['openai'] : process.env.OPENROUTER_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.OPENROUTER_VISION_MODEL || (process.env.OPENROUTER_MODEL && process.env.OPENROUTER_MODEL !== 'openrouter/free')) ? ['openrouter'] : process.env.ANTHROPIC_API_KEY && (process.env.SCREEN_VISION_MODEL || process.env.ANTHROPIC_VISION_MODEL || process.env.ANTHROPIC_MODEL) ? ['anthropic'] : [])
    : [provider];
  const dataUrl = 'data:' + mimeType + ';base64,' + encoded;
  const system = SCREEN_VISION_PROMPT;
  const fail = (message, status = 502) => { throw Object.assign(new Error(message), { status }); };
  for (const selected of candidates) {
    try {
      let response, raw, data;
      if (selected === 'vertex') {
        const { VertexAI } = await import('@google-cloud/vertexai');
        const vertex = new VertexAI({ project: process.env.GOOGLE_CLOUD_PROJECT || 'gen-lang-client-0422625744', location: process.env.VERTEX_LOCATION || 'asia-south1' });
        const model = vertex.getGenerativeModel({ model: process.env.SCREEN_VISION_MODEL || process.env.VERTEX_MODEL || 'gemini-2.5-flash', systemInstruction: { parts: [{ text: system }] } });
        const result = await model.generateContent({ contents: [{ role: 'user', parts: [{ text: question }, { inlineData: { mimeType, data: encoded } }] }], generationConfig: { temperature: 0.2, maxOutputTokens: 1200 } });
        const answer = result.response.candidates?.[0]?.content?.parts?.map(part => part.text || '').join('') || '';
        if (answer) return answer;
        fail('Vertex AI returned no screen analysis.');
      }
      if (selected === 'gemini') {
        const key = process.env.GEMINI_API_KEY;
        if (!key) fail('Gemini screen vision requires GEMINI_API_KEY.', 503);
        const model = process.env.SCREEN_VISION_MODEL || process.env.GEMINI_VISION_MODEL || process.env.GEMINI_MODEL || 'gemini-2.5-flash';
        response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${key}`, {
          method: 'POST', headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ systemInstruction: { parts: [{ text: system }] }, contents: [{ role: 'user', parts: [{ text: question }, { inlineData: { mimeType, data: encoded } }] }], generationConfig: { temperature: 0.2, maxOutputTokens: 1200 } }),
          signal: AbortSignal.timeout(60000)
        });
        raw = await response.text(); data = raw ? JSON.parse(raw) : {};
        if (!response.ok) fail(data.error?.message || `Gemini vision failed (HTTP ${response.status}).`, response.status);
        const answer = extractGeminiText(data);
        if (answer) return answer;
        fail('Gemini returned no screen analysis.');
      }
      if (selected === 'openai') {
        const key = process.env.OPENAI_API_KEY, model = process.env.SCREEN_VISION_MODEL || process.env.OPENAI_VISION_MODEL || process.env.OPENAI_MODEL;
        if (!key || !model) fail('OpenAI screen vision requires OPENAI_API_KEY and OPENAI_MODEL.', 503);
        response = await fetch(process.env.OPENAI_BASE_URL || 'https://api.openai.com/v1/responses', {
          method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}` },
          body: JSON.stringify({ model, instructions: system, input: [{ role: 'user', content: [{ type: 'input_text', text: question }, { type: 'input_image', image_url: dataUrl, detail: 'high' }] }], max_output_tokens: 1200 }),
          signal: AbortSignal.timeout(60000)
        });
        raw = await response.text(); data = raw ? JSON.parse(raw) : {};
        if (!response.ok) fail(data.error?.message || `OpenAI vision failed (HTTP ${response.status}).`, response.status);
        const answer = data.output_text || data.output?.flatMap(item => item.content || []).map(part => part.text || '').join('') || '';
        if (answer) return answer;
        fail('OpenAI returned no screen analysis.');
      }
      if (selected === 'openrouter') {
        const key = process.env.OPENROUTER_API_KEY, model = process.env.SCREEN_VISION_MODEL || process.env.OPENROUTER_VISION_MODEL || (process.env.OPENROUTER_MODEL !== 'openrouter/free' ? process.env.OPENROUTER_MODEL : '');
        if (!key || !model) fail('OpenRouter screen vision requires OPENROUTER_API_KEY and a vision-capable SCREEN_VISION_MODEL (or OPENROUTER_VISION_MODEL). The generic openrouter/free route is not assumed to support images.', 503);
        response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
          method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${key}`, 'HTTP-Referer': process.env.APP_PUBLIC_URL || 'https://helix-ai.vercel.app', 'X-Title': 'HELIX' },
          body: JSON.stringify({ model, messages: [{ role: 'system', content: system }, { role: 'user', content: [{ type: 'text', text: question }, { type: 'image_url', image_url: { url: dataUrl } }] }], max_tokens: 1200 }),
          signal: AbortSignal.timeout(60000)
        });
        raw = await response.text(); data = raw ? JSON.parse(raw) : {};
        if (!response.ok) fail(data.error?.message || `OpenRouter vision failed (HTTP ${response.status}).`, response.status);
        const answer = data.choices?.[0]?.message?.content;
        if (typeof answer === 'string' && answer) return answer;
        if (Array.isArray(answer)) return answer.map(part => part.text || '').join('');
        fail('OpenRouter returned no screen analysis.');
      }
      if (selected === 'anthropic') {
        const key = process.env.ANTHROPIC_API_KEY, model = process.env.SCREEN_VISION_MODEL || process.env.ANTHROPIC_VISION_MODEL || process.env.ANTHROPIC_MODEL;
        if (!key || !model) fail('Anthropic screen vision requires ANTHROPIC_API_KEY and ANTHROPIC_MODEL.', 503);
        response = await fetch('https://api.anthropic.com/v1/messages', {
          method: 'POST', headers: { 'Content-Type': 'application/json', 'x-api-key': key, 'anthropic-version': '2023-06-01' },
          body: JSON.stringify({ model, system, messages: [{ role: 'user', content: [{ type: 'text', text: question }, { type: 'image', source: { type: 'base64', media_type: mimeType, data: encoded } }] }], max_tokens: 1200 }),
          signal: AbortSignal.timeout(60000)
        });
        raw = await response.text(); data = raw ? JSON.parse(raw) : {};
        if (!response.ok) fail(data.error?.message || `Anthropic vision failed (HTTP ${response.status}).`, response.status);
        const answer = data.content?.filter(part => part.type === 'text').map(part => part.text).join('');
        if (answer) return answer;
        fail('Anthropic returned no screen analysis.');
      }
      fail(`Screen vision is not supported for provider "${selected}". Configure Gemini, OpenAI, OpenRouter, or Anthropic.`, 503);
    } catch (error) {
      if (error.status) throw error;
      throw Object.assign(new Error(`Screen vision provider ${selected} failed: ${error.message}`), { status: 502 });
    }
  }
  fail('No vision-capable AI provider is configured. Add a server-side GEMINI_API_KEY, OPENAI_API_KEY + OPENAI_MODEL, OPENROUTER_API_KEY, or ANTHROPIC_API_KEY + ANTHROPIC_MODEL.', 503);
}

export async function reviewMobiusExecution({ request, actions = [], mode = 'deep' }) {
  const objective = String(request || '').trim().slice(0, 4000);
  const evidence = Array.isArray(actions) ? actions.slice(0, 24) : [];
  if (!objective || !evidence.length) {
    return { score: 0, decision: 'needs_attention', summary: 'There is not enough execution evidence to verify this task.', issues: ['No completed tool results were supplied.'], verification: { testCommandPassed: false } };
  }
  const system = [
    'You are the Quality Engineer inside HELIX Mobius, reporting to AGENTX.',
    'Audit the requested outcome using only the supplied tool execution records. Do not infer success from a plan or a claimed summary.',
    'Return JSON only with keys: score (integer 0-100), decision ("verified" or "needs_attention"), summary (string), issues (array of strings).',
    'A terminal command passes only when its actual result has ok=true and code=0. A failed, cancelled, missing, or ambiguous result is not success.',
    'For code changes, look for actual test, build, lint, or type-check command evidence. If code was written but no relevant verification command passed, require attention.',
    'Do not claim that a file was changed unless the file tool result says ok=true. Do not claim that a desktop or browser operation succeeded unless its tool result confirms it.',
    'Never recommend bypassing permissions, tests, or security checks. Do not expose private reasoning.',
    modes[mode] || modes.deep
  ].join(' ');
  let parsed;
  try {
    const raw = await generate(system, [{ role: 'user', content: JSON.stringify({ request: objective, executionEvidence: evidence }).slice(0, 18000) }]);
    parsed = parseModelJson(raw);
  } catch {
    parsed = { score: 0, decision: 'needs_attention', summary: 'The Quality Engineer could not complete a reliable structured review.', issues: ['Structured quality review was unavailable.'] };
  }
  const terminal = evidence.filter(item => item && item.tool === 'terminal.run').map(item => item.result || {});
  const testCommandPassed = terminal.some(result => result.ok === true && result.code === 0 && /\b(test|check|build|lint|typecheck)\b/i.test(String(result.command || '')));
  const failedActions = evidence.filter(item => item && (item.status === 'failed' || item.status === 'cancelled' || item.result?.cancelled === true || item.result?.ok === false || (item.tool === 'terminal.run' && item.result?.code !== 0)));
  const changedFiles = evidence.some(item => item && item.tool === 'files.write' && item.result?.ok === true);
  const codeWork = /\b(code|coding|debug|refactor|migrate|build|test|software|application|project)\b/i.test(objective);
  const issues = Array.isArray(parsed.issues) ? parsed.issues.filter(value => typeof value === 'string').slice(0, 8).map(value => value.slice(0, 300)) : [];
  if (failedActions.length) issues.push('One or more approved operations failed or were cancelled; inspect their actual output.');
  if (codeWork && changedFiles && !testCommandPassed) issues.push('Code was changed, but no successful test, build, lint, or type-check command was recorded.');
  const score = Math.max(0, Math.min(100, Math.round(Number(parsed.score) || 0)));
  const modelApproved = parsed.decision === 'verified' && score >= 80;
  const verified = modelApproved && failedActions.length === 0 && !(codeWork && changedFiles && !testCommandPassed);
  return {
    score: verified ? score : Math.min(score, 79),
    decision: verified ? 'verified' : 'needs_attention',
    summary: cleanText(parsed.summary, verified ? 'The execution evidence passed the quality review.' : 'The task needs further verification before it can be marked complete.', 1200),
    issues: [...new Set(issues)].slice(0, 10),
    verification: { testCommandPassed, terminalCommands: terminal.map(result => ({ command: String(result.command || '').slice(0, 200), exitCode: Number.isInteger(result.code) ? result.code : null, ok: result.ok === true })) }
  };
}
