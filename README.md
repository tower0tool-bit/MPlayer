# MPlayer

A dark, Pixel-inspired local music player starter for Android.

## Build in GitHub Actions
1. Create a new **public or private** GitHub repository named `MPlayer`.
2. Upload the contents of this project to the repository root.
3. Open the **Actions** tab and allow workflows if GitHub asks.
4. Run **Build MPlayer APK** (or push to `main`).
5. Open the completed workflow run and download `MPlayer-debug-apk` under Artifacts.
6. Extract the ZIP on your Android phone and install the APK. You may need to allow installs from your browser/files app.

## Current scope
- Jetpack Compose dark purple UI.
- Android system file picker for one local audio file.
- Media3 ExoPlayer playback.
- Initial plugin API contracts (no external plugin execution yet).

## Plugin security direction
The `.mplugin` package format and catalog are not implemented yet. Before enabling third-party extensions, MPlayer should validate manifests, API compatibility, signatures/hashes, declared permissions, and isolate untrusted code. This starter deliberately does not execute imported plugin code.

## Requirements
- Android Studio / Gradle build environment, or GitHub Actions.
- JDK 17.
