<div align="center">

# M Files

**Pure Java + C99 JNI Android File Manager • Material You UI3 Expressive • Zero Kotlin • Zero Gradle**

[![Build](https://img.shields.io/badge/Build-8-7C5CFF?style=for-the-badge)](https://github.com/madh3swaran/M-Files/releases)
[![Android](https://img.shields.io/badge/Android-7.0%20to%2017%20(API%2024--35)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/madh3swaran/M-Files)
[![Language](https://img.shields.io/badge/Java%20%2B%20C99%20JNI-Zero%20Kotlin-F59E0B?style=for-the-badge)](https://github.com/madh3swaran/M-Files)
[![License](https://img.shields.io/badge/License-MIT-0EA5E9?style=for-the-badge)](LICENSE)

*Fast, lightweight, privacy-first file explorer engineered in pure Java and native C99 (`libmfiles_native.so`), featuring Material You dynamic theming, a global accent palette switcher, E2EE Hidden Storage, Smart Tools, Dual-Pane drag & drop, and one-tap APK installation.*

</div>

---

## Screenshots

### Home Dashboard (Light & Dark)
| Light Mode | Dark Mode |
| :---: | :---: |
| <img src="screenshots/home_light.jpg" width="270" alt="Home Light"/> | <img src="screenshots/home_dark.jpg" width="270" alt="Home Dark"/> |

### File Explorer (Light & Dark)
| Light Mode | Dark Mode |
| :---: | :---: |
| <img src="screenshots/explorer_light.jpg" width="270" alt="Explorer Light"/> | <img src="screenshots/explorer_dark.jpg" width="270" alt="Explorer Dark"/> |

### Smart Tools (Light & Dark)
| Light Mode | Dark Mode |
| :---: | :---: |
| <img src="screenshots/tools_light.jpg" width="270" alt="Tools Light"/> | <img src="screenshots/tools_dark.jpg" width="270" alt="Tools Dark"/> |

### Settings & Developer Profile (Light & Dark)
| Light Mode | Dark Mode |
| :---: | :---: |
| <img src="screenshots/settings_light.jpg" width="270" alt="Settings Light"/> | <img src="screenshots/settings_dark.jpg" width="270" alt="Settings Dark"/> |

---

## Key Features

### Dashboard & Storage Intelligence
- **Circular Storage Ring (`StorageRingView`)**: Live free/used storage readout with rounded-cap progress ring and one-tap jump to Internal Storage (plus automatic SD Card detection).
- **Clean Category Grid**: Instant access to **Docs**, **Images**, **Videos**, **Music**, **Apps**, **ZIPs**, and **Recycle Bin**.
- **Recent Files**: Quick-access recent media & files list with live thumbnails, file sizes, tap-to-open, and long-press/menu actions.

### High-Speed File Explorer
- **Native C99 Scanner (`libmfiles_native.so`)**: Ultra-fast `opendir` / `readdir` / `fstatat` JNI directory traversal with async folder size caching.
- **Multi-Tab & Dual-Pane**: Open multiple folder tabs, switch between List & 3-column Grid views, and drag-and-drop files between panes.
- **Context-Aware Top Bar**: Shows tabs, dual-pane, and view toggles only when relevant, keeping browsing clutter-free.
- **Reliable Multi-Select & Long-Press**: Configurable long-press action (**Multi-Select**, **Action Menu**, or **Drag & Drop**) across primary pane, dual pane, and recent files.
- **Live Background Operations**: Copy, Move, Delete, and ZIP compression run in a foreground service with real-time `WaveProgressView` Bezier waveform progress and system notifications.
- **One-Tap APK Installer**: Parses APK metadata/permissions, automatically checks `canRequestPackageInstalls()`, resumes installation right after permission grant, and handles Android 11+ URI grants cleanly.

### Smart Tools & Security
- **Hidden Storage (E2EE Vault)**: On-device encrypted vault protected by Biometric / Device Credentials / PIN, with **instant auto-lock** whenever you leave the vault.
- **Storage Optimizers**: **Scan Folder**, **Duplicate File Finder**, **Empty Folder Cleaner**, **Large Files (>50 MB)**, **APK Cleaner**, and **Quick Share** (single files or zipped folders).
- **Customizable Tool Sizing**: Switch Smart Tools between `S / M / L` card sizes in Grid or List mode.
- **Recycle Bin**: Safely recover accidentally deleted files or permanently purge them with live progress.

### Theming & Personalization
- **System Auto + Material You (Android 12+)**: Automatically adapts to system Light/Dark mode and wallpaper-extracted `system_accent` / `system_neutral` tokens.
- **Global Palette Color Switcher**: Override the accent color across **all** themes (System Auto, Light, Dark, Anime, and Custom Themes) with 1 tap.
- **Anime Themes**: **Avengers** and **Pokémon** themes with Light/Dark mode toggle and character folder icons (original vector icons are preserved in Light & Dark modes).
- **Custom Theme Creator**: Build, edit, and delete custom themes.

### Background Auto-Update
- **GitHub Releases Integration**: `UpdateCheckJobService` checks GitHub Releases in the background every 6 hours, displays the **APK update file size**, downloads updates in-app with live waveform progress, and launches the installer.

---

## Architecture

| Component | Path | Purpose |
| :--- | :--- | :--- |
| **Dashboard & Explorer** | `src/com/mfiles/app/MainActivity.java` | Greeting dashboard, storage ring, multi-tab & dual-pane explorer |
| **Smart Tools** | `src/com/mfiles/app/ui/ToolsActivity.java` | Duplicate finder, empty folders, large files, APK cleaner, Quick Share, Vault entry |
| **E2EE Vault** | `src/com/mfiles/app/ui/HiddenVaultActivity.java` | Encrypted storage with immediate exit auto-lock |
| **Theme Engine** | `src/com/mfiles/app/util/ThemeManager.java` | System Auto, Material You dynamic tokens, global accent override, Anime & Custom themes |
| **Native Scanner** | `jni/mfiles_native.c` | C99 JNI directory & category scanner (`libmfiles_native.so`) |
| **Background Updater** | `src/com/mfiles/app/util/UpdateChecker.java` | GitHub Releases checker, size parser, in-app downloader, `UpdateCheckJobService` |
| **Build Pipeline** | `build.sh` | Pure-CLI `aapt2` → `javac` → `d8` → `zipalign` → `apksigner` |

---

## Building from Source (Zero Gradle)

Requirements: `aapt2`, `javac` (JDK 11+), `d8`, `zipalign`, `apksigner`, and `android.jar` (API 35).

```bash
bash build.sh
```

The signed APK is output to `/storage/emulated/0/apps/MFiles-Build8.apk`.

---

## Credits & Developer

- **Developer**: **Mady** ([@madh3swaran](https://github.com/madh3swaran) • [Telegram](https://t.me/madh3swaran))
- **UI Inspiration**: Special thanks to **Rendy** ([figma.com/@designbyrendy](https://www.figma.com/@designbyrendy)) for the clean Dashboard UI inspiration.

---

## License

Released under the [MIT License](https://opensource.org/licenses/MIT).
