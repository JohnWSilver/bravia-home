# Bravia Home

A lightweight custom home-screen launcher for Sony Bravia (Google TV / Android TV) sets, built without Gradle.

## Features
- Full-screen home with app rows and an All Apps screen (D-pad friendly)
- Bing Picture of the Day as the background, with a readable dark scrim
- Built-in screensaver (Dream service) using the Bing photo
- Weather widget: location from your public IP via ipwho.is, forecast from Open-Meteo (no API keys)
- Background gradient that shifts with time of day and current weather
- Rows built from the TV's program data and recent app usage

## Build
Requires a JDK and the Android SDK (build-tools 35.0.0, platform android-31).

```bash
export ANDROID_SDK_ROOT=$HOME/android-sdk   # adjust to your SDK path
./build.sh
```

On first run `build.sh` creates a local signing key in `signing/` (git-ignored). Keep that folder private and back it up: updates must be signed with the same key.

`build.sh` checks for the SDK, build-tools, JDK and `zip` first and tells you exactly what's missing.

## Offline behavior
- **Background photo:** the Bing image is cached on the TV. It refreshes when it's from a previous day or older than 6 hours; if a download fails it keeps the cached photo and retries after 15 minutes. With no cached photo yet, the time-of-day gradient is shown instead.
- **Weather:** the last forecast and hourly temps are cached and shown until a refresh succeeds. Location (via ipwho.is) is refreshed once a day; if that lookup fails, the last known location is kept. If the app has never been online, the weather area stays blank.
- App rows and navigation work fully offline.

## Install
```bash
adb connect <tv-ip>:5555
adb install -r bravia-home.apk
```
Then select Bravia Home as the home app (or bind the Home button to it) in your TV settings.

Optional: grant the app usage access (Settings, Apps, Special app access, Usage access) so recent-app ordering works.
