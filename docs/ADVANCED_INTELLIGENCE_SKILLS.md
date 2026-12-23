# HITLER AI Advanced Intelligence Skills

The server-side skill router adds task-specific procedures to existing chat requests. It does not copy vendor model weights, private model training data, or proprietary internal reasoning.

## Included skills

- **Reasoning** — constraints, fact/assumption separation, alternatives, counterexamples, calculation checks, confidence and concise rationale.
- **Coding** — repository conventions, minimal patches, security, validation, tests and honest test reporting.
- **Design** — information hierarchy, design tokens, responsive layouts, accessibility and interaction states.
- **3D** — scene graphs, coordinates, geometry, materials, lighting, cameras, animation and performance budgets for Three.js/WebGL/Blender workflows.
- **Skydive** — explicit permission for camera/microphone/screen capture, observation-versus-control boundaries, stop controls and authorized desktop bridge use.

Skills are selected by matching the current task text. Irrelevant skill instructions are not added.

## Provider configuration

Choose one provider on the server deployment. Keep credentials in server-side environment variables only.

### Claude Sonnet 5.6 (default Anthropic model)

```env
AI_PROVIDER=anthropic
ANTHROPIC_API_KEY=your_anthropic_api_key
ANTHROPIC_MODEL=claude-sonnet-5-6
```

### Claude Opus 5.6

```env
AI_PROVIDER=anthropic
ANTHROPIC_API_KEY=your_anthropic_api_key
ANTHROPIC_MODEL=claude-opus-5-6
```

### GPT-6.3 Astra

```env
AI_PROVIDER=astra
OPENAI_API_KEY=your_openai_api_key
ASTRA_MODEL=gpt-6.3-astra
ASTRA_REASONING_EFFORT=high
ASTRA_MAX_OUTPUT_TOKENS=4096
```

Anthropic model identifiers and availability are controlled by Anthropic. OpenAI API access and usage are billed separately from ChatGPT subscriptions. Verify account access, regional availability, rate limits and current prices before enabling a model.

## Existing architecture retained

This is an additive layer. Firebase authentication, the existing model provider adapters, AGENTX orchestration, Five-AI Council, Skydive Control, local Qwen/Ollama and desktop Freefall bridge are not replaced.

## Validation

Run:

```bash
npm run check
npm test
npm run build
```

Then test each provider with a private authenticated account. A configured credential does not prove the model is reachable; the provider status and a real API request must both succeed.
