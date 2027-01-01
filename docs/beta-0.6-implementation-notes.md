# Beta 0.6 development notes

## Implemented in the current development branch
- Set Android package metadata to version code 6 and version name 0.6-beta.
- Added a bounded 96 MiB disk cache for downloaded wallpaper images. Cached images are decoded from disk at a sampled resolution rather than downloaded again for every preview / selection.
- Added explicit HTTP status handling and connection cleanup for wallpaper image downloads.
- Enabled animated wallpapers in the Medium / balanced performance profile when the device memory and decoder capability checks permit playback. MINI remains static; MAX and CUSTOM remain capability-gated.
- App grid defaults to five columns and can be switched between four and five. The full installed-app catalogue is rendered as continuous rows rather than being capped at a fixed number of rows per page.
- Reworked the glass-surface styling so the Custom opacity value drives the actual focusable launcher and Control Center surfaces. Moving the slider now persists the value and refreshes visible surfaces immediately; Clear, Frosted, and Crystal use distinct fill / edge treatments. This is code-level implementation only and still needs Android build and TV visual validation.

## Still to implement and validate for Beta 0.6
- Added a first Sony BRAVIA IP Control connection probe and SleepTimer command discovery UI. Actual XR-65X94J connection, menu behavior, and automatic duration selection still need on-device testing. The current launcher countdown still does not switch the TV to standby; see `docs/sleep-timer-research.md`.
- Replace the current low-quality static wallpaper selection with a curated, high-quality library. Plume's wallpaper pack and gallery patterns are reference material; each image must be checked for its own reuse rights before inclusion.
- Complete the unified wallpaper picker with separate **Statische Hintergründe** and **Ambient Studio** sections, consistent remote navigation, useful previews, and a clear selected state.
- Improve Ambient Studio playback, loop behavior, resource handling, and pause / resume when another app is opened. Verify decoder behavior on the Sony XR-65X94J before claiming seamless resume.
- Continue the Control Center audit, especially Sony picture settings and D-pad navigation, and remove or clearly disable actions that cannot actually be performed on supported TVs.
- Add media transport controls only after implementing and validating Android active-media-session discovery and its user-granted notification-listener access. No music controls are currently claimed.
- A YouTube subscription feed is not implemented; it requires a separate authenticated YouTube integration and explicit user consent.
- Improve Continue Watching artwork loading and caching without inventing artwork when a provider does not supply it.
- Run the Android debug build and test the APK on the Sony XR-65X94J. A successful CI build is not a substitute for hardware validation.

## Validation status
The latest app-grid and timer-state changes are committed to the beta-0.6-development branch. CI builds 143-146 succeeded for the recent timer and grid commits, and build 148 succeeded for the latest continuous-app-rows commit. CI confirms compilation and packaging only, not Sony hardware behavior, remote navigation, media-session integration, or wallpaper playback on the XR-65X94J. Do not publish this branch as a release until the remaining items and validation are complete.