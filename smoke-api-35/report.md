# Smoke test, API 35

| Check | Result | Detail |
|---|---|---|
| APK installs | pass | Success |
| Cold start | pass | am start -W TotalTime: [1601, 1543, 1421] ms (emulator) |
| Title is shown | pass |  |
| Torch turns on | pass |  |
| Camera service reports the torch on | pass | 12-29 09:26:21 : Torch for camera id 1 turned on for client PID 2389 |
| Brightness slider reaches the maximum level | pass | 10 / 10; slider bounds [74,1702][1006,1818] |
| Torch stays on while brightness changes | pass |  |
| 20 rapid taps end in the starting state | pass |  |
| Torch turns off | pass |  |
| SOS starts | pass |  |
| SOS flashes follow Morse timing | pass | ...---...; lit ms [242, 200, 200, 600, 598, 600, 200, 199, 199] |
| SOS leaves the torch off in the background | pass | confirmed after 2 s |
| SOS stops after leaving the app | pass |  |
| Strobe starts | pass |  |
| Strobe runs at 5 Hz | pass | 31 flashes, median 100 ms lit / 100 ms dark |
| Strobe leaves the torch off in the background | pass | confirmed after 2 s |
| Strobe stops after leaving the app | pass |  |
| Screen light opens | pass |  |
| Screen light closes | pass |  |
| Settings opens | pass |  |
| Switches change | pass |  |
| Back returns to the main screen | pass |  |
| Light on at launch is remembered and works | pass |  |
| Preferences survive a restart | pass | launch=True vibration=False |
| Landscape layout shows the power button | pass |  |
| 1500 random UI events without a crash or ANR | pass |  |
| No crash in logcat | pass |  |

- Memory after start: 25 MB total PSS (emulator)
- Emulator reports a camera flash: yes
