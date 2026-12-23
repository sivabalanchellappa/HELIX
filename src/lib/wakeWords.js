const WAKE_ALIASES = [
  ["AgentX", ["agentx", "agent x", "agent ex", "agent eggs", "a gent x"]],
  ["Mobius", ["mobius", "mobeus", "mobious", "moebius"]],
  ["Hitler", ["hitler", "hit lar", "hitlar", "hittler", "hetler", "hit ler"]],
  ["Ultron", ["ultron", "altron", "ultran", "oltron", "all tron"]],
  ["Vision", ["vision", "vishan", "vison", "vission", "vizion"]],
  ["Jarvis", ["jarvis", "jarviz", "jarves", "jarvish", "javis"]],
  ["Friday", ["friday", "fri day", "fryday"]],
  ["Edith", ["edith", "edis", "edeth", "idith", "eddie"]]
];

export const SUPPORTED_WAKE_WORDS = WAKE_ALIASES.map(([name]) => name);

export function parseWakeWord(input) {
  const text = String(input || "").trim();
  if (!text) return null;
  for (const [name, aliases] of WAKE_ALIASES) {
    for (const alias of aliases) {
      const escaped = alias.replace(/[.*+?^${}()|[\]\\]/g, "\\$&").replace(/\\ /g, "\\s+");
      const pattern = new RegExp("^(?:(?:hey|ok|okay|hello)\\s+)?(" + escaped + ")\\b[,.! ]*(.*)$", "i");
      const match = pattern.exec(text);
      if (match) return { name, command: (match[2] || "").trim(), matchedAlias: alias };
    }
  }
  return null;
}
