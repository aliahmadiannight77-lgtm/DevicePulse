# DevicePulse

Native Android device-monitoring app, based on the approved concept 18. **No WebView, website, browser or backend.** Android 9 (API 28) and later.

## Version 1.3.0 (source update; APK signing pending)

- Redesigned native history charts with clear color-coded values, restrained gradient fill, labeled time/value axes and point selection.
- 1, 5, 15 and 30 minute views, optional detail scaling for percentage charts; observed-sample minimum, maximum, arithmetic mean and count.
- RAM and storage percentages calculated directly from bytes without integer rounding, battery temperature retains its sensor-reported precision, and battery voltage/current histories use actual OS readings where available.
- Old five-column history is migrated without fabricated voltage/current measurements. CSV exports the expanded six measurement columns plus timestamp; missing samples remain gaps.
- No new permissions or background collection. Battery current sign is the Android-reported charging/discharging direction.
- All 58 deterministic checks and Android SDK 35 compilation passed; physical-device rendering is not yet verified. An installable update requires the original signing key.

## Version 1.2.0

- Refined blue pulse adaptive icon inspired by the original.
- Four native tabs: Home, Hardware, Sensors, History; rounded native options sheet.
- Local 30-minute history: battery percentage, temperature, RAM/storage usage with timestamped charts and CSV sharing/clearing. Observations are taken only while the app is visible. No invented measurements or background monitoring.
- Real light, proximity and magnetic-field readings when exposed by the device; motion sensors remain available.
- Precise battery temperature, signed current and calculated battery power, Android security patch/kernel, estimated network bandwidth and validation state, PSS memory and Android low-memory flag.
- Clear storage data-partition labeling; one-tap quick check based on actual reported readings, not an arbitrary score.
- Copy/share device report and sensor lifecycle management. No Internet permission.

## Version 1.1.0

- English interface is consistently left-to-right even when the phone uses Persian or Arabic.
- Redesigned adaptive launcher icon with device diagnostics motif.
- Three native tabs: Overview, Hardware and Sensors.
- Battery charge, charging state, temperature, health, voltage, current, power source and supported time remaining.
- Storage and RAM usage, free space and total capacity.
- Hardware ID, available CPU cores, ABI, screen resolution, display density and refresh rate.
- Active network transport, manufacturer, uptime and battery-saver status.
- Available sensor inventory, live accelerometer and gyroscope values (when supported).
- Manual and five-second foreground refresh; motion sensors are only registered on the Sensors tab while foregrounded.

All values use Android APIs; unavailable values are explicitly labeled. Temperature is from the battery sensor (not CPU). Storage is the usable data partition. Current is the reported instantaneous battery current; charge counter is remaining charge, not design capacity. No Internet permission, analytics, accounts, remote servers or personal identifiers; the normal ACCESS_NETWORK_STATE permission reads only connection type.

## Build and verification
Open in Android Studio (JDK 17+ / Android SDK 35 / Gradle 8.9) and use **Build > Build APK(s)**, or run `gradle :app:assembleDebug`.
The supplied standalone build script compiles, packages and signs a development APK using the official Android SDK command-line tools and a JDK without Gradle dependencies.

```bash
./scripts/test-calculations.sh
./scripts/build-apk.sh
```

Set `ANDROID_SDK_ROOT` and `JAVA_HOME` first. The debug signing key is not included in source or committed; existing app updates require the same signer and a higher version code. The standalone script now refuses to generate a replacement key silently; use `./scripts/build-apk.sh --unsigned` to compile without signing when the original key is unavailable. An unsigned APK is not installable.

Version 1.0.0 was installed on the user's Samsung Galaxy A10 running Android 9. Version 1.1.0 corrects the observed RTL alignment, uneven cards and long device-field wrapping. Local compilation, 14 calculation checks, Android 9 signature validation and same-signer upgrade compatibility passed. The user confirmed v1.1.0 launched on their Galaxy A10; full physical-device testing of v1.2.0 is pending. Version 1.2.0 passed 30 deterministic calculation/history checks and Android 9 signature validation with the same signer.
