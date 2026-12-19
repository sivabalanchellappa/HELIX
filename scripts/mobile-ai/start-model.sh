#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
MODEL="$HOME/models/Qwen3.5-4B-Q4_K_M.gguf"
BIN="$HOME/src/llama.cpp/build/bin/llama-server"
[ -x "$BIN" ] || { echo "llama-server not found. Run scripts/mobile-ai/setup-termux.sh"; exit 1; }
[ -s "$MODEL" ] || { echo "Model not found. Run scripts/mobile-ai/setup-termux.sh"; exit 1; }
mkdir -p "$HOME/logs"
exec "$BIN" -m "$MODEL" --alias hitler-local --host 127.0.0.1 --port 8080 --no-webui -c 4096 -np 1 -t 6 -ngl 0
