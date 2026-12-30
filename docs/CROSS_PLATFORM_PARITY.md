# HELIX cross-platform parity

## Product contract

The production web workspace at https://helix-ai.vercel.app is the visual and product reference. Keep one HELIX identity, one authenticated cloud API, and platform-specific native capabilities.

Do not replace the existing AGENTX planner/supervisor, AI Council, specialist team, provider routing, local Qwen option, Mobius, or Freefall bridge.

## Current platform architecture (verified from main)

- Web: React + Vite application in src/; authenticated requests use Firebase ID tokens and src/lib/apiBase.js.
- Cloud API: Vercel routes in api/; /api/chat, /api/council, and /api/agentx/* authenticate Firebase bearer tokens.
- Windows, Linux, macOS: Electron desktop/main.cjs loads https://helix-ai.vercel.app by default. Therefore web UI deployments automatically update the Electron-rendered workspace; native Mobius/Freefall controls remain in the desktop shell.
- Android: native Jetpack Compose app in android-source/. It authenticates with Firebase and stores workspace data in Firestore. The native app previously used Firebase AI directly for default chat, so its provider routing could differ from the web app.

## Android cloud API

Android default chat now targets the same production endpoint as the web app:

- Base URL: https://helix-ai.vercel.app
- Endpoint: POST /api/chat
- Authentication: current Firebase user's ID token in Authorization: Bearer <token>
- Request body: { messages, agent, mode, prompt }
- Response body: { answer, model }

The base URL can be overridden for a development build with the Gradle property -PhelixApiBaseUrl=https://your-preview.example. Never place provider API keys in the Android client. Per-agent custom-key configuration remains on its existing provider-specific path.

## Brand assets and UI parity

- Web's shared logo asset is public/helix-logo.jpg; the web favicon now points to this existing asset instead of the missing helix-logo.webp.
- Android launcher artwork is currently supplied by android-source/app/src/main/res/drawable-nodpi/app_logo.png through the adaptive icon resources. Compare this artwork with the web asset before replacing binary artwork.
- Electron currently renders the live web app, so its in-app logo and workspace UI come from the same web deployment. Installer-level Windows/macOS/Linux icon assets are a separate packaging task and must be generated from the approved master logo in the required platform formats.
- Preserve responsive layouts, accessibility, dark/light modes, and native capabilities. Do not replace native Android screens with a WebView as a shortcut.

## Required parity acceptance checks

1. Firebase sign-in works on web and Android with the same Firebase project and user identity.
2. A chat sent from Android reaches the production /api/chat route and uses server-side provider routing.
3. AI Council and AGENTX requests use the same authenticated cloud services and preserve approval gates.
4. Conversation and profile data use the same user-scoped Firestore schema where supported.
5. Web deployment updates Electron UI on Windows, Linux, and macOS; desktop native Mobius/Freefall bridges still work.
6. Android app screens use the web brand palette, typography, spacing, navigation hierarchy, and approved HELIX artwork while retaining Android-native interaction patterns.
7. CI builds and automated tests pass for web, Android, Windows, Linux, and macOS before release artifacts are published.