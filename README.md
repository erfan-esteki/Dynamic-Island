# Dynamic Island (Android · Kotlin · Jetpack Compose) — v1.1.0

Native Android Dynamic Island overlay built with **Kotlin + Jetpack Compose + Material 3**, preserving the three-layer Gooey/Metaball/Genie rendering engine while adding Apple Dynamic Island behaviors, multi-language localization, Glass mode, idle auto-hide, and pixel-precise layout controls.

## What's New in v1.1.0
- **Multi-language support (instant, persisted):** English (default), Persian (RTL with Vazirmatn font), Russian, Spanish, and German (`values`, `values-fa`, `values-ru`, `values-es`, `values-de`).
- **Hidden when idle:** Completely disappears when no live activity is active (touch pass-through, `View.GONE`), wakes on events (notifications, charging, music, calls, timers, Bluetooth, navigation, scores, payments), and auto-hides after configurable inactivity.
- **Source App Icons:** Loads each notification's source app icon via `PackageManager` with automatic fallback to the notification's large/small icon.
- **Apple Dynamic Island Activities & Gestures:** Minimal, Compact, and Expanded states; live music controls + animated waveform; incoming/ongoing call UI; pausable countdown timers; charging; Bluetooth connections; Face ID verification animation; turn-by-turn navigation; live sports scores; payment alerts; satellite secondary activity; tap, long-press, pull-down, swipe-up, and horizontal swipe gestures.
- **Glass Mode:** Selectable translucent glassmorphic surface with top specular sheen across all three rendering tiers (AGSL SDF on Android 13+, RenderEffect on Android 12, Cubic Bezier Metaball on Android 8–11).
- **Pixel-Precise Adjustment:** 1 px step sliders, +/- steppers, and numeric `px` inputs for X offset, Y offset, compact width, and compact height—persisted via `SharedPreferences` and applied live to the overlay.

## Build & Test
1. Open the project in Android Studio (Ladybug or newer) with JDK 17.
2. Sync Gradle—the `downloadVazirmatn` task downloads Vazirmatn fonts into `app/src/main/res/font/` automatically (with safe fallback if offline).
3. Run tests:
   - `./gradlew testDebugUnitTest`
   - `./gradlew connectedDebugAndroidTest`