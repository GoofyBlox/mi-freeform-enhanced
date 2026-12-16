# Mi-FreeForm Enhanced 3.0.0

English edition of [Mi-Freeform v2.5.18](https://github.com/sunshine0523/Mi-Freeform/tree/v2.5.18), based on Mi-FreeForm by sunshine0523. Open apps in floating windows from the sidebar, notifications or a Quick Settings tile. Requires Android 8.1 or newer and Shizuku or Sui.

## Setup

Install `com.goofyz.freeform` alongside the original app. Start Shizuku and grant access to the new package. Enable the sidebar service in the app. Under Settings → Appearance, select a theme and adjust opacity and corner radius for newly opened windows.

## Build and download

Open **Actions → Build Android APK**, select a successful run and download **Mi-FreeForm-Enhanced-debug** from Artifacts. Extract the ZIP to find the debug APK.

To build locally, install JDK 11, Android SDK 32 and Build Tools 30.0.3, then run `./gradlew :app:assembleDebug`.

[Integration guide](open_api.md) | [Release notes](app/update.md)

## Library
[AppIconLoader](https://github.com/zhanghai/AppIconLoader)

[Glide](https://github.com/bumptech/glide)

[RikkaX](https://github.com/RikkaApps/RikkaX)

[Shizuku](https://github.com/RikkaApps/Shizuku)

[TinyPinyin](https://github.com/promeG/TinyPinyin)

[Xposed](https://github.com/rovo89/Xposed)

## License
```
Copyright (C) 2021-2022  sunshine0523

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.
```
