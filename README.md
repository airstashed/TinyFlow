# TinyFlow (v1.4)

Minimalist, tactile, 100% offline Android voice dictation app & meeting notes transcriber powered by **Telegram's TinyASR** (quantized INT4 Zipformer + Silero VAD + `tinypar` + `tinylid`).

## Download APK (Choose Your Flavor)
| Flavor | Direct Download | How it writes into other apps | Play Protect (India) |
|---|---|---|---|
| **TinyFlow (Safe)** | [`TinyFlow-safe-debug.apk`](https://github.com/airstashed/TinyFlow/releases/latest/download/TinyFlow-safe-debug.apk) | **Voice Keyboard** writes directly in chats · Floating overlay copies & saves | Installs cleanly with Play Protect ON |
| **TinyFlow Direct** | [`TinyFlow-direct-insert-debug.apk`](https://github.com/airstashed/TinyFlow/releases/latest/download/TinyFlow-direct-insert-debug.apk) | **Floating overlay auto-shows in text fields & writes directly into chats** via Accessibility (`ACTION_SET_TEXT` + paste fallback) | Unlock *Allow restricted settings* (Samsung/Android 13+) or install via `adb` |

- **All Releases:** https://github.com/airstashed/TinyFlow/releases

## Features (v1.4)
- **Auto-Show / Auto-Hide Floating Overlay (`directInsert`):** Pops the `48dp` squircle up automatically when you tap a text box and hides it otherwise.
- **Hold-to-Talk & Quick Settings Tile:** Long-press the floating squircle (`>320ms`) to dictate and release to commit (short tap still toggles). Add the **TinyFlow** tile to your Quick Settings shade for 1-tap toggle anywhere.
- **Offline Spoken Language Detection (`tinylid`):** Bundled `tinylid.bin` detects the spoken language across your active pack offline and seamlessly re-decodes when needed.
- **Auto-Return to Previous Keyboard:** Optionally switch right back to Gboard/Samsung Keyboard after **TinyFlow Voice Keyboard** inserts text.
- **Refined Editorial UI & 3-Primitive Logo:** Warm Alabaster / Soft Stone light theme, Obsidian Ink dark theme & overlay, single Burnt Terracotta (`#D95D39`) accent, monospace telemetry (`Words Dictated` + real `Avg Latency` in `ms`).
- **Squircle-to-Pill Floating Overlay:** Idle `48dp × 48dp` squircle (`16dp` radius) that drags & snaps to screen edges; spring-morphs into a `148dp × 48dp` pill with `×` cancel, reactive 4-bar terracotta waveform, and `✓` confirm.
- **Custom Vocabulary Biasing:** Uses TinyASR's native `tinyasr_session_set_context` to bias recognition toward uncommon names, brands, and acronyms — 100% offline.
- **Voice Snippets & Lists:** Longest-match-first trigger expansions plus auto-formatted **numbered** (`"1. apples 2. bananas"`, `"number one …"`) and **bullet** (`"bullet point milk bullet point eggs"`) lists.
- **Smart Cleanup:** Filler removal (`um`, `uh`, `erm`, `hmm`, stutters), spoken punctuation (`comma`, `period`, `question mark`, `new line`, `new paragraph`), self-corrections (`actually`, `no wait`, `scratch that`), and auto-capitalization.
- **Local Notes & Audio File Transcriber:** Date-grouped offline transcript history with search, editing, Markdown (`.md`) export, and sliding-window audio file transcription (`.wav`, `.m4a`, `.mp3`, `.aac`, `.ogg`, `.mp4`).
- **75 TinyASR Languages:** Bundled English (`en-ru-uk.tzf`) + on-demand downloader for all 37 TinyASR packs.

## Build Instructions
```bash
# Run tests and build both flavors (no Rust setup needed; prebuilt libtinyasr.a included)
gradle testSafeDebugUnitTest assembleSafeDebug assembleDirectInsertDebug
```

## License & Attribution
- TinyASR (`github.com/dkaraush/tinyasr` / `TelegramMessenger/TinyASR`): **Apache License 2.0**
- Silero VAD: **MIT License**
