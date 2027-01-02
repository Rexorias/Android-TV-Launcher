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

## Product backlog additions from user review — 2027-01-02

These items are tracked for systematic implementation and validation. They are requirements / investigation tasks, not claims that the features are already implemented.

### Media: Continue Watching artwork
- Preserve the existing Watch Next data retrieval. Titles and playback progress are already being surfaced; do not rewrite the data query without evidence that it is faulty.
- Investigate why Continue Watching cards can remain black while title and progress information are visible.
- Audit the full artwork path: actual `posterArtUri` values returned by providers, URI scheme and access permissions, network access for HTTPS artwork, cache behavior, bitmap decoding, and final ImageView binding.
- The current poster loader uses `ContentResolver.openInputStream(Uri.parse(uri))`. Verify whether the Sony / streaming-app providers return HTTPS URLs that this loader cannot open; add scheme-appropriate loading only after confirming the real URI types.
- Keep existing card dimensions, image aspect / crop behavior, and layout. Do not invent fallback artwork when a provider supplies none.
- Compare the implementation with proven Android TV Continue Watching projects, then validate real artwork for films and episodes on the Sony XR-65X94J.

### Sony audio output quick setting
- Required destination is the exact Sony quick-setting panel shown by the user: the selectable `TV-Lautsprecher` and `Audiosystem` entries.
- Do not substitute a generic Android sound settings page or a different Sony sound panel.
- Exclude already attempted approaches from being presented as new: `SpeakerDialogActivity`, `SoundSettingActivity`, the Beta 0.6 `HomeTheatreControl` attempt, and `Settings.ACTION_SOUND_SETTINGS`.
- Continue researching a supported way to open the exact quick-setting panel on the Sony XR-65X94J / Android TV 12. Verify on device before marking complete.

### Visual design consistency and background color selection
- Audit the launcher and Control Center for inconsistent visual language; unify surfaces, backgrounds, contrast, focus states, borders, typography, and spacing while preserving previously approved app-icon sizes, banner/image widths, and layout measurements.
- Add a user-selectable background color feature. The user states that the color choices were already discussed and predetermined; recover the exact previously agreed palette before implementation. Do not invent or silently replace the agreed colors.
- Provide a visible selection UI and persist the selected background color. The feature was not included in the current Beta 0.6 implementation notes and must not be described as already implemented.
- Validate the complete design and color choices on the Sony XR-65X94J at TV viewing distance.

### Working method
- Before implementing any item, compare the current branch and earlier Beta versions, previous attempts, user-approved measurements, and known device test results.
- Retain working behavior and approved dimensions. Avoid reintroducing failed approaches or restarting from a generic baseline.
- Treat code implementation, successful CI build, and successful on-device validation as separate completion states.
