#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
command -v cloudflared >/dev/null || { echo "Install cloudflared with: pkg install cloudflared"; exit 1; }
echo "Temporary URL only. Use a named Cloudflare Tunnel for a stable hostname."
exec cloudflared tunnel --url http://127.0.0.1:8787
