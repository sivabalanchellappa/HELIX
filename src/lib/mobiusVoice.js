export function extractMobiusWakeCommand(value) {
  const text = String(value || '').trim();
  const match = text.match(/^(?:hey|okay|ok|hello)\s+mobius[\s,:-]*(.*)$/i);
  if (!match) return null;
  return { activated: true, command: String(match[1] || '').trim() };
}
