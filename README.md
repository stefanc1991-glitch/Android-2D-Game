# Android-2D-Game

A 2D game for Android, written in Kotlin with no game engine.

## Screens

- **Main menu** (`MenuScene.kt`): Play and Quit.
- **Play** (`PlayScene.kt`): placeholder gameplay, a ball that follows your finger. The Menu button or the phone's Back returns to the main menu.

## Build

Open the folder in Android Studio and press Run, or with the Android SDK installed:

```
./gradlew assembleDebug
```

The app is written to `app/build/outputs/apk/debug/app-debug.apk`. It needs Android 8.0 or newer.
