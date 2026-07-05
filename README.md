# DeskDay Mobile

**Automatic office / home attendance tracking, in your pocket — now on
Android *and* iOS.**

DeskDay quietly notices whether you're working from the Office, from Home,
or somewhere else — by recognizing the *places* you work from — and turns
that into timelines, timesheets, attendance summaries, and compliance
reports. This is the Kotlin Multiplatform rewrite of
[deskday-android](https://github.com/appdooni/deskday-android), sharing the
domain logic **and the entire Compose Multiplatform UI** across both
platforms. Companion to [DeskDay for macOS](https://github.com/appdooni/deskday).

```
08:15  Home
09:32  Office
17:45  Home

July 1 — Office 7h 42m · Home 1h 18m → Office Day
```

## Download

| Platform | Artifact |
|---|---|
| Android 8.0+ | [DeskDay-android.apk](https://github.com/appdooni/deskday-mobile/releases/latest/download/DeskDay-android.apk) |
| iOS 15+ | [DeskDay-ios.ipa](https://github.com/appdooni/deskday-mobile/releases/latest/download/DeskDay-ios.ipa) (unsigned — sideload via AltStore/Sideloadly or a developer certificate) |

## Highlights

- **Fully automatic** — geofence / region-monitoring transitions wake the
  app when you arrive at or leave a named place; no check-ins, no timers,
  no persistent notification
- **Local-first & private** — everything stays in a JSON file on your
  phone; no account, no cloud, no telemetry; your position is compared
  against your named places and immediately discarded
- **Named locations** — Home, Office, Client Site, Co-working, Travel
- **Tracking window** — presence is only recorded during your configured
  hours (default 06:00–21:00)
- **Reports** — weekly / monthly ranges as CSV and Excel-friendly CSV,
  shared via the platform share sheet
- **Compliance** — "2 days/week in office" style policies with a live
  weekly status and 8-week trend

## How detection works

Detection is **position-first with network corroboration**:

| Signal | Weight | Android | iOS |
|---|---|---|---|
| Inside geofence | 100 | Play services geofencing | CoreLocation region monitoring |
| Wi-Fi name (SSID) | 90 | ✓ (fine location) | — (not exposed to apps) |
| Router address (BSSID) | 85 | ✓ | — |
| Local subnet | 40 | ✓ | — |
| Public IP (opt-in) | 30 | ✓ | — |

The highest-scoring named place above a threshold wins. On iOS the
geofence signal alone carries classification, which is why onboarding asks
for "Always" location access.

## Architecture

```
shared/
  commonMain   domain (classifier, day summarizer, compliance, reports),
               storage, tracking loop, and the full Compose Multiplatform UI
  commonTest   45 domain unit tests
  androidMain  (platform glue lives in androidApp)
  iosMain      CoreLocation region monitoring, file storage, share sheet,
               MainViewController() entry point
androidApp/    Android shell: Application, MainActivity, Play services
               geofencing, WorkManager safety net, FileProvider share
iosApp/        SwiftUI shell (~30 lines) hosting the shared Compose UI
```

## Versioning

The app follows **semantic versioning**. The single source of truth is
`deskday.version` in [gradle.properties](gradle.properties); it feeds the
Android `versionName`/`versionCode`, the iOS `MARKETING_VERSION`, and the
in-app About card (Settings → About shows version and author). Bump it
before merging to main; CI then tags the release `v<version>`.

## CI / releases

Every push to `main`:

1. runs the shared domain tests,
2. builds the Android release APK (ubuntu) and the unsigned iOS IPA
   (macOS runner, `CODE_SIGNING_ALLOWED=NO`),
3. creates or updates the GitHub release `v<deskday.version>` with
   `DeskDay-android.apk` and `DeskDay-ios.ipa`, so
   `releases/latest/download/…` links stay stable.

## Building locally

```sh
./gradlew :shared:testDebugUnitTest      # domain tests
./gradlew :androidApp:assembleDebug      # Android APK
open iosApp/iosApp.xcodeproj             # iOS (requires Xcode)
```

## Author

Arman Madi
