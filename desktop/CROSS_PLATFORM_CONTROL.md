# Cross-platform native control

The Electron desktop shell selects the native control adapter by operating system:

- **Windows:** existing PowerShell / Win32 adapter (`native-control.cjs`).
- **macOS:** `native-control-portable.cjs`; requires the optional `cliclick` helper for pointer movement/clicks and macOS Accessibility permission for UI scripting. Screen dimensions are read with `system_profiler`. The user must grant permissions in System Settings; the app does not bypass them.
- **Linux:** requires an X11 session with `xdotool`, `xrandr`, and `wmctrl` installed. Wayland sessions may block global input automation; this adapter does not bypass compositor or portal security restrictions.

All requests still pass through Electron IPC and the trusted-origin check. Closing the active app/window requires an explicit confirmation dialog. Unsupported operations fail with a descriptive error rather than being silently simulated.

## Current limitations

This is an initial native-input adapter, not full desktop streaming. It does not yet provide a live screen/audio transport, full accessibility-tree inspection, or feature parity for every input gesture across all OSes. macOS scrolling is intentionally unavailable in this adapter. macOS/Linux packaging success does not prove real-device permission setup; those checks must be performed on physical hosts.
