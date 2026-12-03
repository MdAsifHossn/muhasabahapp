# মুহাসাবাহ — native Android app (Kotlin + Jetpack Compose)

Hybrid app for the site **https://amalnama.vercel.app**: prayer times, Quran, hadith, dua, 99 names
and login are native Compose screens; the logged-in dashboard (amalnama, reviews, groups, messages,
admin) and other site-only pages run in an in-app WebView that shares the login cookie.

- Package: `com.muhasabah.app` · App name: `মুহাসাবাহ`
- Web app source lives in `D:\Asif\muhasabah` (Next.js). **Read-only from here — never edit it.**
  All app behaviour must be done natively in this repo.
- Brand colors: teal `#0f5257`, background `#f7f3ea`, dark `#0a1a1c`.

## Stack / versions (`gradle/libs.versions.toml`)
- Gradle 9.8 wrapper, AGP 9.4 (built-in Kotlin), Kotlin 2.5, compileSdk/targetSdk 37, minSdk 26.
- Compose BOM is pinned to `2026.09.00`: newer BOMs need compileSdk 37.1, only 37.0 is installed.
- OkHttp (disk cache + offline FORCE_CACHE fallback), kotlinx-serialization, media3 ExoPlayer,
  core-splashscreen, Firebase Messaging.

## Layout (`app/src/main/java/com/muhasabah/app/`)
- `MuhasabahApplication.kt` — shared OkHttp client, `catalog`, `api`, `auth`, `prayerStore`.
- `MainActivity.kt` — splash, edge-to-edge, opens `url` extra (notification) / site links (VIEW intent).
- `data/` — `Models.kt`, `Http.kt` (SITE, WebView-backed CookieJar, offline cache), `Repository.kt`
  (bundled catalogs, site JSON API, better-auth login, prayer-place prefs).
- `ui/AppRoot.kt` — bottom tabs (হোম, কুরআন, হাদীস, দোয়া, আমলনামা), routes, `openTarget` maps site
  paths (`/quran`, `/dua/{id}`, `/dashboard/hadith/{book}/{n}`, `/names-of-allah`, `/dashboard`) to
  native screens; anything else opens in the web screen.
- `ui/home`, `ui/quran`, `ui/hadith`, `ui/dua`, `ui/names` — native screens.
- `ui/account/AccountScreen.kt` — native login/sign-up, then the dashboard WebView. App-only CSS hides
  the site's bottom nav; the top-bar menu button opens the site's "আরও" sheet via JS.
- `ui/web/SiteWebView.kt` — WebView (kept alive across tabs), external links/files → system apps.
- `push/` — `PushSetup` (subscribe to topic `all`, log token, tag `MuhasabahPush`), messaging service.
- `app/src/main/assets/data/*.json` — catalogs exported from the website (surahs, hadith books/sections,
  duas, names). Regenerate with `npm run export-data` (reads the website repo, writes only here).
- `resources/make-assets.mjs` — renders launcher icons, `app_logo`, `splash_icon` from `resources/logo.svg`
  (`npm run assets`).

## Commands (PowerShell, from repo root)
- First set: `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`
- Debug APK: `.\gradlew.bat assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk`
- Install: `adb install -r app\build\outputs\apk\debug\app-debug.apk` (adb in `%LOCALAPPDATA%\Android\Sdk\platform-tools`)
- Emulator: AVD `Medium_Phone_API_37.0`; start with `-gpu swiftshader_indirect -memory 4096`.
  `-gpu host` left the screen white/black on this PC; default 2 GB memory → ANR dialogs.
  Right after boot the first app frame can stay black for a few seconds — relaunch the app.
- Screenshot: `adb exec-out screencap -p > screen.png`; text dump: `adb shell uiautomator dump`
  (in Git Bash set `MSYS_NO_PATHCONV=1`).

## Firebase push
- The user places `google-services.json` at `app/google-services.json` themselves (git-ignored).
  The google-services Gradle plugin is applied only when that file exists.
- Never ask for, print, or commit keys/secrets or that file's contents.
- Send from Firebase console → Messaging → target Topic `all`. Optional custom data `url` = `/path`.

## Rules
- The user runs git (init/commit/push) themselves.
