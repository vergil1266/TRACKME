# TRACKME

**A private, offline movement tracker for Android â€” your life on one map, without a cloud.**

TRACKME records where you have been, how far you walked, your speed, your steps and the countries
you have visited. Everything is stored locally in a Room/SQLite database. The app has **no internet
permission at all**, no account, no ads, no analytics and no tracking SDKs.

Built for the **Samsung Galaxy A35**, runs on Android 8.0+ (API 26+).

[![Android CI](https://github.com/vergil1266/TRACKME/actions/workflows/android.yml/badge.svg)](https://github.com/vergil1266/TRACKME/actions/workflows/android.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![License](https://img.shields.io/badge/license-MIT-green)

> Replace `OWNER` in the badge URL after publishing the repository.

---

## Download

- **Signed APK:** [latest GitHub Release](https://github.com/vergil1266/TRACKME/releases/latest)
- **Source archive:** [`dist/TRACKME-1.0-source.zip`](dist/TRACKME-1.0-source.zip)
- **Build it yourself:** see [Build](#build)

## Screenshots

| Home | Map | Records |
|---|---|---|
| ![Home](docs/screenshots/01-home.png) | ![Map](docs/screenshots/02-map.png) | ![Records](docs/screenshots/03-records.png) |

| Countries | History | Time Travel |
|---|---|---|
| ![Countries](docs/screenshots/04-countries.png) | ![History](docs/screenshots/05-history.png) | ![Time Travel](docs/screenshots/06-time-travel.png) |

![Settings](docs/screenshots/07-settings.png)

---

## Features

### Automatic, battery-friendly tracking
- Transparent foreground service with a permanent notification and a stop action.
- Precise GPS via the Android `LocationManager` (no Play Services, no Google location).
- Keeps recording with the screen off; restores after reboot only if the user enabled it.
- Adaptive GPS interval when stationary, hardware step counter, distance-based fallback.
- New trip after longer stops; works with flights/tunnels through a re-anchor mechanism.

### GPS plausibility
- Rejects fixes with poor accuracy (> 60 m by default; 30/60/100 m selectable).
- Drops impossible jumps (> 65 m/s), duplicate timestamps and stationary noise.
- Speed records only from 8â€“15 second windows with accuracy â‰¤ 20 m and consistency checks.
- Sprint record over a full 400 m; no single bad GPS sample can become a record.

### Interactive world map (fully offline)
- Bundled Natural Earth 1:50m country borders â€” no tile server.
- Visited countries highlighted in the accent colour, unvisited countries grey.
- All routes as coloured lines (one colour per day), start markers and heatmap mode.
- Zoom from world view down to street-level GPS tracks, pan, double-tap, scale bar.
- Tap a route for distance, duration, average/max speed and activity type.
- Filters: All, Today, 7 days, 30 days.

### Fitness & movement statistics
- Steps per day, total steps, kilometres, moving time, average speed, top speed.
- Daily, weekly and monthly statistics; 7-day and 6-month charts; activity mix.
- Configurable daily step goal (2,000â€“30,000).

### Country statistics â€” â€œMy World Tourâ€
- Offline country detection with point-in-polygon tests against bundled borders.
- A country only counts after reliable fixes inside its borders; near borders at least
  three fixes over 60 seconds are required.
- Progress in percent, visited/open countries, first visit, visit count, places per country.
- Interactive world map with visited countries highlighted.

### Personal records
- Top speed, fastest 400 m sprint, fastest average route, longest route, farthest journey,
  longest day distance, most steps in a day/week/month.
- Each record shows value, date, place and a mini map of the route.
- Record history is kept; new records trigger a confetti animation with haptics.

### Location diary & time travel
- All days grouped by month, with distance, steps, time and average speed.
- Day detail with map, all trips, countries/places and a jump into time travel.
- Calendar of all recorded days; animated playback along the route with a moving marker,
  timeline, play/pause, seek and 1Ã—/2Ã—/4Ã—/8Ã— speed.

### Language
- **English is the default language.**
- Switch between **English** and **Deutsch** in **Settings â†’ Language**.
- The choice is stored in DataStore and restored on every app start.
- The in-app translation layer is fully offline; dates, numbers, country names and the
  notification are localized as well.

### Privacy (highest priority)
- **No `INTERNET` permission in the manifest** â€” the app cannot send data anywhere.
- No registration, no account, no cloud, no ads, no analytics, no third-party SDKs.
- All data in Room/SQLite in the app-private storage; `allowBackup=false`.
- JSON/GPX export to local files; sharing only through the Android share sheet.
- GPX import from other apps.
- â€œDelete all dataâ€ removes points, trips, days, countries, places and records.
- Transparent tracking: status always visible in the notification and in the app.

---

## Tech stack

- Kotlin 2.0, Jetpack Compose, Material 3, Navigation Compose
- Room 2.6 with KSP, WAL mode
- Foreground service (`foregroundServiceType=location`) + boot receiver
- `LocationManager`, `Sensor.TYPE_STEP_COUNTER`
- Custom Canvas map engine with Web-Mercator projection and hit testing
- Natural Earth 1:50m country polygons, GeoNames `cities15000` (districts removed)
- DataStore for settings, SharedPreferences for the step baseline

### Project structure

```
app/src/main/java/de/trackme/app/
  data/db/        Room entities, DAOs, database
  data/geo/       country index, city index, geo math
  data/repo/      single write path for tracking data
  data/prefs/     DataStore settings (incl. language)
  data/export/    JSON/GPX export, FileProvider
  data/imports/   GPX import, demo data
  domain/         GPS filter, visit tracker, record manager, time helpers
  location/       tracking service, location source, step sensor, live state
  ui/             Compose theme, screens, map engine, view model
  ui/i18n/        offline English/German localization
```

## Build

Requirements: JDK 17, Android SDK Platform 35, Build-Tools 35.0.0, Gradle 8.11.1.

```powershell
# Windows, uses the local toolchain folder if present
.\build-apk.ps1

# or with your own SDK/JDK
$env:JAVA_HOME="C:\path\to\jdk17"
$env:ANDROID_HOME="C:\path\to\android-sdk"
.\gradlew.bat :app:assembleDebug
```

The release build is signed with the included demo keystore
(`.signing/trackme.jks`, password `trackme`, alias `trackme`).
Use your own keystore before publishing.

## Install on the Galaxy A35

1. Copy `dist/TRACKME-1.0.apk` to the phone and install it.
2. Complete onboarding and grant location, background location, activity recognition
   and notification permissions.
3. For reliable screen-off tracking:
   **Settings â†’ Battery â†’ Background usage limits â†’ TRACKME â†’ Unrestricted**.
4. Start/stop tracking with the switch in the app or the notification action.

## Demo data

Use **Home â†’ Demo** or **Settings â†’ Demo Data** to load ten sample routes in Germany, Austria,
Switzerland, France and the Netherlands (12,400 steps, 5 countries, 10 routes, all 9 records).
The demo uses the same import and country-detection pipeline as real data and replaces existing
data. It can be removed with â€œDelete all dataâ€.

## Verification

- Signed release APK built and verified with `apksigner`.
- Tested on an Android 15 emulator at Galaxy-A35 resolution (1080Ã—2400): onboarding,
  permissions, foreground service, GPS recording, step counting, country/city detection,
  map, records (9/9), history, day detail, time travel, language switch and persistence,
  export/import and delete.
- `aapt2 dump badging` confirms there is **no `INTERNET` permission**.

## Known limitations

- The offline map contains **country borders and cities**, but no street tiles. Zooming in
  shows routes and GPS fixes at street scale; a street basemap (e.g. MBTiles) is intentionally
  not bundled so the app stays fully offline and independent.
- Step counting starts with tracking; steps outside a tracking session are not counted.
- On Android 14+, the system may block restarting the location foreground service after a
  reboot; the app then asks the user to open it once.

## Data sources & licenses

- **Natural Earth** 1:50m Admin-0 countries â€” public domain.
- **GeoNames** `cities15000` â€” CC BY 4.0, https://www.geonames.org/
- **Space Grotesk** â€” SIL Open Font License 1.1.
- All other content: TRACKME contributors, MIT.

---

*TRACKME stores everything on your device. There is no server that could receive anything.*
