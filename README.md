# VoiceCraft ASR & Audio

An offline-capable Android app built with **Kotlin** and **Jetpack Compose** for on-device speech-to-text transcription, live microphone transcription with word-level timestamps, and audio format conversion.

---

## Features

### 1. Audio File Transcription & Multi-Format Export
* Pick any device audio file (`MP3`, `WAV`, `M4A`, `AAC`, `OGG`, `FLAC`, etc.)—automatically decoded and resampled to 16 kHz mono PCM on-device.
* Select from multiple languages (**English, Spanish, French, German, Hindi, Portuguese, Russian, Chinese**).
* Tiny (~31–45 MB) **Vosk** ASR models are downloaded once on demand and cached locally for 100% offline transcription afterward.
* Export transcripts in four formats:
  * **SRT (Phrases)** — `.srt` subtitle cues grouped naturally by pauses/phrase length
  * **SRT (Word-Level)** — `.srt` with one cue per word
  * **Word Timestamps** — `.txt` with `[start --> end]` timestamps and confidence scores
  * **JSON** — `.json` containing full text, language code, word count, and word-level `{ word, start, end, confidence }` objects

### 2. Live Recording & Real-Time Transcription
* Stream microphone input directly into Vosk for live partial and confirmed text updates as you speak.
* Automatically saves the recorded audio as a `.wav` file.
* Download both the recorded `.wav` audio and the transcript (`.srt`, `.txt`, `.json`) right after stopping.

### 3. On-Device Audio Converter
* Convert `MP3`, `WAV`, `M4A`, `OGG`, `FLAC`, and other Android-supported audio files directly on your phone using native `MediaExtractor`, `MediaCodec`, and `MediaMuxer`:
  * **WAV** (Lossless 16-bit PCM)
  * **M4A** (AAC-LC)
  * **OGG** (Opus, Android 10 / API 29+)

---

## Tech Stack

* **Language & UI:** Kotlin, Jetpack Compose, Material 3
* **ASR Engine:** [Vosk Android](https://alphacephei.com/vosk/) (`com.alphacephei:vosk-android`)
* **Audio Processing:** Android `AudioRecord`, `MediaExtractor`, `MediaCodec`, `MediaMuxer`
* **Async & State:** Kotlin Coroutines, `StateFlow`, Android `ViewModel`
* **CI/CD:** GitHub Actions (`assembleDebug` APK artifact build)

---

## Project Structure

```text
app/src/main/java/com/example/voicecraft/
├── MainActivity.kt                  # App entry point
├── asr/
│   ├── VoskModelManager.kt          # Language catalog, model download & local caching
│   └── TranscriptionEngine.kt       # Offline PCM & live mic Vosk transcription
├── audio/
│   └── AudioProcessor.kt            # Audio decoding, resampling, WAV/M4A/OGG encoding
├── model/
│   └── TranscriptModels.kt          # Data models & SRT/JSON/Word-Timestamp formatters
└── ui/
    ├── MainViewModel.kt             # App state & coroutine orchestration
    └── AppScreens.kt                # Jetpack Compose 3-tab UI
