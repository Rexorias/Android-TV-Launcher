# Product scope: cross-brand Android TV launcher

## Product identity

This project is a **third-party Android TV launcher**. It is not a Sony Home replacement product, is not branded as Sony software, and is not designed exclusively for Sony televisions.

The first device used for hands-on validation is a Sony XR-65X94J running Android TV 12. The intended platform scope also includes compatible Android TV and Google TV televisions from manufacturers such as TCL and Philips, subject to their firmware and permissions.

## Compatibility strategy

Use public Android APIs as the common baseline. Do not build the core launcher around Sony-only APIs or assumptions.

Keep manufacturer- and firmware-specific behavior behind capability checks/adapters. At runtime, detect available features and provide graceful fallbacks rather than assuming every TV exposes the same controls or content.

### Common baseline
- Android TV / Google TV launcher activity and remote navigation.
- App discovery through TV and standard launcher intent categories.
- App icons, launch intents, package-change refresh.
- Local and online wallpaper selection.
- Watch Next / preview-program reading where the provider and permission allow it.
- Display of available device state and links to standard Android settings.

### Device-dependent capabilities
- Watch Next rows and deep links vary by streaming app, TV provider, firmware, and permissions.
- Wi-Fi, Bluetooth, audio, power, picture, and input controls may be restricted or exposed differently.
- Global overlays, Home-key interception, app switching, and privileged system actions may require special access or may be unavailable to ordinary third-party apps.
- Some televisions ship Android TV, others Google TV; the available system components and provider behavior can differ even on the same Android API level.

## Validation targets

1. Sony XR-65X94J, Android TV 12: first reference device.
2. TCL Android TV / Google TV devices: cross-vendor compatibility target.
3. Philips Android TV devices: cross-vendor compatibility target.

Passing on one model does not establish support for every model from that manufacturer. Record tested model, OS version, firmware/build, granted permissions, and observed capabilities.

## UI and performance

Keep the agreed visual design brand-neutral and consistent across devices. Use capability-based feature availability and four performance profiles: Mini, Medium, Max, and Custom. Device-specific optimizations must not change the product identity or force a manufacturer-specific design.
