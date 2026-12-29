# Changelog — M Files

## Build 8 (2026-12-29)
- **Redesigned Showcase Dashboard**: New greeting header (`Good morning / afternoon / evening` + `M Files 👋`), thick rounded-cap circular `StorageRingView` with Free/Used readout, 4-column pastel `Category` tiles (`Docs`, `Images`, `Videos`, `Music`) with exact vector icons, and clean `Recent` file list cards.
- **System Auto Theme & Global Accent Palette**: Defaults to `System Auto` (follows device Light/Dark + Android 12+ Material You dynamic colors live via `onConfigurationChanged`), plus a new **Palette Color (All Themes)** switcher in Settings that applies across every theme.
- **Elegant Settings & Bottom Bar**: Replaced Settings emoji headers with crisp vector icons (`HiTechIconDrawable`), upgraded the 3rd bottom nav icon to a precision `Tools` icon, and added **Thanks & Credits** (`https://www.figma.com/@designbyrendy`).
- **Original Icons Preserved**: Anime character icons now apply strictly to Anime themes while Light & Dark modes keep clean vector icons.

## Build 7 (2026-12-27)
- **Material You UI3 Expressive**: Added native Android 12+ `system_accent` / `system_neutral` wallpaper-reactive dynamic colors in `ThemeManager` and completely redesigned `SettingsActivity` with Material 3 Expressive grouped cards, sliding switches, and tonal icon badges.
- **Immediate Vault Auto-Lock**: `HiddenVaultActivity` now locks immediately (`VaultCrypto.lock()`) and closes whenever you leave the vault screen.
- **Tools Size Toggle & Larger Recents**: Added `Size: S / M / L` scaling in Smart Tools, increased `Recent files` cards (`148dp × 140dp`), and enhanced the `M Files` adaptive launcher icon.
- **One-Tap APK Installer Fix**: Added `canRequestPackageInstalls()` check with automatic resume on return from Settings, `ClipData` + explicit `grantUriPermission` propagation, and `ACTION_INSTALL_PACKAGE` fallback so APKs install on the first attempt without needing a second tap.
- **Reliable Long-Press, Context-Aware Top Bar, Hi-Quality Wave & Background Auto-Update**: Fixed long-press across primary, dual-pane, and recent files (`longPressAction` respected everywhere); simplified the Files tab top bar to show only context-relevant controls; upgraded `WaveProgressView` with Bezier curves, gradient shader, and ambient echo wave; added 6-hour `UpdateCheckJobService` background update checks and live APK update file size display.

## Build 6 (2026-12-26)
- **Futuristic Hi-Tech HUD UI**: Redesigned App & Settings UI with custom chamfered `hudCard(...)` panels, diagonal gradients, glowing corner reticles, `M FILES // OS` & `SYS // SETTINGS` telemetry headers, and neon `● ON` / `○ OFF` indicators.
- **Wave Progress Start & End Nodes**: Added glowing start and end point anchor nodes to `WaveProgressView`.
- **Light & Dark Mode for All Anime Themes**: Added Light/Dark toggle for Dragon Ball Z, Pokémon, Avengers, and Harry Potter themes.
- **Folder-Only Anime Icons & Animated HP**: Applied face-focused uniform character icons exclusively to folders while showing live image/video/APK previews on files, and replaced Harry Potter icons with animated characters.
- **Folder Sizes & In-Tool Screens**: Added async folder size calculation on every folder and dedicated in-tool screens for Scan Folder, Duplicate Finder, Empty Folders, Large Files, APK Cleaner, and upgraded Wi-Fi Sharing (with browser upload & search).

## Build 5 (2026-12-25)
- **In-App APK Update Download & Installer**: `UpdateChecker` now parses `.apk` assets from GitHub Releases, shows a compact bottom update popup (`Download & Install` / `Later`), downloads the APK in-app with live `WaveProgressView` progress, and launches the Android package installer directly.
- **Synced Build Number Everywhere**: App Intro, Changelog dialog, Settings `Source & License`, and APK output (`MFiles-Build5.apk`) now dynamically read the manifest build number with zero mismatch.
- **Compact Character Icons Across All Themes**: Downloaded verified compact character icons for Dragon Ball Z, Pokémon, Avengers, and Harry Potter, reduced list/grid icon sizes for a cleaner look, and ensured non-repeating icons across adjacent files/folders.
- **Ben 10 Omniverse Dev Profile**: Updated Developer card with a Ben 10 Omniverse character avatar, developer name (`Mady`), and GitHub/Telegram links at the bottom of Settings.
- **Tools Grid Default & Permanent Hidden Storage**: Set Smart Tools to Grid mode by default, moved Hidden Storage permanently inside Tools, and enabled moving files to Hidden Storage from anywhere in File Manager.
- **Simplified Long-Press & Original Bin**: Streamlined file long-press selection actions, kept Recycle Bin as the original bin on Dashboard, made the mathematical wave progress curve seamless, and expanded Custom Theme Creator with 8 backgrounds, 8 accents, and 5 icon styles.

## Build 4 (2026-12-25)
- **Fixed Wi-Fi Sharing & GitHub Update Networking**: Added `INTERNET`, `ACCESS_WIFI_STATE`, and `ACCESS_NETWORK_STATE` permissions, bound `WebShareServer` to `0.0.0.0`, and added GitHub Releases + `AndroidManifest.xml` fallback checks with system notifications on new updates.
- **Smart Tools & UI Polish**: Moved Wi-Fi Sharing into Tools with List/Grid toggle, added `WaveProgressView` & `LoadingSpinnerView`, anchored `+ New File / Folder` popup above the button, and removed `"Dual"` text from dual-pane icon.

## Build 3 (2026-12-25)
- **Native C99 Scanner (`libmfiles_native.so`)**: Added C99 `opendir`/`readdir`/`fstatat` JNI engine for instant folder opening and category scanning.
- **Smart Cleaner & Tools (`ToolsActivity`)**: Replaced Storage Analyzer with Duplicate Finder, Empty Folder Cleaner, Large Files (>50 MB), and APK Cleaner.
- **Live Recycle Bin Deletion**: Added real-time file-by-file deletion progress inside Recycle Bin.

## Build 2 (2026-12-25)
- **Dual-Pane Drag & Drop**: Added long-press drag-and-drop between panes, Grid/List toggle in tab bar, and `+ New File / Folder` pill.
- **GitHub Auto-Update Checker & Sync Toggles**: Added `UpdateChecker.java`, file extension toggle, and instant Internal Storage stats initialization.

## Build 1 (2026-12-25)
- **Initial M Files Release**: Pure-Java Material 3 file manager supporting Android 7–17, E2EE Hidden Storage, Recycle Bin, Themes, WebShare, and Background File Operations.
