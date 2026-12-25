# Tricklenet World TV 🌍💦📺

`com.tricklenet.tv` — a separate Tricklenet-series Android app (not Planetary Radio) for low-bandwidth YouTube/video access.

## Current v1.0.35 signed release
- **🧭 v1.0.35 wizard command fix** — the setup wizard no longer tells you to run `python3 ~/bin/gshell ...` (gshell is a Bash script; running it with Python gives `SyntaxError: unterminated string literal`) or the non-existent `gshell doctor`. It now shows `bash ~/bin/gshell list` and `tnet doctor`. Cloud Shell provisioning guidance also notes `$HOME` free space and the clearer out-of-space report from `tnet 4.0.1`.
- **📦 Signed release APK (~3.2 MB, v2 scheme, `versionCode 35`)** — minified/shrunk, stale Tera Radio ProGuard keeps removed, `allowBackup="false"`, no global cleartext flag, system-only trust anchors (user-supplied plain HTTP radio/HLS URLs still work).
- **🛠️ v1.0.34 format & compression fixes** — `.m3u8` links now use ExoPlayer's `HlsMediaSource` (progressive containers stay on `ProgressiveMediaSource`); the direct-link probe rejects webpages and `application/octet-stream` without a known media extension with an honest error; the Companion transcoder drops source frames on a PTS grid to match the tier fps (3/5/7 fps); Companion status shows the negotiated format (width×height @ fps, audio on/off) and real measured kbps from bytes received.
- **🧭 v1.0.34 wizard hardening** — 9 setup-wizard bugs fixed: role-gated steps 2–4, email/nickname validation with shell-safe quoting, Wi-Fi consent actually gates `tnet setup`, relay URL validation, editable relay field no longer resets, invented `gshell <nick> !` / v14.4 / auto `--authorize-session` claims removed, honest ~55 KB vs ~40 MB ffmpeg note, clickable radio rows, `RUN_COMMAND` permission declared for opt-in Termux handoff.
- **🔗 Share video link** — `🔗 Share` button sends the canonical `youtube.com/watch?v=...` (or the direct URL for non-YouTube media), never an expiring signed stream URL.
- **🎧 Real `MediaSessionService`** — a single process-wide `ExoPlayer` (`PlaybackService.obtain`) is shared by the Activity and the foreground `MediaSessionService`, so lockscreen, headset, TV remote and assistant controls survive leaving the Activity, with `-15s / +15s / Stop` custom actions and a `POST_NOTIFICATIONS` rationale (no promotional notifications).
- **🛠️ Data & search fixes** — "Estimate size" no longer reports the 1 KB probe slice as the file size; search durations and view counts render `runs` correctly; URL-mode search populates duration; blue/green button text contrast fixed to white.
- **🧭 gshell auto-setup wizard (Settings)** — 4-step wizard wrapping real `tnet doctor`, `tnet add-node NAME --kind cloudshell --account EMAIL --priority 10`, `tnet setup NAME`, `tnet nodes`, Copy fallback and opt-in Termux:API `RUN_COMMAND` handoff. No Google OAuth/Cloud SDK in the APK, no always-on server, no billing, no silent downloads. Honest caveats: Cloud Shell is HLS/plain URLs only (not YouTube), and TV playback through the framed-bytes bridge is still experimental via Termux. Wizard omits invented `gshell <nick> !` / `gshell all !` commands and v14.4/`--authorize-session` claims (installed controller is v14.3).
- **🔐 Companion code masked** in the foreground notification (visible only in the Companion tab).

### One-time migration from debug APKs
The signed release uses the same signing key as Tera Radio (`CN=Tera Radio`) but debug builds are signed with the debug key, so Android will **not** upgrade over them. **Uninstall the debug APK once**, then install `TricklenetWorldTV-release-1.0.35.apk`. Library downloads, recents and settings stored in app-private storage are cleared by that uninstall; no account or server data is lost.

SHA-256 (release 1.0.35): `46e89e91ecd457cc41bd20565a389cc08d89e78ac69b7178d7ab31060687abdb`

No background auto-updater, no telemetry/analytics/crash SDKs, no silent quality or data upgrades.

## Current v1.0.31 debug features
- **🛠️ Critical fixes**: TTS settings apply immediately; Cruise fully stops playback on exit (no leftover audio/data) and mounts a `PlayerView` only on the settled page; unreachable fullscreen branch removed; direct-media probe retries a plain GET after HTTP 416; Companion saves the full `tricklenet://companion?host=...&port=...&secret=...&tier=...` invite; TTS requests/releases audio focus and auto-pauses when focus is lost
- **📚 Cleaner 5-tab navigation**: Home / Search / Library / Companion / Modes — Downloads moved into **Library → ⬇️ Active** with a live badge on the Library icon and a "📥 Full manager" view; the top-bar data-saver pill is tappable and jumps to Modes
- **🎢 Cruise polish**: tap the video to play/pause, thin playback progress bar, dismissible "⏭ Next video in 2s… (Cancel)" banner before auto-advance
- **🏷️ Search result clarity**: YouTube vs Direct File badge plus an estimated 2G (16 kbps) data footprint when duration is known

## v1.0.30 debug features
- **🌐 Honest web search**: results are classified into real playable links (direct MP4/MP3/etc. or YouTube) vs. browser-only webpages; webpages open in the browser and are never sent to the player (with an explicit "not a playable video file" message if you try)
- **🔊 Smarter TTS pacing**: transcripts with little/no punctuation are split at sentence punctuation, clauses, conjunctions and word boundaries; each chunk gets natural terminal punctuation and a configurable breath pause between sentences
- **🎛️ TTS control settings** (Modes → TTS read-aloud settings): pitch, speed, voice picker (offline ⬇️ vs network ☁️ voices), sentence pause length, max chunk size, and a "▶ Test voice" preview
- **🎢 Cruise mode (reels-style, data-safe)**: vertical swipe flow over search results/recent searches; only the current video is resolved and loaded (no prefetch), always lowest resolution (144p), auto-advances when a video ends, exits stop playback immediately, capped at 20 items per session

## v1.0.29 debug features
- **📥 Proper download manager (Downloads tab)**: pause / resume / cancel / retry / dismiss, one transfer at a time to protect a 10–20 kbps link, persistent job queue and `.part` byte-range resume across restarts
- **No more redownloading played data**: playback and downloads share a persistent 256 KB byte-range `MediaChunkCache` — bytes already buffered while watching are reused with zero network traffic ("♻️ N from cache"), and downloaded chunks are immediately available to playback
- **▶ Play partial downloads**: paused/failed jobs can be played from the `.part` files already on device; finished downloads still play offline from Library without re-downloading
- Mid-stream 403 on a background download refreshes the signed URL and resumes without throwing away partial progress
- Cache stats + Clear cache button (keeps finished Library downloads)

## v1.0.28 debug features
- Seek/progress bar in Now Playing (elapsed/total, scrub-to-seek, buffered hint) + `-15s/+15s` quick seek buttons (works in audio mode too)
- Playback notification now includes `-15s / Play-Pause / +15s` actions and current position
- Video length shown in now-playing details; "Estimate size" button probes the resolved stream (Content-Length/range) before download
- Portrait fullscreen fix: fullscreen orientation follows video aspect (portrait videos no longer forced to landscape) and default resize is FIT (no stretch) with a Fill toggle

## Current v1.0.27 debug features
- Direct Piped/Invidious search + playback (normal mode)
- **Merged adaptive playback**: normal mode merges the best *video-only* + *audio-only* adaptive streams (so video no longer becomes “audio only” on real links)
- 2G / Tricklenet presets (audio-only, captions, frame skipping, low resolution, speed)
- **Video age/date**: publish date/age shown in Now Playing, Info, Search results and Library, plus a search upload-time filter (past hour/today/week/month/year)
- **Download**: `⬇️ Download this video to Library` saves the stream you are playing (merged video+audio when needed) for offline re-watch
- Transcript fetch (text) + on-device **TTS read-aloud** with pause/resume/back/forward/stop + notification media controls
- **Help & Tips** tab for beginners + contextual tips; richer About page (version, changelog, correct TV releases link)
- True fullscreen: rotates to landscape and stretches the video edge-to-edge
- gshell routing wizard fields (relay node / port / cmd prefix)
- 3 playback modes: Direct / gshell wizard / Companion relay
- 🆘 Companion screen: connect to a local LAN helper over TCP and play or save a tiny re-encoded stream for 10–20 kbps networks
- 📚 Library tab: offline **Downloads** (saved files) + **Watching** history (re-watch without re-downloading)
- 🩺 Doctor tab: last resolved URL, player state/buffer, stream probe, log export, Open in VLC, copy/open resolved URL
- Update check opens the releases page only (no silent self-update)

### Fixed in 1.0.27
- **Offline Library playback fixed**: `file://` / `content://` downloads are routed to Media3's `DefaultDataSource` instead of the OkHttp stream data source, which threw `Expected URL scheme 'http' or 'https' but was 'file'`. Merged video+audio offline downloads play back together as well.

### Fixed in 1.0.26
- **Root-cause 403 fix**: primary stream resolution switched from PO-token-gated ANDROID `20.10.38` (whose URLs return 403 past ~256 KB or on mid-file ranges) to logged-out `IOS_PRODUCER` `0.147.945` (client 92, H.264/mp4a, ~9 KB response), whose signed URLs accept arbitrary bounded and mid-file Range requests.
- **Playback-aligned verification**: pre-playback probe checks both a head 1 KB range and a mid-file 1 KB range, so a stream that would 403 a few seconds in is replaced before ExoPlayer starts.
- **Consistent 256 KB bounded Range chunks**, matching `User-Agent` and manual 302 handling in both playback and Downloads; a 302 with no usable `Location` now triggers fresh-link recovery instead of a dead end.
- Recovery profiles cover `IOS_PRODUCER`, `VISIONOS`, `ANDROID` and bounded mirrors; captions (on demand from ANDROID) and WEB publish-date metadata are retained.

### Fixed in 1.0.25
- **Persistent HTTP 403 playback fix**: signed stream URLs are now *verified* with a tiny Range probe (following googlevideo 302s manually) before playback starts; if the device's egress IP is rejected, the app switches to a verified fresh source instead of starting ExoPlayer on a broken URL.
- Multi-client YouTube Innertube re-resolution (ANDROID / ANDROID_VR / older ANDROID / TVHTML5) plus a bounded Piped/Invidious mirror fallback when direct googlevideo URLs 403.
- Mid-stream 403 recovery records and avoids bad edge hosts, prefers role-matched re-resolved URLs over futile `rrN` hopping, and auto-retries up to 3 times (including `ERROR_CODE_IO_UNSPECIFIED` from the custom DataSource) off the main thread.
- Downloads also refresh & re-verify the signed URL once when a 403 occurs.

### Fixed in 1.0.24
- Fullscreen now truly fills/stretches the screen (not just rotate the app window).
- Real visible Download action saves the playing video to Library for offline playback.
- Mid-stream HTTP 403 handling: switches to an alternate `rrN` googlevideo edge and re-resolves the signed URL (no 8s throttle), so playback/audio-only is less likely to die mid-stream.
- Video publish date/age surfaced (freshness for news) with an upload-time search filter.
- Help page, About/changelog, and beginner tips added; TV releases link corrected.

## Installable APK
- Release: `app/build/outputs/apk/release/app-release.apk` → `/sdcard/Download/TricklenetWorldTV-release-1.0.32.apk`
- Legacy debug: `/sdcard/Download/TricklenetWorldTV-debug-1.0.31.apk`

## Build
```bash
cd /data/user/0/ai.antigem/files/home/projects/tricklenet-internet-tv
adev './gradlew :app:assembleRelease --console=plain'
# debug only:
adev './gradlew :app:assembleDebug --console=plain'
```

## Notes
- This is a debug build. Some YouTube links depend on reachable Piped/Invidious instances and YouTube edge behavior.
- Companion relay is the low-bandwidth path: it fetches the **lowest** source quality and re-compresses to 16–36 kbps MPEG-TS (Dial-up/Low/Medium). It still needs a second device for real LAN testing (Termux/Python + `ffmpeg`).
- No background auto-updater. Update check opens the releases page only.
