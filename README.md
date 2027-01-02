<p align="center">
  <a href="https://github.com/VarshuDev/A1Swaara">
    <img src="assets/promo/banner.svg" alt="A1 Swaara Android Source Code Header" width="100%" />
  </a>
</p>

<p align="center">
  <strong>Privacy-Focused YouTube Audio Client &amp; Android DSP Suite (Native Kotlin Source).</strong>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge&logo=gnu&logoColor=white" alt="License GPLv3" /></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" /></a>
  <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Compose" /></a>
  <a href="https://developer.android.com/media/media3"><img src="https://img.shields.io/badge/Audio-Media3%20ExoPlayer-FF2DAA?style=for-the-badge&logo=android&logoColor=white" alt="Media3" /></a>
  <a href="https://developer.android.com/training/data-storage/room"><img src="https://img.shields.io/badge/DB-Room%20SQLite-3DDC84?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room" /></a>
  <a href="https://github.com/VarshuDev"><img src="https://img.shields.io/badge/Author-%40VarshuDev-38bdf8?style=for-the-badge&logo=github&logoColor=white" alt="Author" /></a>
</p>

<p align="center">

[![Domain by devs.li](https://devs.li/badge.svg)](https://swaara.devs.li)
[![OpenReviews](https://openreviews-nu.vercel.app/api/badge/a1swaara#gh-dark-mode-only)](https://openreviews-nu.vercel.app/r/a1swaara)
[![OpenReviews](https://openreviews-nu.vercel.app/api/badge/a1swaara?theme=light#gh-light-mode-only)](https://openreviews-nu.vercel.app/r/a1swaara)

</p>

<p align="center">
  <a href="#-architecture--codebase-tour"><img src="assets/icons/architecture-mesh.svg" width="16" height="16" align="center" /> Architecture</a> •
  <a href="#-visual-showcase"><img src="assets/icons/device-screen.svg" width="16" height="16" align="center" /> Showcase</a> •
  <a href="#-core-engines-in-code"><img src="assets/icons/signal-core.svg" width="16" height="16" align="center" /> Core Engines</a> •
  <a href="#-building-from-source"><img src="assets/icons/terminal-build.svg" width="16" height="16" align="center" /> Building</a> •
  <a href="#-tech-stack--libraries"><img src="assets/icons/package-cube.svg" width="16" height="16" align="center" /> Tech Stack</a> •
  <a href="#-downloads--pre-built-apks"><img src="assets/icons/package-cube.svg" width="16" height="16" align="center" /> Releases</a>
</p>

---

## <img src="assets/icons/signal-core.svg" width="22" height="22" align="center" /> What is A1 Swaara?

**A1 Swaara** is an open-source, privacy-focused YouTube audio client and Android DSP application built with **Kotlin 2.x, Jetpack Compose Material 3, AndroidX Media3 ExoPlayer, Room SQLite, and NewPipeExtractor**.

It resolves native YouTube **WebM/Opus (itag 251, ~160 kbps VBR, 48 kHz)** and **M4A/AAC (itag 140, 128 kbps)** audio streams without third-party ad networks or analytics SDKs, paired with synced LRCLIB lyrics, a 5-band hardware Android equalizer + bass/virtualizer DSP pipeline, local caching, and optional cloud room/account features.

```
+──────────────────────────────────────────────────────────────────────────+
│  NATIVE ANDROID CLIENT: A1 SWAARA SOURCE REPOSITORY                      │
│  AUTHOR: VarshuDev (https://github.com/VarshuDev)                        │
│  STACK: KOTLIN 2.X * JETPACK COMPOSE M3 * MEDIA3 EXOPLAYER * ROOM        │
+──────────────────────────────────────────────────────────────────────────+
```

---

## <img src="assets/icons/architecture-mesh.svg" width="22" height="22" align="center" /> Architecture &amp; Codebase Tour

A1 Swaara separates Compose UI presentation, Media3 playback & DSP audio processing, NewPipe/InnerTube stream resolution, and Room SQLite persistence:

<p align="center">
  <img src="assets/promo/architecture.svg" alt="A1 Swaara Android Native Architecture" width="100%" />
</p>

### Directory &amp; Package Map

```
app/src/main/kotlin/com/varshudev/a1swaara/
├── audio/              # Hardware 5-band Equalizer, BassBoost, Virtualizer, FFT Visualizer
├── cloud/              # Account merge sync, Live Jam rooms, Connect handoff, Time Capsules
│   ├── SwaaraAccountSyncEngine.kt   # Two-way sync between Room DB and Supabase/Firestore
│   ├── SwaaraJamEngine.kt           # Real-time group listening sessions (Jam)
│   ├── SwaaraRemoteConfig.kt        # Remote manifest & fallback configuration
│   └── SwaaraTopListenerManager.kt  # Listening hours calculation & leaderboard
├── downloader/         # Media3 CacheWriter offline downloads & pre-caching engine
├── extractor/          # NewPipeExtractor audio/video stream negotiation & DNS fallback
├── models/             # Room entities & immutable domain models
├── player/             # Crossfade engine, A-B loop counter & Hook Clipper
├── preferences/        # SharedPreferences/KV quality & appearance settings
├── recommendation/     # Harmonic queue reranking & artist pacing engine
├── repositories/       # Room SQLite repositories & InnerTube data access
├── service/            # Foreground Media3 playback service & notification controls
├── ui/                 # Declarative Jetpack Compose Material 3 screens & components
├── updater/            # Multi-tier OTA manifest checker, delta patcher & PackageInstaller
├── utils/              # Synchronized lyrics parser, story exporter, HTTP retry planner
└── work/               # WorkManager background Smart Stash, OTA & DB backup workers
```

---

## <img src="assets/icons/device-screen.svg" width="22" height="22" align="center" /> Visual Showcase

<table align="center" width="100%">
  <tr>
    <td width="50%" align="center">
      <strong><img src="assets/icons/music-bars.svg" width="18" height="18" align="center" /> Now Playing &amp; Synced Lyrics</strong><br>
      <em>Dynamic artwork-reactive palette with real-time timestamped lyrics.</em><br><br>
      <img src="assets/promo/showcase_player.jpg" alt="A1 Swaara Now Playing & Synced Lyrics" width="100%" />
    </td>
    <td width="50%" align="center">
      <strong><img src="assets/icons/equalizer-knob.svg" width="18" height="18" align="center" /> 5-Band Hardware DSP &amp; Visualizer</strong><br>
      <em>Android Equalizer + BassBoost + Virtualizer DSP and 9:16 Story Creator.</em><br><br>
      <img src="assets/promo/showcase_studio.jpg" alt="A1 Swaara Studio Equalizer" width="100%" />
    </td>
  </tr>
</table>

---

## <img src="assets/icons/signal-core.svg" width="22" height="22" align="center" /> Core Engines in Code

### 1. <img src="assets/icons/headphones.svg" width="20" height="20" align="center" /> Native YouTube Opus/AAC Streaming &amp; Hardware DSP
- Implemented in `com.varshudev.a1swaara.extractor` and `com.varshudev.a1swaara.audio`.
- Resolves direct YouTube streams via NewPipeExtractor, ranking **OPUS (WebM, itag 251, ~160 kbps VBR / 48 kHz)** above **M4A/AAC (itag 140, 128 kbps)** in `Maximum`/`Auto` mode, with `Normal` (~128 kbps) and `High` (~192 kbps target) quality modes and DNS fallback.
- Drives Android's session-bound 5-band hardware `Equalizer` (60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz), `BassBoost`, `Virtualizer`, Boom/Tube Warmth presets, and a 60 FPS hardware FFT `Visualizer` in `SwaaraVisualizerEngine`.
- Uses Media3 `CacheWriter` pre-caching (`SwaaraPrecacheEngine` / `SwaaraSmartStashWorker`) to buffer upcoming queue tracks ahead of playback.

### 2. <img src="assets/icons/microphone.svg" width="20" height="20" align="center" /> Synchronized Lyrics Engine
- Implemented in `com.varshudev.a1swaara.utils.SynchronizedLyrics`.
- Fetches and parses LRC timestamps from LRCLIB / KuGou and YouTube captions, with binary-search line tracking and tap-to-seek sync.

### 3. <img src="assets/icons/canvas-story.svg" width="20" height="20" align="center" /> 9:16 Social Story Canvas Exporter
- Implemented in `com.varshudev.a1swaara.utils.SwaaraStoryExporter`.
- Renders vertical 9:16 cards and clipped video exports (1080×1920) on Android `Canvas` with blurred artwork (`FastBlur.kt`) and waveform overlays.

### 4. <img src="assets/icons/jam-users.svg" width="20" height="20" align="center" /> Live Jam &amp; Collaborative Listening
- Implemented in `com.varshudev.a1swaara.cloud.SwaaraJamEngine`.
- Synchronizes playback state, shared queue votes, dedications, and vibes between host and listeners across Firestore and Supabase.

### 5. <img src="assets/icons/sync-loop.svg" width="20" height="20" align="center" /> Playlist Importer (YouTube &amp; Spotify Metadata Matching)
- Implemented in `com.varshudev.a1swaara.utils.PlaylistImporter`.
- Imports YouTube Music playlists directly by browse ID and maps public Spotify playlist tracklists onto YouTube Music search results—all playback still streams from YouTube.

### 6. <img src="assets/icons/podcast-mic.svg" width="20" height="20" align="center" /> Podcasts &amp; Spoken Audio Feed
- Implemented in `com.varshudev.a1swaara.podcast.SwaaraPodcastFeedClient`.
- Queries YouTube InnerTube for full-length podcasts and interviews by genre with fallback curated episodes.

---

## <img src="assets/icons/terminal-build.svg" width="22" height="22" align="center" /> Building From Source

### Prerequisites
- JDK 17 (or JDK 21), Git, and `make`
- Android SDK platform 37 and the build tools required by the Android Gradle plugin; the app supports API 23 and above.

### Build and test

```bash
git clone https://github.com/VarshuDev/A1Swaara.git
cd A1Swaara
cp local.properties.example local.properties  # set sdk.dir for your machine
make build              # prepares the pinned, patched extractor and builds HTTP/3 debug
make test               # JVM unit tests for both transport flavors
make adbinstall         # installs HTTP/3 debug on a connected device
```

The debug APK is at `app/build/outputs/apk/http3/debug/app-http3-debug.apk`.
After `make setup`, run a direct Gradle command with
`NEWPIPE_EXTRACTOR_DIR=build/newpipeextractor`, for example
`NEWPIPE_EXTRACTOR_DIR=build/newpipeextractor ./gradlew :app:assembleHttp2OnlyDebug`.
The Makefile verifies the extractor commit and fails if its patches cannot be applied.

For releases, `gradle.properties` is the version-name source. CI needs the release
keystore, passwords, alias, and `SWAARA_RELEASE_CERT_SHA256` repository secrets;
the certificate fingerprint must match the key used for already-installed releases.
Never publish an APK signed with an unrelated key.

### Cloud safety and current limitations

The checked-in Supabase policy is not automatically deployed. Test it against a
**disposable** Supabase project before applying it; see `tests/supabase_rls.sql`.
It limits profile columns and restricts Jam mutations to the host. Private Jam
creation is temporarily disabled until authenticated invitations and membership
are implemented; listener counts and stale-room cleanup need server-side services.
Public queue submissions still need abuse controls and rate limiting.

Legacy Firestore library backup/restore is disabled because it did not use user
authentication. Existing cloud data is not deleted. `firestore.rules` is a proposed
fail-closed baseline, **not a deployed configuration**; deploying it as-is will
also disable legacy Firestore features. Audit existing data and migrate those
features to authenticated access first. Supabase library sync currently merges
items by name; it does not fully reconcile playlist edits or deletions and should
not be relied on as a complete backup. Offline listening-stat upload is paused
until it can be made idempotent. Keep an independent local backup.

Room schema export is enabled and missing migration paths fail rather than delete
user data. Commit generated schemas and add migration tests for every version change.

---

## <img src="assets/icons/package-cube.svg" width="22" height="22" align="center" /> Tech Stack &amp; Libraries

| Category | Component / Library | Purpose |
| :--- | :--- | :--- |
| **Language** | Kotlin 2.x | Coroutines, flows, and Android application logic |
| **UI Framework** | Jetpack Compose M3 | Declarative reactive UI with Material You theming |
| **Audio Engine** | AndroidX Media3 ExoPlayer | Adaptive audio playback, caching, foreground service |
| **Local Database** | Room SQLite + KSP | Offline music library, favorites, and listening history |
| **Networking** | OkHttp 5 / HTTP/3 QUIC | Resilient media streaming and InnerTube API extraction |
| **Cloud Services** | Supabase REST / Firestore REST | Account merge, leaderboard stats, and Live Jam sync |
| **Image Pipeline** | Coil 3.x | Asynchronous album art loading and caching |
| **Stream Extraction** | NewPipeExtractor | YouTube audio/video format extraction (Opus itag 251 / AAC) |
| **Background Sync** | AndroidX WorkManager | Smart Stash pre-caching, DB backup, background OTA |

---

## <img src="assets/icons/package-cube.svg" width="22" height="22" align="center" /> Downloads &amp; Pre-Built APKs

Ready-to-install standalone APK packages are published in the release repository:

- **[Download Pre-Built A1 Swaara APKs](https://github.com/VarshuDev/A1Swaara_apk/releases)**

---

## <img src="assets/icons/crown-author.svg" width="22" height="22" align="center" /> Author &amp; Credits

Engineered and maintained by **[VarshuDev](https://github.com/VarshuDev)**.

Released under the **[GNU General Public License v3.0](LICENSE)**.
