# TV Home

A custom home screen for Google TV (tested on TCL, Android TV 14). Built with Kotlin and Jetpack Compose for TV.

It shows a clock and the apps you have picked, at most six per row. Below the apps
is a hidden gear: the first Down press from the bottom row reveals it, the second
focuses it (Up or Back hides it again). It opens edit mode: OK picks up an app,
Left and Right move it, OK drops it and Back undoes the move. Down selects the
trash can below the picked-up app, and OK then removes the app (after asking).
The + card adds an app from the list of installed apps. The back arrow at the
bottom, or Back, exits edit mode.

## Build and install

1. Turn on developer mode and wireless debugging on the TV.
2. Pair and connect:
   ```
   adb pair <tv-ip>:<pairing-port> <code>
   adb connect <tv-ip>:<port>
   ```
3. Install:
   ```
   ./gradlew installRelease
   ```
   The release build is optimized and noticeably faster than `installDebug`. Both
   are signed with the same debug key, so they can replace each other.

The app shows up among the TV's apps as "TV Home".

## Slideshow from Google Drive

The home screen can show a background slideshow of the pictures in one or more
Drive folders. The TV reads the folders with a Google Cloud service account, so it
never needs to sign in and only sees what you share with the account.

1. Create a project at [console.cloud.google.com](https://console.cloud.google.com)
   and enable the **Google Drive API** under APIs & Services → Library.
2. Create a service account under IAM & Admin → Service Accounts (no roles needed).
   Create a key for it under Keys → Add key → JSON.
3. Save the key as `app/src/main/assets/drive-service-account.json`. The file is
   gitignored and must never be committed.
4. Share the Drive folder as Viewer with the service account's email address
   (`client_email` in the key file). Share several folders for several albums.
5. Build and install the app again.

Add pictures by sharing them to the folder, for example from Google Photos with
Share → Drive. The TV fetches changes at most every 15 minutes while the home
screen is showing and stores the pictures downscaled, so the slideshow works
offline too.

## Making it the home screen

Google TV has no setting for changing the home screen. Instead, an accessibility
service in the app catches the Home button and opens TV Home. The same service
opens TV Home when the TV starts, both on a cold boot and when it wakes from
standby. Google's home screen stays installed and comes back if the service is
turned off.

One-time steps after the first install:

```
# TCL blocks apps that may not autostart (same as "Autostart" in the Guard app)
adb shell appops set io.github.sunckist.tvhome AUTO_START allow

# Turn on the service (or: Settings → Accessibility → "TV Home – Home-knappen")
adb shell settings put secure enabled_accessibility_services io.github.sunckist.tvhome/io.github.sunckist.tvhome.home.HomeButtonService
adb shell settings put secure accessibility_enabled 1
```

The `settings put` command replaces the list of enabled accessibility services.
If you have other services enabled, add TV Home to the list instead (separated by `:`).

Simulated key presses (`adb shell input keyevent`) don't go through the service, so
test the Home button with the real remote.
