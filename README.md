<div align="center">
  <img src="docs/assets/walkman-banner.svg" alt="Walkman — Retro-Futuristic Audiophile Music Player by FCGRE" width="100%" />

  <h3>Retro-Futuristic Audiophile Music Player for Android</h3>

  <p>
    Custom <strong>32-bit Float DSP</strong> &middot; <strong>Chronos</strong> Speed Engine &middot; Instant Library Cache &middot; Native <strong>FLAC / CUE / LRC</strong>
  </p>

  <p>
    <img src="https://img.shields.io/badge/v1.1.0-FFB347?style=flat-square&label=Release&labelColor=1A0E12" alt="Release v1.1.0" />
    <img src="https://img.shields.io/badge/Android%207.0%2B-FF2A3B?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin%202.5-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.5" />
    <img src="https://img.shields.io/badge/Compose%20M3-FF7A18?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  </p>
  <p>
    <img src="https://img.shields.io/badge/32--Bit%20Float%20DSP-E63946?style=flat-square" alt="32-Bit Float DSP" />
    <img src="https://img.shields.io/badge/V8A%20%26%20V7A%20APKs-FFB347?style=flat-square&labelColor=1A0E12" alt="Standalone APKs" />
    <img src="https://img.shields.io/badge/MIT-2EA043?style=flat-square&label=License" alt="MIT License" />
  </p>

  <p>
    <a href="#-download"><strong>Download</strong></a> &middot;
    <a href="#-highlights"><strong>Highlights</strong></a> &middot;
    <a href="#-dsp-pipeline"><strong>DSP</strong></a> &middot;
    <a href="#-build--release"><strong>Build</strong></a>
  </p>
</div>

---

## 📦 Download

Signed standalone `.apk` builds are published automatically in **Releases** (direct install — not `.apks`):

| ABI | Build & Device Fit |
| :--- | :--- |
| **arm64-v8a** | `Walkman-v*-arm64-v8a.apk`<br />**Recommended** — Modern 64-bit phones & tablets |
| **armeabi-v7a** | `Walkman-v*-armeabi-v7a.apk`<br />Legacy 32-bit Android devices |

> Every release includes `SHA256SUMS.txt` for quick checksum verification.

---

## ⚡ Highlights

### 🎛️ 32-Bit Float DSP Core
- **Standard Neutral Default EQ:** Ships tuned on a clean, flat **STANDARD** reference curve — switch anytime to *Night City*, *Katana Sub*, *Replaced 84*, *Chrome Club*, or *Vocal Clarity*.
- **10-Band Biquad + 5-Band AutoEQ:** Zero-click gain staging, `.txt` AutoEQ import, and **Pure Direct** bit-perfect bypass.
- **Analog Stage & Protection:** Stereo width, tape saturation, headphone crossfeed, channel balance, mono downmix, soft-clip limiter, and MP3 ISP guard.

### ⏱️ Chronos Speed & Pitch Engine
- **Custom Precision Tempo (`0.25x` – `2.50x`):** Pick speed via presets, `±0.05x` steppers, slider, or exact numeric input, plus independent pitch shift (`0.50x` – `2.00x`).
- **Live Chronos Visuals:** Activating custom speed or pitch triggers orbiting crimson/cyan Chronos time-warp rings, temporal CRT sweep modulation, a live chronometer oscilloscope, and speed-reactive cassette reels.

### 📼 Kinetic Walkman Transport & HUD
- **Animated Play / Pause Transport:** Spring-morphed Play ↔ Pause blades, chamfered shockwave pulse, tactile press recoil, deck engagement flash, and inertia-driven tape reels.
- **Real-Time Telemetry:** 32-band FFT spectrum analyzer with peak hold, dual stereo VU meters, PCM waveform scrubber with A-B loop & bookmarks, CRT oscilloscope, Car HUD, and synced `.lrc` lyrics.
- **System Controls & Cover Art:** Media notification with direct **Shuffle** & **Repeat** buttons, cassette home widget, and multi-resolution Walkman fallback cover art.

### 💿 Instant Vault & Full Metadata Editor
- **Zero-Wait Cold Start + Silent Auto-Rescan:** Loads cached tracks in milliseconds on startup so playback works immediately, then silently scans in the background for new or removed files.
- **Rich Track Metadata & Cover Editor:** Edit **Title**, **Artist**, **Album**, **Album Artist**, **Genre** (with quick chips), **Year**, **Track #**, **Composer**, **Notes**, and **Cover Art** (via zero-permission Android Photo Picker) with instant sync across Deck, Vault, Widget, and Notification.
- **Native Parsers:** Built-in FLAC header inspector, `.cue` sheet splitter, and multi-format Media3 ExoPlayer engine (FLAC, WAV, ALAC, MP3, OPUS, AAC, OGG).

### ⚙️ Hardware Scaling & CyberHaptics
- **Adaptive Tiers:** Automatic or manual `ULTRA`, `BALANCED`, and `ECO` profiles scale FFT density and DSP budgets cleanly.
- **4-Stage Hardware Haptics:** Calibrated Android tactile primitives with live test pads and per-output Auto-EQ routing (USB DAC, Wired, Bluetooth, Speaker).

---

## 🔊 DSP Pipeline

<div align="center">
  <img src="docs/assets/dsp-pipeline.svg" alt="Walkman 32-Bit Float Audio DSP Signal Pipeline" width="100%" />
</div>

---

## 🛠️ Build & Release

<details>
<summary><strong>📌 Versioning Policy (SemVer)</strong></summary>
<br />

Walkman follows `vMAJOR.MINOR.PATCH` with deterministic Android `versionCode` mapping:

```text
versionName = MAJOR.MINOR.PATCH
versionCode = MAJOR * 10000 + MINOR * 100 + PATCH
# Example: v1.1.0 -> versionCode 10100
```

- **MAJOR:** Breaking architecture or storage changes (`2.0.0`)
- **MINOR:** New features or DSP/UI upgrades (`1.1.0`)
- **PATCH:** Bug fixes, polish, and dependency updates (`1.1.1`)

See [CHANGELOG.md](CHANGELOG.md) for full release notes.

</details>

<details>
<summary><strong>💻 Local Gradle Commands (JDK 21 · SDK 37 · Gradle 9.9.3)</strong></summary>
<br />

```bash
# Debug build
./gradlew :app:assembleDebug

# Standalone V8A & V7A Debug APKs
./gradlew :app:assembleDebug -PenableAbiSplits=true

# Standalone V8A & V7A Signed Release APKs
./gradlew :app:assembleRelease -PenableAbiSplits=true

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```

</details>

<details>
<summary><strong>🚀 Automated GitHub Actions & Signing Secrets</strong></summary>
<br />

- **CI (`.github/workflows/ci.yml`):** Runs unit tests and uploads separate `arm64-v8a` & `armeabi-v7a` debug APKs on every push/PR.
- **Release (`.github/workflows/release-apk.yml`):** Publishes signed standalone V8A & V7A APKs + `SHA256SUMS.txt` on `v*` tags or manual trigger.

Optional persistent release signing secrets (**Settings → Secrets → Actions**):

| Secret | Purpose |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64 `.jks` / `.p12` keystore (`upload` alias) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for `upload` |

</details>

<details>
<summary><strong>🗂️ Project Architecture & Stack</strong></summary>
<br />

```text
com.example/
├── audio/      32-bit DSP, Biquad EQ, FFT, Media3 Service, BitmapLoader
├── data/       FLAC/CUE/LRC parsers, Waveform, TrackIndexCache, DataStore
├── model/      Track, Metadata Override, DSP Config, Presets
├── ui/
│   ├── components/  Transport & Chronos FX, HUD, Speed & Tag Dialogs
│   ├── screens/     Deck, Vault, DSP Console, Queue, Settings, Scope, Car HUD
│   └── theme/       Crimson & Amber Material 3 design system
├── util/       HardwareProfile (ULTRA / BALANCED / ECO)
├── viewmodel/  StateFlow Deck, Auto-Reconnect MediaController, Queue Window
└── widget/     Mechanical Cassette AppWidget
```

**Core Stack:** Kotlin 2.5 · Jetpack Compose (Material 3) · AndroidX Media3 · DataStore · Coil · Robolectric

</details>

---

<div align="center">
  <p>
    <a href="CONTRIBUTING.md">Contributing</a> &middot;
    <a href="CHANGELOG.md">Changelog</a> &middot;
    <a href="SECURITY.md">Security</a> &middot;
    <a href="LICENSE">MIT License</a>
  </p>
  <sub><strong>WALKMAN</strong> // Engineered by <strong>FCGRE</strong></sub>
</div>
