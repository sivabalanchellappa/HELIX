# HITLER AI — AGENTX Architecture

## Purpose

AGENTX is the supervised multi-agent execution layer inside HITLER AI. The application name, Five-AI Council and established specialist identities remain unchanged. AGENTX adds structured task planning, specialist delegation, resumable stage execution and Supervisor quality review.

## Architecture

- **Presentation:** Existing React/Vite web workspace plus the native Android Kotlin/Jetpack Compose application.
- **Identity:** Existing Firebase Authentication. Every workflow API request requires a Firebase ID token.
- **Orchestration:** Server-side JavaScript services reuse the existing Gemini/Vertex AI provider abstraction in server/src/ai.js.
- **Persistence:** Named Firestore database, under users/{uid}/agentTasks/{taskId}. Each task contains an objective, plan, outputs, stage statuses, approval state, Supervisor review and timestamps.
- **API:** Express routes for local/Cloud Run and Vercel catch-all routes for hosted web requests.

## Agent roles

| Role | Responsibility | Expected result |
| --- | --- | --- |
| Planner / Head | Decompose the objective and establish quality criteria | Four-stage plan, risks and success criteria |
| Researcher | Organize supplied context and model knowledge | Findings, facts/assumptions/unknowns |
| Analyst | Compare alternatives and reason about trade-offs | Analysis and recommendation |
| Developer | Design a technical or operational solution | Architecture, implementation steps, illustrative code |
| Documentation | Consolidate the previous outputs | Structured final deliverable |
| Supervisor | Audit against the objective and success criteria | Score, approval decision and revision targets |

The existing Five-AI Council remains available as a distinct collaborative perspective feature. AGENTX uses task-focused roles because it is an execution workflow rather than a replacement for the Council.

## Workflow

1. A signed-in user submits an objective.
2. Planner produces a structured plan with four specialist stages.
3. The UI shows the plan, success criteria and risks. No specialist runs until the user approves.
4. Each specialist runs in a separate authenticated API request. Outputs are saved after every stage.
5. The UI can pause after the current specialist and later resume, skipping completed outputs.
6. Supervisor reviews the full output. A score of at least 80 and an explicit model approval are required for completed; otherwise the task becomes review_required.
7. The user can revise flagged stages and request a new review.

## State model

- awaiting_approval: a plan exists but has not been approved.
- running: a specialist or Supervisor request is in progress.
- paused: user paused the workflow or an agent request failed; completed outputs remain saved.
- review_required: Supervisor requested changes.
- completed: Supervisor approved the deliverable.
- failed and cancelled: reserved terminal states for later operational controls.

Agent stage states are queued, running, complete or needs_revision.

## API contract

### POST /api/agentx/plan

Request: { "prompt": "objective", "mode": "fast|balanced|deep" }

Response: { "plan": { "title", "objective", "successCriteria", "risks", "tasks" } }

### POST /api/agentx/agent

Request includes agent, objective, task, plan, priorOutputs, and mode.

Response: { "agent": "Researcher", "output": "..." }

Only the four known specialist names are accepted.

### POST /api/agentx/review

Request includes objective, plan, outputs, and mode.

Response: { "review": { "score", "decision", "summary", "issues", "revisionTargets" } }

All workflow endpoints require Authorization: Bearer <Firebase ID token>.

## Persistence model

A user-owned Firestore document contains:

- userId, title, objective, mode, status
- plan — list of specialist task definitions
- outputs — map keyed by specialist name
- agentStatuses — stage state map
- approved, activeAgent, review, error
- createdAt, updatedAt, completedAt (epoch milliseconds)

Firestore rules allow only the authenticated owner to read or mutate the user's agentTasks subcollection. The root default-deny rule remains in effect for all other paths.

## Safety and execution boundaries

The current release intentionally limits autonomous behavior to model-assisted planning and content generation. It does not claim that a source search or outside action occurred unless a separate trusted integration actually performed it. It does not run generated code, access a user's machine, alter source repositories, deploy, send emails/messages, spend money, or change external records.

Future connectors should use explicit per-action permissions, allowlists, server-side credentials, idempotency keys and audit records. Code execution should be isolated in a sandbox with resource limits and no ambient secrets. User approval should be required before any external side effect.

## Evaluation for the MCA project

Suggested evaluation measures:
- Plan completeness against a fixed task rubric.
- Accuracy and evidence/assumption separation.
- Specialist output relevance and consistency.
- Supervisor precision/recall against manually graded deliverables.
- End-to-end latency and token/cost usage.
- Resume correctness after simulated network or model failures.
- Authorization tests proving one user cannot read another user's tasks.

For repeatable academic evaluation, maintain a benchmark of multi-step tasks with expected subtasks and a manually reviewed reference rubric. Do not use a model's own score as the only measure of its quality.
