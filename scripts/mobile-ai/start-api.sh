#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
export NODE_ENV=production
export PORT="${PORT:-8787}"
export CLIENT_ORIGIN="${CLIENT_ORIGIN:-https://helix-git-main-sivabalanchellappa.vercel.app,https://helix-git-feat-helix-mobius-sidebar-w-d185f1-sivabalanchellappa.vercel.app}"
export AI_PROVIDER="${AI_PROVIDER:-ollama}"
export OLLAMA_BASE_URL="${OLLAMA_BASE_URL:-http://127.0.0.1:8080/v1}"
export OLLAMA_MODEL="${OLLAMA_MODEL:-hitler-local}"
export OLLAMA_MAX_TOKENS="${OLLAMA_MAX_TOKENS:-1024}"
export AI_REQUEST_TIMEOUT_MS="${AI_REQUEST_TIMEOUT_MS:-180000}"
export GOOGLE_APPLICATION_CREDENTIALS="${GOOGLE_APPLICATION_CREDENTIALS:-$HOME/.config/hitler-ai/firebase-service-account.json}"
[ -f "$GOOGLE_APPLICATION_CREDENTIALS" ] || {
  echo "Firebase Admin service-account JSON missing: $GOOGLE_APPLICATION_CREDENTIALS"
  echo "Create a Firebase service-account key and store it at that private path. Never commit it."
  exit 1
}
[ -d "$ROOT/node_modules" ] || npm install
exec node server/index.js
