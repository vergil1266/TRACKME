# Security & Privacy

TRACKME is designed so that location data can never leave the device.

- The app declares **no `INTERNET` permission**.
- No account, cloud, ads, analytics, crash reporting or tracking SDKs.
- Data is stored in a local Room/SQLite database in the app's private storage.
- Backups are disabled (`android:allowBackup="false"`).
- Export happens only to local files and the Android share sheet, initiated by the user.

## Reporting a vulnerability

Please open a private security advisory on GitHub or contact the maintainers directly.
Do not publish location-data leaks or bypasses of the offline guarantee as a public issue
before a fix is available.

## Supported versions

| Version | Supported |
|---|---|
| 1.0.x | Yes |
