# HITLER AI Local Intelligence Skills

HITLER AI defaults to local inference. Sonnet-style, Opus-style and Astra-style are local skill profiles, not vendor model weights or paid API calls.

## Local server environment

Set on the Render backend service:

```env
AI_LOCAL_ONLY=true
AI_PROVIDER=ollama
OLLAMA_BASE_URL=https://YOUR-CLOUDFLARE-TUNNEL/v1
OLLAMA_MODEL=YOUR_EXACT_LLAMA_SERVER_MODEL_ID
OLLAMA_API_KEY=YOUR_LOCAL_LLAMA_SERVER_KEY
```

Use the exact model identifier returned by the phone server's `/v1/models` endpoint. Keep the tunnel URL and key in backend secrets only. Local-only mode blocks hosted-provider fallback even if paid API keys remain configured.

## Local skill profiles

- **Sonnet-style — Fast:** quick coding, everyday reasoning and design assistance.
- **Opus-style — Deep:** multi-stage planning, complex coding, debugging, edge cases and verification.
- **Astra-style — Research:** evidence quality, hypothesis comparison, calculations, coding and visual design direction.

These profiles shape local Qwen instructions; they do not reproduce proprietary Claude or GPT model weights or guarantee equivalent output quality.

## Capability skills

Reasoning, coding, design, 3D scene development and Skydive safety procedures are selected from the user's task. AGENTX and Five-AI Council continue to use the same local-only inference router.

## Skydive vision

The current Qwen3-4B text model cannot analyse screenshots. Configure a separate image-capable model on the same OpenAI-compatible llama.cpp endpoint:

```env
SCREEN_VISION_MODEL=YOUR_LOCAL_VISION_MODEL_ID
```

When local-only mode is enabled without this variable, Skydive screen analysis returns a clear error and does not send images to hosted providers.

## Validation

```bash
npm run check
npm test
npm run build
```

A real authenticated chat request through the current phone tunnel is still needed to verify live inference. Health checks and successful builds alone do not prove that the phone model answered.
