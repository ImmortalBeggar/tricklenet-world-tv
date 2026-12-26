# Tricklenet Planetary TV 🌍🪐📺

`com.tricklenet.tv` (formerly *Tricklenet World TV*, sister app of *Tricklenet Planetary Radio*) for low-bandwidth YouTube and Internet video access.

## Current v1.0.38 signed release
- **🪐 Rebranded to Tricklenet Planetary TV**: updated app launcher icon (`mdpi`–`xxxhdpi` standard/round + adaptive `ic_launcher_foreground.png` over `#0B1B2E`) and in-app branding to *Tricklenet Planetary TV* while keeping `com.tricklenet.tv` so existing installs upgrade seamlessly.
- **🔎 11-character search fix**: bare 11-character ID auto-detection in `VideoRepository.search()` is now gated on `SearchMode.URL` so 11-letter words in `Name` / `Channel` mode (such as `"documentary"`) search properly.
- **⬇️ Direct URL & HLS download hardening**: non-YouTube URLs get unique download keys and real `sourceUrl` values so `✅ Saved` / queue badges match accurately; `.m3u8` / `.m3u` HLS playlists are blocked from single-file offline download with a clear stream-only message.
- **🔄 Playback recovery, queue & cache fixes**: `🎧 Audio only` failure recovery awaits `applyPreset("Audio only")` before retrying playback; tapping `🔄` on an `ERROR` result card calls `dl.retry()` directly; `PAUSED` jobs resume on re-enqueue; exact 256 KB boundary EOF on un-sized streams completes cleanly instead of failing with HTTP 416; HLS segment queries are preserved in cache keys; `evictIfNeeded()` is synchronized; progressive mirror streams are no longer duplicated in `adaptiveVideo`; download picker locks Audio on when Video is selected and disables confirming 0 tracks.
- **🛡️ Concurrency, lifecycle & TLS**: generation-guarded `loading` state and `CancellationException` propagation across overlapping `playItem()` / `doSearch()` / `doWebSearch()` jobs; index-safe keys in `DownloadsTab`; `PlayerView` `onRelease` in `CruiseScreen`; `TricklenetNet` flips `preferTls12` only on TLS/handshake/connect timeouts (not post-handshake read timeouts).
- **📦 Signed release APK (3,691,843 bytes, v2 scheme, `versionCode 38`)** — built locally via `adev` (`:app:assembleRelease`, minified/shrunk with R8).

SHA-256 (release 1.0.38): `10af13baba8536cddd70dc1c5e2b52f845236a0e7f7c97efc629b330060f6a61`

## Previous v1.0.37 signed release
- **💥 Fixed post-search playback crash**: restored `<uses-permission android:name="android.permission.WAKE_LOCK" />` (removed in `v1.0.35` while `PlaybackService` used `C.WAKE_MODE_NETWORK`), guarded `setWakeMode` safely, deduplicated search & web-search results + added index-safe Compose `LazyColumn` keys (`itemsIndexed`), detached `PlayerView` cleanly on tab switch (`onRelease`), rethrew coroutine `CancellationException`, and excluded `.m3u8`/`.m3u` manifests from byte-range chunk caching.
- **⬇️ Direct download from Search & Recents**: added a `⬇️` Download button directly on every `VideoRow` card with live queue progress & `✅ Saved` state, opening the Transcript / Audio / Video picker without interrupting ongoing playback.
- **✨ Search & Player UX**: added Clear (`✕`) button inside the search box, result count & endpoint badge, inline resolving spinner over the player card, and 1-tap `🔄 Retry play` / `🎧 Audio only` / `⬇️ Download` / `🩺 Doctor` recovery actions on playback errors.
- **📦 Signed release APK (3,406,267 bytes, v2 scheme, `versionCode 37`)** — built locally via `adev` (`:app:assembleRelease`, minified/shrunk with R8).

SHA-256 (release 1.0.37): `41a1e99d8962ebcfd648a817121b1f2cf3f8365ed4e1534434133759fb785942`

## Previous v1.0.36 signed release
- **🔐 Compact TLS 1.2 fallback (`TricklenetNet`)**: automatically detects TLS 1.3 handshake/EOF drops or socket timeouts on throttled/restricted mobile networks and switches requests, ExoPlayer streams, downloads, and Companion streams to compact TLS 1.2 (`TLSv1.2`), connecting reliably where TLS 1.3 stalls.
- **🔎 Fast, honest search on slow links**: removed dead Piped/Invidious mirrors, fixed channel search (`SearchMode.CHANNEL` now queries `searchQuery`) and URL metadata lookup (`SearchMode.URL` uses lightweight `oembed`), supports YouTube `/live/` URLs and `lockupViewModel` items, caches recent queries, skips >100s YouTube `youtubei/v1/search` stalls in favor of lightweight Piped search in low-data presets or after timeout, and shows diagnostic status + keyboard `Search`/Retry/Web buttons in the UI.
- **🎞️ Unbroken chunk-cached playback**: fixed `CachedStreamDataSource` returning only the first 256 KB chunk length (or `0L` on `LENGTH_UNSET`), which previously cut off playback after chunk 0 on `2G`, `Audio only`, and `Tricklenet 💦` presets. Now chains seamlessly across 256 KB chunks and parses `Content-Range` total lengths.
- **⚡ Resilient playback & downloads**: Piped/Invidious fallback preserves `videoMuxed = false` + `adaptiveVideo`/`adaptiveAudio`; slow-link preflight timeouts no longer trigger the 12-request `retryFreshForCurrent()` cascade (reserved for HTTP 403/410); `DefaultLoadControl` reduces rebuffer stalls; HLS `.m3u8` URLs are recognized in direct probing and 403 retry logic; fixed `DownloadManager.enqueue()` so failed downloads restart immediately on retry; host-aware headers avoid leaking YouTube headers to non-YouTube URLs.
- **📦 Signed release APK (3,389,855 bytes, v2 scheme, `versionCode 36`)** — built locally via `adev` (`:app:assembleRelease`, minified/shrunk with R8).

SHA-256 (release 1.0.36): `b22c3253d2167d547140db4614d09d1db12981be7a43c60b02f4d94ac273be99`

## Previous v1.0.35 signed release
- **🎢 Cruise mode readability + instant swipe** — light title/meta/status text on the dark reel background (no more dark-on-dark). The player is a single persistent `PlayerView` reused for every item; swapping the settled page cancels the in-flight resolve, immediately stops and clears the old stream, and starts the new item — no lag or leftover audio from the previous video. The auto-advance countdown captures its target page up front and can be cancelled.
- **⚡ Normal preset: direct browser-like fetch + lowest tracks** — Normal playback now fetches the signed media URL directly with an uncapped/open-ended OkHttp range request (no embedded WebView, no ads, no 256 KB windowing) and ExoPlayer's full buffering. Resolution is locked to the lowest adaptive video (144p) merged with the lowest adaptive audio, falling back to the lowest progressive muxed stream — cutting startup buffering on good networks. Other presets keep the 256 KB chunk cache; downloads still use the chunk cache.
- **📥 Active download queue clears on success** — completed/cancelled jobs leave the active queue immediately (saved files stay in Library → Saved); the tab is now "Active download queue". Queue persistence is mutex-protected and throttled, interrupted jobs load as Paused, and mid-download 403/410 refreshes the signed URL once, keeping `.part` data when the format is unchanged.
- **🧭 Setup wizard finishes cleanly** — step 4 now opens a real Finish summary (role, node, account, Wi-Fi consent, relay URL) with "Run again" / "Close" instead of looping back to step 1. `tnet setup` is revealed only after Wi-Fi consent in both step 3 and step 4. Relay URL validation and email/nickname checks remain.
- **🛡️ Companion & data-source hardening** — constant-time invite-secret comparison, capped concurrent clients (`ERR|server busy`), `ERR|` status lines only before the `OK|` handshake, bounded HTTP range reads, complete PAT/PMT CRC bytes in the TS muxer, socket timeouts treated as failures in Companion downloads, and codec/extractor/socket cleanup in the transcoder (same logged-out IOS_PRODUCER source as Direct playback). Removed the unused `WAKE_LOCK` permission and the dead `video/` module scaffold.
- **📚 Library flows off the main thread** — favorites, recents, search history and download reads run on `Dispatchers.IO`.
- **📦 Signed release APK (3,455,019 bytes, v2 scheme, `versionCode 35`)** — minified/shrunk, stale Tera Radio ProGuard keeps removed, `allowBackup="false"`, no global cleartext flag, system-only trust anchors (user-supplied plain HTTP radio/HLS URLs still work).

### One-time migration from debug APKs
The signed release uses the same signing key as Tera Radio (`CN=Tera Radio`) but debug builds are signed with the debug key, so Android will **not** upgrade over them. **Uninstall the debug APK once**, then install `TricklenetWorldTV-release-1.0.35.apk`. Library downloads, recents and settings stored in app-private storage are cleared by that uninstall; no account or server data is lost.

SHA-256 (release 1.0.35): `82f95efd605b026f6dfc4bf6ac8947cc2e94ff290970199c4242b03aa05312c2`

No background auto-updater, no telemetry/analytics/crash SDKs, no silent quality or data upgrades.

## Earlier v1.0.31 features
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
- Release: `app/build/outputs/apk/release/app-release.apk` → copied to `/sdcard/Download/TricklenetPlanetaryTV-release-1.0.38.apk` (3,691,843 bytes, SHA-256 `10af13baba8536cddd70dc1c5e2b52f845236a0e7f7c97efc629b330060f6a61`).
- Debug check build (not published): `app/build/outputs/apk/debug/app-debug.apk` (25,402,437 bytes).

## Build
Can be built locally on-device with `adev` (Ubuntu container with OpenJDK 21 + Android SDK 37) or remotely via `gshell-android-offload`:
```bash
cd /data/user/0/ai.antigem/files/home/projects/tricklenet-internet-tv
adev './gradlew :app:assembleDebug --console=plain'
adev './gradlew :app:assembleRelease --console=plain'
```

## Notes
- Release artifacts are signed with the release keystore (`keystore.properties`, gitignored). Some YouTube links still depend on YouTube edge behavior and on-device egress IP; the app re-resolves and retries up to 3 times automatically on 403.
- Companion relay is the low-bandwidth path: it fetches the **lowest** source quality and re-compresses to 16–36 kbps MPEG-TS (Dial-up/Low/Medium). It still needs a second device for real LAN testing.
- No background auto-updater. Update check opens the releases page only.
