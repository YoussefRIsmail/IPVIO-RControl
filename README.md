# IPVIO RControl

A fast, offline-first native Android remote control app for **IPVIO TV**, built with **Kotlin + Jetpack Compose + Material 3**. Zero cloud dependencies — runs entirely on your local Wi-Fi network.

## Phase 1 Analysis (`app-debugv2.apk` & TV Remote Protocol)

From inspecting the provided `app-debugv2.apk` and live IPVIO TV remote interface (`http://192.168.1.5:8765/r?code=...`):

- **Base URL:** `http://<host>:<port>` (default port `8765`, fallback scan range `8766–8775`)
- **Authentication / Pairing:** Every API request passes the 4-digit pairing code shown on the TV (`?code=<PIN>`). HTTP `403` indicates a wrong or rotated code; HTTP `429` indicates temporary rate-limiting.
- **Endpoints:**
  - `GET /r` — Web remote landing page (used as HTTP fingerprint during LAN discovery)
  - `GET /api/state?code=...` — Live playback state (`a`/`active`, `t`/`title`, `p`/`playing`, `pos`, `dur`, `l`/`live`) and round-trip latency measurement
  - `GET /api/key?code=...&k=<key>&r=<repeat>&hold=<1>` — Remote keys (`up`, `down`, `left`, `right`, `ok`, `back`, `home`, `menu`, `playpause`, `mute`, `volup`, `voldown`, `chup`, `chdown`, `live`, `guide`, `movies`, `series`, `sport`, `red`, `green`, `yellow`, `blue`)
  - `GET /api/ctl?code=...&c=<cmd>&v=<value>` — Playback commands (`seek`, `stop`, etc.)
  - `GET /api/search?code=...&q=<query>` — Search across Live TV, Movies, and Series
  - `GET /api/play?code=...&id=<id>&s=<season>&e=<ep>` — Start playback directly on TV
  - `GET /api/ckeys?code=...` — Color key labels/assignments
  - `GET /api/pls?code=...` — Playlist listing
  - `POST /send` — Push M3U playlist URL (`code`, `url`, optional `name`)

## Features

- **Hybrid Auto-Discovery (`LanScanner.kt`):**
  1. Fast-path probe against the last known & saved hosts
  2. Passive mDNS/NSD (`_http._tcp.`) discovery
  3. Bounded parallel TCP + HTTP `/r` probe across the local `/24` subnet on port `8765`
- **Auto-Connect & Persistence (`DeviceStore.kt`):** Saves last working host, port, and pairing code locally in DataStore Preferences.
- **Deep-Link Support:** Opening `http://<ip>:8765/r?code=...` links directly into the app.
- **Material 3 UI (EN / العربية RTL):** Dark, Light, and System themes, subtle persistent top status bar (device IP, status dot, live latency ms, re-scan button), haptic feedback, and one-handed D-pad ergonomics.

## Build on GitHub

Every push to `main` triggers `.github/workflows/build.yml`, compiles `app-debug.apk`, uploads it as an artifact, and publishes the latest GitHub Release.
