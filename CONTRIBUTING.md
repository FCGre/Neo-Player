# Contributing to Zero Player

Thank you for your interest in contributing to **Zero Player**!

## Development Setup

1. **JDK 21** (Temurin / OpenJDK 21) and **Android SDK 36 (minor 1)** are required.
2. Copy `.env.example` to `.env` before building locally:
   ```bash
   cp .env.example .env
   ```
3. Run the unit & Robolectric test suite:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Build debug APKs:
   ```bash
   # Standard single APK
   ./gradlew :app:assembleDebug

   # Split APKs (arm64-v8a & armeabi-v7a)
   ./gradlew :app:assembleDebug -PenableAbiSplits=true
   ```

## Coding & Architecture Guidelines

- **Language & UI:** Write all new code in Kotlin using Jetpack Compose and Material Design 3. Keep colors and typography centralized in `ui/theme/`.
- **DSP Safety:** Changes to `CyberDspAudioProcessor` or `BiquadFilter` must avoid per-frame allocations on the audio thread and guarantee clipping-safe output bounds.
- **Hardware Scaling:** Respect `HardwareProfile` tiers (`ULTRA`, `BALANCED`, `ECO`) when adding heavy Canvas effects or high-frequency visualizers.
- **Security:** Never commit `.env`, private keystores (`.jks`, `.p12`), or hardcoded secrets.

## Submitting a Pull Request

1. Fork the repository and create a focused branch (`feat/...` or `fix/...`).
2. Keep commits clean and descriptive.
3. Ensure CI checks (`./gradlew :app:testDebugUnitTest` and both debug/split builds) pass locally.
4. Open a Pull Request using the repository template and fill out the verification checklist.
