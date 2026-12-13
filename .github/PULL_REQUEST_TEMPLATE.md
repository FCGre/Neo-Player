## Summary
<!-- Describe what this pull request changes and why. -->

## Subsystem Scope
- [ ] Audio / 32-Bit Float DSP Core (`audio/`)
- [ ] Library, Codecs & Parsers (`data/`)
- [ ] Jetpack Compose HUD / Settings / Overlays (`ui/`)
- [ ] Hardware Tiers / Haptics (`util/`, `CyberHaptics`)
- [ ] Home Widget (`widget/`)
- [ ] Build, CI / Release Workflows (`.github/`, Gradle)

## Verification Checklist
- [ ] `./gradlew :app:testDebugUnitTest` passes locally
- [ ] `./gradlew :app:assembleDebug` builds cleanly
- [ ] `./gradlew :app:assembleDebug -PenableAbiSplits=true` produces both `arm64-v8a` and `armeabi-v7a` APKs
- [ ] No hardcoded API keys or signing secrets committed
- [ ] Audio DSP changes checked for zero clipping / buffer safety (if applicable)

## Screenshots / Audio Notes (Optional)
<!-- Attach UI screenshots or DSP measurement notes if relevant. -->
