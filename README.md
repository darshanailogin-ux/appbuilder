# Growth Desk (Android)

A WebView app that runs `app/src/main/assets/index.html` (your Growth Desk dashboard).

## Get the APK
1. Put every file of this folder in your private repo `growth-desk-android` (root of the repo).
2. GitHub -> Actions -> "Build Android APK" -> Run workflow. (It also runs on every push.)
3. When the run is green, open it and download **GrowthDesk-APK** at the bottom, unzip, install `GrowthDesk.apk`.
4. If the run is red, open it: the "Summary" page shows the error text. Send that text to Claude.

## Update the dashboard later
Replace `app/src/main/assets/index.html` with the new file and commit. A new APK is built automatically.
Install it over the old one (same app, your data stays).

## Notes
- Needs Android 10 or newer.
- Do not uninstall the app before your data is synced; uninstalling clears the on-phone copy.
