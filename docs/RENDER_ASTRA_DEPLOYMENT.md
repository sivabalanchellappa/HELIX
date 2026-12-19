# Render + GPT-6.3 Astra deployment

This repository can run as a single Render Node web service. Render serves the Vite build from `dist/` and exposes the authenticated Express API from the same origin.

## 1. Create the Render service

1. In Render, choose **New → Blueprint** and connect `sivabalanchellappa/HITLER-AI`.
2. Select branch `feature/gpt-6-3-astra-engine` while validating this integration. Do not merge to `main` yet.
3. Render reads `render.yaml`. The service is named `hitler-ai-backend`. The Blueprint uses Render's free instance plan by default; it may sleep after inactivity. Choose a paid plan only if you need always-on availability.
4. Wait for the first build. It runs `npm install && npm run build`, then `npm start`.

If you already have a Render service, you can instead set its branch to the feature branch and use the same build/start commands. Avoid creating a second production service if the existing backend already serves the mobile client; first confirm which URL the website and app currently use.

## 2. Required Render environment variables

Set these in **Render → service → Environment**:

| Key | Value |
|---|---|
| `NODE_ENV` | `production` |
| `AI_PROVIDER` | `astra` |
| `OPENAI_API_KEY` | Your private OpenAI API key (secret) |
| `ASTRA_MODEL` | `gpt-6.3-astra` |
| `ASTRA_REASONING_EFFORT` | `medium` |
| `ASTRA_MAX_OUTPUT_TOKENS` | `4096` |
| `AI_REQUEST_TIMEOUT_MS` | `90000` |
| `GOOGLE_CLOUD_PROJECT` | `gen-lang-client-0422625744` |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Full Firebase Admin service-account JSON (secret) |
| `CLIENT_ORIGIN` | `https://hitler-ai.vercel.app` |

Use Render's secret environment value field for `OPENAI_API_KEY` and `FIREBASE_SERVICE_ACCOUNT_JSON`. Never add either value to GitHub, a Vercel `VITE_*` variable, or browser code.

**Important base URL detail:** leave `OPENAI_BASE_URL` unset for the standard OpenAI API. The backend defaults to `https://api.openai.com/v1/responses`. If you override it, provide the complete `/v1/responses` endpoint, not only `https://api.openai.com/v1`.

Firebase service-account JSON is used only by the backend to verify Firebase ID tokens. Download it from the correct Firebase project under Project settings → Service accounts, protect it as a Render secret, and rotate/revoke it if it has ever been exposed.

## 3. Verify deployment

After Render reports **Live**, open:

- `https://YOUR-RENDER-SERVICE.onrender.com/api/health` — should return `ok: true`.
- `https://YOUR-RENDER-SERVICE.onrender.com/api/ai/status` — should report provider `astra`, model `gpt-6.3-astra`, and `configured: true`.

The status endpoint never returns credentials. A successful health check only confirms the web service is running; it does not prove a real model request succeeded.

Then sign in through the website and send a short test prompt. The authenticated `POST /api/chat` route should return an answer. Check Render Logs if the request fails. Common causes are an invalid/restricted OpenAI API key, unavailable model access, incorrect Firebase service-account JSON, or a Vercel domain missing from `CLIENT_ORIGIN`.

## 4. Connect the Vercel website

Set the frontend's API base URL to the exact Render origin (no trailing slash), using the variable name already read by this branch's frontend: `VITE_API_BASE_URL`. Redeploy the Vercel website after changing it. Do not point this variable at a Render dashboard URL or add `/api` unless the frontend code explicitly expects that suffix.

If the frontend currently uses a hard-coded API base URL, inspect `src/lib/api.js` before changing the Vercel variable. Keep Firebase Web configuration in the frontend as public app configuration; Firebase Admin credentials and provider API keys remain server-only.

## 5. Existing mobile / Termux inference

Render cannot reach `127.0.0.1` on your Android phone. Keep phone-hosted Ollama/llama.cpp as a separate local inference option. To use it remotely, expose it only through a properly authenticated private tunnel or VPN and configure a secure HTTPS endpoint; do not put a Termux localhost URL in Render.

## 6. Rollback

The integration is on the feature branch. If the new deployment fails, switch the Render service back to the previously working branch/commit. Do not merge the feature branch into `main` until the health check, Firebase login, chat, AGENTX and council tests all pass.
