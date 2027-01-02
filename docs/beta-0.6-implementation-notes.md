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

## Consolidated visual and interaction backlog from prior user feedback — 2026-12-30 to 2027-01-02

The following previously reported defects and agreed design requirements must be tracked alongside the newer items above. Do not treat this list as newly discovered scope; it consolidates earlier user feedback that must not be lost.

### App grid, icons and focus presentation
- App icons and tiles were reported as much too large. Reduce them to the previously discussed compact presentation; recover the exact agreed dimensions from earlier implementation / conversation history before changing values.
- Tiles were also reported as excessively large and too heavily outlined. Reduce visual bulk and remove the heavy border treatment in favor of the agreed subtle glass styling.
- Restore the intended gradient treatment; the user reported that the gradient was missing and the interface looked cheap without it.
- Preserve the Apple-TV-inspired continuous home layout and the established app-grid column behavior. Do not reset the grid or icon measurements without checking earlier decisions.
- Focused app tiles should use the previously discussed restrained lift / scale, shadow, light edge and animation treatment inspired by the Plume reference. Keep focus effects clipped within screen bounds and avoid cutting off tiles or artwork.
- Prefer Android TV banner artwork where available; otherwise use the normal app icon. Maintain sharp, correctly sized app artwork.

### Wallpaper and image framing / quality
- The home wallpaper must visually extend to both the left and right screen edges, independent of inner app-tile padding.
- Preserve image aspect ratio. Do not stretch or distort images.
- The user reported that their own image appeared too large and did not fill the left/right edges as intended. Review actual image framing and container bounds, not only source resolution.
- The wallpaper image request width was previously increased from 1920 px to 3840 px for the 4K Sony reference display. Preserve this decision unless measurements show a specific reason to change it.
- Images transferred from the phone to the TV were reported as blurry / too low-resolution. Preserve original detail and resolution through transfer; avoid unnecessary JPEG compression, additional downscaling or recompression on receipt. Display at an appropriate resolution for the 4K panel.
- Keep existing no-distortion behavior and previously agreed framing rules. Check actual layout bounds at runtime rather than assuming panel pixels equal Android view pixels.

### Control Center placement and interaction
- The Control Center button/background at the top-right was reported as extending outside the wallpaper / image display area. Correct its position and clipping so the complete control is contained within the intended image area and screen bounds.
- The dropdown Control Center was previously reported as not opening or not being usable; D-pad / remote navigation was also reported as not working correctly. Verify opening, closing, focus order, selection, back navigation and visibility on the Sony remote.
- Preserve the approved Apple-TV-inspired continuous panel: compact quick-access controls at the top, clear settings rows below, glass surfaces and subtle light-blue edge treatments.
- The compact top quick-access row previously specified WLAN, Bluetooth and Ton; settings rows below include Anzeige, Hintergrundbild and Sleep-Timer. Keep the agreed grouping and labels unless a later user decision changes them.
- Keep the Control Center's existing glass language and subtle Aero-like edges; do not replace it with heavy outlined tiles.
- The user's current clarification for the audio button is the separate Sony quick-setting selection panel with exactly the options TV-Lautsprecher and Audiosystem. This is distinct from the earlier general Sony "Ton" settings page. Keep those two destinations clearly distinguished.

### Continue Watching presentation
- The user previously reported that Continue Watching showed text only and no images, including for Disney+, Prime Video, HBO Max and RTL+.
- The current black-card symptom is a continuation of that earlier artwork defect. Keep the existing data retrieval unless evidence proves it faulty; investigate poster URI access, HTTPS loading, cache, decoding and ImageView display.
- The media row should show real provider artwork and the actual playback progress, not synthetic or unrelated artwork.

### Background color selection and visual consistency
- User explicitly expects selectable launcher background colors. The feature was discussed and colors were previously predetermined in conversation, but no selection UI was included in Beta 0.6.
- Recover the exact agreed color palette from conversation history before implementation. Do not invent replacement colors.
- Add a visible color-selection control, apply the selected background consistently across relevant launcher / Control Center surfaces, and persist the choice.
- Audit overall design consistency: surfaces, gradient, backgrounds, focus states, borders, typography, spacing, icon scale and image bounds should read as one coherent design.

### Acceptance checks for visual work
- Compare screenshots on the Sony XR-65X94J against the earlier approved layout and dimensions.
- Verify all app icons / tiles are compact and consistent, with no unwanted heavy outlines.
- Verify the wallpaper fills the intended horizontal area without distortion and the top-right Control Center control remains inside the image / screen bounds.
- Verify gradients, glass surfaces and focus effects are present and consistent.
- Verify Control Center remote navigation end-to-end.
- Verify phone-imported photos retain sharpness and detail.
- Verify Continue Watching cards show actual artwork and progress where providers supply them.


## Product direction update — 2027-01-02: functional cleanup, glass on app tiles, real wallpaper delivery

### Remove non-functional controls
- Audit every visible control, slider, toggle, menu item and shortcut in the launcher and Control Center against its actual action.
- Remove controls that do not perform a real, supported action. Do not leave decorative or placeholder controls that imply functionality.
- Keep a control only when its action is implemented and can be verified on the target Sony XR-65X94J. If an action is unsupported on Android TV 12 / this Sony model, remove it or clearly omit it rather than exposing a dead setting.
- The glass-strength control is an explicit exception: retain and finish it as a real setting, not a cosmetic-only slider.

### Glass surface: launcher tiles and icons included
- The adjustable glass effect must apply consistently to all intended glass surfaces, including app tiles / icon cards, not only the Control Center or background panels.
- The user must be able to adjust glass intensity and see the change immediately; persist the selected value and apply it consistently after relaunch.
- Audit both the card surface behind each app icon and the tile's focus state. Preserve icon artwork sharpness and do not wash out, blur or tint the icon image itself; the glass treatment belongs to the surrounding surface / overlay.
- Research implementation patterns from existing Android TV launchers before changing the current renderer. Relevant references found:
  - `tlfares/GlassLauncher`: precomputes a blurred static backdrop once at reduced resolution, then each glass panel draws its matching backdrop region with tint, specular highlight, inner glow and rim. Its README explicitly targets Android 7.1+ and explains why it avoids per-frame blur on modest TV GPUs.
  - `B0redDev/glass-launcher`: framework Views, app banner tiles with focus zoom and gloss sweep, a backdrop / glass frame split, and a lightweight implementation tested on a Xiaomi Google TV 14.
  - `KoolestTVLauncher/Koolest-TV-Launcher`: describes glass-edged menu/settings, background sampling behind moving panels, and a light sweep on focused posters.
- These are design / engineering references, not code to copy blindly. Check licenses, Android API compatibility, and performance on the Sony XR-65X94J (Android TV 12) before choosing an approach. In particular, do not depend on Android 13+ AGSL shaders as the only path.
- Acceptance: changing glass intensity visibly changes app tile surfaces as well as Control Center surfaces; focus remains readable; no frame drops or clipping during D-pad navigation.

### Wallpaper library and actual animation
- The user reports that the launcher still shows standard backgrounds and that the offered animated backgrounds do not visibly animate. Treat the current wallpaper experience as not delivered, regardless of catalog / renderer classes already present in source.
- Audit the end-to-end route from picker entry → source selection → catalog response → preview → selected wallpaper persistence → renderer source → visible playback. Identify why the existing library sources are not reaching the actual home background.
- Current source code advertises three catalog sources: Wikimedia Commons, Museum Open Access, and Animated CC0. The animated catalog currently reads `notgamermx/wallpaper` catalog entries with separate video URLs; `WallpaperRenderer` uses Android `VideoView` with lifecycle / visibility gates and a static poster fallback. Verify that the picker actually exposes these sources, that a selected animated entry passes its `videoUrl` through to the renderer, that the video is a supported codec/container on the Sony, and that playback really starts and loops. Do not label a background animated unless motion is visibly playing on the TV.
- Investigate why the user continues to see default backgrounds despite the existing library code. Confirm the selected wallpaper preference, image/video source, network response, cache, renderer binding and fallback path. Show an honest error / unavailable state rather than silently reverting to the default wallpaper.
- Improve the actual library quality and presentation: curated high-resolution still images, strong visual variety, categories / useful previews, correct attribution and license metadata, and genuinely animated high-quality loops. Do not use a low-resolution preview as the final 4K wallpaper.
- Preserve the prior image decisions: full-bleed left/right wallpaper, no aspect-ratio distortion, 3840 px source-width target where available, no unnecessary recompression or downscaling of user-imported phone images, and correct runtime view bounds.
- Acceptance: choose a still from each available source and confirm it persists after restart; choose an animated entry and observe continuous motion, correct looping, pause/resume behavior and a graceful static fallback on the Sony XR-65X94J.

### Completion rule
- A feature is not complete because a class, slider, menu entry, catalog source or preference key exists. It is complete only when its full user-facing path works and has been tested on the target TV.
- Remove non-working controls instead of carrying them forward as visual promises. Do not make unrelated code changes while addressing one item.


## Wallpaper implementation update — 2027-01-02

### Implemented in code (build / TV validation still pending)
- Added a NASA Image and Video Library gallery source with separate search groups for deep space, James Webb, Earth, Moon and Mars. The gallery resolves preview images from NASA search results and original image files from NASA asset manifests; it retains NASA photographer / center metadata and links to NASA media-use guidance.
- Added a curated NASA 4K Cosmic Cliffs image as the first-run wallpaper URL. A user-selected wallpaper continues to take precedence and is not overwritten by the default.
- Added a visible dark-blue gradient behind the wallpaper image so the hero area is not empty black while loading or when the network is unavailable.
- Muted video wallpaper playback so ambient scenes cannot unexpectedly play TV audio.
- Changes are on `beta-0.6-development`; they are not yet validated on the Sony XR-65X94J. The default NASA image currently downloads on first use and is cached by the existing wallpaper cache; it is not yet bundled as an offline APK resource.

### Further gallery work still required
- The existing CC0 animated catalogue is a community collection of 24 stylized 1920×1080 scenes. It is not a substitute for the requested premium photorealistic fireplace, aquarium and other ambient scenes.
- Researched Plume Launcher as the likely launcher reference the user meant (not Bloom): it documents 250+ Apple, Amazon and NASA scenes and downloads selected scenes on demand. Its own assets must not be copied without confirming their individual reuse terms.
- Pexels has suitable 4K fireplace and aquarium examples, including 3840×2160 clips, but its API requires an API key and individual content / redistribution terms must be checked before integrating assets into the launcher. Do not scrape page download endpoints or hard-code guessed CDN URLs.
- NASA's official image library and NASA Scientific Visualization Studio are viable high-quality sources for space / Earth imagery and some 4K video. Confirm individual media credits and whether clips are suitable seamless loops before adding them to Ambient Studio.
- Next: build and validate the current NASA/default-wallpaper path on the Sony; then add legally cleared 4K fireplace / aquarium collections from a source that supports reliable direct media access and caching.
