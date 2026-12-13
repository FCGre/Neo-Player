# Changelog

All notable changes to **Walkman** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project strictly adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) (`vMAJOR.MINOR.PATCH`, with deterministic Android `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`).

## [1.1.0] - 2026-12-13

### Added
- **User-Selectable Playback Speed & Pitch Picker (`0.25x` – `2.50x`):**
  - Replaced the fixed `CHRONOS` toggle with a dedicated **SPEED** control on the Deck and DSP Core opening a precision speed picker dialog (`PlaybackSpeedDialog`).
  - Supports quick preset chips (`0.50x` – `2.00x`), `±0.05x` fine steppers, continuous precision slider, direct exact numeric entry, pitch-shift control (`0.50x` – `2.00x`), one-tap `1.00x` reset, and DataStore persistence across sessions.
- **Instant Cold-Start Library Cache & Silent Background Auto-Rescan:**
  - Hydrates the previously scanned track library immediately on launch from the local binary index cache so tracks are ready to play without waiting.
  - Automatically runs a silent background delta re-scan for newly added or removed audio files without interrupting active playback or flashing blocking scan banners.
- **Expanded Song Metadata & Persistent Cover Art Editor:**
  - Accessible directly from the main **Deck** (`EDIT TAGS` utility chip), **Audio Vault**, and **Signal Queue**.
  - Edit track **Title**, **Artist**, **Album**, pick custom cover art via the zero-permission Android Photo Picker (`PickVisualMedia`), or switch back to Walkman's bespoke cassette cover (`USE WALKMAN COVER`).
  - Locally copies and downscales custom covers into persistent app storage and refreshes Deck, Vault, Queue, Home Widget, and System Media Notification metadata immediately without stopping playback.
- **Strict Semantic Versioning Convention:**
  - Established `MAJOR.MINOR.PATCH` versioning (`v1.1.0`, `versionCode = 10100`).

### Fixed
- **Play Button & MediaSession Reconnection Reliability:**
  - Added automatic `MediaController` disconnect detection, on-demand reconnection, and pending Play/Track/Skip action queuing so tapping Play works reliably on cold start, after background service teardown, at `STATE_ENDED`, or after playback errors.
  - Prevented background library scans from resetting or pausing active playback.
  - Fixed `embedded_art://` URI resolution in `WalkmanBitmapLoader` for system media notifications and lockscreen artwork.

## [1.0.0] - 2026-12-13

### Added
- **32-Bit Float DSP Audio Core (`CyberDspAudioProcessor`):**
  - 10-band parametric biquad equalizer matrix (`BiquadFilter`).
  - Pure Direct bit-exact bypass mode, Pre-Amp Gain staging, Stereo Field Width, Analog Tape Saturation, Headphone Crossfeed, and Soft-Clip Limiter.
  - Chronos time-dilation engine (independent playback speed and pitch shift).
  - MP3 Inter-Sample Peak (ISP) Guard and 4-point Hermite precision interpolation.
- **Retro-Futuristic HUD & Overlays:**
  - Crimson & amber Jetpack Compose Material 3 Deck with pixel typography, custom animated heart control, real PCM waveform scrubber, and live FFT spectrum analyzer (`RealTimeFft`) with Peak Hold and tunable sensitivity.
  - Dedicated CRT Oscilloscope overlay, minimalist Car HUD, Listening Stats overlay, Synced `.lrc` Lyrics Terminal, Tag Editor, and Bookmarks.
  - Mechanical Cassette Home Screen Widget (`widget/`), rich system media notification controls (Shuffle & Repeat), and bespoke multi-resolution fallback cover artwork across Deck, Notification, Lockscreen, Vault, Queue, Mini-Player, and Tag Editor.
- **Audiophile Vault & Parsers:**
  - Native FLAC header parser & metadata cache (`FlacHeaderParser`, `FlacMetadataCache`).
  - `.cue` sheet parser (`CueSheetParser`), `.lrc` lyrics parser (`LrcLyricsParser`), and real PCM waveform extractor (`RealWaveformExtractor`).
  - Local library scanner, codec filtering, instant search, and optional short-clip filter (`<30s`).
- **System Config, Hardware Tiers & Pro Haptics:**
  - Frosted-glass GPU backdrop blur (`Modifier.blur` on API 31+) Settings panel with **FCGRE** PCB creator plate footer.
  - Adaptive and manual Hardware Performance Tiers (`ULTRA`, `BALANCED`, `ECO`) via `HardwareProfile`.
  - Pro Haptic Feedback Engine (`CyberHaptics`) with 4 intensity levels and tactile test pads.
  - CRT scanlines toggle, Keep Screen On, headset auto-pause/auto-resume, double-tap quick seek step, hardware offload toggle, cache purge, and factory reset.
- **GitHub Packaging & Automation:**
  - Opt-in `arm64-v8a` (V8A) & `armeabi-v7a` (V7A) split APK support via `-PenableAbiSplits=true`.
  - GitHub Actions CI (`ci.yml`) and Automated Release Pipeline (`release-apk.yml`) with SHA-256 checksums (`SHA256SUMS.txt`).
