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

### Expanded coding and development toolchain

The native Terminal Engineer allowlist now includes common project toolchains for JavaScript/TypeScript (Node, npm, npx, pnpm, Yarn, Bun, Deno, TypeScript, ESLint, Prettier, Vitest, Jest and Playwright), Python (Python, pytest, Ruff, mypy, Black, uv, pip and Poetry), Go, Rust, .NET, Java/JVM, Ruby, PHP and native C/C++/Swift builds. Git remains available for repository workflows.

These are executable names, not bundled installations: availability depends on what the user has installed and exposed on the desktop PATH. Every command still requires a selected workspace and native approval, runs with `shell: false` (with the existing narrowly constrained Windows package-manager shim), has a 120-second timeout and bounded output. General-purpose shells and privilege-escalation commands are deliberately excluded. Package scripts and build tools can still modify the selected workspace, so users must review the exact command before approving it.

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

The local execution foundation uses the existing AGENTX plan/review flow, approval-gated native bridge and platform-specific desktop adapters. Browser/app automation and advanced desktop vision remain routed through the existing Freefall bridge and require its runtime to be connected.


## Cross-platform Mobius support

The floating cursor is a responsive HELIX web UI and is available wherever the HELIX web app runs. Native control is provided by the platform-specific HELIX companion, not by the browser page alone.

| Platform | In-HELIX cursor and voice | Outside-HELIX control |
| --- | --- | --- |
| Android | Responsive web cursor plus the native HELIX voice assistant and wake-word service | Optional Android Accessibility Service supports explicit home/back/recents/notifications/quick-settings, scroll and basic tap/swipe commands after the user enables it in Android Accessibility settings. It is not arbitrary app scripting or unrestricted screen control. |
| Windows | Floating cursor, voice and native desktop bridge | Native pointer, click, hold/release, scroll, keyboard and confirmed active-window close through Windows APIs. |
| macOS | Floating cursor, voice and native desktop bridge | Native pointer, click, hold/release, scroll, keyboard and confirmed close-active-window action. Uses `cliclick` for pointer actions and Swift/CoreGraphics for scrolling. Requires `cliclick`, the Swift toolchain (normally provided by Xcode Command Line Tools), and macOS Accessibility permission. |
| Linux | Floating cursor, voice and native desktop bridge | Native pointer, click, hold/release, scroll, keyboard and confirmed active-window close using `xdotool`. Requires an X11 session and `xdotool`; Wayland support depends on desktop compositor permissions and is not guaranteed. |

### Platform prerequisites and permission model

- Windows uses the built-in PowerShell/User32 adapter.
- macOS requires `cliclick` on PATH, the Swift command-line tool for CoreGraphics scroll events, and the user to grant HELIX Accessibility permission in System Settings → Privacy & Security → Accessibility.
- Linux requires `xdotool` on PATH and an X11-compatible desktop session.
- Android outside-app gestures require the user to enable **Settings → Accessibility → Helix Mobius Control**. Android restricts arbitrary background touch injection and the service intentionally exposes only the explicit actions listed above.
- The web floating cursor remains available on Android, Windows, macOS and Linux browsers. Arbitrary external desktop control requires the corresponding installed native HELIX app; browser-only sessions are limited to HELIX itself.
- Native actions remain subject to the existing HELIX authentication, approval and operating-system permission boundaries. Unsupported platform actions return an error rather than reporting a false success.

## AGENTX and Quality Engineer verification

Engineering-intent requests are detected with word-boundary matching and receive an AGENTX plan before Mobius generates an executable tool plan. The existing AGENTX remains the orchestration authority; Mobius does not create a second agent council.

After approved operations finish, the authenticated `/api/mobius/plan` with `mode: review` endpoint invokes the dedicated Quality Engineer. It audits only the recorded tool results. A code change is not marked verified unless an actual test, build, lint, or type-check command has a successful exit code. Failed or cancelled operations force a `needs_attention` decision even if the model's proposed review says otherwise.

The review endpoint is available through both the Vercel serverless API and the Express backend. Its requests require Firebase authentication and are size-limited.


## Android Chrome behavior

Chrome for Android cannot load this desktop Manifest V3 extension. The HELIX website detects Android Chrome and presents Android Companion Mode instead of showing an extension-install failure. The floating cursor and HELIX conversation remain available in-page; opening a supported website uses the browser's normal new-tab behavior. Cross-app Android actions require the separately installed HELIX Android app and the user's explicit enablement of **Settings → Accessibility → Helix Mobius Control**. A web tab must never report that the native companion is connected unless a real authenticated native bridge is present.

## Mobius browser extension

The initial Chrome/Edge Manifest V3 bridge lives in `extensions/mobius/`. Load it unpacked from Chrome or Edge extensions in Developer mode, then grant optional site access individually from the extension popup on each target site. The bridge is connected to the HELIX production origin and local Vite development origins. Browser actions supported in this release are opening HTTP(S) links in a new tab, moving the visible cursor, scrolling, clicking visible labelled buttons/links, and typing into a focused field without submitting it.

The extension does not access or transmit cookies, passwords or full page contents. It inspects visible control labels to find a requested click target and reads/updates only the currently focused input when the user asks it to type; that field content is not sent to HELIX or an external service. It blocks high-impact button labels and never submits forms. Every site requires a separate user-granted optional host permission. Chrome/Edge are the first supported extension targets; Firefox and Safari require separate browser-specific packages. Native desktop and Android control remain provided by the existing platform bridges and cannot be replaced by a browser extension.
