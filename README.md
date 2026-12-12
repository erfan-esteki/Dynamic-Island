# Dynamic Island v1.3.0 (Android)

Apple-faithful Dynamic Island overlay for Android built with Jetpack Compose, exact Apple Dynamic Island proportions, live hardware volume tracking, optional real frosted Glass mode, pixel-precise positioning, heads-up popup blocking, and 5 built-in languages (English, Persian RTL, Russian, Spanish, German).

## What's New in v1.3.0 (versionCode 4)

- **Exact Apple Dynamic Island redesign**: Replaced the legacy gooey/drip/neon renderer with a clean, Apple-spec surface engine:
  - **Compact**: `230 × 37 dp` proportion with leading/trailing elements flanking the center punch-hole camera as one cohesive unit.
  - **Minimal & Detached Satellite**: `40 × 37 dp` minimal bubble and `37 × 37 dp` detached satellite circle for simultaneous activities with direction-aware LTR/RTL placement.
  - **Expanded**: `371 dp` width proportion, `88–156 dp` content-fit height, smooth `44 dp` corner radius, `14 dp` inner margins, concentric inner radii, high-contrast medium/bold typography with tabular digits, and focused essential controls (incoming/ongoing call, music player, timer, volume, notifications, charging, Bluetooth, Face ID, navigation, live score, payment).
  - **Default Apple finish**: Matte black opaque (`#000000`) with a refined subtle accent key line and gentle shadow.
- **Fixed Volume island stuck at 80%**: Dedicated `IslandActivity.Volume` + upgraded `AudioMonitor` listening with `RECEIVER_EXPORTED` to `VOLUME_CHANGED_ACTION` / `STREAM_MUTE_CHANGED_ACTION` plus a `Settings.System` `ContentObserver` and active stream detection (`STREAM_VOICE_CALL` / `STREAM_BLUETOOTH_SCO` during calls, `STREAM_MUSIC` otherwise). Updates live on every press with speaker icon, slim animated bar, and accurate percentage, then auto-hides cleanly.
- **Fixed square/clipped expanded corners**: Proper shadow padding and strict `RoundedCornerShape` clipping across all 3 rendering tiers so every corner is smooth with zero rectangular clipping artifacts.
- **Real frosted Glass mode**: Translucent frosted glass surface showing wallpaper and app content behind, using AGSL glass refraction/sheen (API 33+), `RenderEffect` frosted blur (API 31–32), and multi-stop frosted canvas fallback (API 26–30), with a crisp 1px/1dp light border, soft top inner highlight, and gentle drop shadow.

## Blocking Other Apps' Heads-Up Notifications (Honest Android Limitations)

Android does not provide a public API for third-party apps to selectively suppress another app's heads-up banner while keeping the notification in the shade. **Block notification popups** uses Do Not Disturb policy access (`ACCESS_NOTIFICATION_POLICY`) with `SUPPRESSED_EFFECT_PEEK` (API 28+) while preserving alarms, media, system sounds, calls, and events, and restores your exact previous DND policy when disabled or stopped.
