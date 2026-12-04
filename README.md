# Ntsako AI — Android Voice Assistant

Ntsako AI is an Android assistant starter inspired by Siri. It supports tap-to-talk and an optional "Hey Ntsako" wake-phrase mode.

## Features
- Tap microphone to dictate a command.
- Spoken replies using Android TextToSpeech.
- Optional foreground wake listener for "Hey Ntsako".
- Time and date answers, Google/YouTube launch, and web search.
- Explicit microphone permission and a persistent notification while wake listening is active.

## Build
1. Open this repository in Android Studio.
2. Allow Gradle sync.
3. Connect an Android phone or start an emulator.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Wake phrase behaviour and Android limits
Tap-to-talk works independently. Wake listening is opt-in and starts only after the user taps **Enable Hey Ntsako** while the app is open. Android requires a microphone foreground service and a persistent notification. The service uses Android's installed speech-recognition provider and continuously restarts recognition; availability, battery use, lock-screen behaviour, and language accuracy vary by device. Android may stop or restrict microphone access, and this is not a guaranteed system-wide always-on hotword like the built-in Google Assistant.

To stop wake listening, tap **Disable wake listening** in the app or stop the service from Android's foreground-service notification/settings.

## Privacy
Audio is handled by Android's configured speech-recognition service. This app does not secretly record audio or upload recordings to a custom server. Review your device's speech service privacy terms. No AI API key is embedded in this project.

## Current scope
This is a functional starter assistant, not yet a full general-purpose AI assistant or Play Store release. Rich AI responses require a secure backend integration. Test permissions, recognition, and service behaviour on your target Android version before distributing.
