# Tricklenet World TV 🌍💦📺 (Android)

A 2G‑friendly Android YouTube/Internet video app (Tricklenet series). Separate from Tricklenet Planetary Radio.

## What's in this repo (debug builds)
- **app/build.gradle.kts** – version `1.0.21‑debug`, versionCode 22
- **Main activities:** `HomeActivity` (video playback, transcript, TTS, Doctor)
- **Data** – InnerTube resolver, bounded‑range OkHttp `DataSource`, YouTube metadata/captions, DuckDuckGo web‑video search
- **UI (Compose):** `HomeTab`, `SearchTab`, `DoctorTab`; text‑first layout, emoji icons, `ActionPill` helpers, caption selection, transcript scroll+copy, read‑aloud (phone TTS, chunked)
- **Transcript** – multi‑source fetch (json3 → srv3 → raw, plus ASR fallback); deduped, newline‑preserved text; size shown
- **TTS (offline)** – reads loaded transcript or description; chunked into ~700‑char pieces; **Pause/Resume/Back/Forward/Stop** via notification; uses Android `TextToSpeech` (offline engine)
- **Notifications** – foreground playback notification with Play/Pause/Stop; TTS notification with chunk progress and transport controls (pause, resume, back, forward, stop)
- **Doctor/Diagnostics** – probe URL, copy report, clear log, Open in VLC, resolved host/URL, recent logs, resolver diagnostics
- **Modes:** Direct (YouTube/Video), gshell routing, Companion relay (companion APK on another phone)
- **Data‑first defaults:** audio‑only = lowest data; transcript/info before play; bounded 128KB ranges for 403 fix

## How to test
1. Install the debug APK from `/sdcard/Download/TricklenetWorldTV-debug-1.0.21.apk`
2. Play a video → try **Info → Transcript** → see full text, not just one line
3. Press **🔊 Read aloud** → listen to chunked TTS; try **⏸ Pause**, **▶️ Resume**, **⏪ Back**, **⏩ Forward**
4. Leave the app while playback/TTS runs → check the notification panel controls
5. If caption‑on causes 403/playback errors, open **Doctor → Copy report** and share

## Build
```bash
./gradlew :app:assembleDebug
```

## License
MIT License (see LICENSE)
