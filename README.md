# iOS Launcher v6 (Multi-Page Liquid Glass Edition)

Unified Android 8+ launcher combining all **iOSLauncher-v5-merged** Liquid Glass 2.0 features with true **multi-page Home**, **Jiggle Mode cross-page edge-drag & page spawning**, **Spotlight area conversions & Wi-Fi / Torch quick actions**, and compile fixes.

## What's New in v6
- **Multi-page Home → App Library:** `HorizontalPager` now dynamically spans `homePages.size + 1` pages (`0..N-1` = Home pages, `N` = App Library).
  - Page 0 keeps the live `HomeWidgetsRow` + 4×3 (12-slot) grid.
  - Pages 1+ expand to a full 4×5 (20-slot) app grid (up to 8 Home pages).
  - Persistent Search pill, tappable Page Dots (with App Library grid icon), and `DockBar` stay pinned across Home pages and slide smoothly off-screen as you enter App Library.
- **Jiggle Mode Cross-Page Edge-Drag & New-Page Spawn:**
  - Dragging any app, folder, or Dock icon near the left/right screen edge triggers a timed page flip (`520ms` initial hold, `780ms` repeat) with translucent edge-glow indicators and haptics.
  - Dragging past the right edge of the last non-empty Home page automatically spawns a new page (with a `+` edge indicator) and drops cleanly onto it.
  - Dynamic `beyondViewportPageCount` keeps drag gestures alive across multiple pages; unused trailing empty pages auto-trim on drop/cancel.
- **Spotlight Upgrades (`SpotlightEngine.kt` + `SpotlightOverlay.kt`):**
  - **Area unit conversions:** `sqmm`/`mm2`, `sqcm`/`cm2`, `sqm`/`m2`/`m²`, `sqkm`/`km2`, `sqin`/`in2`, `sqft`/`ft2`/`ft²`, `sqyd`/`yd2`, `sqmi`/`mi2`, `acre`/`acres`, `ha`/`hectare`/`hectares` (e.g., `100 sqm to sqft`, `2 acres to sqft`, `100 m² to ft²`), plus optional `sq ` spacing.
  - **System quick actions:**
    - `wifi` / `wi-fi` / `wlan`: opens the Android Wi-Fi toggle panel (`Settings.Panel.ACTION_WIFI` on API 29+, `Settings.ACTION_WIFI_SETTINGS` fallback).
    - `torch` / `flashlight` / `flash`: toggles the rear flashlight via `CameraManager.setTorchMode` with live ON/OFF status synced via `TorchCallback`.
- **Compile & Persistence Fixes:**
  - Fixed unescaped inner quotes in `SpotlightOverlay.kt` (`"Search web for \"${query.trim()}\""`).
  - Added `V5IntegrationScreen.kt` exhaustive handling for `SpotlightResult.SystemAction`.
  - Schema v6 JSON backup/restore (`homePages` + multi-page `pages` mirror) with seamless migration from v5/v4 single-page `homeItems` and `SharedPreferences`.
  - Bumped `versionCode = 6`, `versionName = "6.0.0"`, Settings title to **iOS Launcher v6 Settings**, and GitHub Actions artifact name to `iOSLauncher-v6-debug-apk`.

## Build & Install (GitHub Actions)
1. Push the contents inside `iOSLauncher-v6/` (including `.github/workflows/build-apk.yml` and `.gitignore`) to the root of your GitHub repository.
2. Run **Build Android Debug APK** in GitHub Actions and download **`iOSLauncher-v6-debug-apk`**.
3. On OnePlus / ColorOS:
   - Set **iOS Launcher** as the default Home app.
   - Grant Notification Access once (**iOS Launcher Badges & Now Playing**).
   - App Info → Battery usage → Allow background activity for live media updates.
   - Long-press an empty space to enter **Jiggle Mode** → drag icons to screen edges to flip pages or spawn a new page.

## iPhone-Style Icon Pack Update
- Added `ui/icons/IosIconPack.kt`: 256×256 Retina Canvas-drawn iOS icons for 36 popular/system apps (Phone, Messages, Camera, Photos, Safari/Chrome, Settings, Live Clock, Live Calendar, Mail/Gmail, Maps, Weather, Calculator, Notes, Music, Spotify, Play Store, Contacts, Files, WhatsApp, Instagram, YouTube, Telegram, X, Snapchat, Facebook, Netflix, Drive, Recorder, Reminders, Wallet/UPI, Books/PDF, Health, Podcasts, Meet/Zoom, GitHub, FocusBlock) across Light, Dark, Clear & Tinted styles, plus smart auto-squircle rendering for all other apps.
- Updated `ui/theme/Theme.kt`: true iOS continuous-curvature superellipse squircle (`AppSquircleShape` / `AppLargeSquircleShape`).
- Default icon style switched to `LIGHT` (`DEFAULT` + `LIGHT` in Liquid Glass) with an **iPhone-Style Icons** toggle under **Settings → App Icons**.
- Live Clock & Calendar icons auto-refresh on resume and every minute boundary via `AppRepository.refreshDynamicClock()`.
- Applied `AppSquircleShape` consistently across `FolderIconView.kt` mini-grid icons and `AppLibraryPage.kt` list/category tiles.
- Made `AppRepository.iconCache` thread-safe using `ConcurrentHashMap`.
