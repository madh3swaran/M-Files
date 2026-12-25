# Changelog — M Files

## Build 4 (2026-12-25)
- **Fixed Wi-Fi Sharing & GitHub Update Networking**: Added `INTERNET`, `ACCESS_WIFI_STATE`, and `ACCESS_NETWORK_STATE` permissions, bound `WebShareServer` to `0.0.0.0` with active server management, and added GitHub Releases + raw `AndroidManifest.xml` fallback with system notifications on new updates.
- **Smart Tools Tab Upgrade**: Moved Wi-Fi Sharing into the Tools tab, added a List / Grid view toggle at the top of the Tools tab, and separated every tool action.
- **Reverted DBZ Character Icons & Pure-Icon Themes**: Restored Build 2 DBZ character icons (`dbz_goku`, `dbz_piccolo`) paired with vector DBZ emblems, and kept Pokémon, Avengers, and Harry Potter as pure-vector icons.
- **Mathematical Wave Progress & Orbital Loader**: Replaced linear progress bars with an animated sine/cosine `WaveProgressView` and added `LoadingSpinnerView`.
- **Explorer & File Preview Polish**: Anchored `+ New File / Folder` popup directly above the button, removed `"Dual"` text from the dual-pane icon, enabled full-extension display and preview across files.
- **Settings & Omniverse Dev Card**: Styled inner settings lists with refined typography and smaller text, moved the Developer card to the bottom with a Ben 10 Omniverse avatar, developer name, and social links.

## Build 3 (2026-12-25)
- **Native C99 Scanner (`libmfiles_native.so`)**: Added C99 `opendir`/`readdir`/`fstatat` JNI engine.
- **Smart Cleaner & Tools (`ToolsActivity`)**: Added Duplicate Finder, Empty Folder Cleaner, Large Files, and APK Cleaner.
- **Live Recycle Bin Deletion**: Added real-time file-by-file deletion progress inside Recycle Bin.
