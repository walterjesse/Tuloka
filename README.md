# Tuloka

**One Loka for everything.** Free, private file backup that lives in your own
Telegram account instead of someone else's cloud.

A **Loka** is your locker: a private Telegram channel that holds your files,
folders and their metadata. You can keep several — personal, work, photos —
each with its own key.

## Why

Cloud storage is a monthly bill and someone else's server. Tuloka uses the
storage you already have on Telegram, adds a real file manager on top of it,
and never sends your files anywhere else.

## Features

- **Automatic backup** of chosen folders, with schedules, exclusions and
  Wi-Fi/charging rules on Android
- **No file size limit** — large files are split across messages and
  reassembled transparently, up to tens of GB
- **Optional encryption** (AES-256-GCM) for file bodies, names, captions and
  the folder tree, with a recovery passphrase
- **Browse and search** your files, favorites, hidden and archived items,
  with a trash that expires on your schedule
- **Streaming playback** and inline previews for images, text, ZIP and PDF
- **Multiple Lokas**, transfers with pause/resume, duplicate detection
- **Android and desktop** (Windows, Linux, macOS) from one codebase

## Requirements

- Android 8.0 (API 26)+, or Windows 10+, Linux x86_64, macOS on Apple Silicon
- Your own Telegram API credentials (free at
  [my.telegram.org](https://my.telegram.org) → *API development tools*)

## Build

```bash
# JDK 21 for Gradle/AGP, JDK 17 for the desktop toolchain
# Android SDK with platform 37 and build-tools 37.0.0

./gradlew :android:assembleDebug     # APKs in android/build/outputs/apk/debug
./gradlew :desktop:compileKotlin     # desktop compilation
./gradlew :desktop:run               # run the desktop app
./gradlew :desktop:packageMsi        # Windows installer
```

The Gradle wrapper fetches Gradle 9.7.0 itself. VLC natives for the desktop
media player are downloaded by the build on Windows and macOS.

## Layout

```
shared/    KMP storage engine, crypto, sync, transfers
ui/        KMP screens, theme and string resources
android/   Android shell: keystore, MediaStore, workers, media3
desktop/   Desktop shell: window, tray, packaging
```

## Licence

Apache License 2.0 — see `LICENSE`.

Tuloka is an independent project. It began as a fork of
[TeleDrive](https://github.com/Mahmud0808/TeleDrive) by Mahmud0808
(Apache-2.0); see `NOTICE` for attribution and `CHANGES.md` for the list of
modifications. Not affiliated with or endorsed by Telegram.
