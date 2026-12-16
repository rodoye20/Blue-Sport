<div align="center">

<img src="screenshots/banner.png" alt="Blue Sport" width="100%" />

# Blue Sport

**Live sports streaming for Android**

[![Android](https://img.shields.io/badge/Android-5.0+-3DDC84?logo=android&logoColor=white&style=flat-square)](https://www.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white&style=flat-square)](https://kotlinlang.org)
[![Media3](https://img.shields.io/badge/Media3-1.4-4285F4?style=flat-square)](https://developer.android.com/media/media3)
[![License](https://img.shields.io/badge/License-MIT-22c55e?style=flat-square)](LICENSE)

</div>

---

## Screenshots

<div align="center">

| Channels | Matches | Player | Settings |
|:---:|:---:|:---:|:---:|
| <img src="screenshots/channels.png" width="180" /> | <img src="screenshots/matches.png" width="180" /> | <img src="screenshots/player.png" width="180" /> | <img src="screenshots/settings.png" width="180" /> |

</div>

---

## Features

- **📺 Channels** — Categories, instant search, adaptive grid (1–4 columns), pull-to-refresh
- **⚽ Matches** — 365scores integration, live/upcoming tabs, team logos, match minute, TV networks
- **🎬 Player** — ExoPlayer/Media3, HLS · DASH, DRM (Widevine · ClearKey · PlayReady), PiP, multi-server
- **🎨 Themes** — Auto · Dark · Light · Violet · Blue (`?attr/` powered, instant switch)
- **🌍 Languages** — العربية (RTL) · English (LTR), instant toggle, API-level translation
- **🔒 Security** — API endpoints in `libnative-lib.so` (C++), XOR-encoded strings, stripped symbols, anti-debug

---

## Tech Stack

`Kotlin 2.0` · `Media3 / ExoPlayer` · `OkHttp 5` · `Glide` · `Coil` · `BlurView` · `Lottie` · `C++17 / JNI`

---

## Build

```bash
git clone https://github.com/YOUR_USERNAME/blue-sport.git
cd blue-sport
./gradlew assembleRelease