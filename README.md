<img src="docs/icon.png" width="96" alt="FlashLight Pro icon">

# FlashLight Pro

A small, fast, offline flashlight for Android. No ads, no accounts, no tracking,
and no permissions.

<p>
  <img src="docs/screenshots/off.png" width="200" alt="Main screen, light off">
  <img src="docs/screenshots/on.png" width="200" alt="Main screen, light on">
  <img src="docs/screenshots/sos.png" width="200" alt="SOS mode">
  <img src="docs/screenshots/settings.png" width="200" alt="Settings">
</p>

## Download

**[Download FlashLightPro-1.0.0.apk](https://github.com/mohajbtyt/flashlight-pro/releases/download/v1.0.0/FlashLightPro-1.0.0.apk)**
([all releases](https://github.com/mohajbtyt/flashlight-pro/releases))

Open the file on your phone and allow "install from unknown sources" when asked.
Each workflow run also attaches the APK as the `FlashLightPro-apk` artifact.

**Minimum Android version:** 7.0 (API 24).

## Features

- Flashlight on/off with a large animated button
- SOS in Morse code (··· ––– ···; 200 ms unit, 1/3/3/7 timing)
- Strobe, 1–15 Hz
- Screen light in white, warm or red, with adjustable brightness
- Flash brightness control on Android 13+ phones whose hardware supports it
- Optional vibration feedback, dark/light/system themes
- Optional "light on at launch" and "stay on in background"
- Preferences saved on the device
- Phones without a flash can still use the screen light

SOS and strobe always stop when you leave the app or change mode. A steady light
stays on in the background unless you turn that setting off.

## Technology

Kotlin, Jetpack Compose, Material 3, `CameraManager.setTorchMode()`, coroutines and
`SharedPreferences`. No services, no third-party libraries beyond AndroidX and
kotlinx.coroutines.

```
app/src/main/java/com/flashlightpro/app/
├── torch/      flash engine, camera access, SOS pattern
├── settings/   preferences
└── ui/         theme, components, screens, view model
```

The torch API needs no camera permission, so the app never asks for one.

## Build

Requires JDK 17 and the Android SDK (platform 36).

```bash
./gradlew testReleaseUnitTest lintRelease assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

## Signing

Without a signing key, the release APK is signed with the Android **debug** key.
It installs normally, but it is not suitable for Google Play, and because each CI
machine creates its own debug key, you must uninstall the old version before
installing a newer build.

For a permanent identity, create your own keystore, keep a backup of it, and add
these repository secrets:

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 your.jks` |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | key alias |
| `SIGNING_KEY_PASSWORD` | key password |

## Testing

The workflow runs unit tests and lint, then installs the release APK on Android
emulators (API 24 and 35) and drives it through `scripts/smoke_test.py`, which
also checks SOS and strobe timing against the emulator's camera log. Reports and
screenshots are pushed to the `ci-reports` branch.

Emulators do not have a physical LED. Real flash output, strobe timing and
brightness levels need to be checked on a phone.
