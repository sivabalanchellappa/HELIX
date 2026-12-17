# HITLER AI inference setup

HITLER AI separates **application authentication** from **model inference**.

- Firebase ID tokens authenticate signed-in people using the existing app.
- `HITLERAI_API_KEY` is reserved for future server-to-server integrations. It is not an LLM credential and must never be placed in browser/mobile code.
- An inference provider supplies the actual model computation. No custom app key can replace that requirement.

## Run a model locally with no provider API key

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

A Vercel serverless function cannot connect to `127.0.0.1` on your Windows PC. The local configuration above is for local development / a desktop setup where the API process and Ollama share a machine. To serve the public Vercel deployment, configure a reachable hosted inference endpoint and its provider credential as server-side Vercel environment variables, or deploy the inference/API service on a secured GPU host. Never expose the hosted provider key in `VITE_*` variables.

Ollama's hosted API is a separate service and requires its own Ollama API key; local Ollama and hosted Ollama are not the same free unlimited service. Check the provider's current usage and pricing before enabling it.

## AI_PROVIDER modes

- `ollama`: use the configured Ollama-compatible endpoint.
- `gemini`, `openai`, `anthropic`: use the corresponding provider credentials and model IDs.
- `auto`: route across only providers that are configured. If only Ollama is configured, Ollama is the available route.
- `vertex`: use Google Cloud Vertex AI with the required Google Cloud IAM setup.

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
