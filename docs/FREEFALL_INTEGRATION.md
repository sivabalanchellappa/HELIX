# Freefall integration for Skydive Control

HITLER AI connects to [Freefall](https://github.com/walidboulanouar/freefall) using Freefall's documented MCP-over-HTTP server. Freefall is a separate desktop application/agent; this repository does not vendor or fork its code.

## Desktop setup

1. Install Freefall on the computer that runs the HITLER AI Electron desktop client. Freefall currently has macOS, Windows and Linux desktop clients; Android is not a supported Freefall computer-control client.
2. Generate a private bearer token:

   ```bash
   openssl rand -hex 32
   ```

3. Start Freefall's MCP server on loopback with that token. Example for PowerShell:

   ```powershell
   $env:FREEFALL_MCP_TOKEN = "paste-your-generated-token"
   freefall mcp --http 127.0.0.1:8766
   ```

   macOS/Linux:

   ```bash
   export FREEFALL_MCP_TOKEN="paste-your-generated-token"
   freefall mcp --http 127.0.0.1:8766
   ```

4. Launch the HITLER AI Electron app from an environment that has the same token and these settings:

   ```env
   FREEFALL_MCP_URL=http://127.0.0.1:8766/mcp
   FREEFALL_MCP_TOKEN=the-same-generated-token
   ```

5. Open **Skydive Control**, wait for the Freefall status to become connected, then use **Observe screen** or **Preview task (dry-run)**.

Keep the MCP server bound to `127.0.0.1`. Do not expose port 8766 to the internet, commit the token, or put it in a `VITE_` variable. The Electron main process holds the token; it is never exposed to the React renderer. If the desktop app was already open when the environment variable was set, fully quit and relaunch it.

## Safety model

- HITLER AI only calls `freefall_run_task` with `mode: "dry-run"`. This integration does not provide an IPC method to switch to Drive or Background mode.
- Screen observation and task planning are explicit user-triggered actions.
- Freefall retains its own screen/microphone consent, safety gate, confirmations and emergency stop. Use Freefall's UI to enable any live mode after reviewing its permissions and privacy disclosure.
- Screen frames and task text are processed by the model provider configured in Freefall. Do not capture sensitive screens unless you have reviewed the provider and privacy settings.

## Platform scope

Freefall's native computer-use clients target desktop macOS, Windows and Linux (Windows/Linux are preview platforms in the upstream project). HITLER AI's existing camera hand-tracking and browser voice input remain available separately. Android does not gain operating-system mouse/keyboard control from this integration; a native Android Accessibility Service would be a separate feature and permission flow.

## Upstream project

- Repository: https://github.com/walidboulanouar/freefall
- License: MIT
- The MCP tool interface used here is `freefall_observe`, `freefall_run_task` and `freefall_stop`.
