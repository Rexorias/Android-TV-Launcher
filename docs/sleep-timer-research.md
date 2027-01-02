# Sleep timer research and implementation plan

## Repositories reviewed

### Apple-TV-themed CleanYourTV fork
Repository: https://github.com/Semihh75/Cleanyourtv-appletv
Reference: `APPLE-TV.md`

The project explicitly lists a Sleep timer inside its Control Center, alongside Wi-Fi and Power. It is built on CleanYourTV and reports testing on a Xiaomi TV A Pro running Google TV / Android 14. The README describes the feature, but this overview alone does not establish which parts are portable to other manufacturers.

### CleanYourTV Haier fork
Repository: https://github.com/abuhasanrumi/cleanyourtv-haier
Reference: `launcher/app/src/main/java/com/gathin/tvhome/Sleep.java`

This fork contains a concrete implementation:
- Timer steps: Off, 30, 60, 90, 120 minutes.
- Stores the target time in SharedPreferences.
- Schedules an AlarmManager broadcast.
- Uses exact alarms when Android permits them, otherwise a time window.
- At expiry, asks an attached AccessibilityService to perform Android's global lock-screen action.
- Checks that the alarm is not stale before acting.
- Exposes remaining minutes rounded up and a cycle function for the UI.

The implementation explicitly says many TVs do not let ordinary apps turn the television off. Its standby approach depends on the user enabling an Accessibility Service and on Android/device support for the global lock-screen action. This is not a universal public power-off API and must be tested on each target model. We should not copy this behavior blindly.

## Design for this launcher

The desired maximum is 220 minutes. Proposed choices:
- Off
- 15, 30, 45, 60, 90, 120, 150, 180, 210, 220 minutes
- Custom duration, capped at 220 minutes

The timer engine should:
1. Persist an absolute deadline, not only a decrementing counter.
2. Use AlarmManager to survive ordinary process death.
3. Restore/display remaining time from the deadline when the launcher resumes.
4. Cancel and replace any existing pending alarm when the duration changes.
5. Guard against stale alarms and duplicate expiry handling.
6. Use exact alarms only where permitted; otherwise document the possible delay.
7. Keep timer expiry separate from the power action behind a capability interface.
8. Never claim that the TV will switch off unless a tested power capability is available.

## Power integration levels

1. **No device power capability:** timer expires and clearly reports that automatic standby is unavailable. Do not fake a power-off.
2. **User-enabled Accessibility Service:** investigate the global lock-screen action as an optional adapter. Explain the sensitive permission and test behavior on the actual TV before enabling or recommending it.
3. **Manufacturer/system API:** use a documented API or privileged/system integration only when legitimately available on the device. Do not assume sideloaded third-party launchers can call privileged APIs.

## Native TV sleep timer

The reviewed repositories do not demonstrate a universal API for reading the television's own native sleep timer. Native timer read/write must remain a separate, model-specific capability and be researched on Sony, TCL, and Philips independently.

## Current status

The repository now contains an initial launcher timer implementation:

- `app/src/main/java/de/rexorias/androidtvlauncher/SleepTimer.kt` stores an absolute deadline and schedules an AlarmManager broadcast.
- `MainActivity.kt` exposes 1- and 2-minute test presets plus 15, 30, 45, 60, 90, 120, 150, 180, 210, and 220-minute presets. It displays a live countdown and offers cancellation.
- `AndroidManifest.xml` registers the non-exported expiry receiver.
- The receiver records expiry but deliberately does not attempt to power off the TV.

This is an initial implementation, not yet a verified release. The custom-duration input is not implemented yet. Reboot restoration is not implemented yet. The countdown and alarm behavior still need an Android build and on-device testing. No Sony standby or native TV timer integration is claimed.

## Sony XR-65X94J: model-specific integration research (2027-01-01)

### Confirmed native capability
Sony's product specification for the XR-65X94J lists a Sleep Timer. Sony's model-specific support material describes the native choices as 15, 30, 45, 60, 90, and 120 minutes. The native timer is the preferred power-off mechanism because the TV itself owns the timer and standby transition.

### Candidate remote-control bridge
Sony's Android TV IP Remote documentation describes IP Control authentication with a Pre-Shared Key and Simple IP Control. Sony's BRAVIA IP control documentation describes IRCC-IP, which emulates remote-control button presses over the local network. Sony's remote-controller information API can be queried at runtime to discover the IRCC commands supported by the actual TV.

A SleepTimer IRCC code is reported by community implementations for some BRAVIA models. This is a candidate only, not proof that the XR-65X94J exposes it. The launcher must query getRemoteControllerInfo and check whether a SleepTimer command is present. Do not hardcode an assumed command as universally supported.

### Proposed implementation path
1. Add an optional Sony TV connection setup in the launcher. The user explicitly enables IP Control on the TV and supplies its local IP address and Pre-Shared Key. Keep credentials in private app storage and never log them.
2. Probe the TV using getSystemInformation and getRemoteControllerInfo. Clearly report connection/authentication status and whether SleepTimer is exposed.
3. If SleepTimer is available, send the corresponding IRCC button press to open the TV's native Sleep Timer interface. Verify the exact interaction on the XR-65X94J.
4. Investigate whether the native timer can be selected and confirmed by a deterministic sequence of IRCC navigation commands. This must be validated against the actual on-screen menu and starting focus state. If the menu cannot be queried reliably, do not silently guess the selection.
5. Prefer the TV's native choices (15-120 minutes) for a true unattended standby timer. Keep the launcher's own 150-220 minute countdown clearly labelled as countdown-only unless a separately verified standby action exists.
6. If native selection cannot be automated reliably, provide a truthful assisted mode: open the Sony timer menu and ask the user to confirm the desired duration on the TV. Do not report the TV timer as armed until that confirmation is known.

### Requirements and security
- TV and launcher must be on the same trusted local network.
- IP Control / authentication must be enabled on the TV. Sony's IP Remote guide documents Pre-Shared Key setup for Android TV models.
- Use runtime command discovery and bounded network timeouts. Handle TV offline, authentication failure, and unsupported command separately.
- Do not expose the PSK in logs, diagnostics, QR codes, or repository files.
- Sony's professional-display REST API is not by itself proof that every consumer XR model supports every power endpoint. Use only the remote-control interface confirmed by the XR-65X94J.

### Current status
The launcher currently schedules its own AlarmManager countdown and records expiry only. It does not power off the TV. The Sony IRCC/IP-Control route is a promising, model-specific integration to prototype next; it has not yet been tested against the user's TV.
### Beta 0.6 prototype status
- Added `SonyBraviaClient.kt` with the documented JSON-RPC call to `/sony/system` for `getRemoteControllerInfo` and SOAP IRCC transmission to `/sony/IRCC`.
- Added a Control Center setup dialog for the TV IP address and PSK, plus a connection probe that checks the returned remote-command list for `SleepTimer`.
- The PSK is stored in app-private SharedPreferences and is not printed in diagnostics. The TV address and PSK are only used for local-network communication.
- The app currently permits cleartext HTTP because Sony's documented IRCC-IP endpoint uses HTTP. This should be restricted as narrowly as practical and used only on a trusted home network.
- The connection probe is not yet verified on the user's XR-65X94J. No SleepTimer IRCC command is sent automatically yet; the next stage is to confirm that the TV exposes it and observe exactly what the command opens.
### Important IRCC command ambiguity
Sony's published REST API reference lists `SleepTimer` and `PowerOff` / `Sleep` with the same IRCC code in its generic appendix. That means a discovered command named `SleepTimer` must not automatically be assumed to open the timer-duration menu. The prototype now compares the discovered SleepTimer code with PowerOff / Sleep and explicitly refuses to send it blindly when the codes match. In that case, use the documented native menu route (Input → Timers & Clock → Sleep timer) and test remote navigation separately.

Relevant Sony documentation:
- IRCC-IP protocol and authentication: https://pro-bravia.sony.net/remote-display-control/ircc-ip/
- REST API `getRemoteControllerInfo` response structure and command aliases: https://pro-bravia.sony.net/remote-display-control/rest-api/reference/
- Sony Help Guide for Timers & Clock and Sleep timer: https://helpguide.sony.net/tv/musltn1/v1/en-003/print.html