# Mi-FreeForm Enhanced

An enhanced version of Mi-Freeform for Android.

## Features

- Open apps in floating windows
- Move and resize windows
- Minimize and restore apps
- Customize window opacity and corner radius
- Choose light, dark, or system themes
- Use Shizuku or Sui

## Requirements

- Android 8.1 or later (Android 10 or later recommended)
- Shizuku or Sui
- Permission to display over other apps

## Installation

1. Download the latest signed APK from [Releases](https://github.com/GoofyBlox/mi-freeform-enhanced/releases).
2. Install Mi-FreeForm Enhanced.
3. Start Shizuku or Sui.
4. Grant the required permissions.
5. Enable the floating window service.

**Tip:** Hold the L-shaped handle at the bottom right and drag inward to shrink the window or outward to enlarge it.

Under **Settings → Resize grip**, adjust idle and held opacity, resize sensitivity, fading and vibration.

## Build

With JDK 11, Android SDK 32, and Build Tools 30.0.3 installed, run:

```sh
./gradlew assembleDebug
```

The APK is saved to `app/build/outputs/apk/debug/app-debug.apk`.

## Credits

Based on [Mi-Freeform](https://github.com/sunshine0523/Mi-Freeform) by sunshine0523.

## License

[GPL-3.0-or-later](LICENSE)
