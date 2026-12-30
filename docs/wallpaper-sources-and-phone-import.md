# Wallpaper sources and phone import

## Named source catalog

The wallpaper picker is designed around named providers rather than one merged, unattributed image list.

### 1. Wikimedia Commons
- Provider ID: `commons`
- Runtime source: Wikimedia Commons API, currently the Featured Pictures category.
- Each returned item carries the file title, artist metadata where supplied, short license label and license URL.
- This source is useful for photography, nature, places, architecture and a broad range of subjects. Individual file licenses still need to be respected.

### 2. Museum Open Access
- Provider ID: `museum_open`
- Runtime catalog: `tools/art/picks.json` from the public `KunalGehlot/rattan-launcher` repository.
- The upstream Rattan project describes its 128-image art gallery as public-domain museum works and lists the Art Institute of Chicago, Cleveland Museum of Art and National Gallery of Art among its sources.
- The upstream catalog includes title, artist, museum, source page, image URL and a per-item license field. The launcher preserves that metadata in the gallery.
- Upstream code is MIT-licensed; artwork rights remain governed by each museum's stated open-access terms. The listed paintings are marked CC0/public domain in the catalog.

Upstream references:
- Rattan Launcher: https://github.com/KunalGehlot/rattan-launcher
- Curated artwork catalog: https://github.com/KunalGehlot/rattan-launcher/blob/main/tools/art/picks.json
- CalyxOS Wallpapers: https://github.com/CalyxOS/wallpapers

CalyxOS Wallpapers is a useful model for a static JSON gallery and documents CC BY-SA 3.0 for its collection, but its current public image directories contain only placeholder files. It is therefore not currently wired in as a live image source. It can be reconsidered when its published gallery contains actual entries.

## Phone-to-TV import feasibility

This is feasible on Android TV and Google TV without a cloud account or an external upload service. Two public projects demonstrate the pattern:
- OmarchyTV: temporary LAN-only upload server, QR pairing, one-time PIN, file validation, quotas and free-space checks.
- Free My TV: TV displays a QR code, phone opens a temporary web page on the TV's LAN address, and photos transfer directly over the home Wi-Fi.

Recommended implementation for this launcher:
1. User opens **Eigene Bilder importieren** on the TV.
2. TV starts a temporary HTTP upload endpoint bound to the local network interface, generates a cryptographically random one-time token and short PIN, and displays a QR code containing the local URL and token.
3. Phone scans the QR code and opens a responsive upload page served by the TV itself. No companion phone app is required.
4. User selects one or more photos. The phone page uploads them directly to the TV over the local network.
5. TV validates MIME type and actual image decoding, file count, per-file size, total quota and available disk space. It writes generated filenames into the app-private wallpaper directory and confirms each completed file.
6. TV stops the server when the import screen closes or after a short timeout. The token is single-use/short-lived and the endpoint is not exposed to the public internet.
7. Imported photos appear as a separate **Eigene Bilder** source in the same wallpaper picker.

Privacy and safety requirements:
- No cloud relay and no account.
- LAN-only binding, one-time token plus PIN, short session timeout.
- Reject path traversal and arbitrary filenames; generate internal filenames.
- Accept only supported image formats (JPEG, PNG and WebP initially).
- Enforce file-count, per-file and total-storage limits.
- Decode/re-encode on the TV to normalize orientation and strip EXIF/GPS metadata before adding the image to the library.
- Never silently overwrite an existing personal image.
- Show an explicit completion result and allow deletion from the TV.

Android 12 does not prevent this design. The main engineering work is a small embedded HTTP server, QR generation, and robust upload validation. The current launcher build has not yet implemented or tested this receiver; this document records the verified feasibility and the planned security contract.


## Research: animated wallpaper sources on GitHub

A first scan found several potentially useful repositories. They are not all equally suitable for redistribution:

### Preferred candidate for a first test collection
- `notgamermx/wallpaper`: https://github.com/notgamermx/wallpaper
- Publishes 25 original animated WebM loops and matching still images, 1920 x 1080, six seconds each, under CC0 according to its README.
- Categories include nature, space, abstract, anime-style scenery and gaming-style backgrounds.
- This is a strong candidate for a small proof-of-concept collection. It is WebM rather than GIF, which is preferable for smooth full-screen animation and more efficient decoding. Confirm the individual files and metadata before importing them.

### GIF discovery candidate, not cleared for redistribution
- `Realdhiru/wallps`: https://github.com/Realdhiru/wallps
- Its gallery lists 55 GIFs, including several 1080p 16:9 loops, plus seasonal-adjacent themes such as Nord, Sakura and Sunset.
- Important rights warning: the repository says the wallpaper works belong to their respective artists; its MIT license applies to scripts/templates, not automatically to the images. Do not bundle or redistribute these GIFs unless each asset's own license or creator permission is confirmed. It can be used as a discovery/reference gallery only for now.

### Video collection with unclear asset rights
- `adiambassador/wallpapers`: https://github.com/adiambassador/wallpapers
- Contains MP4/WebM animated wallpapers, generally 1080p/1440p, with categories such as abstract and game/anime themes.
- No clear asset license was found in the inspected README. Do not redistribute its media without checking each creator's rights.

### Integration decision
- Do not hotlink arbitrary GitHub raw files as the production wallpaper CDN. GitHub is source hosting, not a guaranteed media-delivery service; files may move, repositories may disappear, and bandwidth/rate limits are not a product SLA.
- Maintain a curated catalog with title, category, preview, format, dimensions, duration, file size, creator/source URL and explicit asset license.
- Download approved assets into our own controlled release/storage location or package a small starter set. Keep source attribution and license text with every asset.
- Prefer WebM/MP4 for high-quality animated scenes; keep GIF as an optional compatibility format for short, small pixel-art loops.
- Seasonal Christmas/sleigh scenes were not verified in a clearly redistributable GitHub collection during this scan. We should create original seasonal loops or source them individually from repositories with explicit per-asset permissive licenses.


## Animated catalog integration status (2026-12-30)

The first animated provider is now wired into the launcher wallpaper source picker:
- Provider ID: `animated_cc0`
- Upstream catalog: `https://raw.githubusercontent.com/notgamermx/wallpaper/main/catalog.json`
- 25 entries across nature, space, abstract, anime-style scenery and gaming-style backgrounds.
- The upstream catalog lists each loop as 1920 x 1080 and `CC0-1.0`; the repository LICENSE explicitly dedicates original media under CC0 1.0.
- The app reads the catalog metadata and shows each item's preview, title, creator and license.
- On selection, the WebM URL is passed directly to Android's video renderer. The app does not persist the video file. Android may buffer network data temporarily for playback, but this is not a user-managed download.
- Static previews and full-size static images are fetched directly from their source URLs and decoded in memory; they are not saved as files by the launcher. The selected still-image URL and video URL are remembered. Mini and Medium keep the still image; Max and Custom may play the loop directly from its source URL. Playback remains subject to Android TV codec support and lifecycle gating.

Remaining validation:
- CI build must pass.
- Verify WebM decoding and smooth looping on Sony XR-65X94J / Android TV 12.
- Measure memory, temperature and frame pacing during long playback.
- If the TV does not decode a particular WebM, the static preview remains the fallback.
- GitHub is currently the upstream source for the initial proof-of-concept catalog, not a production CDN. Before a public release, move approved media to controlled product storage or package a small starter collection with its license record.


### Direct retrieval preference

The launcher uses direct source retrieval as the default:
- Catalog metadata is requested from the provider API / JSON catalog.
- Static wallpaper thumbnails and images are fetched from the original image URL and decoded in memory. No permanent image download is created by the launcher.
- Animated WebM loops are handed to the platform player as HTTPS URLs. The player can buffer while playing, but the launcher does not save a separate video file.
- A source can still impose rate limits, hotlink restrictions, URL expiry or availability changes. If a provider blocks direct playback, the static preview remains available. A controlled cache can be introduced later as an explicit optional setting, not as the default.
