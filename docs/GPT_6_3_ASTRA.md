# GPT-6.3 Astra provider

HITLER AI can optionally route its existing chat, Five-AI Council, and AGENTX generation calls through OpenAI GPT-6.3 Astra. This is an additive provider adapter: it does not replace the existing personas, orchestration, Firebase authentication, local inference, or other provider integrations.

## Enable

Set these values in the server deployment environment (or local server-only `.env`):

```env
AI_PROVIDER=astra
OPENAI_API_KEY=your_openai_api_key
ASTRA_MODEL=gpt-6.3-astra
ASTRA_REASONING_EFFORT=medium
ASTRA_MAX_OUTPUT_TOKENS=4096
AI_REQUEST_TIMEOUT_MS=180000
```

The API key must remain server-side. Never use a `VITE_` prefix, commit a real key, or place the key in Android/desktop/web client configuration. Restart or redeploy the API after changing environment variables.

## Reasoning configuration

Supported effort values are `low`, `medium`, `high`, `xhigh`, and `max`. The adapter defaults to `medium`; unsupported values safely fall back to `medium`. HITLER AI's existing Fast/Balanced/Deep modes and specialist personas remain intact; the Astra effort is configured independently through the server environment.

## What this enables

- Existing chat requests use the Responses API when `AI_PROVIDER=astra`.
- Five-AI Council and AGENTX planning/specialist/review stages inherit the configured provider through the shared AI generation layer.
- Existing Firebase ID-token authentication and API rate limiting remain in front of protected routes.
- Existing local Ollama, Gemini, OpenRouter, generic OpenAI, Anthropic and Vertex AI paths remain available when selected/configured.
- API responses report the configured Astra model name.

## What this does not enable automatically

This adapter is a text-generation provider integration. It does not itself add hosted tools, web search, computer use, audio/video input, persistent sessions, or operating-system control. Those require explicit tool orchestration, permission checks, platform-specific interfaces and tests. Browser screen analysis continues through the existing vision endpoint/provider path; it is not silently redirected to Astra.

## Cost and rollout

OpenAI API usage is billed separately according to the selected model and current account pricing/limits. Do not enable Astra as the default for all users until representative tasks have been evaluated for quality, latency, and cost. Start with a private deployment or test account, run the automated tests, and then compare real task outcomes before wider rollout.

Official references:
- https://developers.openai.com/api/docs/models/gpt-6.3-astra
- https://developers.openai.com/api/docs/guides/reasoning
- https://developers.openai.com/api/docs/guides/deployment-checklist
