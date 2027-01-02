# Version 0.4 implementation notes

## Implemented in this source update
- Home layout: full-width hero wallpaper area, dark lower fade, three-or-more app rows below the image, original app icons centred in smaller rounded tiles, and 4/5-column layout.
- Wallpaper gallery: D-pad focus indication on entries; keep the gallery open until the selected full-size image has actually loaded; scale Art Institute IIIF artwork requests for lighter previews and full images.
- Phone photo import: remove the broken six-digit PIN flow. The one-time upload URL retains a random 128-bit session token (32 hex characters); the session accepts one image and closes after upload.
- Animated wallpaper: enable playback under the Medium profile when the device reports a suitable decoder and at least 128 MB app memory class; Max remains supported. Mini remains static.
- Control Center: narrower panel, no redundant clock, explicit scroll fallback at the panel's vertical edges, and a quick Sleep-Timer tile that cycles 15, 30, 45, 60, 90, 120 minutes, then Off.
- Continue Watching: reduce card dimensions to keep a compact filmstrip and preserve app-published title, progress, and poster artwork.
- Sony Audioausgabe: use the dedicated `com.sony.dtv.audiooutput` package launch intent (Leanback first, normal launcher intent fallback), following the Sony-TV-specific launcher implementation at https://github.com/dhruv2003/sony-tv-launcher. Do not route to `com.sony.dtv.configsettings.SoundSettingActivity`, which is the separate sound-settings panel.
- Version metadata: 0.4 / versionCode 4.

## Follow-up corrections on beta-0.6-development
- Audioausgabe tile: removed the fallback to the general Sony SoundSettingActivity. The tile now targets only the dedicated `com.sony.dtv.audiooutput` package and reports unavailable if that entry point is not exposed by the firmware.
- Continue Watching poster artwork: added a local cache for provider poster URIs, downsampled decoding, and a 64 MB cache ceiling to reduce repeat network reads and memory pressure.
- Animated wallpaper: the Medium profile now uses the existing runtime codec and memory capability check instead of unconditionally disabling animation. Mini remains static.
- App grid: the selectable row width is constrained to the requested four or five columns, with five as the default.

## Hardware and service limits requiring validation on the Sony XR-65X94J
- The Sony audio-output package may differ by firmware. The package launch intent must be confirmed on the user's actual television.
- Android TV Watch Next content and poster URIs are supplied by streaming apps and the TV provider. The launcher cannot manufacture missing episode metadata or artwork.
- YouTube subscription feed access is not included: it requires an authenticated YouTube Data API/OAuth integration and is optional.
- Background music transport controls are not yet integrated. Android active-session access requires notification-listener access granted by the user; no silent or fake control is included.
- The Sleep-Timer counts down in the launcher. Automatic TV standby is not claimed or triggered because a verified Sony standby capability is not yet available.
- No physical Sony TV test is possible from the GitHub build environment. The build verifies compilation and packaging, not end-to-end remote navigation, playback, or Sony firmware behavior.

## Validation sequence
1. GitHub Actions debug APK build.
2. Install on Sony XR-65X94J.
3. Test wallpaper source loading, gallery D-pad focus, selecting a still/video, and photo import without PIN.
4. Test three app rows, 4/5 columns, Control Center scroll, Sleep-Timer cycling, and Sony Audioausgabe launch.
5. Check service-provided Watch Next titles/posters and report missing provider data separately from launcher rendering.
