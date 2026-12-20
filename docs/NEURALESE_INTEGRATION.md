# Neuralese integration

HITLER AI integrates two distinct Neuralese tracks:

1. **Neuralese programming language** — reference source lives in `neuralese/`. Install the compiler using the official Neuralese distribution, then run:
   ```sh
   neuralese run neuralese/examples/agentx_vector.nls
   ```
   The web deployment does not require the compiler; `GET /api/neuralese/status` reports whether the CLI is installed on the server runtime.

2. **Latent/vector agent communication** — `server/src/neuralese.js` implements the authenticated HITLER-AI-NL/1 envelope, vector validation, SHA-256 integrity digest, cosine similarity helper and metadata-only audit logging. `POST /api/neuralese/relay` routes a vector envelope between distinct AGENTX roles.

## Important model compatibility boundary

Neuralese is not a universal natural language or a standard shared embedding format. Arbitrary model embeddings, hidden states and KV caches are not interchangeable. A real latent handoff requires sender and receiver adapters trained or otherwise verified for the same representation space and tensor shape. Set both `NEURALESE_ADAPTER_ID` and `NEURALESE_ADAPTER_URL` only after deploying such a compatible adapter; optionally set `NEURALESE_ADAPTER_TOKEN` as a server-only secret. Relay rejects missing or mismatched adapter configuration. The current LLM provider abstraction does not expose arbitrary hidden states/KV caches, so this integration does not claim that the existing Gemini/OpenAI/other providers have been converted into latent-reasoning models.

## API

- `GET /api/neuralese/status` — authenticated compiler, adapter and safety status.
- `POST /api/neuralese/relay` — authenticated relay. JSON body:
  ```json
  {
    "senderAgent": "Researcher",
    "recipientAgent": "Analyst",
    "adapterId": "shared-adapter-v1",
    "taskId": "task-id",
    "approved": true,
    "vector": [0.1, 0.2, 0.3]
  }
  ```

The endpoint requires `NEURALESE_ADAPTER_ID=shared-adapter-v1` on the server. It validates the payload and forwards the envelope to the configured adapter endpoint; it does not execute tools or perform other external actions. Human approval is mandatory. Audit logs include sender, recipient, adapter, dimension and digest, never raw vector values. Keep vectors out of client logs and analytics.

## Runtime installation

The Neuralese compiler is an optional host runtime dependency, not an npm dependency. Install it on a Linux host with a C compiler following the official Neuralese instructions. Vercel's serverless deployment may report the compiler as unavailable unless the binary is explicitly packaged in a supported runtime. The rest of HITLER AI continues to work without it.
