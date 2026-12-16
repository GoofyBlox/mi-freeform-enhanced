# Mi-FreeForm Enhanced

[![Android build](https://github.com/GoofyBlox/mi-freeform-enhanced/actions/workflows/android.yml/badge.svg)](https://github.com/GoofyBlox/mi-freeform-enhanced/actions/workflows/android.yml)
[Releases](https://github.com/GoofyBlox/mi-freeform-enhanced/releases) · [Changelog](app/update.md) · [Integration guide](open_api.md)

**3.1.0 · `com.goofyz.freeform`**

Open an app in a movable window without leaving the app underneath. Launch from the sidebar, Quick Settings or supported notifications. Choose a light, dark or system theme, then adjust window opacity and corner radius under **Settings → Appearance**.

## Get started

1. Install a signed APK from **Releases** when available. For testing, download the **debug** artifact from a successful [Actions run](https://github.com/GoofyBlox/mi-freeform-enhanced/actions/workflows/android.yml) and unzip it.
2. Start [Shizuku](https://shizuku.rikka.app/guide/setup/) or use Sui on a compatible rooted device. Authorize **Mi-FreeForm Enhanced**, not the original Mi-Freeform package.
3. Grant overlay access when prompted. Enable the sidebar service and choose your favorite apps. Only grant accessibility or notification access if you use the corresponding features.
4. Open an app from the sidebar. Look for the two purple grips near the bottom corners of the window.

The APK declares Android 8.1 as its minimum. Android 10 or newer is recommended. Floating windows depend on system display and input APIs; support varies by device, ROM and app. Xposed integration is optional.

## Window controls

| Control | Action |
| --- | --- |
| Drag either purple grip | Resize horizontally, vertically or diagonally while preserving proportions |
| Tap either grip | Toggle between compact and large sizes |
| Drag the center of the bottom bar | Move the window |
| Drag the center into a screen corner | Minimize; tap the thumbnail to restore |
| Tap the left end / hold it | Close / move the app to the main display |
| Tap the right end / hold it | Go back / send the window to the background |
| Double-tap the center | Rotate when manual rotation is enabled |

For a different shape, enable **Independent width and height** in Settings and reopen the window. Drag sideways to change width or vertically to change height. Some apps restart when their display dimensions change. Leave this setting off for those apps.

## Troubleshooting

- **Window does not open:** Check that Shizuku is running and permission is granted. Wireless debugging setups may need to restart Shizuku after a reboot.
- **No grips:** Restore a minimized window first. Bring a background window to the front before resizing it.
- **Touches miss their targets:** Reopen the window with independent resizing off and default display scaling. If it persists, report the affected app, device, Android version and orientation in [Issues](https://github.com/GoofyBlox/mi-freeform-enhanced/issues).
- **Update rejected:** Android requires the same signing certificate for updates. Debug builds from separate runners may use different keys. Uninstalling a conflicting build clears local preferences.

## Build and publish

Use JDK 11, Android SDK 32, Build Tools 30.0.3 and the included Gradle wrapper.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
```

| Output under `app/build/outputs/apk/` | Purpose |
| --- | --- |
| `debug/app-debug.apk` | Installable test build, not for publication |
| `release/app-release-unsigned.apk` | Optimized build requiring your own signature |

Keep your signing key outside the repository. Set `KEYSTORE` and `KEY_ALIAS` locally, put Android Build Tools on your PATH, and let `apksigner` prompt for passwords.

```sh
apk=Mi-FreeForm-Enhanced-3.1.0.apk
apksigner sign --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" --out "$apk" app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose --print-certs "$apk"
sha256sum "$apk"
```

Before publishing, install the signed APK on a test device. Check authorization, both grips, rotation, touch accuracy, minimize/restore and service restart. Publish the signed APK with its checksum and matching source tag. Keep the same key for future releases.

## Credits and license

English-language fork of [Mi-Freeform v2.5.18](https://github.com/sunshine0523/Mi-Freeform/tree/v2.5.18) by sunshine0523. This edition changes the package, interface and resize controls and removes Bugly crash reporting.

Copyright (C) 2021–2022 sunshine0523. Distributed under [GPL-3.0 or later](LICENSE), without warranty.
