# HITLER AI benchmark lab

This repository does not claim a benchmark score until a benchmark's official harness has been run and its output retained. Third-party benchmarks can have licenses, hidden test sets, provider-specific settings, and version changes. Use their official task packages and reporting rules; do not infer results from a chat demo.

## Benchmark coverage

Track the benchmark versions requested for the project:

- Vals Index v2.3 — professional work
- AA Intelligence Index v5.0.2 — general capabilities
- Terminal-Bench 4.1 — agentic coding
- FrontierCode-AA 2.0 — agentic coding
- Vals Code Migration v1.1 — code migration
- Terminal-Bench-Science 0.1 — scientific research
- Harvey Legal Agent Benchmark-AA v1.1 — multi-step legal tasks
- Julius DeepFinance — deal analysis
- Data Science internal — business data analysis

## Required protocol

1. Pin the exact benchmark version, task split, model ID, provider, reasoning effort, tool harness, system prompt, temperature, and retry policy.
2. Run every model on the same task set with the same tools and timeouts. Record per-task outcomes, not just an aggregate.
3. Keep raw request/response traces with secrets redacted, tool-call logs, test output, latency, token usage, and provider cost.
4. Prefer deterministic graders (unit tests, hidden tests, schemas, exact calculations, citation checks) over model-only judging. Use blinded human review for rubric tasks.
5. Report pass rate, confidence interval, cost per successful task, latency, timeout rate, tool success rate, and fallback rate.
6. Do not compare results across different benchmark versions or materially different harness settings as if they were the same experiment.

## Engineering strategy

- Route each task to the best available configured provider, then fall back only under a documented policy.
- Use specialist agents for research, analysis, implementation, and review; keep the supervisor responsible for acceptance.
- Give coding agents an isolated, reproducible execution sandbox and require tests to pass before accepting a patch.
- Add retrieval with source provenance for research, legal, and finance tasks.
- Add deterministic calculators and domain validators for numerical work.
- Keep human approval for external side effects and high-impact actions.
- Run regression suites on every change and publish benchmark deltas with the exact configuration.

## Provider configuration

The server supports Gemini, OpenAI Responses API, and Anthropic Messages API. Configure keys and model IDs only as server-side Vercel environment variables. In automatic mode, coding-oriented prompts prefer OpenAI, research/legal/finance prompts prefer Anthropic, and general prompts prefer Gemini; the router falls back to other configured providers when an upstream request fails.

Required environment names:

- `AI_PROVIDER=auto`
- `GEMINI_API_KEY`, optional `GEMINI_MODEL`
- `OPENAI_API_KEY` and `OPENAI_MODEL`
- `ANTHROPIC_API_KEY` and `ANTHROPIC_MODEL`

This routing policy is a starting hypothesis, not a claim that one provider is universally best. Benchmark data must determine the final routing policy.


## Run the internal smoke suite

After configuring at least one server-side provider, run:

```bash
npm run eval:smoke
```

The six deterministic checks cover exact arithmetic, CAGR calculation, JSON structure, code implementation, safe JSON parsing, and multi-step planning. The report includes per-task pass/fail and latency. This is a lightweight regression gate, not a substitute for the official benchmark suites above and not a public leaderboard score.
