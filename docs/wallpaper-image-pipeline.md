# Wallpaper image pipeline

## Target display

The first reference device is the Sony XR-65X94J. Sony lists its panel as 3840 x 2160 pixels, 16:9. The wallpaper renderer must use the actual layout bounds at runtime; it must not assume that every future launcher screen or device has the same panel density or dimensions.

## Accepted upload formats

Initial import allowlist:
- JPEG (.jpg, .jpeg)
- PNG (.png)
- WebP (.webp)
- HEIF/HEIC (.heif, .heic) only when the device decoder reports support; otherwise the phone upload page should convert to JPEG before transfer or report a clear unsupported-format message.

Android 12 compatibility requires JPEG, PNG, WebP and several other decoders. HEIF decoding is conditional on HEVC decoder support. Sony's own published USB photo list for this TV family lists JPEG, HEIF and ARW playback; ARW is for playback only and is not part of the launcher import allowlist. The launcher uses Android app decoding, not Sony's USB media-player path, so the app must validate actual decoding itself.

Do not accept arbitrary file extensions as proof of image type. Check MIME type, magic bytes and successful decode. Reject animated/multi-frame formats in the first release, very large decompression bombs, corrupted files and unsupported raw camera formats.

## Resolution and file-size policy

- Panel reference: 3840 x 2160 (16:9).
- Preferred source resolution: at least 3840 x 2160 for landscape images intended to fill the full canvas.
- Good minimum for the full-canvas wallpaper: 1920 x 1080. Smaller sources may be imported but show a quality warning and are never falsely advertised as native 4K.
- Input maximum dimension: 12,000 pixels; input file maximum: 25 MiB per image; upload session maximum: 100 MiB and 20 images. These are initial product limits, configurable after device testing.
- Decode using bounds inspection and subsampling; never decode a huge original into a full-size in-memory bitmap.
- Store a normalized display derivative at 3840 x 2160 where source quality permits, otherwise at the source's effective resolution without artificial upscaling. Keep a small thumbnail for the picker.
- JPEG derivative quality target: 92; use lossless PNG/WebP where transparency or source characteristics justify it. Avoid repeated recompression.

The file-size limits are application safety/storage policy, not a Sony hardware limit. The Sony specification does not publish a maximum wallpaper image file size for a third-party launcher.

## Framing without cutting off faces

Use one fixed 16:9 wallpaper canvas on the home screen, sized from the actual view bounds. Never stretch an image non-uniformly.

Default mode: **show the entire photo**.
1. Apply EXIF orientation before layout.
2. Scale the original proportionally to fit inside the 16:9 canvas (FIT_CENTER). No source pixels are cropped.
3. Fill unused canvas space with a softly blurred, darkened, cover-scaled copy of the same photo.
4. Keep the sharp foreground image fully visible and centered. This works for portrait family photos and landscape photos without cutting off heads.

Optional future mode: **fill the frame**. Use a cover crop only after a user preview and manual focal-position adjustment. Do not use automatic face detection as the only safeguard, and never silently crop a family photo.

For images that are not 16:9, the UI must preview the final composition before applying it. The TV may offer a simple left/right/up/down focal adjustment for the optional crop mode.

## Performance and privacy

- Use ImageDecoder/BitmapFactory with bounds and sampling; process on a background executor.
- Cache only normalized derivatives and thumbnails; avoid retaining full-resolution originals in memory.
- Strip GPS and other EXIF metadata from the stored derivative. Keep original files only if the user explicitly enables that option.
- Keep imported photos in app-private storage, separate from public/community wallpaper sources.
- The home screen loads the cached derivative, not the phone-uploaded original.

## Verification still required

- Test the actual Sony XR-65X94J for JPEG, PNG, WebP and HEIC decode paths.
- Test large portrait and landscape photos, including family faces near all four edges.
- Measure import time, memory use and rendered sharpness on the TV.
- Tune file-size and image-count limits from observed storage and performance.


## Animated wallpapers (GIF and animated WebP)

Animated wallpapers are supported in principle on the Android 12 target. Android's `ImageDecoder.decodeDrawable` returns an `AnimatedImageDrawable` for animated GIF and animated WebP; `AnimatedImageDrawable` can be started and configured with `REPEAT_INFINITE`. The framework decodes subsequent frames on a separate thread and animates only while the drawable is displayed.

Product policy for the first animated-wallpaper implementation:
- Accept animated GIF and animated WebP only when the device decoder successfully identifies and decodes them.
- Keep JPEG/PNG/WebP still images as the default, lightweight option.
- Enforce upload limits separately for animation: initial proposal 15 MiB, maximum canvas 1920 x 1080, maximum 60 seconds, and maximum 30 frames per second. These are conservative product limits, not Android or Sony hardware specifications; tune after testing.
- Inspect frame count, dimensions and duration before accepting. Reject malformed files, extreme frame counts, oversized canvases and decompression bombs.
- Render into the same 16:9 wallpaper frame and use the same no-crop default: preserve the complete animation canvas, proportionally fit it, and fill any unused area with a blurred/dimmed still from the animation's first frame. Never crop faces by default.
- Do not upscale low-resolution animation and do not promise 4K animation merely because the TV panel is 4K.
- Provide a visible pause/static mode and automatically pause animation when the launcher is not in the foreground, the screen is off, or the device enters a power-saving state where the app can detect it.
- Only one animated wallpaper may run at a time. Stop and release the drawable when replaced or when the launcher leaves the foreground.
- Keep animation opt-in. Static wallpaper remains the default for performance and power use.

The Sony XR-65X94J / Android TV 12 combination still requires on-device validation for actual GIF/WebP decoding, smoothness, memory use, heat and long-running stability. A successful Android API decode does not guarantee that every file will perform well on the TV.


## Seasonal and themed animated wallpaper collections

The wallpaper library should support optional themed collections in addition to personal photos and community still wallpapers. Initial collection concepts:
- Winter / Christmas: gently falling snow, a sleigh crossing a winter night sky, warm window lights, subtle festive scenes.
- Spring: blossoms, fresh greenery, light rain or drifting petals.
- Summer: sunny skies, sea or landscape scenes, slow cloud movement, sunrise/sunset.
- Autumn: falling leaves, warm colors and changing light.
- Ambient / year-round: starfields, slow clouds, fireplace and other low-motion scenes.

Seasonal collections are opt-in and selectable manually. A future automatic mode may suggest or switch collections based on calendar date and local time, but must always allow the user to disable automation and choose a fixed wallpaper. Time-of-day scenes (for example sunrise, daylight, sunset and night) should use the device's local time zone and a user-configurable schedule; do not infer weather or exact sunrise/sunset unless a reliable source is available.

Keep motion calm and low-contrast so app tiles and text remain legible. Each theme should offer a static fallback and a reduced-motion option. Animated assets follow the animation size, duration, frame-rate and lifecycle limits above. Seasonal content must be licensed or original, with source and license metadata stored for community assets.


## Performance profiles and animated wallpaper policy

Animated wallpapers are optional and must never be required for the launcher to function.

- **Mini:** static wallpapers only. Disable animated playback, blur effects and expensive transitions. Use cached still derivatives.
- **Medium:** static by default. If enabled by the user and the device passes capability checks, allow only low-resolution, low-frame-rate, short, low-motion loops. Pause immediately when the launcher is not visible.
- **Max:** allow animated GIF/WebP and supported video loops (WebM/MP4) within validated device limits. Keep one animation active, decode off the UI thread, cache a poster frame and stop/release playback when backgrounded.
- **Custom:** expose separate controls for animation on/off, resolution/quality cap, frame-rate cap, blur, and motion. Always provide a static fallback.

Device capability checks and runtime monitoring take precedence over the selected profile. If decoding fails, frame timing becomes unstable, memory pressure is detected, or the TV reports low resources, automatically fall back to the cached static poster and explain the fallback in settings. Do not assume that a profile label alone guarantees that every device can play a given animation smoothly.

Initial implementation should prefer video playback for longer/high-quality scenes and GIF/animated WebP only for short, small loops. Use a lightweight player surface, one decoder at a time, and no playback when the launcher is not foreground-visible. Exact codec/container support must be verified on each target TV model and firmware.
