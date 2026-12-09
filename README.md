<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/logo-transparent-white.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/logo-transparent-black.svg">
    <img alt="wMANdroid" src="docs/brand/logo-transparent-black.svg" width="260">
  </picture>
</p>

<h1 align="center">wMANdroid</h1>

<p align="center">
  Native Android client built with <strong>Material 3 Expressive</strong> to control the <a href="https://github.com/aldostools/webMAN-MOD"><strong>webMAN MOD</strong></a> plugin over your local network.
</p>

<p align="center">
  🇺🇸 <strong>English</strong> &nbsp;|&nbsp; <a href="README.pt-BR.md">🇧🇷 Português</a>
</p>

<p align="center">
  <img alt="Release v0.2.0" src="https://img.shields.io/badge/release-v0.2.0-0070D1?style=flat-square">
  <img alt="Android 8.0+ (API 26)" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square">
  <img alt="Kotlin 2.0.21" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square">
  <img alt="Material 3 Expressive" src="https://img.shields.io/badge/Material%203-Expressive-6750A4?style=flat-square">
  <img alt="License GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square">
</p>

---

## Overview

**wMANdroid** (`com.webman.android`) is a native Android application written in **Kotlin + Jetpack Compose** to monitor and control consoles running [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) over LAN HTTP.

The client is engineered around the constraints of the console's embedded HTTP server (`MAX_WWW_THREADS = 8`):

- Strict client-side HTTP concurrency cap (`maxRequests = 4`, `maxRequestsPerHost = 2`) and explicit socket closing on command requests.
- On-demand Admin mode activation triggered only after an administrative block response, avoiding wasted password attempts.
- Lazy loading across secondary tabs so cold launch and Home telemetry stay responsive.
- `100 MB` disk cover cache via Coil to minimize repeated LAN traffic.

---

## Key Features

- **Home**
  - Live CPU and GPU (`RSX`) temperature readings with thermal severity colors.
  - Fan speed control across `SYSCON`, `Dynamic`, `Manual`, and `Classic Mode`.
  - Mounted title card with unmount action and quick **Return to last game** shortcut.
  - **Games & apps** section featuring the persistent **My Games** folder (opening the Library) alongside installed system titles.
  - Customizable quick actions and optional top bar power buttons (Restart / Shut down).
- **Library**
  - Automatic cascading list loader with manual refresh support.
  - Search by title or Title ID, grid/list layout toggle, and category filters (`All`, `Console`, `Classic 2`, `Classic 1`, `Handheld`, `Videos`, `ROMs`).
  - Mount, mount & launch, or unmount directly from the item sheet.
- **Functions**
  - Virtual gamepad (**VPAD**), live screen capture, display controls, and system quick actions.
  - **PS3MAPI** panel (LEDs, buzzer, plugins, syscalls, and status).
  - GPU clock control (**RSX Overclock**), **Thermal Chart**, and an **Updates** catalog with sequential availability checks against upstream hosts.
- **Package Manager**
  - Clean 4-item root layout: **Network content**, **Install package files**, **Delete package files**, and **Download file by URL on console**.
  - Verified `.pkg` installation and deletion workflow reporting exact states (`In progress`, `Completed`, `Could not confirm`, `Failed`) without false failure banners.
- **File Manager & Transfers**
  - Directory browser on the console, built-in text editor, and transfer queue.
- **App & [webMAN MOD](https://github.com/aldostools/webMAN-MOD) Settings**
  - Multi-console profile management over LAN.
  - Light/Dark/System theme, Dynamic Color (Android 12+), and built-in language switcher (**Follow device language**, **Português (Brasil)**, **English (United States)**).
  - Toggle to show or hide top bar power buttons on Home.
  - Optional background monitoring service and **Overheat alert on Android** (disabled by default), synced with the console's dynamic thermal target.
  - Full [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) server settings form organized into 10 sections with search, horizontal filter pills, save verification, and confirmation dialogs for sensitive actions.

---

## Requirements

- **Android 8.0 (API 26)** or higher.
- A console connected to the **same local network (Wi-Fi/LAN)** with [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) running and reachable over HTTP (tested on [webMAN MOD](https://github.com/aldostools/webMAN-MOD) `1.47.50`).

---

## Download & Install

Grab the prebuilt APK from the releases page:

👉 **[GitHub Releases — rorati/wmandroid](https://github.com/rorati/wmandroid/releases)**

- Current release asset: **`MANdroid-v0.2.0.apk`** (published under the previous `MANdroid` name; paired with `SHA256SUMS.txt` for checksum verification — the next update will adopt the **wMANdroid** name).
- When installing outside an app store, grant permission to install apps from unknown sources if prompted by Android.
- This build is signed with the standard `Android Debug` development key, allowing direct in-place upgrades over `v0.1.0`.

---

## Build & Test

### Prerequisites

- **JDK 17** or **JDK 21** (JVM target `17`)
- **Android SDK 35** (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, `buildToolsVersion = "35.0.0"`)

### Commands

Run inside the Android project directory:

```bash
# Run all unit tests (87 tests)
./gradlew testDebugUnitTest

# Build the Debug APK
./gradlew assembleDebug

# Install onto a connected device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The built APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

---

## Architecture & Tech Stack

- **Language & UI:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Material 3 Expressive (`1.5.0-alpha18`) with `MaterialExpressiveTheme` and `MotionScheme.expressive()`.
- **Navigation & Lifecycle:** `navigation-compose` `2.8.5`, `lifecycle` `2.8.7`.
- **Networking, HTML & Images:** `OkHttp` `4.12.0`, `Jsoup` `1.18.3`, `Coil` `2.7.0`.
- **Persistence & Serialization:** `DataStore Preferences` `1.1.1`, `kotlinx-serialization-json` `1.7.3`, `kotlinx-coroutines` `1.9.0`.
- **Dependency Injection:** manual `AppContainer` wiring with no KSP annotation processors.
- **Quality & Testing:** **87 unit tests** powered by `JUnit 4` and `MockWebServer`, covering binary/HTML parsers, URL encoding, Android ICU regex compatibility, repository flows, and ViewModel behavior.
- **Protocol Reference:** see [docs/WEBMAN_PROTOCOL.md](docs/WEBMAN_PROTOCOL.md) for the full map of endpoints and local server pages.

---

## Visual Identity (`docs/brand/`)

Official monochrome vector brand assets live in `docs/brand/` (from the **wMANdroid Material 3** kit):

| Asset | Purpose |
|---|---|
| `logo-transparent-white.svg` / `logo-transparent-black.svg` | Full wordmark with transparent background (dark / light themes) |
| `logo-dark.svg` / `logo-light.svg` | Full wordmark on solid `#000000` / `#FFFFFF` background |
| `symbol-dark.svg` / `symbol-light.svg` | Vector mark without wordmark |
| `adaptive-foreground.svg` / `adaptive-background.svg` / `adaptive-monochrome.svg` | `108×108` adaptive launcher icon layers for Android (`API 26+` and `API 33+`) |

> Note: the brand mark is adapted for Material 3 interfaces and is not an official Google icon.

---

## Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Local-network HTTP communication with the [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) server |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Check local network availability before and during requests |
| `POST_NOTIFICATIONS` | Show optional persistent status notifications and overheat alerts on Android 13+ |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Keep optional background status and thermal monitoring active |

---

## Credits

- [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) — maintained by [**aldostools**](https://github.com/aldostools) and community contributors. All local HTTP, FTP, and `PS3MAPI` services controlled by **wMANdroid** are powered by this plugin.
- **webMAN** — original plugin created by **DeanK**.
- Official commands and protocol documentation: [**webMAN MOD** Wiki](https://github.com/aldostools/webMAN-MOD/wiki).

---

## License & Disclaimer

Licensed under the **[GNU General Public License v3.0](LICENSE)**.

**wMANdroid** is an independent client built for the open-source [**webMAN MOD**](https://github.com/aldostools/webMAN-MOD) ecosystem and is not affiliated with, sponsored by, or endorsed by any hardware or platform trademark holders.
