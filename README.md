# my-music-library

A native, **read-only** Android app (Kotlin + Jetpack Compose, Material 3) that presents a
music catalogue — artists, albums, discs, tracks, the USB play position, lyrics, and library
statistics.

The catalogue is **fetched at runtime** from a public S3 bucket and **cached on the device**.
The app downloads the data once and is then fully usable **offline**; it re-checks for updates
automatically while open (every hour) and on demand from Settings.

There is no backend owned by this repo: the catalogue artifacts are generated and uploaded by
the separate **Music project**.

## Features

- Browse the whole catalogue: artists, albums, discs, and tracks.
- **Album cover art wherever available**, fetched on demand and cached; a deterministic
  gradient + initials placeholder is shown when no art exists.
- Per-track number, duration, size, **USB position** (`#n` / `N/A`), and a lyrics indicator.
- Dedicated destinations: **Home, Artists, Albums, Tracks, Lyrics**, plus **On USB**,
  **Search**, and **Settings/About**.
- Global search across artists, albums, and tracks (an album match reveals its tracks).
- **Featured covers** on Home rotate randomly.
- **Settings → Update library** for a manual refresh; the app also refreshes automatically
  every hour while open.
- Material 3 with Material You dynamic colour on Android 12+, a curated fallback scheme,
  light/dark/system modes, adaptive bottom bar ↔ navigation rail, and edge-to-edge layout.

Not in v1.1.0: audio playback, in-app editing.

## Requirements

- JDK 17–21 (JDK 21 works).
- Android SDK with platform 35 (path in `local.properties`, git-ignored).
- A network connection on first run (to download the catalogue). After that the app works
  offline.

## Build & test

```bash
./gradlew :app:assembleDebug            # build the debug APK
./gradlew :app:testDebugUnitTest        # unit tests
./scripts/pre-commit.sh                 # the pre-commit definition (unit tests)
./gradlew :app:connectedDebugAndroidTest  # instrumented UI tests (needs a device)
```

## Data pipeline (runtime, S3)

The app reads these public objects at runtime:

| Object | URL |
|---|---|
| Library tree | `https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library/library.json` |
| Lyrics | `https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library/lyrics.json` |
| Covers | `https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library/covers/<albumId>.webp` |
| Catalogue page | `https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library/LIBRARY.html` |

The schema (v1) is produced by the Music project. `library.json` carries `sourceHash` (change
detection), `generatedAt`, `schemaVersion`, and the full tree; `lyrics.json` is keyed by track
id; covers are normalized WebP. The app caches everything under `filesDir/catalogue/` with
atomic writes. Refresh is foreground-only (launch + hourly in-app loop + manual button) — there
is no background worker.

## Architecture

Single Gradle module, three layers, unidirectional data flow:

```
app/src/main/java/com/kirill/musiclibrary/
├─ data/     LibraryApi/HttpLibraryApi, LibraryCache, CoverStore, RemoteLibraryRepository,
│            SettingsRepository (DataStore)
├─ domain/   pure models, Format rules, LibraryIndex, SearchUseCase, UsbOrderUseCase
└─ ui/       theme, adaptive nav, screens, components (cache/remote cover loader)
```

No Room/database: the data is read-only over an in-memory graph with `StateFlow`. DI is manual
(no Hilt). The application id is `ru.kirillmakeev.mymusiclibrary` (Kotlin namespace
`com.kirill.musiclibrary`).

See `plans/PLAN.md` for the v1.0.0 offline design (historical) and `AGENTS.md` for contributor
rules.
