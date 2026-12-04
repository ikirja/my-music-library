# AGENTS.md — my-music-library

Instructions for agents working in this repository. Read this before making changes.

## What this project is

A native, read-only **Android** app (Kotlin + Jetpack Compose, Material 3) that presents a music
catalogue — artists, albums, tracks, USB play position, lyrics, statistics. The catalogue is
**fetched at runtime** from a public S3 bucket and **cached locally**; the app is fully usable
offline once the catalogue has been downloaded. There is no backend owned by this repo.

The catalogue artifacts (`library.json`, `lyrics.json`, `covers/<albumId>.webp`) and the
human-facing `LIBRARY.html` are **generated and uploaded by the separate Music project**. This
repo no longer generates data and does not bundle a catalogue.

See `plans/PLAN.md` (v1.0.0 offline design, historical), the v1.1.0 plan (in the global Kilo
plans folder), and `README.md` for the feature overview.

## Repository layout

```
.                              # Gradle root (Kotlin DSL + version catalog)
├─ app/                        # single Android module
│  └─ src/main/java/com/kirill/musiclibrary/
│     ├─ data/                 # LibraryApi/HttpLibraryApi, LibraryCache, CoverStore,
│     │                        # RemoteLibraryRepository, SettingsRepository
│     ├─ domain/               # pure models, Format, LibraryIndex, use cases
│     └─ ui/                   # theme, adaptive nav, screens, components
├─ plans/PLAN.md               # v1.0.0 source plan (read-only reference)
├─ scripts/pre-commit.sh       # the pre-commit command
└─ keystore.properties         # release signing (git-ignored; optional)
```

## Remote catalogue

- Base URL and paths live in `data/Catalogue.kt`
  (`https://s3.ru1.storage.beget.cloud/b2dcc7566caf-my-music-library`).
- The app reads `library.json` (tree + meta), lazily reads `lyrics.json`, and fetches
  `covers/<albumId>.webp` on demand.
- `library.json.sourceHash` drives change detection; `schemaVersion` guards compatibility.
- The HTTP transport is `HttpURLConnection` (no third-party HTTP/image dependency).
- Refresh is **foreground-only, every 1 hour** (launch check + an in-app loop) plus a manual
  **Settings → Update library** button. There is no WorkManager / background worker.
- Cache lives under `filesDir/catalogue/`; writes are atomic (temp + rename).

## Build & test commands

- Build debug: `./gradlew :app:assembleDebug`
- Unit tests: `./gradlew :app:testDebugUnitTest`
- **Pre-commit (definition):** `./scripts/pre-commit.sh` — runs `:app:testDebugUnitTest`.
- Instrumented UI tests (`./gradlew :app:connectedDebugAndroidTest`) require a device/emulator
  and are run manually; they seed a fixture catalogue into the cache and make no network calls.

A JDK 17–21 is required. The Android SDK path lives in `local.properties` (git-ignored).

## Release & signing

- Release signing is read from a git-ignored `keystore.properties` at the repo root
  (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Without it, `assembleRelease`
  produces an **unsigned** APK.
- Tags use the `vX.Y.Z` form (`v1.0.0`, `v1.1.0`). The signed release APK is attached to the
  GitHub release; the project's F-Droid repo consumes it.

## Commit style

Conventional Commits: `feat:`, `fix:`, `refactor:`, `perf:`, `test:`, `docs:`, `chore:`,
`build:`, `ci:`. Subject in the imperative, lower-case, no trailing period. One logical
change per commit. **Never push** unless explicitly asked.

## Changelog

`CHANGELOG.md` follows [Keep a Changelog](https://keepachangelog.com/) and Semantic
Versioning. Add notable **user-facing** changes to the `[Unreleased]` section under
`Added` / `Changed` / `Fixed` / `Removed`. Entries in English.

## Never commit

- `TEMP.md` / `TEMP_*.md` — developer-only decision logs (git-ignored).
- `keystore.properties`, `*.jks`, `*.keystore`, `release/`, `*.apk`, `*.aab` — signing/output.
- `local.properties`, `.gradle/`, `build/`, `.idea/`, `.kotlin/`, any secrets or keystores.
