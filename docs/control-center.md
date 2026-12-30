# Control Center: initial concept and capability boundaries

The Control Center is a right-side panel inside the launcher. The first implementation is intentionally launcher-local; it does not draw over other apps and does not require an Accessibility Service or overlay permission.

## Initial baseline

| Area | First implementation | Cross-device status |
| --- | --- | --- |
| Wi-Fi and network | Open Android network settings | Public settings intent; screen layout varies by TV |
| Picture and display | Open display settings | Public settings intent; vendor pages vary |
| Sound | Open sound settings | Public settings intent; vendor pages vary |
| Do Not Disturb | Open Zen Mode settings where available | Availability and behavior vary by Android build |
| All settings | Open device settings | Public settings intent; vendor pages vary |
| Close / back | Close the panel and return to launcher | Launcher-controlled |

The panel can be opened with its on-screen control or the remote's MENU key. Back closes the panel.

## Direct controls deliberately not faked

A normal third-party launcher cannot reliably toggle Wi-Fi, change system volume, change brightness, power off the TV, or put every TV into standby through one universal public API. Those actions need a supported public API, an explicit user-granted service, or a manufacturer adapter. Until then, the UI must open the relevant settings page or clearly mark a capability as unavailable. It must never display a switch that appears to have changed system state when it has not.

## Planned capability layer

1. Detect Android version and available system activities.
2. Add a common capability interface for network, audio, display, DND, and power.
3. Use public Android APIs as the baseline.
4. Add vendor adapters only when their behavior is documented and tested on actual hardware.
5. Show unavailable actions as disabled or route to system settings.
6. Test on Sony XR-65X94J first, then validate TCL and Philips models separately.

## Visual and performance direction

The panel uses a dark translucent surface, rounded corners, a dimmed background, large focusable remote-friendly rows, and a short slide-in transition. Future Mini, Medium, Max, and Custom profiles will control transparency, blur, shadows, and animation. The current panel does not yet implement dynamic blur or full custom styling.
