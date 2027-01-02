# HELIX Mobius — NVIDIA NOCA hybrid integration

## Integration boundary

HELIX integrates the official NVIDIA NOCA CLI as an optional computer-use execution engine. It does not vendor or fork NVIDIA source. The existing Mobius Nebula Dust cursor, voice experience, AGENTX planning/review, Five-AI Council, provider routing, local workspace engine and Freefall adapter remain in place.

Upstream:
- NOCA: https://github.com/NVIDIA/NOCA
- Architecture: https://docs.nvidia.com/noca/docs/architecture
- NOCA CLI guide: https://github.com/NVIDIA/NOCA/blob/main/docs/cli/README.md

NOCA is experimental. It supplies a CLI, an agent runtime and target-side computer/browser/terminal controllers. The NOCA agent executes inside an NVIDIA OpenShell sandbox; it controls a separately registered target. The operator host runs the CLI, OpenShell gateway, Docker-backed sandbox runtime and model router. A sandbox is not a security boundary around effects on the target machine.

## Hybrid topology

- **Operator host:** a dedicated Linux or macOS machine running Docker, the NOCA CLI and OpenShell gateway. Keep the gateway and NOCA model router on loopback/private interfaces.
- **Targets:** separate managed Multipass VMs or BYOVM machines registered through NOCA's documented VM/SSH workflow. Register only machines whose owners have explicitly authorized computer-use access.
- **Windows:** use as a separately managed target only after the matching upstream controller/service workflow is installed and verified. The current NOCA CLI release archive list documents Linux and macOS operator binaries; do not assume a native Windows operator build.
- **Android:** HELIX Android/Chrome is a companion client, not a NOCA controller host. Android does not acquire unrestricted OS control from this integration. Remote Android task submission requires a separately deployed, authenticated operator relay; this branch does not expose the NOCA CLI or gateway directly to the public internet.
- **HELIX web:** continues to use the existing Firebase-authenticated app and AI APIs. Browser-only sessions retain their current web permissions and do not gain native computer control.

The first implementation stage wires NOCA CLI operations into the existing trusted Electron desktop main process. It provides local status, task start, task status, task events and cooperative stop. It does not create an internet-facing NOCA endpoint.

## Desktop integration

The new `desktop/noca-bridge.cjs` module:
- launches the installed `noca` executable using `spawn(..., { shell: false })`;
- uses only fixed documented CLI command shapes;
- validates sandbox names, task identifiers and task input sizes;
- requires a native Electron approval before starting or stopping a task;
- bounds command output and task runtime;
- keeps provider credentials in the operator-host process environment, never in the renderer or sandbox arguments.

Electron IPC is registered in `desktop/main.cjs` and exposed through the isolated `desktop/preload.cjs` bridge. The Mobius Engineering panel exposes NOCA status and task controls when opened in the desktop app. The web-only interface remains unchanged.

Set `NOCA_CLI_PATH` in the desktop app launch environment only when the executable is not named `noca` or is not on PATH. Do not put API keys in this variable or in renderer configuration.

## Install and provision the NOCA operator

Follow the upstream release and installation instructions. Verify the release checksum and retain NVIDIA's license notices.

1. Install Docker and confirm `docker info` succeeds.
2. Install a compatible NVIDIA NOCA CLI release and verify `noca version`.
3. Start the managed gateway with `noca gateway start`, then verify `noca gateway status`.
4. Configure an inference provider and model routes using the upstream NOCA router documentation. Provider credentials must be entered on the operator host; never paste them into HELIX task text.
5. Create/register a target, create an OpenShell sandbox and link it to the target using the exact commands from the installed NOCA release documentation.
6. Verify the target controller services, sandbox link and router connectivity before running a task.
7. Open the HELIX Electron app on the operator host, open Mobius Engineering and refresh NOCA status.

The exact upstream command sequence can change with NOCA releases. This adapter deliberately does not install NOCA, create gateways, provision VMs, create sandboxes, configure provider routes or destroy infrastructure automatically.

## Supported adapter commands

The bridge currently uses these documented CLI operations:
- `noca version`
- `noca gateway status`
- `noca sandbox list`
- `noca task start <sandbox> --task-id <id> --query <text>`
- `noca task status <sandbox> --task-id <id>`
- `noca task events <sandbox> --task-id <id> --after <sequence> --limit <count>`
- `noca task stop <sandbox> --task-id <id>`

Gateway start, sandbox creation/destruction, VM provisioning, provider configuration and router lifecycle are intentionally operator-managed and not exposed as one-click UI actions.

## Security and operational limits

- OpenShell network policy, service authentication and tool authorization are separate controls; all must be configured.
- NOCA's target controllers act in the target user's session. A sandbox does not make those target-side effects harmless.
- Never expose NOCA gateway, router or target controller ports to the public internet.
- The desktop bridge is local-only and accepts IPC only from the trusted HELIX origin.
- Starting and stopping a task require a native confirmation dialog. Task status/events are read-only.
- Task prompts and resulting artifacts may be sent to the model provider configured in NOCA. Review provider retention and data handling before use.
- HELIX's Firebase auth protects the HELIX app; it does not automatically authenticate a future remote NOCA relay.
- Remote Android/browser-to-operator task relay, live event streaming, multi-operator identity mapping, and per-user NOCA sandbox authorization remain future work and must be implemented before Android can launch NOCA tasks remotely.
- The existing local Mobius workspace engine and Freefall bridge remain separate execution paths. Do not silently route their commands into NOCA.

## Validation

Run:
```bash
npm run check
npm test
npm run build
```

The NOCA bridge tests use a fake child process and do not require Docker, OpenShell, NVIDIA credentials, or a live target. A real end-to-end check requires a supported operator host, installed NOCA CLI, running gateway/router, linked target and approved test account. No live NOCA task or production deployment is claimed by source-level tests.
