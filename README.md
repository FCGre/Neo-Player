<div align="center">
  <img src="docs/assets/walkman-banner.svg" alt="Walkman — Retro-Futuristic Audiophile Music Player by FCGRE" width="100%" />

  <br />
  <br />

  <p>
    <strong>A retro-futuristic crimson &amp; amber audiophile music player for Android</strong><br />
    Powered by a custom <strong>32-bit Float DSP Engine</strong>, instant cold-start library caching with silent background auto-rescan, precision selectable playback speed, native <strong>FLAC / CUE / LRC</strong> parsers, live <strong>FFT Spectrum HUD</strong>, and adaptive hardware scaling.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Version-v1.1.0-FFB347?style=for-the-badge&labelColor=1A0E12" alt="Version v1.1.0" />
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024)-FF2A3B?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.5" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-FF7A18?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Audio-Media3%20%7C%2032--Bit%20Float%20DSP-E63946?style=for-the-badge" alt="32-Bit Float DSP" />
    <img src="https://img.shields.io/badge/APKs-arm64--v8a%20%7C%20armeabi--v7a-FFB347?style=for-the-badge&labelColor=1A0E12" alt="Split APKs" />
    <img src="https://img.shields.io/badge/License-MIT-2EA043?style=for-the-badge" alt="MIT License" />
  </p>

  <p>
    <a href="#-features">Features</a> &nbsp;•&nbsp;
    <a href="#-dsp-signal-architecture">DSP Architecture</a> &nbsp;•&nbsp;
    <a href="#-downloads-v8a--v7a">Downloads (V8A &amp; V7A)</a> &nbsp;•&nbsp;
    <a href="#-versioning-policy">Versioning</a> &nbsp;•&nbsp;
    <a href="#-build--release">Build &amp; Release</a> &nbsp;•&nbsp;
    <a href="#-project-structure">Architecture</a>
  </p>
</div>

---

## ⚡ Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🎛️ 32-Bit Float DSP Core</h3>
      <ul>
        <li><strong>10-Band Parametric Biquad EQ</strong> + 5-band AutoEQ import with real-time zero-click gain staging.</li>
        <li><strong>Pure Direct Bypass</strong> to route lossless PCM directly to the DAC without DSP coloring.</li>
        <li><strong>Precision Playback Speed &amp; Pitch Control:</strong> User-selectable speed from <code>0.25x</code> to <code>2.50x</code> via quick presets, <code>±0.05x</code> fine steppers, continuous slider, or exact numeric input, plus independent pitch shift (<code>0.50x</code> – <code>2.00x</code>) persisted across sessions.</li>
        <li><strong>Analog Stage &amp; Spatial Field:</strong> Stereo field width, warm analog tape saturation, headphone crossfeed, channel balance, and mono downmix.</li>
        <li><strong>Zero-Clip Protection:</strong> Soft-clip limiter + dedicated <strong>MP3 Inter-Sample Peak (ISP) Guard</strong> &amp; 4-point Hermite precision resampling.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>📡 Retro-Futuristic HUD &amp; System Controls</h3>
      <ul>
        <li><strong>Live FFT Spectrum Analyzer</strong> with peak hold, tunable FFT sensitivity, dual stereo VU meters, and dynamic color rails.</li>
        <li><strong>Real PCM Waveform Scrubber</strong> with A-B Loop markers, timestamped bookmarks, and double-tap quick-seek step control.</li>
        <li><strong>Dedicated Overlays:</strong> CRT Oscilloscope &amp; Vectorscope, minimalist Car HUD, Listening Stats, and Synced <code>.lrc</code> Lyrics Terminal.</li>
        <li><strong>Rich System Media Notification &amp; Cassette Widget:</strong> Direct <strong>Shuffle</strong> and <strong>Repeat</strong> controls in the Android media notification, auto-reconnecting Media3 playback session, and bespoke multi-resolution Walkman fallback cover art across Deck, Notification, Lockscreen, Vault, Queue, and Mini-Player.</li>
        <li><strong>Frosted-Glass System Config:</strong> GPU backdrop blur (API 31+), optional CRT scanlines, Keep Screen On, and <strong>FCGRE</strong> PCB plate.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>💿 Instant Vault, Auto-Rescan &amp; Tag Editor</h3>
      <ul>
        <li><strong>Instant Cold-Start Cache + Silent Background Auto-Rescan:</strong> Loads your previously scanned library in milliseconds on startup so playback is immediately ready, then silently scans in the background for newly added or removed audio files without interrupting playback.</li>
        <li><strong>Full Track Info &amp; Cover Art Editor:</strong> Edit <strong>Title</strong>, <strong>Artist</strong>, <strong>Album</strong>, and <strong>Cover Art</strong> (via zero-permission Android Photo Picker or Walkman's bespoke default cover) directly from the <strong>Deck</strong>, <strong>Vault</strong>, or <strong>Queue</strong>. Custom covers are stored persistently and sync live to notifications and widgets.</li>
        <li><strong>Native FLAC &amp; CUE Parsers:</strong> Extracts exact bit-depth, sample rate, ReplayGain, embedded lyrics, and splits single-file <code>.cue</code> albums seamlessly.</li>
        <li><strong>Multi-Format Playback:</strong> FLAC, WAV, ALAC, MP3, OPUS, M4A/AAC, OGG via AndroidX Media3 ExoPlayer.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>⚙️ Hardware Tiers &amp; Pro Haptics</h3>
      <ul>
        <li><strong>Adaptive &amp; Manual Performance Tiers:</strong> Switch cleanly between <code>ULTRA</code>, <code>BALANCED</code>, and <code>ECO</code> to scale FFT density, frame budgets, and Hermite DSP precision across every device class.</li>
        <li><strong>Pro Haptic Feedback Engine (<code>CyberHaptics</code>):</strong> 4 intensity profiles with live tactile test pads for mechanical detents.</li>
        <li><strong>Smart Audio Routing:</strong> Live output device profiler (USB DAC, Wired, Bluetooth, Speaker) with per-device Auto-EQ profiles + headset auto-pause &amp; auto-resume.</li>
      </ul>
    </td>
  </tr>
</table>

---

## 🔊 DSP Signal Architecture

<div align="center">
  <img src="docs/assets/dsp-pipeline.svg" alt="Walkman 32-Bit Float Audio DSP Signal Pipeline" width="100%" />
</div>

---

## 📦 Downloads (V8A & V7A)

Pre-built signed releases are published automatically in the repository's **Releases** section as **two separate standalone `.apk` files** (direct install, not `.apks`):

| Architecture | File Pattern | Recommended For |
| :--- | :--- | :--- |
| **arm64-v8a (V8A)** | `Walkman-v*-arm64-v8a.apk` | **Recommended** — Modern 64-bit Android smartphones &amp; tablets (2017+). |
| **armeabi-v7a (V7A)** | `Walkman-v*-armeabi-v7a.apk` | Older 32-bit Android devices and legacy ARMv7 hardware. |

> Each GitHub Release also includes a `SHA256SUMS.txt` file so you can verify APK integrity before installing.

---

## 🏷️ Versioning Policy

Walkman strictly follows **Semantic Versioning (`vMAJOR.MINOR.PATCH`)** paired with a deterministic Android `versionCode` formula so every release upgrades cleanly in place:

```text
versionName = MAJOR.MINOR.PATCH       (e.g. 1.1.0 -> git tag v1.1.0)
versionCode = MAJOR * 10000 + MINOR * 100 + PATCH   (e.g. 1.1.0 -> 10100)
```

| Segment | When It Increments | Example |
| :--- | :--- | :--- |
| **MAJOR** | Breaking architecture, storage schema, or major UX overhaul | `1.1.0` → `2.0.0` (`20000`) |
| **MINOR** | New user-facing features, DSP capabilities, or non-breaking improvements | `1.0.0` → `1.1.0` (`10100`) |
| **PATCH** | Bug fixes, playback/stability patches, dependency updates | `1.1.0` → `1.1.1` (`10101`) |

See [CHANGELOG.md](CHANGELOG.md) for the complete version history.

---

## 🛠️ Build & Release

### Prerequisites
- **JDK 21** (Temurin / OpenJDK 21)
- **Android SDK 37 (minor 1)** &amp; Gradle 9.9.3 (`./gradlew`)

### Local Commands

```bash
# 1. Standard Debug Build
./gradlew :app:assembleDebug

# 2. Separate V8A & V7A APKs — Debug
./gradlew :app:assembleDebug -PenableAbiSplits=true

# 3. Separate V8A & V7A APKs — Signed Release
./gradlew :app:assembleRelease -PenableAbiSplits=true

# 4. Run Local Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest
```

### Automated GitHub Releases

This repository includes two ready-to-use GitHub Actions workflows:

1. **Continuous Integration (`.github/workflows/ci.yml`)** — Runs on every push to `main` and every Pull Request: executes the JVM/Robolectric unit test suite and builds two separate standalone debug `.apk` artifacts (`arm64-v8a` and `armeabi-v7a`).
2. **Release APKs (`.github/workflows/release-apk.yml`)** — Automatically builds and publishes two separate signed standalone `.apk` files (`arm64-v8a` and `armeabi-v7a`) + `SHA256SUMS.txt` whenever you:
   - Push a semantic version tag (`git tag v1.1.0 && git push origin v1.1.0`), **or**
   - Trigger **Release APKs (V8A & V7A)** manually from the **Actions** tab.

<details>
<summary><strong>Optional: Using Your Own Persistent Release Keystore in GitHub Actions</strong></summary>

By default, the release workflow automatically generates a valid PKCS12 signing key if no secrets are configured so your very first release works immediately. For consistent in-place APK upgrades across releases, add these three repository secrets in **Settings → Secrets and variables → Actions**:

| Secret Name | Description |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` keystore containing key alias `upload` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |

</details>

---

## 🗂️ Project Structure

```text
app/src/main/java/com/example/
├── audio/                  # 32-bit float DSP core, Biquad EQ, RealTimeFft, Media3 PlaybackService, WalkmanBitmapLoader, OutputDeviceProfiler
├── data/                   # FLAC header parser, CUE & LRC parsers, PCM waveform extractor, TrackIndexCache, MediaStore & DataStore
├── model/                  # Track, tag override, DSP state, settings, equalizer presets, and audio session models
├── ui/
│   ├── components/         # CyberHaptics engine, HUD controls, PlaybackSpeedDialog, DSP extended sliders, Lyrics terminal, Tag & Bookmark dialogs
│   ├── screens/            # Deck, Audio Vault, DSP Console, Signal Queue, Settings (GPU blur), CRT Scope, Car HUD, Stats
│   └── theme/              # Crimson/Amber Material 3 color system, pixel & mono typography
├── util/                   # HardwareProfile (ULTRA / BALANCED / ECO tier auto-detection & override)
├── viewmodel/              # Reactive StateFlow audio deck, auto-reconnecting MediaController, silent rescan & queue window orchestration
└── widget/                 # Mechanical Cassette home screen AppWidget
```

---

## 🧰 Tech Stack

- **Language:** Kotlin 2.5 + Coroutines &amp; StateFlow
- **UI:** Jetpack Compose + Material Design 3 + Custom Canvas HUDs
- **Audio Engine:** AndroidX Media3 (ExoPlayer + MediaSession + Custom BitmapLoader) + Custom 32-bit Float `AudioProcessor`
- **Persistence:** Jetpack DataStore Preferences + Binary Cold-Start Track Index Cache + Local Cover Art Storage
- **Artwork:** Coil Compose + Multi-Resolution Walkman Fallback Drawables
- **Testing:** JUnit 4, Coroutines Test, Robolectric

---

## 🤝 Contributing & License

Contributions, bug reports, and DSP/UI suggestions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md), [CHANGELOG.md](CHANGELOG.md), and [SECURITY.md](SECURITY.md) for details.

Released under the [MIT License](LICENSE).

<div align="center">
  <br />
  <sub><strong>WALKMAN</strong> // Engineered by <strong>FCGRE</strong></sub>
</div>
