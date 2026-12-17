# Android app build and release guide

The native Android app source is included at `android-source/` (Kotlin, Jetpack Compose, Firebase Authentication/Firestore, Credential Manager Google Sign-In, and Android voice features). It is a separate native app; the Electron desktop packages do not replace it.

## Requirements

- Android Studio (current stable) with Android SDK Platform 36 and Build Tools installed
- JDK 17 (the Android module compiles with Java 17)
- Android device/emulator running Android 7.0 (API 24) or newer
- Network access for Gradle dependency resolution

## Open and run

1. Open the `android-source/` directory in Android Studio (not the repository root).
2. Allow Gradle project sync and install any prompted Android SDK components.
3. Select the `app` run configuration and an emulator/device, then press **Run**.
4. For a command-line debug build from `android-source/`:

   ```bash
   gradle :app:assembleDebug
   ```

   The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

If you use Android Studio's bundled Gradle, open the project there and run the Gradle task `:app:assembleDebug`. A Gradle wrapper is not bundled in this archive; Android Studio can import the project and configure Gradle, or you can install a compatible Gradle distribution.

## Firebase and Google Sign-In setup

The Android Firebase configuration file is `app/google-services.json`. It must belong to Firebase project `gen-lang-client-0422625744` and contain an Android app registered with package name `com.tcprivatelimited.hitlerai`.

In Firebase Console:

1. Authentication → Sign-in method: enable Google and any other providers used by the app.
2. Project settings → Your apps → Android app: register package `com.tcprivatelimited.hitlerai`.
3. Add the SHA-1 and SHA-256 fingerprints for every signing certificate used (debug and release). For local debug builds, obtain them with `gradle signingReport` from this directory.
4. Download a fresh `google-services.json` after registering fingerprints and replace `app/google-services.json`.
5. Confirm the OAuth consent screen and Google OAuth Android client are configured for the same package and SHA fingerprints.

Google sign-in will not be fully verifiable until the Firebase Console provider and matching OAuth fingerprints are configured. Never commit a production signing keystore or passwords.

## Release APK / Play Store bundle

Create a private release keystore locally and store its passwords outside source control. Configure a Gradle `signingConfig` using environment variables or an untracked `keystore.properties` file, then build:

```bash
gradle :app:assembleRelease
gradle :app:bundleRelease
```

Outputs are under `app/build/outputs/apk/release/` and `app/build/outputs/bundle/release/`. Before publishing, replace any debug signing configuration with your own release signing key, increment `versionCode`, test on physical devices, and complete Google Play app signing / store declarations. Do not distribute a debug-signed release build.

## Notes

- `minSdk` is 24 (Android 7.0); `targetSdk` and `compileSdk` are 36 as declared in `app/build.gradle.kts`.
- Android builds and signing are separate from the React/Electron build steps.
- Build outputs are not precompiled in this ZIP. They must be generated with Android SDK/Gradle on your machine or CI.
- Firebase API configuration in a client app is not a substitute for Firestore security rules. Review and deploy the included rules before production.


## Skydive phone control (optional)

The native app now declares an optional accessibility service for Skydive voice navigation. After installing the app, open **Settings → Accessibility → HITLER AI Skydive Control** and enable it only if you want system navigation commands. Android will show its standard accessibility disclosure. You can turn it off again at any time from the same screen.

Supported voice navigation commands include: “go home”, “go back”, “show recent apps”, “open notifications”, “quick settings”, “scroll up/down”, “tap center”, and “swipe up/down/left/right”. The service does not silently monitor screen content or execute arbitrary scripts. Camera-based touch gestures still require a separate on-device vision integration and are not claimed as complete by this service foundation.
