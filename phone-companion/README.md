# SlideRemote - Android companion

Receives the messages sent by the watch app (through Garmin Connect Mobile) and forwards each one over HTTP to the relay running on the PC (`../pc-relay/relay.py`, port 8765).

## Requirements

- Android 8.0 or newer (minSdk 26) with **Garmin Connect** installed and the Forerunner 165 already paired.
- **Android Studio** on the PC (it brings the Android SDK and Gradle).
- The Garmin SDK is downloaded automatically from Maven Central (`com.garmin.connectiq:ciq-companion-app-sdk:2.4.0`); nothing to install by hand.

The Gradle, Kotlin and SDK versions mirror Garmin's official sample (`garmin/connectiq-android-sdk`, "Comm Android").

## Build and install

1. Android Studio -> *Open* -> select **this folder** (`phone-companion`, the one with `settings.gradle.kts`). Wait for the first Gradle sync (it downloads a few hundred MB).
2. On the phone: *Settings -> About phone* -> tap *Build number* 7 times -> *Developer options* -> enable **USB debugging**.
3. Connect the phone to the PC over USB and accept the debugging prompt on the phone.
4. Pick your phone in the toolbar and press **Run**.

## Use it

1. Start the relay on the PC (`python relay.py`) and allow the Windows firewall prompt for **private networks**.
2. Find the PC's IPv4 address on the Wi-Fi adapter (`ipconfig`).
3. Open the app on the phone, type that address and tap *Save IP*.
4. Test **phone -> PC** first with the app's *Previous / Next* buttons (PowerPoint in slide show mode and focused).
5. Then open SlideRemote on the watch and press a button.

## Notes

- **Keep the app open in the foreground** while presenting. The screen is kept on so Android does not suspend the app and drop the link to the watch.
- `WATCH_APP_ID` in `MainActivity.kt` must equal the `id` in `watch-app/manifest.xml` (32 hexadecimal characters).
- The app uses plain HTTP inside your local network (`usesCleartextTraffic` is enabled) and the relay has no password. Do not use it on public networks.
