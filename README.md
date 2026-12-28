# DevicePulse

Native Android device-monitoring app, based on the approved concept 18. **No WebView, website, browser or backend.** Android 9 (API 28) and later.

## Features
- Live battery charge and state, OS-provided charging-time estimate when available.
- Actual data-partition storage and system memory usage.
- Battery temperature and platform-reported health, details and refresh.
- Device model, Android release and build number.
- Auto-refresh every five seconds in foreground; no background tasks, networking, analytics or declared permissions.

Data comes from Android's BatteryManager, StatFs, ActivityManager and Build APIs. The temperature is battery sensor temperature, not CPU temperature. Storage is usable data partition capacity, not marketing capacity. Unsupported charging estimates display "Estimate unavailable".

## Build
Open this folder in Android Studio (JDK 17+ / Android SDK 35 / Gradle 8.9) and use **Build > Build APK(s)**, or run `gradle :app:assembleDebug`.
The supplied standalone build script also compiles, packages and signs an APK using the official Android SDK command-line tools and a JDK, without Gradle dependencies.

English interface as shown in the approved concept. App deliberately has no internet permission.
