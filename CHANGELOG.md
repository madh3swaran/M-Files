# Changelog — M Files

## Build 5 (2026-12-25)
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
