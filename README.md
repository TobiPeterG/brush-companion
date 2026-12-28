# Brush Companion

Android app and Home Assistant custom integration for Philips Sonicare toothbrushes that use the classic GATT protocol (service `477ea600-a260-11e4-ae37-0002a5d5…`, e.g. DiamondClean 9000 HX991X). Condor models (7100 series) are not supported.

## Layout

- `app/` Android app (Kotlin, Jetpack Compose, Material 3 with dynamic colors)
- `fastlane/` store listing metadata for F-Droid/Play (descriptions, icon, changelogs per versionCode)
- Home Assistant integration: separate repository https://github.com/TobiPeterG/brush-companion-ha (installation via HACS/Marketplace or manual, releases). A checkout can keep a working copy under `homeassistant/custom_components/brush_companion/`, which is not part of this Git repository.
- `.github/workflows/` CI (tests, lint, debug build) and release (signed APK, GitHub release)

## Releases

1. Set `versionCode` and `versionName` in `app/build.gradle.kts` (literal values, F-Droid reads them as text).
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (max 500 characters) and the German one under `de-DE`.
3. Tag the commit `v<versionName>` and push the tag. `release.yml` checks that tag and `versionName` match, runs the unit tests and lint, builds the signed release APK (secrets `BRUSH_KEYSTORE_BASE64`, `BRUSH_KEYSTORE_PASSWORD`, `BRUSH_KEY_ALIAS`, `BRUSH_KEY_PASSWORD`) and attaches it to a GitHub release.

F-Droid builds the app from this repository itself (no APK upload). It watches tags (`UpdateCheckMode: Tags`, `AutoUpdateMode: Version`) and adds new versions to fdroiddata automatically, so a release on GitHub and on F-Droid share the same tag. The fdroiddata recipe is kept in `fdroid/io.github.tobipeterg.brushcompanion.yml` and sent to the fdroiddata project on GitLab as a merge request.

## License

GPL-3.0-or-later, see LICENSE.

## App

Build: `./gradlew :app:assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`

Flow: grant Bluetooth permissions, scan for the brush, connect (Android will ask to bond), then the app registers a background scan for the brush advertisement and asks Android to associate the brush as a companion device. From then on the OS wakes the app when the brush advertises (it does so briefly when picked up or after a session), the app connects for that one session, reads the finished session back (storage service, record type 0), stores it as JSON and goes back to sleep. No permanent foreground service and no permanent notification; a notification only appears while the app is actually connected, and a second, silent one shows the remaining brushing time and pressure while a session runs.

Screens: bottom navigation with Home, Analytics and Tips; settings (gear icon) hold the paired brush, goals and tracked habits, Home Assistant and About. The debug screen (raw BLE log and the last recorded crash, debug builds only) is under About.

- Battery history is recorded whenever the level or charging state changes and the Home screen estimates when the next charge is due.
- Analytics aggregates 7/30/90/365 days: totals, averages, streaks, sessions per day and weekday, mode and intensity distribution, pressure time.

## Home Assistant integration

Install from https://github.com/TobiPeterG/brush-companion-ha: copy `custom_components/brush_companion` to `<ha-config>/custom_components/`, restart HA, then Settings -> Devices & services -> Add integration -> Brush Companion. Works in a container install (plain `custom_components` folder, no HACS needed). Each brush is its own config entry (name only), so several brushes can live in one HA instance. The entry is created as soon as the name is submitted, before the pairing screen: its HTTP API is already live while the QR code is shown, and the dialog's Finish/OK button only closes it. The integration keeps the data of each entry in its own `.storage` file and shows a pairing link (and its QR code in the frontend) containing the HA URL and a per-entry token.

The app has two ways to connect:
- **Pairing QR code** (Settings -> Home Assistant -> Scan QR code, or the phone camera on the link): the token is sent as `X-Brush-Token` to the integration's own HTTP API at `/api/brush_companion/{sessions,habits,brushheads,check}`. No HA account or long-lived token needed; the token can only read and write that one entry's data. The in-app scanner is CameraX (preview plus ImageAnalysis) with ZXing core decoding the luminance plane of each frame, so it needs no Play Services and no extra scanner app. It asks for the camera permission on first use; the permission list in the settings shows the same state. A pairing link opened by another camera app (deep link) opens the Home Assistant settings page and prefills URL and token.
- **Long-lived HA token** (JWT): sent as Bearer to the classic `brush_companion.*` services below (the app detects this by the `eyJ` prefix).

After the first connection is saved the app runs a full two-way sync: it pushes all local sessions, habits, brush heads and the newest battery reading to Home Assistant, then pulls what Home Assistant has and merges it into the local store. The same sync runs from the **Sync now** button in Settings -> Home Assistant, which also shows how many records were sent and how many came back new.

Services (operate on all entries, called with a Bearer long-lived token):

| Service | Purpose |
| --- | --- |
| `brush_companion.ingest_sessions` | store a list of sessions (key, session_id, started_at ISO or epoch, duration, routine_length, mode, intensity, pressure_seconds) |
| `brush_companion.get_sessions` | return all stored sessions (with `?return_response`) |
| `brush_companion.ingest_habits` | store habit entries (date, habit, done) |
| `brush_companion.get_habits` | return all habit entries |
| `brush_companion.ingest_brushheads` | store brush head records (serial, type, usage_seconds, limit_seconds) |
| `brush_companion.get_brushheads` | return all brush head records with derived wear percent |

HTTP API (per-entry token in `X-Brush-Token`): `GET/POST /api/brush_companion/sessions`, `.../habits`, `.../brushheads`, `POST .../battery`, `GET .../check`.

Sensors (one set per config entry): brushing sessions (count of non-ignored sessions + last session attributes), last session duration (duration, pressure_seconds and brush head attributes), brush head wear (wear percent + serial/type/usage/sessions attributes) and battery level (newest reading + charging/measured_at). Sessions carry `ignored: true` when the user marked them in the app; the session sensors leave them out like the app's statistics. Battery readings are pushed after every stored sample, the integration keeps only the newest one.

Old v1 entries are migrated automatically (they get a generated pairing token and keep their stored data).

## What the app reads from the handle

- Device info: model, serial, firmware, hardware, software, manufacturer
- Sonicare/Routine: handle state, brushing state, mode, intensity, timers, QuadPacer segment (`0x40a0`), easy-start stage (`0x40c0`), motor runtime (`0x4040`), handle clock (`0x4050`)
- Storage: session count, latest session id; stored session records kind 0 (routine), kind 5 (pressure summary: seconds brushed too hard), kind 4 (brush head tag id + usage) plus backfill of up to 5 older sessions
- Brush head: NFC type, serial, manufacturing date, lifetime limit/usage, ring id, wear and estimated sessions left; head swaps are detected from the serial notification
- Sensors during brushing: live pressure (value + alarm, integrated seconds too hard), handle temperature, accelerometer magnitude (gyroscope frame; stored as magnitude only)
- Diagnostics: persistent/volatile error codes, settings bitmask (adaptive intensity, scrubbing feedback, pressure feedback)
