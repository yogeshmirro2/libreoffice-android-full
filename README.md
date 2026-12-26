# LibreOffice Android Full (arm64-v8a, Android 7.0+)

Offline Android office suite powered by the prebuilt **LibreOffice 26.8** `arm64-v8a` core engine (`liblo-native-code.so`, NDK r27c, `min_android_api=21`), built for **Android 7.0+ (API 24+)** including devices like Redmi Note 4 (`mido`).

## Features
- **100% Offline** — bundled core engine, 25 fonts (`Caladea`, `Carlito`, `Liberation`, `OpenSymbol`), `.xcd` registries, and **4,542 official Colibre icons** (`images_colibre.zip`).
- **All 5 Modules**: Writer (`.odt`/`.docx`), Calc (`.ods`/`.xlsx`/`.csv`), Impress (`.odp`/`.pptx`), Draw (`.odg`), Math (`.odf`).
- **Desktop-Style Tabbed Ribbon UI** with real Colibre `cmd/32/*.png` icons:
  - **Home**, **Insert**, **Layout**, **Table**, **Calc** (+ live Formula bar & Sheet tabs), **Slides** (+ Slideshow mode), **Review**, **View**
- **Power Tools**: Searchable **UNO Command Explorer / Console** (150+ desktop `.uno:*` commands with custom JSON args), PDF Export, Android `PrintManager` printing, Save As multi-format, Password protection, Recent files, and in-app **Crash/Diagnostics Log Viewer**.
- **Built via GitHub Actions** — no local Android Studio required.

## Prebuilt Engine Release Asset
This repository does **not** commit the ~466 MB prebuilt tarball into git history. Instead, GitHub Actions downloads `libreoffice-android-prebuilt-aarch64.tar.gz` from the repository's `engine-v26.8` GitHub Release (or a configurable `PREBUILT_URL`), extracts `lib/arm64-v8a/*.so` + `assets/`, and builds a signed APK.

## Build on GitHub Actions
Push to `main` or run the **Build Android APK** workflow manually from the Actions tab. The signed APK is uploaded as a workflow artifact and (on manual/tag runs) attached to releases.
