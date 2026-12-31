# TinyFlow (v1.1)

Offline, Wispr Flow–style Android voice dictation app & local meeting notes transcriber powered by **Telegram's TinyASR** (quantized INT4 Zipformer + Silero VAD + `tinypar`).

## Download APK (Direct Install)
- **Latest Test Build (v1.1 — Play Protect–friendly):** [Download `TinyFlow-v1-debug.apk`](https://github.com/airstashed/TinyFlow/releases/latest/download/TinyFlow-v1-debug.apk)
- **All Releases:** https://github.com/airstashed/TinyFlow/releases

> **Why v1.1 installs cleanly with Google Play Protect ON:** v1.1 removes `BIND_ACCESSIBILITY_SERVICE` and uses a dedicated **TinyFlow Voice Keyboard (`InputMethodService`)** plus the **Floating Bubble (Copy & Save to Notes)** instead—no more Play Protect fraud-protection hard block in India!

## What's New in v1.1
- **Play Protect–friendly Voice Keyboard (`TinyFlow Voice Keyboard`):** Works inside *every* app (WhatsApp, Gmail, Teams chat, Notes, Chrome, and even banking/UPI apps) by switching keyboards and tapping **Tap to Speak**.
- **Local Meeting Notes History (`Notes` tab):** Auto-saves every dictation, keyboard entry, floating bubble transcript, and imported audio transcript privately on-device with search, inline editing, word count, copy, share, and **Markdown (`.md`) export**.
- **Offline Audio File Transcriber:** Pick any saved recording (`.wav`, `.m4a`, `.mp3`, `.aac`, `.ogg`, `.mp4`, etc.) from the **Notes** tab and transcribe it offline via TinyASR's bounded sliding-window `tinyasr_file_*` API (~2–3 MiB RAM even for hour-long meetings).
- **Floating Dictation Bubble (Copy & Save):** Draggable edge-snapping overlay with live streaming preview pill; copies finalized text to clipboard and saves it straight to Notes.

## Features
- **Offline English Bundled + On-Demand 75-Language Downloader:** Bundles `en-ru-uk.tzf`, `silero_vad.onnx`, and `tinypar.tpar` offline in the APK, plus an on-demand downloader for all 37 TinyASR packs (~30–38 MB each) from Hugging Face (`TelegramMessenger/TinyASR`).
- **Smart Cleanup (Offline Post-Processing):** Filler removal (`um`, `uh`, `erm`, `hmm`, stutters), spoken punctuation (`comma`, `period`, `question mark`, `new line`, `new paragraph`), self-corrections (`actually`, `no wait`, `scratch that`), and auto-capitalization.
- **Native TinyASR Rust + JNI Engine:** Prebuilt for `arm64-v8a` and `x86_64` with Android big-core pinning and 16 KB ELF page alignment.

## Notes on Teams / Google Meet / Calls on Android
- Android OS blocks third-party apps from capturing the other caller's audio stream (`USAGE_VOICE_COMMUNICATION` / phone call audio).
- **Best ways to use TinyFlow for meetings on Android:**
  1. **In-person meetings:** Put your phone on the table and record/dictate into TinyFlow.
  2. **Recorded meetings:** Export/save the meeting audio (`.mp4`/`.m4a`/`.mp3`) and tap **Transcribe File** in the **Notes** tab.
  3. **Teams/Meet/WhatsApp chat:** Use **TinyFlow Voice Keyboard** to dictate messages cleanly offline.

## Build Instructions
```bash
gradle testDebugUnitTest assembleDebug
```
*(Prebuilt `libtinyasr.a` libraries are already included—no Rust toolchain required to build the APK.)*

## License & Attribution
- TinyASR (`github.com/dkaraush/tinyasr` / `TelegramMessenger/TinyASR`): **Apache License 2.0**
- Silero VAD: **MIT License**
