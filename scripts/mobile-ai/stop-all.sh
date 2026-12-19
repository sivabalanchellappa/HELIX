#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
if command -v tmux >/dev/null 2>&1 && tmux has-session -t hitler-ai 2>/dev/null; then
  tmux kill-session -t hitler-ai
fi
if command -v termux-wake-unlock >/dev/null 2>&1; then
  termux-wake-unlock || true
fi
echo "HITLER AI phone server stopped."
