# Beta 0.6 development notes

## Implemented in the current development branch
- Set Android package metadata to version code 6 and version name 0.6-beta.
- Added a bounded 96 MiB disk cache for downloaded wallpaper images. Cached images are decoded from disk at a sampled resolution rather than downloaded again for every preview / selection.
- Added explicit HTTP status handling and connection cleanup for wallpaper image downloads.
- Kept animated wallpapers disabled in the Medium / balanced performance profile. Animated playback remains available through Max and the independently enabled Custom profile, subject to device capability checks.
- Added independent app-grid controls for 3 to 8 columns and 1 to 6 rows per page, with page navigation so all installed apps remain reachable.

## Still to implement and validate for Beta 0.6
- Implement and test the Sony XR-65X94J native Sleep Timer bridge over IP Control / IRCC. The current launcher countdown still does not switch the TV to standby; the new research and test requirements are in `docs/sleep-timer-research.md`.
- Replace the current low-quality static wallpaper selection with a curated, high-quality library. Plume's wallpaper pack and gallery patterns are reference material; each image must be checked for its own reuse rights before inclusion.
- Complete the unified wallpaper picker with separate **Statische Hintergründe** and **Ambient Studio** sections, consistent remote navigation, useful previews, and a clear selected state.
- Improve Ambient Studio playback, loop behavior, resource handling, and pause / resume when another app is opened. Verify decoder behavior on the Sony XR-65X94J before claiming seamless resume.
- Add independent, usable horizontal and vertical app-grid arrangement controls.
- Audit Control Center actions and layout ordering; remove or clearly disable actions that cannot actually be performed on supported TVs.
- Improve Continue Watching artwork loading and caching without inventing artwork when a provider does not supply it.
- Run the Android debug build and test the APK on the Sony XR-65X94J. A successful CI build is not a substitute for hardware validation.

## Validation status
The changes listed as implemented above have been committed to the beta-0.6-development branch. They have not yet been confirmed by a successful Android build or on-device test. Do not publish this branch as a release until the remaining items and validation are complete.