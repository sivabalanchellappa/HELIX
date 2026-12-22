# HITLER AI inference setup

HITLER AI separates **application authentication** from **model inference**.

- Firebase ID tokens authenticate signed-in people using the existing app.
- `HITLERAI_API_KEY` is reserved for future server-to-server integrations. It is not an LLM credential and must never be placed in browser/mobile code.
- An inference provider supplies the actual model computation. No custom app key can replace that requirement.

## Recommended for mobile + Vercel: OpenRouter

1. Create an account at [OpenRouter](https://openrouter.ai/) from your phone browser.
2. Create an API key at [OpenRouter API Keys](https://openrouter.ai/keys).
3. In Vercel, open the HITLER AI project → Settings → Environment Variables and add:

```dotenv
AI_PROVIDER=openrouter
OPENROUTER_API_KEY=your_server_side_key
OPENROUTER_MODEL=openrouter/free
```

4. Apply the variables to the deployment environment you use and redeploy.

The key must remain in Vercel server environment variables. Never put it in a `VITE_*` variable, Android resource, or client-side JavaScript. OpenRouter currently lists free model variants, but free usage is rate-limited (currently 20 requests/minute and 50/day for free variants). Free capacity and model availability can change. It is suitable for prototyping, not guaranteed production uptime. See [free models](https://openrouter.ai/collections/free-models) and [pricing/limits](https://openrouter.ai/pricing).

## Optional: run a model locally (not required for your mobile workflow)

1. Install Ollama on the machine that will run the HITLER AI API.
2. Pull a model, for example:

```bash
ollama pull qwen2.5-coder:7b
```

3. Copy `.env.example` to `.env` and set:

```dotenv
AI_PROVIDER=ollama
OLLAMA_BASE_URL=http://127.0.0.1:11434/v1
OLLAMA_MODEL=qwen2.5-coder:7b
OLLAMA_API_KEY=
```

4. Start the API on the same machine as Ollama:

```bash
npm install
npm run server:dev
```

The provider uses Ollama's OpenAI-compatible `/chat/completions` endpoint. Local Ollama does not require an API key.

## Important Vercel limitation

A Vercel serverless function cannot connect to `127.0.0.1` on your phone or PC. The local configuration above is only for development where the API process and Ollama share a machine. For the public mobile app, use OpenRouter or another reachable hosted inference endpoint with credentials stored as server-side Vercel environment variables. Never expose provider keys in `VITE_*` variables.

Ollama's hosted API is a separate service and requires its own Ollama API key; local Ollama and hosted Ollama are not the same free unlimited service. Check the provider's current usage and pricing before enabling it.

## AI_PROVIDER modes

- `openrouter`: use hosted OpenRouter inference (default model `openrouter/free`).
- `ollama`: use the configured Ollama-compatible endpoint.
- `gemini`, `openai`, `anthropic`: use the corresponding provider credentials and model IDs.
- `auto`: route across only providers that are configured. If only Ollama is configured, Ollama is the available route.
- `vertex`: use Google Cloud Vertex AI with the required Google Cloud IAM setup.

## Jarvis voice and screen vision

Jarvis voice requests use the same configured API base URL as the main chat and require a valid Firebase ID token. The browser's speech recognition and speech synthesis are device/browser features; they do not provide model inference credentials. If the user says only "Jarvis", the interface acknowledges the wake phrase and asks for the next command rather than sending the word to the model as a chat prompt.

Screen analysis is a separate multimodal capability. A text-only Qwen/Ollama endpoint is not treated as an image model. Configure a vision-capable provider on the backend (Render environment variables, never `VITE_*`):

```dotenv
SCREEN_VISION_PROVIDER=auto
SCREEN_VISION_MODEL=your-provider-supported-vision-model-id
```

For OpenRouter, use `OPENROUTER_API_KEY` plus `SCREEN_VISION_MODEL` (or `OPENROUTER_VISION_MODEL`) set to a model that explicitly supports image input. The generic `openrouter/free` text route is not assumed to support vision. Gemini, OpenAI, Anthropic, and Vertex can use their configured vision-capable model IDs; `SCREEN_VISION_MODEL` overrides the text model for image analysis.

On browsers/devices that do not expose `getDisplayMedia()` (common on mobile browsers), use the **Upload screenshot** fallback. Screen capture and image upload are user initiated; only the still image submitted for analysis is sent to the server.

## Quality and benchmark plan

Do not route high-stakes tasks based only on keywords. Build a versioned evaluation set and record:

| Capability | Evaluation |
| --- | --- |
| Coding / migration | Unit-test pass rate, patch correctness, regression rate, repo-level task completion |
| Multi-step agents | End-to-end completion, correct tool selection, recovery rate, human approval compliance |
| Research | Claim-level citation precision, source freshness, source agreement, unsupported-claim rate |
| Finance / numerical | Exact-answer accuracy, calculation reproducibility, unit/currency correctness |
| Legal | Issue-spotting coverage, jurisdiction/date awareness, citation validity, uncertainty disclosure |
| Structured output | JSON schema validity, required-field coverage, deterministic parsing |
| Tool reliability | Successful execution, retries, idempotency, timeout recovery, audit trail |

Use a separate model/provider leaderboard for each task class. Add deterministic tools for arithmetic, date calculations, code tests, schema validation, and source retrieval; do not ask a language model to be the sole verifier of its own output. Legal and financial outputs should be treated as informational drafts and independently reviewed by qualified people.

The repository's smoke tests are internal engineering checks, not official benchmark scores.
