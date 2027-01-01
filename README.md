<div align="center">

# 🎙️ VoiceCraft ASR & Audio

**Offline On-Device Speech-to-Text, Live Transcription & Audio Converter for Android**

![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Vosk ASR](https://img.shields.io/badge/ASR-Vosk%20Offline-orange?style=for-the-badge)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=for-the-badge)

[Download Latest APK](../../releases) • [Report Bug](../../issues) • [Request Feature](../../issues)

</div>

---

## ✨ Overview

**VoiceCraft** brings private, on-device speech recognition and audio conversion to Android—no cloud API keys, no subscriptions, and 100% offline transcription once a tiny language model (~31–45 MB) is cached.

> **📸 App Demo:** *(Tip: Record a short screen video on your Android phone and drag-and-drop it here while editing `README.md` on GitHub to embed a live preview!)*

---

## 🚀 Key Features

| Module | What It Does | Supported Formats |
| :--- | :--- | :--- |
| 📄 **File Transcription** | Upload any audio file, select language, transcribe offline with word timestamps | **In:** MP3, WAV, M4A, AAC, OGG, FLAC<br>**Out:** `.srt` (Phrases & Word-Level), `.txt`, `.json` |
| 🎤 **Live Recording** | Real-time microphone transcription showing partial + confirmed words live | **Out:** `.wav` audio + `.srt` / `.txt` / `.json` |
| 🔄 **Audio Converter** | Fast hardware-accelerated decoding & encoding directly on-device | **Out:** WAV (PCM), M4A (AAC), OGG (Opus, Android 10+) |

---

## 🧠 How It Works

```mermaid
flowchart LR
    A["Audio File / Mic"] --> B["MediaCodec / AudioRecord"]
    B --> C["16 kHz Mono PCM"]
    C --> D["Vosk On-Device ASR"]
    D --> E["Word-Level Timestamps"]
    E --> F[".SRT / .JSON / .TXT"]
    B --> G["Audio Converter"]
    G --> H[".WAV / .M4A / .OGG"]



    📲 Installation
Go to the Releases page.
Download the latest .apk file.
Tap the downloaded APK on your Android phone (Android 8.0+) and allow installation from unknown sources if prompted.
🛠️ Tech Stack & Build
UI: Kotlin + Jetpack Compose (Material 3)
Speech Recognition: com.alphacephei:vosk-android
Audio Engine: Native Android AudioRecord, MediaExtractor, MediaCodec, MediaMuxer
Cloud CI: Builds automatically via GitHub Actions (build.yml)
To build locally, open the project in Android Studio (JDK 17, compileSdk 35, minSdk 26) and run ./gradlew assembleDebug.
🙏 Credits & Third-Party Licenses
Vosk Speech Recognition Toolkit — Licensed under the Apache License 2.0.
AndroidX & Jetpack Compose — Licensed under the Apache License 2.0.
