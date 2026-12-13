<div align="center">
  <img src="docs/assets/neo-player-banner.svg" alt="Neo Player — Retro-Futuristic Audiophile Music Player by FCGRE" width="100%" />

  <br />
  <br />

  <p>
    <strong>A retro-futuristic crimson &amp; amber audiophile music player for Android</strong><br />
    Powered by a custom <strong>32-bit Float DSP Engine</strong>, native <strong>FLAC / CUE / LRC</strong> parsers, live <strong>FFT Spectrum HUD</strong>, and adaptive hardware scaling.
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024)-FF2A3B?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-FF7A18?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
    <img src="https://img.shields.io/badge/Audio-Media3%20%7C%2032--Bit%20Float%20DSP-E63946?style=for-the-badge" alt="32-Bit Float DSP" />
    <img src="https://img.shields.io/badge/APKs-arm64--v8a%20%7C%20armeabi--v7a-FFB347?style=for-the-badge&labelColor=1A0E12" alt="Split APKs" />
    <img src="https://img.shields.io/badge/License-MIT-2EA043?style=for-the-badge" alt="MIT License" />
  </p>

  <p>
    <a href="#-features">Features</a> &nbsp;•&nbsp;
    <a href="#-dsp-signal-architecture">DSP Architecture</a> &nbsp;•&nbsp;
    <a href="#-downloads-v8a--v7a">Downloads (V8A &amp; V7A)</a> &nbsp;•&nbsp;
    <a href="#-build--release">Build &amp; Release</a> &nbsp;•&nbsp;
    <a href="#-project-structure">Architecture</a> &nbsp;•&nbsp;
    <a href="#-معرفی-سریع-فارسی">فارسی</a>
  </p>
</div>

---

## ⚡ Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>🎛️ 32-Bit Float DSP Core</h3>
      <ul>
        <li><strong>10-Band Parametric Biquad EQ</strong> with real-time zero-click gain staging.</li>
        <li><strong>Pure Direct Bypass</strong> to route lossless PCM directly to the DAC without DSP coloring.</li>
        <li><strong>Analog Stage &amp; Spatial Field:</strong> Stereo field width, warm analog tape saturation, and headphone crossfeed.</li>
        <li><strong>Zero-Clip Protection:</strong> Soft-clip limiter + dedicated <strong>MP3 Inter-Sample Peak (ISP) Guard</strong>.</li>
        <li><strong>Chronos Time-Dilation:</strong> Independent playback speed &amp; pitch-shift control.</li>
        <li><strong>Hermite 4-Point Precision Engine</strong> &amp; Hardware Offload awareness.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>📡 Retro-Futuristic HUD &amp; Overlays</h3>
      <ul>
        <li><strong>Live FFT Spectrum Analyzer</strong> with peak hold, tunable FFT sensitivity, and dynamic color rails.</li>
        <li><strong>Real PCM Waveform Scrubber</strong> with instant seek &amp; double-tap quick-seek step control.</li>
        <li><strong>Dedicated Overlays:</strong> CRT Oscilloscope mode, minimalist Car HUD, Listening Stats, and Synced <code>.lrc</code> Lyrics Terminal.</li>
        <li><strong>Frosted-Glass System Config:</strong> GPU backdrop blur (API 31+), optional CRT scanlines, Keep Screen On, and <strong>FCGRE</strong> PCB plate.</li>
        <li><strong>Mechanical Cassette Home Widget</strong> for instant lock/home-screen playback control.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>💿 Audiophile Vault &amp; Parsers</h3>
      <ul>
        <li><strong>Native FLAC Header Parser</strong> extracting exact bit-depth, sample rate, channel count, and cached metadata.</li>
        <li><strong>CUE Sheet Support (<code>.cue</code>)</strong> for seamless single-file album track splitting.</li>
        <li><strong>Multi-Format Playback:</strong> FLAC, WAV, MP3, OPUS, M4A/AAC, OGG via AndroidX Media3 ExoPlayer.</li>
        <li><strong>Smart Vault Filtering:</strong> Codec filters (Lossless / All / Favorites), instant search, bookmarks, tag editor, and optional short-clip filter (&lt;30s).</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>⚙️ Hardware Tiers &amp; Pro Haptics</h3>
      <ul>
        <li><strong>Adaptive &amp; Manual Performance Tiers:</strong> Switch cleanly between <code>ULTRA</code>, <code>BALANCED</code>, and <code>ECO</code> to scale FFT density, frame budgets, and Hermite DSP precision across every device class.</li>
        <li><strong>Pro Haptic Feedback Engine (<code>CyberHaptics</code>):</strong> 4 intensity profiles with live tactile test pads for mechanical detents.</li>
        <li><strong>Smart Audio Routing:</strong> Live output device profiler (USB DAC, Wired, Bluetooth, Speaker) + headset auto-pause &amp; auto-resume.</li>
      </ul>
    </td>
  </tr>
</table>

---

## 🔊 DSP Signal Architecture

<div align="center">
  <img src="docs/assets/dsp-pipeline.svg" alt="Neo Player 32-Bit Float Audio DSP Signal Pipeline" width="100%" />
</div>

---

## 📦 Downloads (V8A & V7A)

Pre-built signed APKs are published automatically in the repository's **Releases** section in two architecture-optimized builds:

| Architecture | File Pattern | Recommended For |
| :--- | :--- | :--- |
| **arm64-v8a (V8A)** | `NeoPlayer-v*-arm64-v8a.apk` | **Recommended** — Modern 64-bit Android smartphones &amp; tablets (2017+). |
| **armeabi-v7a (V7A)** | `NeoPlayer-v*-armeabi-v7a.apk` | Older 32-bit Android devices and legacy ARMv7 hardware. |

> Each GitHub Release also includes a `SHA256SUMS.txt` file so you can verify APK integrity before installing.

---

## 🛠️ Build & Release

### Prerequisites
- **JDK 21** (Temurin / OpenJDK 21)
- **Android SDK 36 (minor 1)** &amp; Gradle Wrapper (`./gradlew`)

### Local Commands

```bash
# 1. Standard Debug Build
./gradlew :app:assembleDebug

# 2. Split APKs (arm64-v8a & armeabi-v7a) — Debug
./gradlew :app:assembleDebug -PenableAbiSplits=true

# 3. Split APKs (arm64-v8a & armeabi-v7a) — Signed Release
./gradlew :app:assembleRelease -PenableAbiSplits=true

# 4. Run Local Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest
```

### Automated GitHub Releases

This repository includes two ready-to-use GitHub Actions workflows:

1. **Continuous Integration (`.github/workflows/ci.yml`)** — Runs on every push to `main` and every Pull Request: compiles debug builds, verifies V8A/V7A split APK generation, and runs the JVM/Robolectric unit test suite.
2. **Release Split APKs (`.github/workflows/release-apk.yml`)** — Automatically builds and publishes signed `arm64-v8a` and `armeabi-v7a` release APKs + `SHA256SUMS.txt` whenever you:
   - Push a semantic version tag (`git tag v1.0.0 && git push origin v1.0.0`), **or**
   - Trigger **Release Split APKs (V8A & V7A)** manually from the **Actions** tab.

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
├── audio/                  # 32-bit float DSP core, Biquad EQ, RealTimeFft, Media3 PlaybackService, OutputDeviceProfiler
├── data/                   # FLAC header parser, CUE & LRC parsers, PCM waveform extractor, MediaStore & DataStore
├── model/                  # Track, DSP state, settings, equalizer presets, and audio session models
├── ui/
│   ├── components/         # CyberHaptics engine, HUD controls, DSP extended sliders, Lyrics terminal, Tag & Bookmark dialogs
│   ├── screens/            # Deck, Audio Vault, DSP Console, Signal Queue, Settings (GPU blur), CRT Scope, Car HUD, Stats
│   └── theme/              # Crimson/Amber Material 3 color system, pixel & mono typography
├── util/                   # HardwareProfile (ULTRA / BALANCED / ECO tier auto-detection & override)
├── viewmodel/              # Reactive StateFlow audio deck & settings orchestration
└── widget/                 # Mechanical Cassette home screen AppWidget
```

---

## 🧰 Tech Stack

- **Language:** Kotlin + Coroutines &amp; StateFlow
- **UI:** Jetpack Compose + Material Design 3 + Custom Canvas HUDs
- **Audio Engine:** AndroidX Media3 (ExoPlayer + MediaSession) + Custom 32-bit Float `AudioProcessor`
- **Persistence:** Jetpack DataStore Preferences + Local Metadata/Index Caches
- **Artwork:** Coil Compose
- **Testing:** JUnit 4, Coroutines Test, Robolectric

---

## 🇮🇷 معرفی سریع فارسی

**نئو پلیر (Neo Player)** یک موزیک‌پلیر حرفه‌ای و آدیوفایل برای اندروید با طراحی رترو-فیوچریستیک (قرمز و کهربایی) ساخته **FCGRE** است:

- **موتور پردازش صدای ۳۲ بیتی Float DSP:** اکولایزر پارامتریک ۱۰ بانده، حالت Pure Direct Bypass، گرمای آنالوگ Tape، عرض استریو، کراس‌فید هدفون، محافظ MP3 ISP Guard و لیمیتر بدون کلیپینگ.
- **پشتیبانی کامل فرمت‌های باکیفیت:** FLAC (با پارس دقیق هدر و بیت‌ریت)، WAV، MP3، OPUS، فایل‌های `.cue` و متن آهنگ همگام `.lrc`.
- **نمایشگر زنده و تنظیمات حرفه‌ای:** طیف‌سنج زنده FFT با Peak Hold، ویوفرم واقعی PCM، پنل تنظیمات با پس‌زمینه بلور شیشه‌ای، بازخورد لرزشی حرفه‌ای (Pro Haptics)، ویجت کاست مکانیکی و انتخاب سطح سخت‌افزار (`ULTRA` / `BALANCED` / `ECO`).
- **انتشار خودکار دو نسخه V8A و V7A:** از بخش **Releases** در گیت‌هاب می‌توانید نسخه مناسب دستگاه خود (`arm64-v8a` برای گوشی‌های جدید ۶۴ بیتی یا `armeabi-v7a` برای دستگاه‌های ۳۲ بیتی) را مستقیم دانلود کنید.

---

## 🤝 Contributing & License

Contributions, bug reports, and DSP/UI suggestions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md), [CHANGELOG.md](CHANGELOG.md), and [SECURITY.md](SECURITY.md) for details.

Released under the [MIT License](LICENSE).

<div align="center">
  <br />
  <sub><strong>NEO PLAYER</strong> // Engineered by <strong>FCGRE</strong></sub>
</div>
