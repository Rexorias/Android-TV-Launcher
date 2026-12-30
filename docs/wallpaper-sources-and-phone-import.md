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
