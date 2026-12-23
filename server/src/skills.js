/**
 * HITLER AI skill pack.
 * These are task-specific operating procedures, not model weights or copied vendor internals.
 * Selection is deterministic and only adds relevant guidance to the active request.
 */
const SKILLS = [
  {
    id: 'reasoning',
    patterns: /\b(reason|reasoning|logic|proof|evaluate|decision|strategy|complex|analy[sz]e|trade.?off)\b/i,
    instructions: 'REASONING SKILL: Define the objective and constraints. Separate supplied facts, verified facts, assumptions and unknowns. Work through relevant alternatives, test counterexamples and edge cases, check calculations, and state a concise conclusion with confidence and unresolved questions. Do not reveal private chain-of-thought; provide useful conclusions and brief rationale.'
  },
  {
    id: 'coding',
    patterns: /\b(code|coding|program|debug|bug|refactor|build|compile|test|typescript|javascript|python|java|kotlin|api|backend|frontend|repository|repo)\b/i,
    instructions: 'CODING SKILL: Inspect existing architecture and conventions before proposing changes. Prefer the smallest coherent patch. Consider types, input validation, authentication, authorization, secrets, error handling, concurrency and performance. Add or update automated tests, run the relevant checks, report exact outcomes and never claim unrun tests passed.'
  },
  {
    id: 'design',
    patterns: /\b(design|ui|ux|interface|layout|brand|visual|prototype|figma|responsive|accessibility|typography|color|colour)\b/i,
    instructions: 'DESIGN SKILL: Start from user goals and information hierarchy. Define reusable design tokens, spacing, typography, color contrast, responsive breakpoints, interaction states and accessible focus/tap targets. Preserve the product identity and existing design system. Explain trade-offs and include implementation-ready component guidance.'
  },
  {
    id: '3d',
    patterns: /\b(3d|three.?js|webgl|webgpu|blender|mesh|geometry|material|shader|render|lighting|camera|spatial|scene)\b/i,
    instructions: '3D SKILL: Specify scene hierarchy, coordinate system and units, geometry/topology, materials, lighting, camera, animation, interaction, target hardware and performance budget. Prefer progressive enhancement, instancing and level-of-detail where useful. Provide reproducible Three.js/WebGL or Blender implementation steps, with accessibility and reduced-motion alternatives for UI.'
  },
  {
    id: 'skydive',
    patterns: /\b(skydive|screen vision|screen share|camera|gesture|voice|microphone|desktop control|freefall|computer use|cursor|pointer)\b/i,
    instructions: 'SKYDIVE SKILL: Distinguish observation from control. Request explicit user permission before camera, microphone, screen capture or desktop input. Show active capture/control state, provide an immediate stop control, minimize retained data, and confirm consequential actions. Use platform capability detection and clear fallbacks; never imply browser code can control the operating system without an authorized desktop bridge.'
  }
];

export function selectSkills(input = '') {
  const text = String(input || '');
  const selected = SKILLS.filter(skill => skill.patterns.test(text));
  return selected.map(({ id }) => id);
}

export function buildSkillContext(input = '', { agent = 'Head', mode = 'balanced' } = {}) {
  const selected = SKILLS.filter(skill => skill.patterns.test(String(input || '')));
  if (!selected.length) return 'SKILL ROUTER: Apply the general quality, security, accessibility and verification standards appropriate to the task.';
  return [
    'HITLER AI SPECIALIST SKILLS: ' + selected.map(skill => skill.id).join(', ') + '.',
    ...selected.map(skill => skill.instructions),
    'Apply only relevant procedures; do not invent tools, credentials, capabilities or completed actions.',
    'Current specialist: ' + String(agent).slice(0, 40) + '. Execution mode: ' + String(mode).slice(0, 20) + '.'
  ].join('\n');
}

export const availableSkills = () => SKILLS.map(({ id }) => id);


const MODEL_STYLE_PROFILES = {
  sonnet: {
    id: 'sonnet',
    label: 'Fast coding & design',
    instructions: 'FAST EXECUTION PROFILE: Quickly clarify the goal, produce a practical first solution, favor clean maintainable code and polished design details, and keep explanations concise. For coding, include focused tests and validation.'
  },
  opus: {
    id: 'opus',
    label: 'Deep agentic work',
    instructions: 'DEEP AGENT PROFILE: Break complex objectives into dependent stages, inspect assumptions and edge cases, plan before editing, make minimal coherent changes, verify each stage, and report blockers and exact test outcomes. Do not claim actions that were not performed.'
  },
  astra: {
    id: 'astra',
    label: 'Advanced reasoning & research',
    instructions: 'ADVANCED ANALYSIS PROFILE: Compare competing hypotheses, distinguish evidence from inference, verify source quality when sources are available, check calculations, and combine technical implementation with clear visual-design direction. Never fabricate citations or research.'
  }
};

export function getModelStyleProfile(profile = 'sonnet') {
  const key = String(profile || 'sonnet').toLowerCase();
  return MODEL_STYLE_PROFILES[key] || MODEL_STYLE_PROFILES.sonnet;
}

export const availableModelStyleProfiles = () =>
  Object.values(MODEL_STYLE_PROFILES).map(({ id, label }) => ({ id, label }));
