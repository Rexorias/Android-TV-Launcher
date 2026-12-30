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
