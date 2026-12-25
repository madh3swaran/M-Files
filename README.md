<div align="center">

# ⚡ M Files

**Next-Generation Pure-Java + C99 Native Android File Manager (Android 7 – 17)**

[![Platform](https://img.shields.io/badge/Platform-Android%207%E2%80%9317%20(API%2024%E2%80%9335)-10B981?style=for-the-badge)]()
[![Language](https://img.shields.io/badge/Core-Pure%20Java%20%2B%20C99%20JNI-4F46E5?style=for-the-badge)]()
[![Architecture](https://img.shields.io/badge/ABI-ARM64%20(aarch64)-F59E0B?style=for-the-badge)]()
[![Build](https://img.shields.io/badge/Build-4-EC4899?style=for-the-badge)]()

*Zero Kotlin • Native `libmfiles_native.so` Speed • E2EE Vault • Dual-Pane Drag & Drop • Password-Protected Wi-Fi Share*

</div>

---

## 🚀 Overview

**M Files** is a high-performance, Material 3 file explorer engineered from the ground up in **pure Java** paired with a custom **C99 JNI native scanning engine** (`libmfiles_native.so`). Designed to run across **Android 7 (API 24) through Android 17 (API 35)** without Gradle bloat, it delivers near-instant folder loading, encrypted on-device storage, universe-themed vector icons, and an embedded HTTP/1.1 Wi-Fi sharing server.

---

## 📸 Screenshots

| Home & Categories | Smart Tools | Settings |
| :---: | :---: | :---: |
| <img src="screenshots/home.jpg" width="240" alt="Home Dashboard"/> | <img src="screenshots/tools.jpg" width="240" alt="Smart Tools"/> | <img src="screenshots/settings.jpg" width="240" alt="Settings"/> |

---

## ✨ Key Capabilities

| Module | Highlights |
| :--- | :--- |
| **⚡ Native C99 Scanner (`libmfiles_native.so`)** | Direct `opendir` / `readdir` / `fstatat` traversal packed into NUL-delimited `byte[]` buffers for instant folder loading and category indexing. |
| **🔐 E2EE Hidden Storage** | AES-encrypted on-device vault with PIN/password + Biometric (Fingerprint/Face) support and animated border glow. |
| **🗑 Live Recycle Bin** | Non-blocking recovery vault with in-app file preview, original-path restore, and live file-by-file deletion progress. |
| **📡 Advanced Wi-Fi Sharing** | Embedded pure-Java HTTP/1.1 server supporting **individual files & full folders**, folder browsing, on-the-fly **ZIP downloads**, and optional **password protection**. |
| **🧰 Smart Cleaner & Tools** | Duplicate File Finder (size + SHA-256 header hash), Empty Folder Cleaner, Large File Inspector (`>50 MB`), and APK Installer Cleaner. |
| **🪟 Dual-Pane + Drag & Drop** | Split-pane file management with long-press `startDragAndDrop` copy/move between panes. |
| **🎨 Theme & Vector Universe Engine** | Material 3 themes (System, Midnight Slate, Sakura Light, Emerald) + pure-vector **Dragon Ball Z**, **Pokémon**, **Avengers**, and **Harry Potter** emblem packs + Custom Theme Builder. |
| **🔄 GitHub Auto-Updater** | Built-in release checker against `madh3swaran/M-Files` with startup & manual update checks. |

---

## 🏗️ Architecture

```text
M-Files/
├── jni/
│   └── mfiles_native.c          # C99 opendir/readdir/fstatat JNI engine
├── libs/arm64-v8a/
│   └── libmfiles_native.so      # Compiled ARMv8.1-A shared library
├── src/com/mfiles/app/
│   ├── MainActivity.java        # Dashboard, Dual-Pane Explorer, Dynamic Nav, WebShare Config
│   ├── model/                   # FileItem, FileCategory
│   ├── provider/                # LocalFileProvider (FileProvider-free URI sharing)
│   ├── service/                 # FileOperationService (background copy/move/delete notifications)
│   ├── ui/
│   │   ├── ToolsActivity.java   # Duplicate Finder, Empty Folders, Large Files, APK Cleaner
│   │   ├── HiddenVaultActivity.java
│   │   ├── RecycleBinActivity.java
│   │   ├── SettingsActivity.java
│   │   ├── ImageViewerActivity.java
│   │   └── TextEditorActivity.java
│   └── util/
│       ├── NativeScanner.java   # JNI bridge with Java fallback
│       ├── WebShareServer.java  # HTTP/1.1 server (files, folders, ZIP, password auth)
│       ├── FileIconHelper.java  # UniverseEmblemDrawable pure-vector icons
│       ├── VaultCrypto.java     # On-device E2EE vault encryption
│       └── UpdateChecker.java   # GitHub Releases API checker
└── build.sh                     # On-device aapt2 + javac + d8 + ZipAlign + apksigner pipeline
```

---

## 🛠️ Building On-Device (Zero Gradle)

```bash
# 1. Compile native C99 engine (ARM64)
aarch64-linux-android-clang -shared -fPIC -O3 -march=armv8.1-a \
  -I$JAVA_HOME/include -I$JAVA_HOME/include/linux \
  jni/mfiles_native.c -o libs/arm64-v8a/libmfiles_native.so

# 2. Compile resources, Java, DEX, align & sign APK
bash build.sh
```

---

## 👨‍💻 Developer

- **Developer:** Mady (`madh3swaran`)
- **Telegram:** [@madh3swaran](https://t.me/madh3swaran)
- **GitHub:** [madh3swaran](https://github.com/madh3swaran)
