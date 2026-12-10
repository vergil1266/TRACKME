# Contributing to TRACKME

Thanks for helping! TRACKME is a privacy-first, offline-only Android app.

## Ground rules

- **Never add network access.** The manifest intentionally has no `INTERNET` permission.
  Do not add analytics, ads, crash reporting, cloud sync or third-party tracking SDKs.
- Keep all personal data on the device.
- User-visible text must work in **English (default)** and **German**.
  Add new strings to the German source and an English entry in
  `app/src/main/java/de/trackme/app/ui/i18n/EnTranslations.kt` (or a rule in `Translator.kt`).
- GPS/record changes must not weaken the plausibility filters.

## Development

```bash
git clone https://github.com/OWNER/TRACKME.git
cd TRACKME
# JDK 17 + Android SDK 35
./gradlew :app:assembleDebug
```

Install the debug APK on a device/emulator, complete onboarding and enable tracking.
For test data use **Home → Demo** (it uses the real import pipeline).

## Pull requests

1. Fork the repository and create a feature branch.
2. Keep changes focused; do not reformat unrelated code.
3. Describe what you changed and how you tested it (device/emulator, Android version).
4. By contributing you agree that your work is licensed under the MIT License.

## Code style

- Kotlin, 4 spaces, no wildcard imports.
- Compose UI follows the existing dark neon design (Material 3, rounded cards).
- Room schema changes need a migration and a version bump.
- No new dependencies unless they are offline and privacy-respecting.
