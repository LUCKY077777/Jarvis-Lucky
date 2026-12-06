# JARVIS — Hands-Free Offline Android Voice Assistant

JARVIS is a native Kotlin + Jetpack Compose + Material 3 hands-free voice assistant inspired by Google Voice Access and Iron Man's HUD. It operates 100% free with zero paid cloud APIs, zero subscriptions, and offline-first speech & wake-word processing.

---

## 1. Architecture Overview

- **UI Layer:** Jetpack Compose + Material 3 (`#050810` dark HUD, custom Canvas `JarvisCoreOrb`, real-time 24-bar audio waveform, 16 screens).
- **DI & State:** Hilt Dependency Injection, `ViewModel` + `StateFlow`, Navigation Compose (`@Serializable` type-safe routes).
- **Voice Pipeline (`com.lucky.jarvis.voice` & `services`):**
  - `JarvisAudioRecorder`: Coordinated single-microphone 16kHz Mono `AudioRecord` stream with live RMS/waveform telemetry and incoming-call conflict guarding. Audio is never saved to disk.
  - `WakeWordDetector`: Offline grammar-constrained Vosk Keyword Spotter (`com.alphacephei:vosk-android:0.3.75`) + Sherpa-ONNX Zipformer KWS runtime bridge, adaptive ambient noise floor, cooldown gating, and TTS echo suppression.
  - `SpeechRecognitionManager`: Offline Vosk streaming ASR with automatic Android `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE`) fallback when offline packs are not yet downloaded.
  - `TextToSpeechManager`: Android `TextToSpeech` using offline device voices, configurable speed/pitch/language, and `isSpeaking` feedback gating.
  - `VoiceForegroundService`: `FOREGROUND_SERVICE_MICROPHONE` service with persistent notification (`Listen`, `Pause/Resume`, `Stop`).
- **Accessibility Engine (`com.lucky.jarvis.accessibility`):**
  - `JarvisAccessibilityService`: UI tree traversal (`findNodeByText`, `findNodeById`, `findNodeByDescription`, `findEditableField`), click/long-click, text entry/editing, scrolling, `dispatchGesture` swipes, global navigation (`Back`, `Home`, `Recents`, `Notifications`), and non-blocking `TYPE_ACCESSIBILITY_OVERLAY` numbered touch badges & 3x4 grid overlays. Automatically skips password fields and user-excluded sensitive packages.
- **Command & Automation Engine (`com.lucky.jarvis.commands`, `automation`):**
  - `CommandParser`: Offline deterministic NLP supporting English, Hindi (Devanagari + romanized), Hinglish, multi-step chaining, spelled usernames (`dot`, `underscore`, digits), context follow-ups, and custom routines.
  - `InstagramAutomation`, `WhatsAppAutomation`, `YouTubeAutomation`, `BrowserAutomation`, `SystemController`, `AppLauncher`.
- **Persistence (`com.lucky.jarvis.data`):**
  - Room Database (`CustomCommandEntity`, `CommandHistoryEntity`, `AppAliasEntity`, `OfflineModelEntity`) and Jetpack DataStore Preferences.

---

## 2. Offline Speech & Wake Word Setup

### Built-In Vosk Offline Models (One-Tap In-App Download)
Open **Offline Speech Models** inside the app to download Apache-2.0 models directly into app-private storage (`filesDir/jarvis_models/`):
1. **Vosk Small English (India)** — `vosk-model-small-en-in-0.4.zip` (~36 MB, best for English + Hinglish)
2. **Vosk Small English (US)** — `vosk-model-small-en-us-0.15.zip` (~40 MB)
3. **Vosk Small Hindi** — `vosk-model-small-hi-0.22.zip` (~42 MB)

### Optional Sherpa-ONNX Zipformer KWS Setup
1. Download the **Sherpa-ONNX Zipformer KWS** pack (`sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2`) inside the **Offline Speech Models** screen.
2. To enable native Sherpa-ONNX C++/JNI decoding in addition to built-in Vosk KWS, download the matching `sherpa-onnx-*.aar` from `https://github.com/k2-fsa/sherpa-onnx/releases`, place it in `app/libs/`, and add `implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))` in `app/build.gradle.kts`.
3. JARVIS automatically generates `jarvis_keywords.txt` with configurable wake phrases:
   ```text
   HEY JARVIS :1.5 #0.25 @HEY_JARVIS
   JARVIS :1.5 #0.25 @JARVIS
   HELLO JARVIS :1.5 #0.25 @HELLO_JARVIS
   OKAY JARVIS :1.5 #0.25 @OKAY_JARVIS
   ```

---

## 3. Building & Installing (Windows / Android Studio)

1. Open the project folder in **Android Studio** (JDK 11+, Android SDK 36).
2. Let Gradle sync resolve dependencies from Google & Maven Central.
3. Connect an Android 8.0+ (API 26+) device via USB Debugging or start an emulator.
4. Build & install Debug APK:
   - In Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)** or click **Run**.
   - CLI: `gradle :app:assembleDebug` -> output at `app/build/outputs/apk/debug/app-debug.apk`.
5. Release APK:
   - Configure your upload keystore via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) or Android Studio **Build → Generate Signed Bundle / APK**, then run `gradle :app:assembleRelease`.

---

## 4. Permission Setup Guide

1. **Microphone (`RECORD_AUDIO`)**: Required for wake word and voice recognition.
2. **Accessibility Service (`JarvisAccessibilityService`)**: Go to **Android Settings → Accessibility → Installed Services → JARVIS → Enable**. Required for clicking, scrolling, typing, Instagram/WhatsApp automation, and `Show numbers` overlay.
3. **Notifications (`POST_NOTIFICATIONS`)**: Required on Android 13+ for the foreground microphone Pause/Stop notification.
4. **Modify System Settings (`WRITE_SETTINGS`)**: Optional, only needed if you want JARVIS to change screen brightness by voice.

---

## 5. Supported Voice Commands

| Category | Example Commands |
|---|---|
| **Wake Words** | `Hey Jarvis`, `Jarvis`, `Hello Jarvis`, `Okay Jarvis` |
| **Apps (EN/HI)** | `Open Instagram`, `Instagram kholo`, `WhatsApp open karo`, `Open Calculator` |
| **Instagram** | `Open Instagram, search lucky_jogi and follow him`, `Open Reels`, `Next reel`, `Open my Instagram profile` |
| **WhatsApp** | `Send a message to Rahul on WhatsApp saying I will reach in 10 minutes`, `Open Rahul's chat`, `Send this message` |
| **YouTube & Web** | `YouTube par Arijit Singh search karo`, `Play first result`, `Pause video`, `Skip forward 10 seconds`, `Search on Google for ...` |
| **Universal Screen** | `Show numbers`, `Tap number 5`, `Hide numbers`, `Show grid`, `Click Search`, `Neeche scroll karo`, `Go back`, `Home screen pe jao` |
| **Dictation** | `Start typing`, `Select all`, `Delete last word`, `Clear text`, `Stop typing` |
| **System Control** | `Volume badhao`, `Set volume to 50 percent`, `Flashlight on`, `Show battery percentage`, `Tell current time`, `Set an alarm for 7:30 am` |
| **Safety** | `Jarvis stop everything`, `Yes` / `Haan`, `Cancel` / `Nahi` |

---

## 6. Known Limitations & Troubleshooting

- **Mixed-language Hinglish:** Offline single-language acoustic models recognize Romanized Hinglish best with `Vosk Small English (India)`. Pure Devanagari Hindi works best with `Vosk Small Hindi`.
- **Background & Lock Screen:** Android 11+ restricts background activity launches and lock-screen wake-word bypasses for security. Use the persistent notification or set JARVIS as the default Assist app for quick hardware-button activation.
- **Third-Party UI Changes:** Instagram and WhatsApp frequently update layouts; JARVIS uses text/description selectors and deep-link fallbacks rather than brittle hardcoded IDs, and requires physical device verification against the installed app version.
- **Audio Conflicts:** If microphone capture fails during a phone call, JARVIS pauses automatically and resumes once the call ends.
