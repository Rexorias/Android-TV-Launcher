# Android TV capability research

Research notes for the Sony XR-65X94J running Android TV 12. This document separates public Android APIs from features that depend on individual TV firmware, permissions, or app publishers.

## Reference projects reviewed

- [FLauncher (Zomp fork)](https://github.com/zompinc/flauncher): Flutter launcher with app categories, app ordering, wallpapers, settings/app-info shortcuts, and offline-friendly behavior.
- [LTvLauncher](https://github.com/leanbitlab-org/LtvLauncher): FLauncher-derived project with Watch Next cards, themes, banners, status information, and system notifications. Its Kotlin successor is [L2TvLauncher](https://github.com/LeanBitLab/L2TvLauncher).
- [Arc Launcher](https://github.com/meddouribadis/arclauncher): FLauncher/LTvLauncher-derived project with configurable grids, video/slideshow wallpapers, backdrop blur controls, and remote navigation.
- [Orbit TV Launcher](https://github.com/dmikots/orbit-tv-launcher): documents reading Android TV Watch Next rows and preview programs, plus wallpaper and app management.
- [tvhome](https://github.com/hamdalaa/tvhome): Kotlin/Jetpack Compose implementation with a Control Center and app switcher implemented through an AccessibilityService overlay. Its README documents additional ADB-granted permissions and device-specific setup; those are optional/advanced paths, not universal launcher privileges.

## Capabilities and constraints

### Installed apps
Use PackageManager queries for TV launcher activities (LEANBACK_LAUNCHER), with a fallback to ordinary LAUNCHER activities where appropriate. Refresh the catalogue on package add/remove/change broadcasts. App icons and launch intents are available through Android's public package APIs, subject to package-visibility rules for the app's target SDK.

### Continue Watching / Watch Next
Android TV exposes app-published rows through:
- `TvContract.WatchNextPrograms`
- `TvContract.PreviewPrograms`

A reader normally requests `android.permission.READ_TV_LISTINGS`. Without the privileged `ACCESS_ALL_EPG_DATA` permission, it must not assume access to every row: visibility is limited by provider rules, including rows marked searchable and the caller's own rows. Query without a selection and provide an explicit projection. A documented Android TV 12 Philips device returned a SQLite error when the default projection was used because it included a missing `split_id` column.

Rows can include title, poster URI, intent URI, watch-next type, last engagement time, playback position, and duration. The launcher must validate URIs, constrain intents to the publishing package, handle malformed or stale entries, and fall back to launching the app. Poster loading must be sampled and memory-safe.

**Service coverage is not guaranteed.** A public test report found Watch Next entries from Prime Video and HBO Max on one Google TV 12 device, but Netflix and Disney+ were absent on some other tested devices; other devices showed Netflix rows. Therefore, the Sony must be probed directly before promising which services appear.

Source notes and device observations: [cleanyourtv Watch Next research](https://github.com/Gathin23/cleanyourtv/blob/main/docs/watch-next.md). Additional implementation examples: [Orbit TV Launcher](https://github.com/dmikots/orbit-tv-launcher).

### System status and controls
Public Android APIs can expose some state and launch system settings panels, but a normal third-party app does not automatically inherit Sony launcher/system privileges. Some operations need special permissions, user-granted access, or ADB provisioning; some may be blocked by firmware.

### Global Control Center / app switcher
A panel that appears over other apps is possible using an AccessibilityService and overlay window, as demonstrated by [tvhome's SystemUiService](https://github.com/hamdalaa/tvhome/blob/main/app/src/main/java/com/hamad/tvhome/system/SystemUiService.kt). This requires explicit user enablement and careful remote-key handling. It is not equivalent to unrestricted system UI access. We should make this an optional feature and retain a launcher-only fallback.

### Wallpapers and performance
Custom wallpaper handling is necessary because WallpaperManager is not consistently supported on Android TV devices. Keep local wallpaper selection independent from the online catalogue. Blur and video backgrounds can be expensive; provide a no-blur performance mode and avoid decoding large artwork at full resolution.

## Implementation order for this project

1. Replace the basic app list with a TV-aware package catalogue and package-change refresh.
2. Add a Watch Next reader with explicit columns, safe URI handling, sorting/expiry rules, and a Sony-device diagnostic screen.
3. Implement the home layout and wallpaper pipeline.
4. Add optional system controls and accessibility overlay only where the Sony firmware permits them.
5. Verify each capability on the XR-65X94J; do not treat results from Chromecast, TCL, Philips, or generic Android boxes as proof of Sony support.
