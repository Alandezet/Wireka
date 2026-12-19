# Wireka

Android field-survey app for locally recording nearby Wi-Fi access points and Bluetooth LE advertisers with the phone's location. Observation data stays in the app's SQLite database unless you export it. JSON import merges rows and preserves existing observations; duplicate records are ignored.

## Build an APK

Open this repository in Android Studio (current stable) and let it sync Gradle, then choose **Build → Build APK(s)**. The checked-in Gradle 8.9 wrapper (`./gradlew`) downloads the matching Gradle distribution automatically. The debug APK is normally at `app/build/outputs/apk/debug/app-debug.apk`. Requires Android SDK 35; minimum Android 8 (API 26). From a terminal, run `./gradlew assembleDebug`.

## Use

Grant location permission and tap **Start survey**. Android may require enabling location services, Wi-Fi/Bluetooth, and notification permission. Android's background-location policies vary by OS version and device vendor; to survey after leaving the app, enable **Allow all the time** for location in system settings when available. Keep the foreground-service notification active. Stop the survey in the app when finished. Search by network/device name or radio identifier. The map uses OpenStreetMap tiles through osmdroid; tile access requires internet.

Export creates a JSON file using Android's document picker. Import accepts that JSON format and merges it into the local database instead of clearing it.

## Accuracy and privacy notes

Wi-Fi identity is the BSSID (not SSID), so same-name networks are kept distinct. BLE is keyed by its advertising address when Android exposes it; privacy-randomized addresses may change and cannot reliably identify a physical device. Stored coordinates mark where the phone observed a signal, not the transmitter's verified position. The app includes a deliberately rough RSSI range estimate (log-distance path-loss model, nominal -59 dBm at one metre and path-loss exponent 2.7). The map draws a circle around each observation with that estimated range as its radius, representing a possible transmitter area, not a verified location. It is **not** calibrated to each radio or phone. RSSI varies with walls, antenna orientation, interference, device hardware, transmit power, and BLE/Wi-Fi radio differences; estimates can be wrong by many times. Multiple observations are retained for later comparison, but this version does not triangulate or combine them into a statistically validated transmitter fix.

Background radio scanning is throttled or restricted by Android and manufacturers. Wi-Fi scan frequency is controlled by the operating system; BLE scanning is best-effort. Local radio collection can capture identifiers belonging to others. Use only where lawful and with appropriate consent. The app does not upload observations to a server.
