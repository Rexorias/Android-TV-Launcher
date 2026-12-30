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

The repository's current Sleep Timer UI is only a prototype. This document records research and a safer architecture; it does not claim that a working countdown or TV standby action has shipped.
