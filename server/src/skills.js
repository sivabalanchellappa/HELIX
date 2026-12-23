// Skills are instruction packs added to the system prompt. They guide whichever model answers.
export const SKILLS = {
  reasoning: 'Skill: reasoning. Restate the goal and constraints, split the problem into parts, compare at least two approaches, check the result against edge cases, and state assumptions. Show conclusions and key checks, not private chain-of-thought.',
  coding: 'Skill: coding. Ask for or infer the language and runtime. Give complete runnable code, handle errors and untrusted input, explain how to test it, and never claim to have run it.',
  design: 'Skill: UI/UX design. Start from the user and their task. Specify layout, hierarchy, type, color and spacing tokens, component states, responsive behavior and WCAG AA contrast and keyboard access.',
  '3d': 'Skill: 3D. Default to Three.js for the web. Cover scene, camera, lighting, materials, animation loop, resize handling, resource disposal and performance budget, and give runnable code.'
};

const detectors = {
  '3d': /\b(3d|three\.?js|webgl|blender|shader|mesh)\b/i,
  coding: /\b(code|coding|debug|bug|function|api|refactor|javascript|typescript|python|kotlin|java|react)\b/i,
  design: /\b(design|ui|ux|layout|figma|wireframe|typography|palette)\b/i,
  reasoning: /\b(why|compare|trade-?offs?|decide|analy[sz]e|prove|plan|strategy)\b/i
};

export function skillPrompt(skill, prompt = '') {
  if (skill === 'none') return '';
  if (Object.hasOwn(SKILLS, skill)) return SKILLS[skill];
  return Object.keys(detectors).filter(name => detectors[name].test(prompt)).slice(0, 2).map(name => SKILLS[name]).join('\n');
}
