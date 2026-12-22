# Tricklenet World TV 🌍💦📺 (Android)

A 2G‑friendly Android YouTube/Internet video app (Tricklenet series). Separate from Tricklenet Planetary Radio.

## What's in this repo (debug builds)
- **app/build.gradle.kts** – version `1.0.23‑debug`, versionCode 23
- **Main activities:** `HomeActivity` (video playback, fullscreen, transcript, TTS, Doctor)
- **Data** – InnerTube resolver, bounded‑range OkHttp `DataSource`, YouTube metadata/captions, DuckDuckGo web‑video search
- **Playback (1.0.23)**
  - Normal mode plays a single muxed progressive stream (video+audio together). Other resolutions use adaptive video + audio merged with `MergingMediaSource` (so audio and video always play together).
  - Signed‑URL 403 recovery: the DataSource no longer rewrites googlevideo hosts (that invalidated signatures). It follows normal redirects, and on HTTP 403 re‑resolves a fresh signed URL for the same track and retries. Player errors also auto‑retry once after a 403.
  - Bounded 128 KB ranges with correct `remaining`, HTTP 200 fallback skipping to the requested position.
  - Fullscreen: expand button on the player + PlayerView fullscreen button → landscape, immersive (system bars hidden); Back exits fullscreen. PiP is entered on Home press when video is playing.
  - Bug fixes: audio-only stream is used only in audio-only mode; render modes (Unicode/Dot‑matrix) no longer hide a playing video.
- **UI (Compose):** `HomeTab`, `SearchTab`, `LibraryTab`, `CompanionTab`, `SettingsTab`, `DoctorTab`; text‑first layout, emoji icons, `ActionPill` helpers, caption selection, transcript scroll+copy, read‑aloud (phone TTS, chunked). Buttons are weighted so labels no longer wrap ("YouTube" pill fixed).
- **Transcript** – multi‑source fetch (json3 → srv3 → raw, plus ASR fallback); deduped, newline‑preserved text; size shown
- **TTS (offline)** – reads loaded transcript or description; chunked into ~700‑char pieces; **Pause/Resume/Back/Forward/Stop** via notification; uses Android `TextToSpeech` (offline engine)
- **Notifications** – foreground playback notification with Play/Pause/Stop; TTS notification with chunk progress and transport controls (pause, resume, back, forward, stop)
- **Library** – Downloads list (local `.ts` files) + Watching history (re‑watch without re‑downloading)
- **Companion** – server + client protocol over TCP 8765 (`TLNT1|secret|tier|videoId`), MPEG‑TS tiny streams at three tiers (dialup 32×24/3fps, low 48×32/5fps, medium 64×48/7fps); Companion fetches the lowest source quality only and re‑compresses. Save button stores the stream as a local `.ts` download.
- **Doctor/Diagnostics** – probe URL, copy report, clear log, Open in VLC, resolved host/URL, recent logs, resolver diagnostics
- **Modes:** Direct (YouTube/Video), gshell routing, Companion relay (companion phone)
- **Data‑first defaults:** audio‑only = lowest data; transcript/info before play; bounded 128KB ranges

## How to test
1. Install the debug APK from `/sdcard/Download/TricklenetWorldTV-debug-1.0.23.apk`
2. Play a video (Normal preset) → video **and** audio play together; press ⛶ / fullscreen button → landscape fullscreen, Back returns
3. Switch to audio‑only (2G / Tricklenet 💦 or Modes → Audio only) → audio plays; if a link expires (403) it re‑resolves and resumes
4. Try **Info → Transcript** → see full text, not just one line
5. Press **🔊 Read aloud** → listen to chunked TTS; try **⏸ Pause**, **▶️ Resume**, **⏪ Back**, **⏩ Forward**
6. Leave the app while playback/TTS runs → check the notification panel controls
7. If playback fails, open **Doctor → Copy report** and share

## Build
```bash
./gradlew :app:assembleDebug
```
(If `JAVA_HOME is not set`, use `adev './gradlew :app:assembleDebug --console=plain'`.)

## License
MIT License (see LICENSE)
