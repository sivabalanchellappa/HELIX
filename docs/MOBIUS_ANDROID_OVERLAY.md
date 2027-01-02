# Mobius Android floating overlay and voice behaviour

## Android floating entry point

When the user enables **Helix Mobius Control** in Android Accessibility settings, the accessibility service displays a small draggable Mobius entry point above other apps using Android's `TYPE_ACCESSIBILITY_OVERLAY` window type. This avoids requesting the broad "display over other apps" permission.

- Drag the orb to reposition it.
- Tap it to return to HELIX.
- The orb does not tap, type, read messages, post, or perform actions in the foreground app by itself.
- Device actions remain explicit and must be approved in HELIX.
- Android and individual apps can restrict overlays or accessibility actions. Availability is not guaranteed in every protected screen or app.
- The native orb is currently a lightweight visual entry point; the website's existing Mobius artwork remains unchanged. The native asset-matching pass is still required before claiming visual parity.

## Friendly voice output

The web Mobius speech layer removes common Markdown decoration, list markers, raw URLs, and code blocks before text-to-speech. It sends a response-style hint requesting short, friendly, simple answers. The backend may ignore that hint until its plan prompt is updated; the client-side speech cleanup still applies to spoken output.

## Validation

The Android workflow now runs for pull requests that touch Android source. A successful CI build is not a substitute for testing on a physical Android device. Verify overlay visibility, drag/tap behaviour, battery restrictions, accessibility enable/disable lifecycle, and voice playback on the target device.
