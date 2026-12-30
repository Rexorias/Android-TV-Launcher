# Beta 0.1 integration audit

Last updated: 2026-12-30

This document separates code that is present from behavior that still needs a real Android TV test. A source change is not proof that a feature works on the Sony XR-65X94J.

## Implemented in the repository

- Android TV launcher entry point and app catalog.
- Watch Next reads the Android TV listings provider when permission and provider data are available.
- Side control center with system-settings shortcuts.
- Sleep timer countdown UI. It does not power off the television.
- Online wallpaper providers and direct URL retrieval.
- Static poster fallback for animated wallpaper playback errors.
- Animation lifecycle gating when the launcher is stopped or its wallpaper surface is hidden.
- Performance presets Mini, Medium, Max and Custom.
- Custom values persisted in preferences: glass opacity, app focus transitions, control-center animation, shadows and animated wallpaper toggle.
- Glass opacity and Clear/Frosted/Crystal style applied to focused app tiles and control-center action cards; unfocused items return to their normal appearance.
- Runtime capability snapshot for Android version, memory class and available AVC/VP9 decoders.
- Source-aware animation gating for WebM and MP4 URLs.
- Local video document URI persistence across launcher restarts.
- Wallpaper gallery grouped by provider category.

## Implemented but not yet fully integrated or verified

- Glass opacity controls focused app tiles and focusable control-center actions only. The wallpaper is never modified. Custom offers Clear, Frosted and Crystal glass treatments with different transparency and edge intensity. The current implementation is a glass-style translucent gradient and highlight border, not a true live backdrop blur.
- Shadow setting is stored and editable, but no view currently consumes it.
- Blur is represented in the effect model but no blur renderer is wired up.
- The animation codec check is a conservative preflight only. The actual player may still reject a URL because of codec profile, server headers, redirects, TLS, range support or device firmware. The static poster fallback must be tested.
- Local video selection persists a content URI, but permission persistence and playback must be tested on the target TV.
- Wallpaper categories currently appear as grouped headings. Category filtering and seasonal collections are not implemented.
- No production cache or bounded image cache is integrated.
- Full-photo, no-crop wallpaper rendering (FIT_CENTER foreground with blurred backdrop) is not integrated.

## Not implemented

- Seasonal wallpaper collections and optional calendar/time automation.
- Production-grade caching, cache eviction and offline behavior.
- Explicit device-specific playback diagnostics and user-visible fallback explanation.
- Automated and manual acceptance-test suite for Sony, TCL and Philips devices.
- Seasonal wallpaper collections and optional calendar/time automation.
- Production-grade caching, cache eviction and offline behavior.
- Explicit device-specific playback diagnostics and user-visible fallback explanation.
- Automated and manual acceptance-test suite for Sony, TCL and Philips devices.

## Phone photo import: first implementation

- A temporary local HTTP receiver and a browser-based 16:9 crop/position editor are present.
- The wallpaper picker opens a QR pairing dialog with a random session token and six-digit PIN.
- The phone browser uses the system photo picker, renders the adjusted result to JPEG, and sends it directly to the TV.
- The TV validates image decoding and dimensions, re-encodes the image as JPEG in app-private storage, and selects it as the personal wallpaper.
- No companion phone app, cloud relay, or bundled media is used. ZXing Core is the only added dependency for QR generation.
- This is source integration only. QR scanning, iOS Safari behavior, Android browser behavior, network isolation, memory use, upload limits and the actual APK size still require device/build verification.

## Beta 0.1 acceptance checks on Sony XR-65X94J

1. Install and launch; confirm focus navigation and app launch.
2. Confirm Watch Next permission flow and that only provider-supplied items appear.
3. Open/close control center with remote MENU and BACK; test focus order.
4. Change all four presets and restart the launcher; verify persistence.
5. Change each Custom toggle and opacity value; verify values persist after restart and that visible effects match settings.
6. Select a static wallpaper; verify load, attribution and persistence after restart.
7. Select a catalog WebM wallpaper in Max; verify actual playback, loop, stop/resume behavior and poster fallback after network interruption.
8. Select a local video; restart launcher and verify URI access and playback.
9. Verify the app remains responsive while wallpaper requests are loading.
10. Verify sleep timer countdown and cancellation. Do not expect TV standby.

## Build and test status

No new APK was built as part of this integration pass. The current changes have not yet been confirmed by a successful CI build or by running on the Sony TV. Do not label Beta 0.1 as device-tested until the acceptance checks above are completed.
