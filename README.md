
<div align="center">

# 🎙️ VoiceCraft

### Offline Speech-to-Text & Audio Converter for Android

**Your voice. Your device. Your privacy.**

Convert audio into accurate transcripts with word-level timestamps, record live conversations, and convert audio formats — entirely on your Android device.

<br/>

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Vosk](https://img.shields.io/badge/ASR-Vosk_Offline-orange?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-yellow?style=for-the-badge)

<br/>

[📥 Download APK](../../releases) ·
[🐛 Report a Bug](../../issues) ·
[💡 Request a Feature](../../issues)

<br/>

**100% Offline · No API Keys · No Subscriptions · Privacy First**

</div>

---

## 📖 About VoiceCraft

**VoiceCraft** is an offline-first Android application designed to make speech recognition and audio processing accessible, fast, and private.

Powered by the **Vosk Speech Recognition Engine**, VoiceCraft processes audio directly on your device without relying on cloud services or external APIs.

Whether you want to transcribe an audio recording, capture live conversations, extract word-level timestamps, or convert audio formats, VoiceCraft brings everything together in one application.

### Why VoiceCraft?

- 🔒 **Privacy First:** Your audio stays on your device.
- 📴 **Works Offline:** No internet connection required after downloading the language model.
- ⚡ **Fast Processing:** Uses native Android media APIs for audio processing.
- 📝 **Precise Transcription:** Generate transcripts with word-level timestamps.
- 💸 **Completely Free:** No subscriptions, API keys, or cloud processing costs.

---

## ✨ Features

### 1. 📄 Audio File Transcription

Turn existing audio recordings into readable, timestamped transcripts.

- Import audio files directly from your device.
- Select the appropriate language model.
- Perform speech recognition completely offline.
- Generate phrase-level and word-level timestamps.
- Export transcripts in multiple formats.

**Supported Input Formats**

`MP3` `WAV` `M4A` `AAC` `OGG` `FLAC`

**Export Formats**

| Format | Description |
|:---|:---|
| `.srt` | Subtitle files with phrase-level timestamps |
| `.srt` | Word-level timestamped subtitles |
| `.txt` | Plain text transcript |
| `.json` | Structured transcription data |

### 2. 🎤 Live Voice Recording

Capture and transcribe speech in real time.

- Record audio directly through your microphone.
- View partial transcription results instantly.
- Display confirmed words as speech progresses.
- Save recordings locally as WAV files.
- Export the generated transcript.

**Output Formats**

`WAV` `SRT` `TXT` `JSON`

### 3. 🔄 Audio Converter

Convert audio files into commonly used formats without relying on external services.

- Native Android audio decoding and encoding.
- On-device audio conversion.
- PCM-based WAV output.
- AAC encoding for M4A files.
- Opus encoding for OGG files on supported Android versions.

**Supported Output Formats**

| Format | Encoding | Compatibility |
|:---|:---|:---|
| WAV | PCM | Android 8.0+ |
| M4A | AAC | Android 8.0+ |
| OGG | Opus | Android 10+ |

---

## 🧠 How It Works

VoiceCraft uses Android's native audio processing capabilities alongside the Vosk offline speech recognition engine.

### Audio Processing Pipeline

```mermaid
flowchart TD
    A["🎵 Audio File / 🎤 Microphone"]

    A --> B["Audio Input Processing"]

    B --> C["MediaExtractor / MediaCodec"]
    B --> D["AudioRecord"]

    C --> E["16 kHz Mono PCM"]
    D --> E

    E --> F["Vosk Offline ASR Engine"]

    F --> G["Speech Recognition Results"]

    G --> H["Word-Level Timestamps"]

    H --> I["SRT / TXT / JSON"]

    C --> J["Audio Converter"]
    J --> K["WAV / M4A / OGG"]

    style F fill:#243b55,color:#fff,stroke:#4285f4
    style I fill:#1b4332,color:#fff,stroke:#2d6a4f
    style K fill:#1b4332,color:#fff,stroke:#2d6a4f
```

### Speech Recognition Workflow

1. Audio is imported or captured through the microphone.
2. Audio is decoded and converted into the required PCM format.
3. The Vosk engine processes the audio locally.
4. Recognition results are collected with timestamps.
5. Transcription data is exported into the selected format.

---

## 🛠️ Technology Stack

VoiceCraft is built using modern Android development technologies.

| Technology | Purpose |
|:---|:---|
| Kotlin 2.0 | Primary programming language |
| Jetpack Compose | Modern declarative UI |
| Material 3 | UI components and design system |
| Vosk Android | Offline speech recognition |
| AudioRecord | Live microphone recording |
| MediaExtractor | Audio file extraction |
| MediaCodec | Audio decoding and encoding |
| MediaMuxer | Audio container generation |
| GitHub Actions | Automated CI builds |

---

## 📱 Installation

### Download the APK

1. Visit the [VoiceCraft Releases](../../releases) page.
2. Download the latest APK.
3. Open the downloaded APK on your Android device.
4. Allow installation from unknown sources if prompted.
5. Install and launch VoiceCraft.

**System Requirements**

| Requirement | Minimum |
|:---|:---|
| Android Version | Android 8.0 (API 26) |
| Internet | Required for initial model download |
| Storage | Sufficient space for the application and language model |
| Microphone | Required for live recording |

> **Note:** Download the required speech recognition model before using offline transcription. Once cached, transcription can work without an internet connection.

---

## 👨‍💻 Build from Source

Want to explore the code or build VoiceCraft yourself?

### Prerequisites

- Android Studio
- JDK 17
- Android SDK 35
- Android device or emulator

### 1. Clone the Repository

```bash
git clone https://github.com/USERNAME/VoiceCraft.git
```

### 2. Navigate to the Project

```bash
cd VoiceCraft
```

### 3. Build the Debug APK

```bash
./gradlew assembleDebug
```

On Windows:

```bash
gradlew.bat assembleDebug
```

### 4. Locate the APK

After a successful build, find the generated APK at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## ⚙️ Continuous Integration

VoiceCraft uses **GitHub Actions** to automate the Android build process.

The CI workflow:

- Sets up the required Java environment.
- Configures the Android build environment.
- Builds the application using Gradle.
- Produces an APK artifact.

Workflow configuration:

```text
.github/workflows/build.yml
```

---

## 🔐 Privacy & Security

Privacy is a core principle behind VoiceCraft.

- Audio transcription is performed locally using Vosk.
- No cloud-based speech recognition APIs are required.
- No external API keys are needed.
- Audio files are processed on-device.
- Internet access is only needed when downloading the required language model.

**Your recordings remain yours.**

---

## 🙏 Credits & Acknowledgements

VoiceCraft is made possible by the following open-source technologies:

- **[Vosk](https://alphacephei.com/vosk/)** — Offline speech recognition toolkit. Licensed under Apache License 2.0.
- **[Kotlin](https://kotlinlang.org/)** — Modern programming language for Android development.
- **[Jetpack Compose](https://developer.android.com/compose)** — Modern Android UI toolkit.
- **[AndroidX](https://developer.android.com/jetpack/androidx)** — Android development libraries.

---

## 📜 License

VoiceCraft is released under the **MIT License**.

You are free to use, modify, and distribute this project under the terms of the license.

See the [LICENSE](LICENSE) file for details.

---

<div align="center">

### 🎙️ VoiceCraft

**Speech recognition without boundaries.**

Built with ❤️ using Kotlin and Jetpack Compose.

[⬇️ Get VoiceCraft](../../releases) · [⭐ Star this Repository](../../)

</div>
