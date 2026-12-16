# Mi-Freeform integration

Launch `com.goofyz.freeform.ui.floating.FloatingActivity` to show the app picker while the keep-alive service is running. Alternatively, send this broadcast with the target package, exported activity and optional profile ID (default 0).

```kotlin
val packageName: String = "com.goofyz.freeform"
val activityName: String = "com.goofyz.freeform.ui.main.MainActivity"
val userId: Int = 0
val intent = Intent("com.goofyz.freeform.start_freeform").apply {
                    setPackage("com.goofyz.freeform")
                    putExtra("packageName", packageName)
                    putExtra("activityName", activityName)
                    putExtra("userId", userId)
                }
context.sendBroadcast(intent)
```