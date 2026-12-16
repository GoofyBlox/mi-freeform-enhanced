# Mi-Freeform integration

Launch `com.sunshine.freeform.ui.floating.FloatingActivity` to show the app picker while the keep-alive service is running. Alternatively, send this broadcast with the target package, exported activity and optional profile ID (default 0).

```kotlin
val packageName: String = "com.sunshine.freeform"
val activityName: String = "com.sunshine.freeform.ui.main.MainActivity"
val userId: Int = 0
val intent = Intent("com.sunshine.freeform.start_freeform").apply {
                    setPackage("com.sunshine.freeform")
                    putExtra("packageName", packageName)
                    putExtra("activityName", activityName)
                    putExtra("userId", userId)
                }
context.sendBroadcast(intent)
```