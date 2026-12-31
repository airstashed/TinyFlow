# TinyFlow (v1)

Offline, Wispr Flow–style Android voice dictation app powered by **Telegram's TinyASR** (quantized INT4 Zipformer + Silero VAD + `tinypar`).

## Download APK (Direct Install)
- **Latest Test Build:** [Download `TinyFlow-v1-debug.apk`](https://github.com/airstashed/TinyFlow/releases/latest/download/TinyFlow-v1-debug.apk)
- **All Releases:** https://github.com/airstashed/TinyFlow/releases

*(Open the link on your Android phone, tap the downloaded APK, and allow **Install unknown apps** if prompted. The APK is automatically rebuilt and published by GitHub Actions on every push to `main`, keeping git history clean without committing a 63 MB binary.)*

## Features (v1)
- **Floating Dictation Bubble + Accessibility Service**: Works over any app (WhatsApp, Gmail, Notes, Chrome, etc.), snaps to screen edges, optionally auto-shows only when a text box is focused, displays a live streaming pill, and auto-inserts finalized text with clipboard paste fallback.
- **In-App Dictation Studio**: Animated mic orb reacting to live audio amplitude, real-time partial + committed streaming preview, second-pass polished transcript, raw-vs-cleaned diff toggle, Copy, Share, and Clear.
- **Offline English Bundled + On-Demand 75-Language Downloader**: Ships `en-ru-uk.tzf.gz` (English, Russian, Ukrainian), `silero_vad.onnx.gz`, and `tinypar.tpar.gz` ready offline out of the box. Download any of the other 36 TinyASR packs (~30–38 MB each) directly from Hugging Face (`TelegramMessenger/TinyASR`).
- **Smart Cleanup (Offline Post-Processing)**:
  - Filler word removal (`um`, `uh`, `erm`, `hmm`, simple word stutters)
  - Spoken punctuation (`comma`, `period`, `full stop`, `question mark`, `exclamation mark`, `colon`, `semicolon`, `new line`, `new paragraph`)
  - Self-correction rules (`at 4 pm, actually 3 pm`, `on Tuesday, no wait Wednesday`, `scratch that`)
  - Auto-capitalization repair
- **Native TinyASR Rust + JNI Engine**: Compiled for `arm64-v8a` and `x86_64` with Android big-core thread pinning, UTF-8 safe JNI string conversion, and 16 KB page-size alignment.

## Build Instructions

### 1. Rebuild TinyASR native libraries (optional — prebuilt `.a` libs are already included)
```bash
./scripts/build_tinyasr_android.sh
```

### 2. Run unit tests & build Debug APK
```bash
gradle testDebugUnitTest assembleDebug
```
The built APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

## First-Time App Setup on Android
1. Grant **Microphone access**.
2. Grant **Display over other apps** to enable the floating bubble.
3. Enable **TinyFlow Dictation Insert** under *Settings → Accessibility* for automatic text-box detection and direct insertion.
4. Toggle **Floating Dictation Bubble** on the Home tab and tap the bubble in any app!

## License & Attribution
- TinyASR (`github.com/dkaraush/tinyasr` / `TelegramMessenger/TinyASR`): **Apache License 2.0**
- Silero VAD: **MIT License**
