# Smoke test, API 24

| Check | Result | Detail |
|---|---|---|
| APK installs | pass | Success |
| Cold start | pass | am start -W TotalTime: [579, 547, 533] ms (emulator) |
| Title is shown | pass |  |
| No-flash device shows a message and opens in Screen mode | pass |  |
| Screen light opens | pass |  |
| Screen light closes | pass |  |
| Settings opens | pass |  |
| Switches change | pass |  |
| Back returns to the main screen | pass |  |
| Preferences survive a restart | pass | launch=True vibration=False |
| Landscape layout shows the power button | pass |  |
| 1500 random UI events without a crash or ANR | pass |  |
| No crash in logcat | pass |  |

- Memory after start: 17 MB total PSS (emulator)
- Emulator reports a camera flash: no
