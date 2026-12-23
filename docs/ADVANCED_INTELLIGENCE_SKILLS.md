# HITLER AI Local Intelligence Skills

HITLER AI now defaults to local inference. The Sonnet-style, Opus-style and Astra-style options are **local skill profiles**: task-specific instructions that shape how the local model approaches work. They are not Claude or GPT model weights, do not call those vendors, and cannot guarantee identical model quality.

## Local inference (default)

Configure these server-side environment variables on the backend:

```env
AI_LOCAL_ONLY=true
AI_PROVIDER=ollama
OLLAMA_BASE_URL=https://YOUR-CLOUDFLARE-TUNNEL/v1
OLLAMA_MODEL=YOUR_EXACT_LLAMA_SERVER_MODEL_ID
OLLAMA_API_KEY=YOUR_LOCAL_LLAMA_SERVER_KEY
```

Use the exact model identifier returned by the phone server's `/v1/models` endpoint. Keep the tunnel URL and key in server-side secrets only. Do not put either in frontend code. Local-only mode is the default and blocks automatic fallback to hosted providers, even if hosted API keys are present.

## Local skill profiles

The chat composer provides three selectable profiles:

- **Sonnet-style — Fast:** fast implementation, everyday reasoning, clean code and concise design assistance.
- **Opus-style — Deep:** staged planning, complex coding, debugging, edge cases and verification.
- **Astra-style — Research:** hypothesis comparison, evidence quality, calculation checks, coding and visual design direction.

The profile instructions are applied to requests sent to the local model. Select the profile and execution depth independently.

## Capability skills

- **Reasoning** — constraints, fact/assumption separation, alternatives, counterexamples, calculation checks, confidence and concise rationale.
- **Coding** — repository conventions, minimal patches, security, validation, tests and honest test reporting.
- **Design** — information hierarchy, design tokens, responsive layouts, accessibility and interaction states.
- **3D** — scene graphs, coordinates, geometry, materials, lighting, cameras, animation and performance budgets for Three.js/WebGL/Blender workflows.
- **Skydive** — explicit permission for camera/microphone/screen capture, observation-versus-control boundaries, stop controls and authorized desktop bridge use.

Skills are selected from the task. AGENTX, Five-AI Council and existing specialist agents continue to use the local-first provider router.

## Local Skydive vision

The current Qwen3-4B text model is not a vision model. To keep screen analysis local, configure a separate image-capable model served through the same OpenAI-compatible llama.cpp endpoint:

```env
SCREEN_VISION_MODEL=YOUR_LOCAL_VISION_MODEL_ID
```

When local-only mode is active and this is not configured, screen analysis returns a clear setup error instead of sending the image to a paid cloud provider. Camera and screen capture still require user permission.

## Optional hosted providers

Hosted Claude, Astra, Gemini or other providers may remain available only if an operator explicitly disables local-only mode and configures the corresponding server-side provider. They are not needed for local chat and must not be configured as an automatic fallback for this setup.

## Validation

Run:

```bash
npm run check
npm test
npm run build
```

Then test an authenticated chat request through the deployed backend while the phone tunnel is online. A successful deployment or health check alone does not prove that the phone-hosted model answered a real request.
