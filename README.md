# Dynamic Island v1.2.0 (Android)

Dynamic Island overlay for Android built with Jetpack Compose, 3-tier Gooey rendering (AGSL SDF Shader, RenderEffect blur threshold, and Canvas cubic Bezier metaballs), glass mode, pixel-precise positioning, and 5 built-in languages (English, Persian RTL, Russian, Spanish, German).

## What's New in v1.2.0 (versionCode 3)

- **Fixed satellite overlap**: Aligned the main pill and satellite circle coordinates symmetrically across both LTR and RTL layouts (`satelliteOnLeft`) so the secondary satellite never overlaps compact pill text or icons.
- **Fixed expanded card corners & drips**: Increased AGSL/Canvas padding and corner radius (`32.dp`), clipped the expanded container to `RoundedCornerShape(cornerRadius)`, and made bottom-edge liquify drips a brief settle-to-zero animation on expand so the expanded card always has smooth rounded corners.
- **True idle hiding & no auto-demo on start**: When no live activities are active (and "Hide completely when idle" is enabled), the overlay window is fully hidden and non-touchable (`View.GONE`, alpha `0f`, `FLAG_NOT_TOUCHABLE` / detached from `WindowManager`). Demo activities only appear when triggered via the explicit demo buttons in the app.
- **Real source app icons in notifications**: Loads the sender app's own launcher icon via `PackageManager.getApplicationIcon(packageName)` (with notification `largeIcon` and `smallIcon` fallbacks and `QUERY_ALL_PACKAGES` / `<queries>` manifest support), caches bitmaps in `AppIconCache`, and renders them cleanly in both compact and expanded views.
- **Dedicated Settings screen & Reset to Default**: Moved pixel-precise position/size controls, popup blocking, and appearance settings to a dedicated Settings screen, keeping the main screen focused on status, service toggle, permissions, and demos. Added a **Reset to Default** button for density-scaled layout defaults.
- **Compact top-right language switcher**: Replaced the large language card on the main screen with a compact dropdown selector in the top-right header bar.
- **Block notification popups (Heads-Up Blocker)**: Added an opt-in **Block notification popups** toggle in Settings backed by `HeadsUpBlocker`.

## Blocking Other Apps' Heads-Up Notifications (Honest Android Limitations)

Android does not provide a public API for third-party apps to selectively cancel or suppress another app's heads-up (peeking) banner while keeping the notification alive in the shade.

To provide the best practical non-root solution, **Block notification popups** uses Do Not Disturb policy access (`android.permission.ACCESS_NOTIFICATION_POLICY` via `Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`):

1. When enabled, `HeadsUpBlocker` snapshots your current interruption filter and `NotificationManager.Policy` once into `SharedPreferences`.
2. It configures `NotificationManager.Policy` with `SUPPRESSED_EFFECT_PEEK` (API 28+, falling back to `SUPPRESSED_EFFECT_SCREEN_ON` on API 26–27) and sets `INTERRUPTION_FILTER_PRIORITY`, while preserving alarms, media, system sounds, calls, and events.
3. Incoming notifications still reach `IslandNotificationListenerService` and remain in the notification shade, so Dynamic Island displays them without the standard peeking banner.
4. Turning the toggle off (or stopping the overlay service) restores your exact previously saved interruption filter and DND policy.

#### Known Android & OEM Limitations

- **DND status icon**: Because Android's Priority DND filter is active while popup blocking is enabled, the system status bar may display the Do Not Disturb icon.
- **OEM skin variations**: Some manufacturers (such as MIUI/HyperOS, ColorOS, One UI, or OriginOS) apply custom floating-notification rules that may still show banners for certain apps even when `SUPPRESSED_EFFECT_PEEK` is set.
- **Per-app DND overrides**: Apps or notification channels explicitly configured by the user to "Override Do Not Disturb" (or critical system/telephony alerts) will still display heads-up banners.
- **Manual DND changes**: If you manually toggle Do Not Disturb from Quick Settings while popup blocking is enabled, Android's manual toggle takes precedence until you toggle popup blocking again.
