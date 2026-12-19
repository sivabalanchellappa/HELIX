#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SESSION="hitler-ai"

if ! command -v tmux >/dev/null; then
  echo "tmux is missing. Run scripts/mobile-ai/setup-termux.sh first."
  exit 1
fi
if [ ! -s "$HOME/.config/hitler-ai/firebase-service-account.json" ]; then
  echo "Firebase Admin key is missing."
  echo "Save it as ~/.config/hitler-ai/firebase-service-account.json before starting."
  exit 1
fi

if tmux has-session -t "$SESSION" 2>/dev/null; then
  echo "HITLER AI session already exists. Attach with: tmux attach -t $SESSION"
  exit 0
fi

mkdir -p "$HOME/logs"
if command -v termux-wake-lock >/dev/null 2>&1; then
  termux-wake-lock || true
fi

tmux new-session -d -s "$SESSION" -n model "bash '$ROOT/scripts/mobile-ai/start-model.sh' 2>&1 | tee '$HOME/logs/model.log'"
echo "Waiting for local model..."
for i in $(seq 1 180); do
  if curl -fsS http://127.0.0.1:8080/health >/dev/null 2>&1; then break; fi
  if [ "$i" -eq 180 ]; then echo "Model did not become ready. Check ~/logs/model.log"; exit 1; fi
  sleep 2
done

tmux new-window -t "$SESSION" -n api "bash '$ROOT/scripts/mobile-ai/start-api.sh' 2>&1 | tee '$HOME/logs/api.log'"
echo "Waiting for HITLER AI API..."
for i in $(seq 1 60); do
  if curl -fsS http://127.0.0.1:8787/api/health >/dev/null 2>&1; then break; fi
  if [ "$i" -eq 60 ]; then echo "API did not become ready. Check ~/logs/api.log"; exit 1; fi
  sleep 2
done

tmux new-window -t "$SESSION" -n tunnel "bash '$ROOT/scripts/mobile-ai/start-quick-tunnel.sh' 2>&1 | tee '$HOME/logs/tunnel.log'"
tmux select-window -t "$SESSION:tunnel"
echo "HITLER AI services started. Keep this Termux session alive."
echo "Use Ctrl+B then 0/1/2 to switch between model, API and tunnel."
exec tmux attach -t "$SESSION"
