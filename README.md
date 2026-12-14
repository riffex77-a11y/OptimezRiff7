# OptimezRiff 15.0 — ROG Game Space Evolution

V15 refocuses the product around Game Space while preserving the existing Android package (`com.optimez.riff`) and local user preferences.

## Product direction
- Game Space remains the landing page and the primary gaming hub.
- Main navigation is simplified to GAME, MONITOR, PROFIL, DEVICE, and SETELAN.
- The general-purpose shell terminal and `.sh` import/runner are removed from the app UI to keep the product focused and reduce accidental execution of privileged commands.
- The visual system moves to a deeper navy/graphite palette with a vivid red gaming accent.

## Reliability and telemetry changes
- CPU clock sampling now discovers all available `cpuN` directories instead of assuming at most 12 cores.
- Monitor labels distinguish CPU clock frequency from CPU utilization, and a TCP connectivity check from actual in-game server ping.
- Background optimization no longer attempts to kill every third-party app when Shizuku is unavailable.
- The global `am kill-all` command is removed; Shizuku mode only targets cached third-party packages that pass the existing protection filter.
- Existing read-only device telemetry and Shizuku permission boundaries are retained.

## Compatibility
- Application ID remains `com.optimez.riff`.
- `minSdk 24`, `compileSdk 34`, and `targetSdk 34` are retained.
- Version: 15.0 (`versionCode` 21).

## Build and verification
Open with Android Studio, JDK 17, and Android SDK 34, then run `gradle assembleDebug`. This working environment does not include the Android SDK/Gradle build toolchain, so the APK has not been compiled or device-tested here. A successful CI or Android Studio build and real-device validation are required before distribution.
