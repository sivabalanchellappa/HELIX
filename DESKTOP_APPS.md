# Desktop apps (Windows, macOS, Linux)

This repository now includes an Electron desktop shell. It opens the deployed Hitler AI web workspace in a native desktop window and uses the same Firebase Authentication, Firestore and Cloud Run backend as the browser app. It does not bundle private API keys or a local copy of the AI backend.

## Before packaging

1. Deploy the web app to Firebase Hosting or Google Cloud Run.
2. Confirm the deployed URL works in a browser and Firebase Authentication has that hostname in Authorized domains.
3. In `desktop/main.cjs`, update `DEFAULT_APP_URL` to the real production URL. The default currently points at the configured Firebase Hosting site; verify that hosting has been deployed before distributing installers.
4. Run `npm install` to install Electron and electron-builder.

## Build installers

Build on the target operating system for best reliability:

```bash
npm run desktop:mac    # macOS .dmg and .zip
npm run desktop:win    # Windows NSIS .exe installer
npm run desktop:linux  # Linux .AppImage
```

Artifacts are written to `release/`.

Cross-building all three platforms from one OS is not guaranteed. macOS signing/notarization requires an Apple Developer account for trusted distribution; Windows signing is recommended to reduce SmartScreen warnings. Linux AppImages should be tested on the target distributions.

## Local development of the shell

```bash
npm install
npx electron .
```

To point at a staging deployment:

```bash
# macOS/Linux
HITLER_AI_CLOUD_URL=https://YOUR-STAGING-URL npm run desktop:dir

# PowerShell
$env:HITLER_AI_CLOUD_URL='https://YOUR-STAGING-URL'; npm run desktop:dir
```

The desktop shell requires network access to the configured cloud URL. It is not an offline application. Google sign-in behavior is governed by Firebase's authorized domains and OAuth configuration.


## Skydive Windows native control

The Electron companion includes an optional Windows-only native input bridge for Skydive. The cloud page can call only the narrow allowlisted actions exposed by `desktop/preload.cjs`: normalized pointer movement, left/right/middle click, mouse hold/release for drawing, scrolling, a small key allowlist, screen dimensions, and a confirmed close-window request.

- The bridge is enabled only inside the trusted configured cloud origin.
- Renderer JavaScript receives no Node.js or shell access.
- Closing the active window always shows a native confirmation dialog.
- Camera inference remains in the browser; the cloud service receives text prompts, not camera frames.
- Native mouse control works only while the user explicitly enables it in Skydive Control.
- Build and test the Windows installer on Windows. PowerShell and the Windows user32 APIs are required.

For preview testing, set `HITLER_AI_CLOUD_URL` to the current Vercel preview URL before launching the desktop shell. The installed app defaults to the production Vercel workspace.
