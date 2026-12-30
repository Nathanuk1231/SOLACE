# SØLACE — Android music player

A fresh Android starter project for SØLACE, built with Kotlin, Jetpack Compose and AndroidX Media3.

## What works in this build
- Dark SØLACE interface with Home, Library and Connect sections.
- Import multiple audio files from your device using Android's file picker.
- Play and pause imported local audio.
- Skip between imported tracks.
- Search your imported library.
- Favourite tracks during the current app session.
- Basic queue/list view.

## Provider integrations
Spotify, SoundCloud and YouTube Music are shown as planned connections, not working in-app streaming integrations in this version. Each provider has its own API, playback and licensing restrictions. SØLACE does not scrape streams, bypass DRM, or extract audio from YouTube. Those connections need to be implemented using each provider's permitted APIs and playback methods.

## Build an APK without Android Studio
1. Upload the contents of this ZIP to your GitHub repository `Nathanuk1231/SOLACE`.
2. Make sure the `.github/workflows/build.yml` file is included.
3. Open the repository's **Actions** tab.
4. Select **Build SØLACE APK**, then **Run workflow** (or push a commit to `main`).
5. When the workflow finishes, open the run and download the `SOLACE-debug-apk` artifact.

The workflow builds a debug APK. It is for testing and is not a Play Store release.

## Local build
Requires JDK 17 and Gradle 8.10.2:
```bash
gradle assembleDebug
```
The APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

## Project details
- Application ID: `com.solace.music`
- Minimum Android version: Android 8.0 (API 26)
- Compile SDK: 35
- Kotlin: 2.0.21
- Android Gradle Plugin: 8.8.1
- Media3: 1.5.1
