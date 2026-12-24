# Helix Flutter companion

This companion uses the same Firebase project as the supplied Android app and React web workspace.

## Configure

```bash
dart pub global activate flutterfire_cli
flutter pub get
flutterfire configure --project=gen-lang-client-0422625744
```

The included `lib/firebase_options.dart` contains the Android app values from the supplied `google-services.json`. Running FlutterFire configure is still required to generate additional platform options (iOS/macOS/web) and to confirm app registrations. The existing native Android project is retained separately in `../android-source` and is not replaced by this Flutter companion.

The Android Firebase app in the source archive is registered as `com.tcprivatelimited.hitlerai`. This Flutter companion reuses that Android registration; treat it as an alternate client build with that application ID, not as a second separately installable Android package. Register a new Firebase Android app if you want both native and Flutter APKs installed side by side.

## Shared data

`WorkspaceRepository` targets the named Firestore database already referenced by the original Android source:

`ai-studio-android-hitlerai-d5ec51c2-7788-41d2-b4d7-7d248c648e62`

It uses `/users/{uid}/conversations/{conversationId}` and its `messages` subcollection. The original `firestore.rules` remains the security source of truth. Enable Google sign-in in Firebase Authentication and configure the OAuth consent screen / SHA fingerprints as required by your Android signing key.
