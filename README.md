<div align="center">
  <img src="docs/assets/walkman-banner.svg" alt="Walkman — Retro-Futuristic Audiophile Music Player by FCGRE" width="100%" />

  <h3>Retro-Futuristic Audiophile Music Player for Android</h3>

  <p>
    Custom <strong>32-bit Float DSP</strong> &middot; <strong>6 Cyber Themes</strong> &middot; <strong>LRCLIB Synced Lyrics</strong> &middot; <strong>StandBy Desk Mode</strong> &middot; Native <strong>FLAC / CUE / M3U8</strong>
  </p>

  <p>
    <img src="https://img.shields.io/badge/v1.2.0-FCEE0A?style=flat-square&label=Release&labelColor=0D111C" alt="Release v1.2.0" />
    <img src="https://img.shields.io/badge/Android%207.0%2B-FF2A3B?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin%202.5-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.5" />
    <img src="https://img.shields.io/badge/Compose%20M3-00F0FF?style=flat-square&logo=jetpackcompose&logoColor=070910" alt="Jetpack Compose" />
  </p>
  <p>
    <img src="https://img.shields.io/badge/32--Bit%20Float%20DSP-E63946?style=flat-square" alt="32-Bit Float DSP" />
    <img src="https://img.shields.io/badge/6%20Live%20Themes-FCEE0A?style=flat-square&labelColor=0D111C" alt="6 Live Themes" />
    <img src="https://img.shields.io/badge/MIT-2EA043?style=flat-square&label=License" alt="MIT License" />
  </p>

  <p>
    <a href="#-download"><strong>Download</strong></a> &middot;
    <a href="#-screenshots"><strong>Screenshots</strong></a> &middot;
    <a href="#-themes"><strong>Themes</strong></a> &middot;
    <a href="#-highlights"><strong>Highlights</strong></a> &middot;
    <a href="#-dsp-pipeline"><strong>DSP</strong></a> &middot;
    <a href="#-build--release"><strong>Build</strong></a>
  </p>
</div>

---

## 📦 Download

Signed standalone `.apk` builds are published automatically in **[GitHub Releases](../../releases)**:

| ABI | Package & Recommended Devices |
| :--- | :--- |
| **arm64-v8a** | `Walkman-v*-arm64-v8a.apk`<br />**Recommended** — Modern 64-bit Android phones & tablets |
| **armeabi-v7a** | `Walkman-v*-armeabi-v7a.apk`<br />Legacy 32-bit Android devices |

> Every release includes `SHA256SUMS.txt` for checksum verification.

---

## 📸 Screenshots

<div align="center">
  <img src="docs/assets/screenshots-showcase.svg" alt="Walkman v1.2.0 Screenshots — Deck Ember, Deck Cyberpunk, 32-Bit DSP Console, and StandBy Desk Mode" width="100%" />
</div>

---

## 🎨 Themes

Every theme dynamically transforms the entire Deck, backdrop gradient, panels, artwork vignette, waveform, visualizers, and bottom navigation bar with zero frozen tints:

<div align="center">
  <img src="docs/assets/themes-showcase.svg" alt="Walkman v1.2.0 Themes — Replaced Ember, Cyberpunk, Katana Cyan, CRT Phosphor, AMOLED Black, Cover Neon" width="100%" />
</div>

| Theme | Tag | Visual Style |
| :--- | :---: | :--- |
| **Replaced Ember** | `EMBER` | Signature sodium-vapor orange (`#FF6A00`) & warm amber (`#FFB020`) |
| **Cyberpunk** *(New)* | `CYBER` | Iconic yellow (`#FCEE0A`) & electric cyan-blue (`#00F0FF`) on deep Night City slate |
| **Katana Cyan** | `KATANA` | Electric cyan (`#00F0FF`) & neon magenta (`#FF2E93`) rain |
| **CRT Phosphor** | `CRT` | Vintage oscilloscope green (`#39FF14`) terminal |
| **AMOLED Black** | `AMOLED` | Pure `#000000` OLED black for maximum contrast & power saving |
| **Cover Neon** | `AUTO` | Adaptive neon palette extracted live from the active track cover art |

---

## ⚡ Highlights

### 🎛️ 32-Bit Float DSP Core
- **Standard Neutral Reference EQ:** Ships tuned on a clean, flat **STANDARD** curve — switch anytime to *Night City*, *Katana Sub*, *Replaced 84*, *Chrome Club*, or *Vocal Clarity*.
- **10-Band Biquad + 5-Band Parametric AutoEQ:** Zero-click gain staging, `.txt` AutoEQ import, and **Pure Direct** bit-perfect bypass.
- **Analog Stage & Protection:** Stereo width, tape warmth saturation, headphone crossfeed, channel balance, mono downmix, soft-clip limiter, and MP3 ISP headroom guard.

### ⏱️ Chronos Speed & Pitch Engine
- **Precision Tempo (`0.25x` – `2.50x`):** Pick playback speed via quick presets, `±0.05x` steppers, continuous slider, or exact numeric input, plus independent pitch shift (`0.50x` – `2.00x`).
- **Live Chronos Visuals:** Custom speed or pitch activates orbiting Chronos time-warp rings, reactive background CRT sweep modulation, and speed-synchronized cassette reels.

### 📼 Kinetic Walkman Deck & StandBy Mode
- **Interactive `WALKMAN` Header & Background CRT Sweep:** Tap the Deck wordmark for chromatic glitch bursts and rotating system taglines, backed by a calm, slow retro CRT phosphor scanline gliding behind artwork, panels, and buttons.
- **Zero-Lag Track Skipping:** Hardware-accelerated skip button animations, crisp GPU slide+fade cover transitions, adjacent (Next/Prev) cover memory prewarming, and deferred waveform/palette extraction.
- **One-Tap A-B Loop on Deck:** Loop any musical section directly from the Deck waveform with a single tap (`A-B` → `SET B` → `A↔B`) and live loop range bar.
- **Full-Screen Desk / StandBy Tape Mode (`DESK`):** Keeps the screen awake with a bedside digital clock, animated dual-reel cassette deck, live VU/FFT meters, and tap-to-toggle transport controls in portrait or landscape.

### 🎤 Online Synced Lyrics (LRCLIB) & Timing Calibration
- **One-Tap Online Fetch:** Automatically search and download synchronized `.LRC` (or plain fallback) lyrics from [LRCLIB](https://lrclib.net) inside the Lyrics Terminal, alongside local `.lrc` file import.
- **Per-Track Timing Offset:** Fine-tune lyrics synchronization on the fly with `±0.2s` / `±0.5s` steppers and instant reset, saved persistently per track.

### 💿 Pro Vault, M3U8 Playlists & JSON Backup
- **Instant Cold Start + Silent Auto-Rescan:** Loads cached tracks in milliseconds on startup so playback starts immediately, then silently syncs new or removed files in the background.
- **Multi-Select Batch Operations:** Long-press any track or tap `SELECT` in Vault to select multiple tracks and batch **Queue**, **Add to Playlist**, or **Favorite**.
- **Folder Blacklist & Duration Filter:** Exclude unwanted folders (e.g., voice memos or notifications) and filter out short clips (`OFF / 15s / 30s / 60s`) from Settings.
- **M3U8 Import/Export & Full JSON Backup:** Import/export `.m3u8` playlists and back up or restore your entire Walkman setup (EQ/DSP presets, theme, playlists, favorites, bookmarks, tag overrides, and folder filters) as a portable `.json` file.
- **Rich Metadata & Cover Editor:** Edit Title, Artist, Album, Album Artist, Genre, Year, Track #, Composer, Notes, and Cover Art (via zero-permission Android Photo Picker) with instant sync across Deck, Vault, Widget, and System Notification.

### ⚙️ Hardware Scaling & CyberHaptics
- **Adaptive Performance Tiers:** Automatic or manual `ULTRA`, `BALANCED`, and `ECO` profiles scale FFT density and rendering budgets cleanly across devices.
- **4-Stage Hardware Haptics & Mechanical SFX:** Calibrated Android tactile primitives with live test pads, optional retro Walkman mechanical button sounds, and per-output Auto-EQ routing (USB DAC, Wired, Bluetooth, Speaker).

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
# Example: v1.2.0 -> versionCode 10200
```

- **MAJOR:** Breaking architecture or storage changes (`2.0.0`)
- **MINOR:** New features or DSP/UI upgrades (`1.2.0`)
- **PATCH:** Bug fixes, polish, and dependency updates (`1.2.1`)

See [CHANGELOG.md](CHANGELOG.md) for full release notes.

</details>

<details>
<summary><strong>💻 Local Gradle Commands (JDK 21 · SDK 37 · Gradle 9.9.4)</strong></summary>
<br />

```bash
# Debug build
./gradlew :app:assembleDebug

# Standalone arm64-v8a & armeabi-v7a Debug APKs
./gradlew :app:assembleDebug -PenableAbiSplits=true

# Standalone arm64-v8a & armeabi-v7a Release APKs
./gradlew :app:assembleRelease -PenableAbiSplits=true

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```

</details>

<details>
<summary><strong>🚀 Automated GitHub Actions & Signing Secrets</strong></summary>
<br />

- **CI (`.github/workflows/ci.yml`):** Runs JVM & Robolectric unit tests and uploads `arm64-v8a` & `armeabi-v7a` debug builds on every push/PR.
- **Release (`.github/workflows/release-apk.yml`):** Publishes signed `arm64-v8a` & `armeabi-v7a` APKs + `SHA256SUMS.txt` on `v*` tags or manual trigger.

Optional persistent release signing secrets (**Settings → Secrets → Actions**):

| Secret | Purpose |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` keystore (`upload` alias) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for `upload` |

</details>

<details>
<summary><strong>🗂️ Project Architecture & Stack</strong></summary>
<br />

```text
com.example/
├── audio/      32-bit DSP, Biquad EQ, FFT, Media3 Service, BitmapLoader, Mechanical SFX
├── data/       FLAC/CUE/LRC parsers, LRCLIB Online Fetcher, M3U8 Codec, JSON Backup, DataStore
├── model/      Track, Metadata Override, DSP Config, Presets, 6 Theme Modes
├── ui/
│   ├── components/  Transport & Chronos FX, Background CRT Sweep, Lyrics Terminal, HUD
│   ├── screens/     Deck, Vault (Multi-Select), DSP Console, StandBy Desk, Settings, Scope, Car HUD
│   └── theme/       6-Palette Dynamic Material 3 Theme Engine
├── util/       HardwareProfile (ULTRA / BALANCED / ECO)
├── viewmodel/  StateFlow Deck, Auto-Reconnect MediaController, Adjacent Cover Prewarmer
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
