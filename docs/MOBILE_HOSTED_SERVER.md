# HITLER AI — Android phone-hosted AI server

This guide runs the local Qwen model and the existing Node/Express API on an Android phone using Termux. The Vercel web UI remains a client. The phone must be online and awake to serve remote inference.

## Target hardware and model

- Device: Nothing Phone (3a) Pro, 12 GB RAM, 256 GB storage.
- Runtime: Termux + native Termux build of llama.cpp.
- Model: `ggml-org/Qwen3.5-4B-GGUF:Q4_K_M` (about 3.03 GB).
- Context: 4,096 tokens to start; reduce to 2,048 if Android reports memory pressure.
- llama.cpp listens only on `127.0.0.1:8080`.
- Express API listens on `127.0.0.1:8787`.
- Remote access is through Cloudflare Tunnel to the API only. Never publish port 8080.

Qwen3.5 4B is an Apache-2.0 GGUF model. The quantized model file size is not the same as total runtime memory: allow several additional GB for KV cache, runtime buffers and Android. Start with one inference request at a time. The AI Council has been changed to run its specialist generations sequentially to reduce memory spikes.

## 1. Install Termux

1. Install Termux from the official F-Droid listing or official GitHub releases: https://github.com/termux/termux-app
2. Do not mix Termux and add-on apps from different signing sources.
3. Open Termux and run:

```bash
termux-setup-storage
pkg update -y && pkg upgrade -y
```

Grant storage permission when Android asks. Keep the model under Termux's private home directory (`$HOME/models`), not shared Downloads, for reliable file permissions and performance.

## 2. Get the feature branch and build the local model server

```bash
pkg install -y git
git clone --branch feat/mobius-sidebar-wakewords https://github.com/sivabalanchellappa/HITLER-AI.git ~/HITLER-AI
cd ~/HITLER-AI
bash scripts/mobile-ai/setup-termux.sh
```

The setup script installs Termux build dependencies, compiles upstream llama.cpp for the phone, and downloads the Qwen3.5 4B Q4_K_M GGUF (approximately 3 GB). Use Wi-Fi and keep at least 8–10 GB free during compilation and model download. Build time depends on phone temperature and available memory. If the compiler is killed, close other apps and retry with fewer build jobs.

Start the model:

```bash
cd ~/HITLER-AI
bash scripts/mobile-ai/start-model.sh
```

Keep this Termux session open. In a second Termux session, test the local model API:

```bash
curl http://127.0.0.1:8080/health
curl http://127.0.0.1:8080/v1/models
```

The model server is bound to loopback only. Do not change `--host 127.0.0.1` to `0.0.0.0` and do not expose port 8080 through a tunnel.

## 3. Configure Firebase Admin credentials on the phone

The existing Express API verifies Firebase ID tokens. It uses Firebase Admin SDK Application Default Credentials, so the phone needs a private service-account JSON file.

1. Open Google Cloud Console for Firebase project `gen-lang-client-0422625744` → IAM & Admin → Service Accounts.
2. Select the Firebase Admin/runtime service account used by this project, or create a dedicated service account with only the permissions your server actually needs.
3. Create a JSON key and download it directly to your phone. Treat it as a password.
4. In Termux:

```bash
mkdir -p ~/.config/hitler-ai
termux-setup-storage
cp ~/storage/downloads/YOUR-SERVICE-ACCOUNT-FILE.json ~/.config/hitler-ai/firebase-service-account.json
chmod 600 ~/.config/hitler-ai/firebase-service-account.json
```

Replace the source filename with the exact downloaded filename. Do not paste the JSON into chat, do not commit it, and do not put it in the Vite `VITE_*` environment. If the key is ever exposed, revoke it immediately in Google Cloud IAM.

## 4. Start the HITLER AI API on the phone

Install the Node dependencies once and then start all three services in one managed tmux session:

```bash
cd ~/HITLER-AI
npm install
bash scripts/mobile-ai/start-all.sh
```

The launcher starts the model, waits for its health check, starts the authenticated Node API, waits for its health check, and then opens the remote quick tunnel. Switch tmux windows with Ctrl+B followed by 0 (model), 1 (API), or 2 (tunnel). The HTTPS quick-tunnel URL appears in the tunnel window and is also written to `~/logs/tunnel.log`.

To stop all services safely, open another Termux session and run:

```bash
cd ~/HITLER-AI
bash scripts/mobile-ai/stop-all.sh
```

The API uses the local llama.cpp OpenAI-compatible endpoint at `http://127.0.0.1:8080/v1`. The Node API is on `http://127.0.0.1:8787`.

Check health:

```bash
curl http://127.0.0.1:8787/api/health
```

The chat, council and AGENTX routes require a valid Firebase signed-in user token. Do not remove the authentication middleware.

## 5. Remote access using Cloudflare Tunnel

### Temporary test URL (no domain required)

Install cloudflared (also installed by the setup script):

```bash
pkg install cloudflared
cd ~/HITLER-AI
bash scripts/mobile-ai/start-quick-tunnel.sh
```

Cloudflare prints a temporary `https://….trycloudflare.com` URL. Copy it and test `https://YOUR-TEMP-URL/api/health`. Quick Tunnel URLs are temporary and change when restarted; use them only for testing.

### Stable hostname (recommended for regular use)

A stable hostname requires a Cloudflare account and a domain whose DNS is managed by Cloudflare.

1. Add your domain to Cloudflare and confirm its nameservers are active.
2. In Termux:

```bash
cloudflared tunnel login
cloudflared tunnel create hitler-ai-phone
cloudflared tunnel route dns hitler-ai-phone ai-api.YOUR-DOMAIN
```

3. Create `~/.cloudflared/config.yml` using the tunnel UUID and credential JSON path printed by Cloudflare:

```yaml
tunnel: YOUR-TUNNEL-UUID
credentials-file: /data/data/com.termux/files/home/.cloudflared/YOUR-TUNNEL-UUID.json
ingress:
  - hostname: ai-api.YOUR-DOMAIN
    path: ^/api/.*
    service: http://127.0.0.1:8787
  - service: http_status:404
```

4. Start the named tunnel:

```bash
cloudflared tunnel run hitler-ai-phone
```

This ingress exposes only API paths, not the llama.cpp port or the model's own web UI. Keep the tunnel credential JSON private. The application still validates Firebase ID tokens; the tunnel is transport, not user authentication.

## 6. Point the Vercel frontend at your phone

In the Vercel project that builds the HITLER AI frontend:

1. Open Settings → Environment Variables.
2. Add `VITE_API_BASE_URL` with the full stable origin, for example `https://ai-api.YOUR-DOMAIN` (no trailing slash).
3. For this unmerged feature branch, set the target to **Preview only** and set Git Branch to `feat/mobius-sidebar-wakewords`. Do not change Production yet.
4. Redeploy the feature branch so Vite bakes the value into the browser bundle. The Termux API script allows the production domain and stable feature-branch preview domain by default; override `CLIENT_ORIGIN` if your Vercel branch domain differs.

The branch now routes chat, council and AGENTX requests through this configurable base URL. Firebase Authentication remains the identity layer. The phone's Express API must set `CLIENT_ORIGIN` to the exact Vercel origin(s), comma-separated, for example:

```bash
export CLIENT_ORIGIN="https://hitler-ai.vercel.app,https://YOUR-PREVIEW.vercel.app"
```

If your actual production hostname differs, use that exact hostname. Restart the Node API after changing it. Never set `VITE_API_BASE_URL` to `127.0.0.1` for a remote browser: that would point to the visitor's own device.

## 7. Keep the phone available

- Android Settings → Apps → Termux → Battery usage: allow unrestricted/background activity (wording varies by Nothing OS version).
- Keep Termux notifications enabled. Optionally install the matching Termux:API add-on and use `termux-wake-lock` while hosting.
- Keep the phone ventilated; avoid running the model while charging in direct sunlight.
- Prefer stable Wi-Fi and a charger. Android may still stop background processes under memory or thermal pressure.
- Keep the model and API in separate Termux sessions or use `tmux`; do not close the sessions while serving.
- The server is not highly available: phone reboot, battery depletion, network loss or OS process termination will take HITLER AI offline.

## 8. Smoke tests

With model, API and tunnel running:

```bash
curl https://ai-api.YOUR-DOMAIN/api/health
```

Then sign in to the Vercel HITLER AI UI and send a short test prompt. Test AGENTX planning next. If the browser reports a CORS error, correct `CLIENT_ORIGIN` and restart the API. If the API returns 401, check the Firebase Admin credential path and confirm the browser is sending its Firebase ID token.

## Security and limitations

- Do not expose port 8080. It is intentionally loopback-only and has no independent user authentication.
- Do not expose the phone's SSH, Termux shell, or arbitrary command execution.
- Keep Firebase service-account and Cloudflare tunnel credential JSON files private and outside Git.
- Do not place `HITLERAI_API_KEY`, Firebase service-account JSON, or tunnel credentials in frontend variables.
- The local model can answer offline once downloaded, but remote clients need the phone and internet connection online.
- Qwen3.5 4B is a compact local model, not a substitute for large hosted models. Live web research still needs a separate search integration; the model's internal knowledge is not live.
