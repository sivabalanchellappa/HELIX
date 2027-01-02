# HELIX Mobius — independent engine architecture

Mobius is a HELIX-owned computer-use system. It does not depend on NVIDIA Nova or NVIDIA NOCA. External tools and research may inform design choices, but the runtime, permission model, agent coordination and user experience belong to HELIX.

## Runtime pipeline

1. **Perception** — capture only the screen/window context the user authorizes; redact password fields and configured sensitive regions before model processing.
2. **Understanding** — convert visual observations and user intent into a structured, typed state description.
3. **Planning** — ask the configured HELIX model router for a bounded action plan. AGENTX can coordinate planning and review; the Five-AI Council can critique high-impact plans without gaining direct device privileges.
4. **Policy gate** — evaluate the action against user permissions, target scope, risk class and current session grants. Sensitive operations require a native desktop approval.
5. **Execution** — dispatch approved actions through platform-specific adapters. Project commands should run in the Private Locker, not in the unrestricted host shell.
6. **Verification** — observe the result, compare it with the intended postcondition, and stop or request help when verification fails.
7. **Audit** — record task ID, policy decision, approved capabilities, timestamps, action summaries and outcome. Do not store secrets, raw passwords or full screen recordings by default.

## Private Locker

The initial implementation adds a Docker-backed execution container for selected project workspaces. Network is disabled, root filesystem is read-only, capabilities are dropped, privilege escalation is disabled, resources are capped, and the selected workspace is mounted read-only unless a separate write grant is approved. The container receives no browser profiles, home directory, SSH keys, cloud credentials or AI provider secrets.

The Locker is an execution boundary, not a replacement for operating-system security. Docker daemon access remains privileged; keep Docker patched and never mount the daemon socket into the task container.

## Platform adapters

- Windows: retain the current native pointer/keyboard adapter and progressively add window-scoped access and explicit accessibility permissions.
- macOS: use Accessibility and Screen Recording permissions with visible, revocable grants.
- Linux: support X11 first and add Wayland through desktop portals rather than bypassing compositor security.
- Android: companion UI only until a separately authenticated, per-device relay and Android permission model are implemented. No unrestricted remote control is implied.

## Android companion hand-off (initial)
 
The Android app registers the `helix://mobius/action` deep link. The website may request only a fixed allowlist of device actions; the app validates the scheme, host, path, action name and request ID, requires a signed-in HELIX session, and presents a native approval dialog before calling the user-enabled Accessibility service. If Accessibility is not enabled, the app opens Android Accessibility Settings and does not execute the pending action. The user must retry after enabling it.
 
This is a foreground, user-approved request hand-off, not a persistent browser-to-app socket or background remote-control channel. Initial browser integration routes scroll-up/down requests only. Cross-app automation, arbitrary touch coordinates, text entry, screen capture, remote execution and unattended actions remain unsupported. The app must be installed, signed in and explicitly granted Accessibility access. Each action requires approval.
 
## Provider and architecture boundaries

Mobius uses HELIX's existing model/provider routing. Provider credentials remain in the trusted HELIX host/backend and are never mounted into the Locker. AGENTX remains the planner/supervisor; Five-AI Council remains an advisory review layer. Mobius owns the policy gate and execution permissions. No provider or council agent can silently grant itself desktop access.

## Delivery stages

- Stage 1: private Docker Locker, approval gate, workspace-only mount, basic command allowlist and mocked tests.
- Stage 2: structured action schema, risk policy, screen redaction and task audit.
- Stage 3: verified Windows/macOS/Linux adapters and user-visible pause/stop controls.
- Stage 4: AGENTX orchestration, provider-aware task planning and council review.
- Stage 5: authenticated Android companion relay with per-device authorization and revocation.

The current branch implements Stage 1 foundations. It does not claim full cross-platform autonomous computer use or production readiness.
