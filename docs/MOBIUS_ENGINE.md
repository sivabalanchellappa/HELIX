# Mobius Personal Assistant & Engineering Foundation

Mobius is the personal-assistant and engineering execution layer inside HELIX. It uses the existing HELIX sign-in, AI provider routing, AGENTX planner/specialists/reviewer, Five-AI Council, local Qwen and Freefall bridge. It is not a separate assistant or a replacement for those systems.

## Experience

- Voice input and spoken replies remain in `src/components/MobiusControl.jsx`.
- Voice requests now use the authenticated `/api/mobius/plan` endpoint. Engineering requests are informed by the existing AGENTX plan; Mobius returns a normal reply, a clarification request, or a validated list of local tool actions.
- After each approved action batch, Mobius can re-plan from the actual tool results for up to three follow-up rounds. This supports read → edit → test workflows without pretending unseen files were modified.
- Mobius displays an action plan and requires an explicit user approval before execution. Each sensitive local operation then receives its own native operating-system confirmation.
- The Mobius engineering panel is mounted below the voice interface.
- The original supplied Mobius MP4 is the visual reference for the energy-core/orbit treatment. The uploaded file is a 15.4-second video-only asset; it has no audio track and therefore is not a source for speech recognition or voice synthesis.
- The MP4 itself must be copied into the repository's public asset directory before it can be served by the deployed web app. Do not replace the source with a generated substitute.

## Engineering capabilities

| Engineer | Foundation |
| --- | --- |
| AI Development Engineer | Uses AGENTX/AI provider routing to plan code generation, debugging, refactoring and migration tasks. |
| Terminal Engineer | Local commands run from a user-selected workspace, without a shell, from an executable allowlist, with a native approval dialog and timeout. |
| File Engineer | Lists, reads, creates, edits and deletes files within the selected workspace. Writes and deletions require native approval. |
| Desktop Engineer | Uses the existing native pointer/keyboard bridge and an allowlisted application launcher. App launches require native approval. |
| Engineering Agent | AGENTX coordinates plans and specialist outputs; Mobius provides the local tool surface. |
| Quality Engineer | Runs approved project test/build commands and reports exit status, stdout and stderr. |

## Security boundaries

- Electron IPC accepts calls only from the configured HELIX origin.
- File and terminal operations require an explicitly selected workspace.
- Absolute paths, path traversal and symlink escapes are blocked.
- File reads are capped at 2 MB; file writes are capped at 2 MB.
- Terminal commands use `spawn(..., { shell: false })`, an executable allowlist, a 120-second timeout and output caps.
- File writes, file/directory deletions, terminal commands and application launches show a native approval dialog.
- URL opening accepts HTTP(S) only.
- The engine does not expose arbitrary remote shell access and does not bypass Freefall's own safety controls.

## Current foundation versus future work

This change establishes the local execution foundation and desktop bridge. Full natural-language tool planning/execution still needs a structured AGENTX tool-call contract, task ledger, cancellation, streaming progress, quality-review loop and cross-platform native adapters. Browser/app automation and advanced desktop vision remain routed through the existing Freefall bridge and require its runtime to be connected.


## AGENTX and Quality Engineer verification

Engineering-intent requests are detected with word-boundary matching and receive an AGENTX plan before Mobius generates an executable tool plan. The existing AGENTX remains the orchestration authority; Mobius does not create a second agent council.

After approved operations finish, the authenticated `/api/mobius/plan` with `mode: review` endpoint invokes the dedicated Quality Engineer. It audits only the recorded tool results. A code change is not marked verified unless an actual test, build, lint, or type-check command has a successful exit code. Failed or cancelled operations force a `needs_attention` decision even if the model's proposed review says otherwise.

The review endpoint is available through both the Vercel serverless API and the Express backend. Its requests require Firebase authentication and are size-limited.


## Persistent task memory and hands-free voice

- Every natural-language task is written to the signed-in user's `users/{uid}/mobiusTasks/{taskId}` collection with a minimal prompt, title, status, reply, timestamps and client platform.
- Firestore rules restrict list/read/create/update/delete to the owning Firebase UID and validate field sizes and task states. The browser keeps a per-user localStorage fallback when cloud persistence is unavailable; it is not shared across devices until Firestore rules are deployed.
- The Mobius view shows recent tasks and allows the user to delete individual history entries.
- Hands-free mode is explicit opt-in. While enabled, Mobius listens in the foreground and only submits a command after hearing the wake phrase “Hey Mobius” (also accepts “Okay Mobius” and “Hello Mobius”). The user can turn it off at any time; microphone activity is shown in the UI.
- Speech recognition uses the browser/system Web Speech implementation. Browser support, microphone permission and background execution limits still apply; this is not a hidden always-on operating-system service.

## Cross-platform native control

- Windows retains the existing PowerShell/User32 adapter.
- Linux adds an optional `xdotool` adapter for pointer movement, clicks, scroll, key presses and close-window requests.
- macOS adds an optional `cliclick` adapter for pointer movement and clicks, plus System Events for keyboard and close-window requests. macOS accessibility permissions and the `cliclick` utility are required.
- Unsupported operations return explicit errors rather than claiming success. macOS scroll and pointer hold/release are not implemented in this adapter yet.
- Native controls continue to require an authenticated HELIX renderer origin and a native confirmation for closing the active window. File, terminal and application operations retain their existing workspace restrictions and per-action confirmations.
