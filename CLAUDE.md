# আমলনামা — native Android app (Kotlin + Jetpack Compose)

Fully native app for the site **https://amalnama.vercel.app** — no WebView. Every site page (Quran,
hadith, dua, names, prayer, the whole logged-in dashboard, ustad/admin panels) is a Compose screen.
The site has no JSON API for most pages, so the app reads the same React Server Components payload the
site's pages use and calls the site's own server actions (see `data/site/`).

- Package: `com.muhasabah.app` · App name: `আমলনামা` (was মুহাসাবাহ; package, class names and the release file name `muhasabah.apk` stay — changing them breaks updates)
- Web app source lives in `D:\Asif\muhasabah` (Next.js). **Read-only from here — never edit it.**
  All app behaviour must be done natively in this repo.
- Brand colors: teal `#0f5257`, background `#f7f3ea`, dark `#0a1a1c`.

## Stack / versions (`gradle/libs.versions.toml`)
- Gradle 9.8 wrapper, AGP 9.4 (built-in Kotlin), Kotlin 2.5, compileSdk/targetSdk 37, minSdk 26.
- Compose BOM is pinned to `2026.09.00`: newer BOMs need compileSdk 37.1, only 37.0 is installed.
- OkHttp (disk cache + offline FORCE_CACHE fallback), kotlinx-serialization, media3 ExoPlayer,
  core-splashscreen, Firebase Messaging.

## Layout (`app/src/main/java/com/muhasabah/app/`)
- `MuhasabahApplication.kt` — shared OkHttp `http`, `catalog`, `api`, `auth`, `prayerStore`, `site` (SiteBridge).
- `MainActivity.kt` — splash, edge-to-edge, opens `url` extra (notification) / site links (VIEW intent).
- `data/` — `Models.kt`, `Http.kt` (SITE, WebView-backed CookieJar, offline cache), `Repository.kt`
  (bundled catalogs, site JSON API incl. `/api/quran`, better-auth login, `PrayerStore`).
- `data/site/` — talking to the site's pages:
  - `SiteBridge.page(path)` → `Flight` (GET with header `RSC: 1`; `LoggedOutException` on a /login redirect).
  - `SiteBridge.action(name, pagePath, args…)` → calls a `"use server"` function; its id is found by name in
    that page's JS chunks. Args are JSON values, or a `Form` (multipart) for FormData actions.
  - `Flight.kt` (parser, `firstProps("ClientComponent")`, `textLeaves`), `DashboardData.kt` (`main()` = the
    page segment, `decode<T>()`), and one `<Feature>Data.kt` per feature (Amal, Social, Me, Pages, Staff, Quran).
- `ui/AppRoot.kt` — bottom tabs (হোম, কুরআন, হাদীস, দোয়া, আমলনামা), NavHost. `siteLinks` maps website paths
  to native routes (each feature's `<feature>Links` + `coreLinks`); `Navigator.openSite(path)` uses it.
- Feature packages, each with `<Feature>Graph.kt` (`<feature>Links` + `<feature>Graph()`):
  `ui/dashboard` (home, daily amalnama), `ui/amal` (history, grid, progress, leaderboard), `ui/social`
  (messages, groups, notices, reviews, notifications), `ui/me` (profile, settings, books, bookmarks, prayer,
  offline Quran), `ui/pages` (calendar, mahram, prayer duas, library), `ui/staff` (ustad + admin panels),
  `ui/quran` (home, reader/mushaf, tafsir, audio, settings). Plus `ui/home`, `ui/hadith`, `ui/dua`, `ui/names`.
- `ui/common/` — `Components.kt`, `Loading.kt` (`rememberLoader`, `LoadContent`), `Nav.kt` (`nav()`, `SiteLink`),
  `Design.kt` (design system: `AppCard` 3D card, `HeroCard`, `HeroButton`, `QuickTile`/`TileGrid`, `StatPill`,
  `SectionTitle`, `Modifier.bounceClick`), `BottomBar.kt` (floating tab bar).
- English version: code and data stay Bangla; `ui/common/Lang.kt` translates when shown (`Text`/`Icon` from `ui.common`, `Lang.t()`; people's own words use `OwnText`).
  **Only the app's own words** (buttons, menus, settings, messages) are English. Quran translation, tafsir, hadith, dua, amal names and the printed amalnama are Bangla in both languages (owner's decision).
  Dictionary `assets/i18n/en.json` (hand-kept; new UI texts need an entry); names that must stay Bangla: `assets/i18n/keep.json`, regenerate with `npm run export-keep`.
  `node tools/i18n-extract.mjs` lists texts without English.
- `ui/theme/` — `Theme.kt` (Material schemes, status-bar icons), `Palette.kt` (`palette.*` hero/gold/status colours per
  light/dark, `heroBrush`, `Color.tuned()`). **Never hard-code `Color(0x…)` in screens** — use these or `colorScheme`.
- `data/quran/` — offline Quran: `QuranBundle` (all 114 surahs from `assets/quran/text`, tafsir 267 short/default, 164, 166, 514 bundled; 164 and 168 group ayahs, `QuranTafsirStore.get` finds the passage and fills gaps from 267),
  `QuranAudioCache` (media3 SimpleCache, kept), `QuranTafsirStore`, `QuranDownloads` (WorkManager downloads).
  Downloads screen: route `quran/downloads` (site path `/dashboard/offline`). Regenerate text: `npm run export-quran`; tafsir 267/514: `npm run export-tafsir-extra`.
  The IndoPak Nastaleeq font may NOT be bundled (QuranWBW licence) — downloaded on first use; Scheherazade New (OFL) is bundled.
- `push/` — `PushSetup` (FCM topic `all`, tag `MuhasabahPush`), messaging service, `PrayerAlarms` (local
  waqt / forbidden-time reminders, rules from the site's `src/lib/forbidden-times.ts`; re-armed on boot).
- `app/src/debug/.../ProbeReceiver.kt` — debug-only receiver that replays a request with the app's cookie
  and writes the reply to `files/probe/<out>` (for reading live payloads; GET only).
- `app/src/main/assets/data/*.json` — catalogs exported from the website. Regenerate with `npm run export-data`.
  Mahram / salat-duas / juz data: from `D:\Asif\muhasabah` run
  `node_modules/.bin/tsx --tsconfig tsconfig.json D:/Asif/muhasabahapp/tools/export-pages-data.ts`
  (both only read the website repo and write here).
- `resources/make-assets.mjs` — renders launcher icons (emblem only), `app_logo`, `splash_icon` (emblem + Bangla name) from `resources/logo-source.webp` (the owner's logo)
  (`npm run assets`).

## Commands (PowerShell, from repo root)
- First set: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`
- Debug APK: `.\gradlew.bat assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk` (slow on the emulator: ~20 s start)
- Release APK (R8, fast, ~8 MB, for phones): `.\gradlew.bat assembleRelease` → `app\build\outputs\apk\release\app-release.apk`.
  Signed with your key from `keystore.properties` (git-ignored) if present, otherwise the debug key (sideload only).
- Test app beside the real one (never released): `.\gradlew.bat assembleLocaltest` → `app\build\outputs\apk\localtest\app-localtest.apk`, package `com.muhasabah.app.test`,
  "আমলনামা টেস্ট", talks to `http://localhost:3100` = the website built and started on this PC with a throwaway database
  (`adb reverse tcp:3100 tcp:3100`). Use it to try website + app changes before anything goes live.
- Automatic releases: `.github/workflows/release.yml` builds, signs and publishes a GitHub release on every push to
  `master` that touches the app (versionCode = 10 + run number, name 2.(6 + run)); `[skip release]` in the commit skips it.
  Needs repo secrets KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD, GOOGLE_SERVICES_JSON (the user adds them).
  Installed apps update themselves (`update/AutoUpdate.kt`: WorkManager + PackageInstaller, silent on Android 12+ once
  "install unknown apps" is allowed; installs only while the app is not on screen). Local `-PupdateBase=` is for tests only.
- Install: `adb install -r app\build\outputs\apk\debug\app-debug.apk` (adb in `%LOCALAPPDATA%\Android\Sdk\platform-tools`)
- Emulator: AVD `Medium_Phone_API_37.0`; start with `-gpu swiftshader_indirect -memory 4096 -no-snapshot-load`.
  `-gpu host` left the screen white/black on this PC; default 2 GB memory → ANR dialogs.
  Right after boot the first app frame can stay black for a few seconds, and "Pixel Launcher isn't
  responding" dialogs appear for a while — tap Wait / relaunch the app.
- Screenshot: `adb exec-out screencap -p > screen.png`; text dump: `adb shell uiautomator dump`
  (in Git Bash set `MSYS_NO_PATHCONV=1`). Quote deep links containing `&` inside `adb shell "am start … 'url'"`.

## Firebase push
- The user places `google-services.json` at `app/google-services.json` themselves (git-ignored).
  The google-services Gradle plugin is applied only when that file exists.
- Never ask for, print, or commit keys/secrets or that file's contents.
- Send from Firebase console → Messaging → target Topic `all`. Optional custom data `url` = `/path`.

## Rules
- The user runs git (init/commit/push) themselves.
- Edit source with Write/Edit or node scripts: PowerShell Get-Content/Set-Content corrupts the Bengali text.
- Test with the user's own login on the emulator; never use passwords. Site actions change real data.
