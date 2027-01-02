# Wallpaper library

## Version 0.1 implementation

The launcher home screen now contains a **Hintergrundbilder** entry on the hero image. It opens a remote gallery backed by Wikimedia Commons' Featured pictures category.

The gallery:
- Requests up to 30 featured image entries from the Wikimedia Commons API.
- Loads image previews asynchronously so the TV UI thread is not blocked.
- Shows the file title, artist/creator metadata where available, and the short license label.
- Applies a selected image to the launcher hero area.
- Persists the selected image URL and attribution metadata in private app preferences.
- Reloads the selected image when the launcher starts again.

The app requires the Android `INTERNET` permission. The gallery requires a network connection. If the request fails, the dialog displays an error instead of pretending that the library is available.

## Privacy and licensing

The selected image and its metadata are stored locally in the app's private preferences. The launcher does not upload a user's personal wallpaper.

The source is Wikimedia Commons. Individual files have individual license and attribution requirements. The gallery surfaces the creator and license label returned by Commons; before any later public redistribution or bundling, each file's license and attribution must be reviewed individually. This implementation does not copy Commons images into the repository.

## Known limitations for the first TV test

- The catalog currently uses one Commons category, not a category browser.
- The selected wallpaper is stored as a Commons thumbnail URL, currently requested at 1920 pixels wide.
- No offline wallpaper download/cache manager is implemented yet.
- The gallery layout and remote-control focus behavior still need validation on the Sony XR-65X94J.
- Network and API availability have not yet been verified on the television.

## Test checklist

1. Open the launcher and focus **Hintergrundbilder** on the hero image.
2. Open the gallery with the remote's select/OK key.
3. Confirm thumbnails and creator/license labels appear.
4. Select an image and confirm it fills the hero area.
5. Leave and reopen the launcher; confirm the chosen image is restored.
6. Repeat with the TV temporarily offline and confirm the error state is understandable.
