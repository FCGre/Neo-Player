# Changelog

All notable changes to **Walkman** are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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
