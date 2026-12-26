package com.tricklenet.tv.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tricklenet.tv.data.*
import com.tricklenet.tv.companion.*
import com.tricklenet.tv.player.PlaybackService
import com.tricklenet.tv.service.CompanionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.lifecycleScope
import java.util.Locale

private enum class Tab(val label: String) { HOME("Home"), SEARCH("Search"), LIBRARY("Library"), COMPANION("Companion"), SETTINGS("Modes"), DOCTOR("Doctor"), HELP("Help"), ABOUT("About") }

private const val TV_NOTIF_CHANNEL = "tv_playback"
private const val TV_NOTIF_ID = 2201
private const val TV_ACTION_PLAY_PAUSE = "com.tricklenet.tv.action.PLAY_PAUSE"
private const val TV_ACTION_STOP = "com.tricklenet.tv.action.STOP"

private const val TTS_NOTIF_CHANNEL = "tv_tts"
private const val TTS_NOTIF_ID = 2202
private const val TTS_ACTION_PAUSE_RESUME = "com.tricklenet.tv.action.TTS_PAUSE_RESUME"
private const val TTS_ACTION_STOP = "com.tricklenet.tv.action.TTS_STOP"
private const val TTS_ACTION_BACK = "com.tricklenet.tv.action.TTS_BACK"
private const val TTS_ACTION_FORWARD = "com.tricklenet.tv.action.TTS_FORWARD"
private const val TV_ACTION_BACK_15 = "com.tricklenet.tv.action.BACK_15"
private const val TV_ACTION_FORWARD_15 = "com.tricklenet.tv.action.FORWARD_15"

class HomeActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var repoRef: VideoRepository? = null
    private var dlManagerRef: DownloadManager? = null
    private val playerStatus = mutableStateOf("")
    private val isPlayingState = mutableStateOf(false)
    /** Desired playback state: true while playWhenReady, including buffering. */
    private val wantsPlayState = mutableStateOf(false)
    private val isFullscreenState = mutableStateOf(false)
    private val fullscreenFillState = mutableStateOf(false)
    private val cruiseProgress = mutableFloatStateOf(0f)
    private val videoWidthState = mutableIntStateOf(0)
    private val videoHeightState = mutableIntStateOf(0)
    private var playbackFailed = false
    private var autoRetryCount = 0
    private var playJob: Job? = null
    private var playGeneration = 0
    private var searchJob: Job? = null
    private var searchGeneration = 0
    private var playerListener: Player.Listener? = null
    private var nowTitle: String = "Tricklenet Planetary TV"
    private var nowDetail: String = ""
    private var tts: TextToSpeech? = null
    private var ttsChunks: List<String> = emptyList()
    private var ttsIndex: Int = 0
    private var ttsSpeaking: Boolean = false
    private var ttsPaused: Boolean = false
    private val ttsStatus = mutableStateOf("TTS idle")
    private val ttsActive = mutableStateOf(false)
    private val notifTickHandler = Handler(Looper.getMainLooper())
    private val notifTick = object : Runnable {
        override fun run() {
            player?.let { p ->
                if (p.isPlaying) {
                    if (p.duration > 0) {
                        cruiseProgress.floatValue = (p.currentPosition.toFloat() / p.duration.toFloat()).coerceIn(0f, 1f)
                    }
                    updatePlaybackNotification(true)
                    notifTickHandler.postDelayed(this, 1_000L)
                }
            }
        }
    }

    private val notifActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                TV_ACTION_PLAY_PAUSE -> {
                    val p = player ?: return
                    if (p.isPlaying) p.pause() else p.play()
                }
                TV_ACTION_STOP -> {
                    val p = player ?: return
                    p.pause(); p.stop(); p.clearMediaItems()
                    NotificationManagerCompat.from(this@HomeActivity).cancel(TV_NOTIF_ID)
                    isPlayingState.value = false
                    playerStatus.value = "Stopped"
                }
                TV_ACTION_BACK_15 -> seekByMs(-15_000)
                TV_ACTION_FORWARD_15 -> seekByMs(15_000)
                TTS_ACTION_PAUSE_RESUME -> if (ttsPaused) resumeTts() else pauseTts()
                TTS_ACTION_STOP -> stopTts()
                TTS_ACTION_BACK -> ttsBack15s()
                TTS_ACTION_FORWARD -> ttsForward15s()
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = VideoRepository(applicationContext)
        repoRef = repo
        val lib = LibraryRepository(applicationContext)
        val dl = DownloadManager(applicationContext, repo, lib, repo.chunkCache)
        dl.attach(lifecycleScope)
        lifecycleScope.launch { dl.load() }
        dlManagerRef = dl
        val exo = PlaybackService.obtain(this)
        PlaybackService.attachActivity()
        // Clear any legacy notification from pre-MediaSession builds; Media3 owns playback now.
        try { NotificationManagerCompat.from(this).cancel(TV_NOTIF_ID) } catch (_: Exception) {}
        player = exo
        tts = TextToSpeech(this) { status ->
            // Engine ready: pick up saved voice/pitch/rate and list voices for the TTS settings UI.
            if (status == TextToSpeech.SUCCESS) {
                applyTtsParams()
                refreshTtsVoices()
                ttsVoicesVersion.value++
            }
        }
        createNotifChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Show playback controls?")
                .setMessage("Notifications let you pause, seek and see TTS read-aloud progress on the lockscreen. No promotional notifications are ever sent. You can turn this off in Android settings anytime.")
                .setPositiveButton("Allow") { _, _ ->
                    try { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101) } catch (_: Exception) {}
                }
                .setNegativeButton("No thanks", null)
                .show()
        }
        val filter = IntentFilter().apply {
            addAction(TV_ACTION_PLAY_PAUSE); addAction(TV_ACTION_STOP)
            addAction(TV_ACTION_BACK_15); addAction(TV_ACTION_FORWARD_15)
            addAction(TTS_ACTION_PAUSE_RESUME); addAction(TTS_ACTION_STOP); addAction(TTS_ACTION_BACK); addAction(TTS_ACTION_FORWARD)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(notifActionReceiver, filter, RECEIVER_NOT_EXPORTED) else registerReceiver(notifActionReceiver, filter)
        val playerListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackFailed = true
                val cause = error.cause?.message?.take(100).orEmpty()
                val msg = error.message?.take(100).orEmpty()
                playerStatus.value = "Playback error: ${error.errorCodeName} - $msg $cause"
                TvLog.add("PLAYER", "onPlayerError ${error.errorCodeName} msg=$msg cause=$cause")
                updatePlaybackNotification(exo.isPlaying)
                // Auto-recover from HTTP 403 by re-resolving & verifying fresh URLs off the main thread.
                // Our DataSource throws IOException("HTTP 403..."), which Media3 reports as
                // ERROR_CODE_IO_UNSPECIFIED (not BAD_HTTP_STATUS) - accept both.
                val r = repoRef
                val text = "$msg $cause"
                val is403 = text.contains("403") && (
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                )
                if (r != null && is403 && autoRetryCount < 3) {
                    autoRetryCount++
                    playerStatus.value = "Stream link expired (403) - refreshing ($autoRetryCount/3)…"
                    lifecycleScope.launch(Dispatchers.IO) {
                        val fresh = try { r.retryFreshForCurrent() } catch (_: Exception) { null }
                        val useCap = try { r.currentProfile().preset != "Normal" } catch (_: Exception) { true }
                        withContext(Dispatchers.Main) {
                            if (fresh == null) {
                                playerStatus.value = "Playback blocked (HTTP 403). Try another video, Normal mode, or Companion."
                                TvLog.add("PLAYER", "auto-retry $autoRetryCount/3 failed to verify a fresh URL")
                                return@withContext
                            }
                            TvLog.add("PLAYER", "auto-retry $autoRetryCount/3 verified: merged=${fresh.isMerged}")
                            playbackFailed = false
                            playerStatus.value = "Stream refreshed - resuming…"
                            try {
                                fun retrySrc(u: String): MediaSource {
                                    val uri = Uri.parse(u)
                                    val path = (uri.path ?: "").lowercase()
                                    val factory = r.mediaDataSourceFactory(useWindowCap = useCap)
                                    return if (path.endsWith(".m3u8") || path.endsWith(".m3u") || u.contains(".m3u8", ignoreCase = true)) {
                                        HlsMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(uri))
                                    } else {
                                        ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(uri))
                                    }
                                }
                                val v = fresh.videoUrl
                                val a = fresh.audioUrl
                                val src: MediaSource = when {
                                    !fresh.audioOnly && fresh.isMerged && v != null && a != null ->
                                        MergingMediaSource(retrySrc(v), retrySrc(a))
                                    fresh.primaryUrl != null -> retrySrc(fresh.primaryUrl!!)
                                    else -> return@withContext
                                }
                                exo.setMediaSource(src)
                                exo.prepare()
                                exo.playWhenReady = true
                            } catch (e: Exception) {
                                TvLog.add("PLAYER", "auto-retry source error: ${e.javaClass.simpleName} ${e.message?.take(80)}")
                            }
                        }
                    }
                }
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                wantsPlayState.value = playWhenReady
                if (!playWhenReady) notifTickHandler.removeCallbacks(notifTick)
                updatePlaybackNotification(playWhenReady)
            }
            override fun onPlaybackStateChanged(state: Int) {
                wantsPlayState.value = exo.playWhenReady
                if (!playbackFailed) playerStatus.value = when (state) {
                    Player.STATE_BUFFERING -> if (exo.playWhenReady) "Buffering..." else "Paused / loading"
                    Player.STATE_READY -> if (exo.isPlaying) "Playing" else "Paused / Ready"
                    Player.STATE_ENDED -> {
                        cruiseProgress.floatValue = 0f
                        if (cruiseActiveState.value) {
                            when {
                                cruiseLoopState.value -> {
                                    exo.seekTo(0)
                                    exo.playWhenReady = true
                                    "🎢 Cruise: looping current video…"
                                }
                                cruiseAutoAdvanceState.value -> {
                                    cruiseAdvanceState.value++
                                    "🎢 Cruise: next video…"
                                }
                                else -> "🎢 Cruise: finished (autoplay off)"
                            }
                        } else "Playback finished"
                    }
                    else -> "Player idle"
                }
                updatePlaybackNotification(exo.playWhenReady)
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingState.value = isPlaying
                if (isPlaying) {
                    playerStatus.value = "Playing"
                    notifTickHandler.removeCallbacks(notifTick)
                    notifTickHandler.post(notifTick)
                } else {
                    notifTickHandler.removeCallbacks(notifTick)
                }
                updatePlaybackNotification(isPlaying)
            }
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoWidthState.intValue = videoSize.width
                videoHeightState.intValue = videoSize.height
                if (isFullscreenState.value) {
                    requestedOrientation = preferredFullscreenOrientation()
                }
            }
        }
        this.playerListener = playerListener
        exo.addListener(playerListener)

        setContent {
            val scope = rememberCoroutineScope()
            val ctx = LocalContext.current
            var tab by remember { mutableStateOf(Tab.HOME) }
            var librarySection by remember { mutableStateOf("downloads") }
            var fullDownloadManager by remember { mutableStateOf(false) }

            val mode by repo.playbackMode.collectAsState(initial = PlaybackMode.DIRECT)
            val preset by repo.preset.collectAsState(initial = "2G")
            val captions by repo.captions.collectAsState(initial = CaptionProfile(false, "English"))
            val audioOnly by repo.audioOnly.collectAsState(initial = false)
            val resolution by repo.resolution.collectAsState(initial = ResolutionMode.P144)
            val renderMode by repo.renderMode.collectAsState(initial = RenderMode.NORMAL)
            val frameSkip by repo.frameSkip.collectAsState(initial = FrameSkip.NONE)
            val speed by repo.speed.collectAsState(initial = 0.75f)
            val audioCodec by repo.audioCodec.collectAsState(initial = AudioCodecPref.OPUS_16K)
            val relayUrl by repo.relayUrl.collectAsState(initial = "")
            val companionUrl by repo.companionUrl.collectAsState(initial = "")
            val ttsSettings by repo.ttsSettings.collectAsState(initial = VideoRepository.TtsSettings())
            // Keep the Activity-side TTS controller in sync with DataStore so pitch/rate/voice/pause
            // changes take effect immediately, not just on the next TTS restart.
            LaunchedEffect(ttsSettings) {
                this@HomeActivity.ttsSettings = ttsSettings
                applyTtsParams()
            }
            val ttsVoicesRevision = ttsVoicesVersion.intValue
            val favorites by repo.favorites.collectAsState(initial = emptyList())
            val recents by repo.recents.collectAsState(initial = emptyList())
            val history by repo.searchHistory.collectAsState(initial = emptyList())
            val libraryItems by lib.items.collectAsState(initial = emptyList())
            val watchedItems by lib.watched.collectAsState(initial = emptyList())
            val dlJobs by dl.jobs.collectAsState(initial = emptyList())
            var cacheSize by remember { mutableLongStateOf(repo.chunkCache.sizeBytes()) }
            val activeDl = dlJobs.firstOrNull { it.status == DlStatus.RUNNING || it.status == DlStatus.QUEUED }
            val downloadBusy = activeDl != null
            val downloadProgress = activeDl?.let {
                "⬇️ ${formatBytes(it.bytes)}${if (it.totalBytes > 0) "/${formatBytes(it.totalBytes)}" else ""}" +
                    if (it.cachedBytes > 0) " • ♻️ ${formatBytes(it.cachedBytes)} cache" else ""
            }.orEmpty()

            var query by remember { mutableStateOf("") }
            var searchMode by remember { mutableStateOf(SearchMode.NAME) }
            var results by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
            var webPages by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
            var webNote by remember { mutableStateOf("") }
            var searchDiag by remember { mutableStateOf("") }
            var hasSearched by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(false) }
            var status by remember { mutableStateOf("Ready. 2G-friendly defaults on.") }
            var nowPlaying by remember { mutableStateOf<VideoItem?>(null) }
            var streamTitle by remember { mutableStateOf("") }
            var streamDesc by remember { mutableStateOf("") }
            var captionTracks by remember { mutableStateOf<List<CaptionTrack>>(emptyList()) }
            var selectedCaption by remember { mutableStateOf<String?>(null) }
            var showPlayer by remember { mutableStateOf(false) }
            var isFavorite by remember { mutableStateOf(false) }
            var lastResolvedUrl by remember { mutableStateOf("") }
            var lastResolvedHost by remember { mutableStateOf("") }
            var probeResult by remember { mutableStateOf("") }
            var infoText by remember { mutableStateOf<VideoRepository.VideoInfoText?>(null) }
            var transcriptText by remember { mutableStateOf("") }
            var transcriptLoading by remember { mutableStateOf(false) }
            var lastPlayable by remember { mutableStateOf<PlayableSource?>(null) }
            var searchAge by remember { mutableStateOf(AgeFilter.ANY) }
            var cruiseItems by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
            var cruiseStart by remember { mutableStateOf(0) }
            var pendingDownloadTarget by remember { mutableStateOf<VideoItem?>(null) }
            var downloadStayOnCurrentTab by remember { mutableStateOf(false) }
            var preparingDownloadIds by remember { mutableStateOf<Set<String>>(emptySet()) }
            var dlWantText by remember { mutableStateOf(true) }
            var dlWantAudio by remember { mutableStateOf(true) }
            var dlWantVideo by remember { mutableStateOf(false) }
            var linkSuggestion by remember { mutableStateOf<Pair<String, String>?>(null) }
            LaunchedEffect(preset, audioOnly, resolution) {
                while (isActive) {
                    linkSuggestion = LinkMeter.suggest(preset, audioOnly || resolution == ResolutionMode.AUDIO_ONLY)
                    delay(5_000L)
                }
            }
            val cruiseActive by cruiseActiveState
            val cruiseAdvance by cruiseAdvanceState

            // Live Companion telemetry: real negotiated format + measured throughput from
            // PeerVideoDataSource (bytes read / elapsed), instead of only advertised tier values.
            LaunchedEffect(Unit) {
                while (isActive) {
                    delay(1000L)
                    if (lastResolvedHost.startsWith("companion")) {
                        val summary = PeerVideoDataSource.statusSummary()
                        if (summary != null && PeerVideoDataSource.lastError.isBlank()) {
                            status = summary
                            nowDetail = summary
                        }
                    }
                }
            }

            fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

            fun buildSource(url: String): MediaSource {
                // HLS manifests (.m3u8, with or without query string) need HlsMediaSource;
                // everything else (mp4/webm/ts/audio files) stays on ProgressiveMediaSource.
                val uri = Uri.parse(url)
                val pathLower = (uri.path ?: "").lowercase()
                val isHls = pathLower.endsWith(".m3u8") || pathLower.endsWith(".m3u") || url.contains(".m3u8", ignoreCase = true)
                // ⚡ Normal mode = direct, browser-like continuous fetch with full ExoPlayer buffering;
                // every other preset keeps the 256 KB bounded window for low-data links.
                val windowCap = preset != "Normal"
                return if (isHls) {
                    HlsMediaSource.Factory(repo.mediaDataSourceFactory(useWindowCap = windowCap))
                        .createMediaSource(MediaItem.fromUri(uri))
                } else {
                    ProgressiveMediaSource.Factory(repo.mediaDataSourceFactory(useWindowCap = windowCap))
                        .createMediaSource(MediaItem.fromUri(uri))
                }
            }

            /**
             * Plays a resolved PlayableSource. When the resolver only has separate video-only and
             * audio-only streams, both are attached with a MergingMediaSource so audio+video play
             * together (previously audio-only alone was played -> "Video" with no sound).
             */
            fun playResolved(videoId: String?, playable: PlayableSource, profile: ContentProfile) {
                val vUrl = playable.videoUrl
                val aUrl = playable.audioUrl
                val source: MediaSource = when {
                    !playable.audioOnly && playable.isMerged && vUrl != null && aUrl != null ->
                        MergingMediaSource(buildSource(vUrl), buildSource(aUrl))
                    playable.primaryUrl != null -> buildSource(playable.primaryUrl!!)
                    else -> throw IllegalStateException("No playable stream URL")
                }
                repo.rememberPlayback(videoId, playable, profile)
                PlaybackService.start(this@HomeActivity)
                exo.setMediaSource(source)
                exo.prepare()
                exo.playWhenReady = true
                exo.playbackParameters = androidx.media3.common.PlaybackParameters(profile.speed)
            }

            fun playItem(item: VideoItem) {
                // Swipe-to-next must feel instant: cancel any in-flight resolve and immediately
                // stop the outgoing stream so the old video never keeps playing over the new one.
                playGeneration++
                val gen = playGeneration
                playJob?.cancel()
                runCatching { exo.stop(); exo.clearMediaItems() }
                cruiseProgress.floatValue = 0f
                loading = true
                playerStatus.value = ""
                playbackFailed = false
                this@HomeActivity.autoRetryCount = 0
                status = "Resolving streams..."
                nowPlaying = item
                showPlayer = true
                if (!cruiseActiveState.value) tab = Tab.HOME
                playJob = scope.launch {
                    try {
                        val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                        val activeProfile = repo.currentProfile()
                        if (gen != playGeneration) return@launch
                        // Text / TTS mode: fetch YouTube auto-generated (kind=asr) captions just-in-time,
                        // before any Innertube metadata or media bytes, and read them with offline phone TTS.
                        if (activeProfile.preset == "Text / TTS" && mode == PlaybackMode.DIRECT && id.isNotBlank()) {
                            status = "Text / TTS: fetching auto-generated captions (few KB, no video)..."
                            val text = runCatching { repo.fetchTranscript(id, asrFirst = true) }.getOrDefault("")
                            if (gen != playGeneration) return@launch
                            if (text.isNotBlank() && !text.startsWith("(")) {
                                transcriptText = text
                                streamTitle = item.title
                                streamDesc = ""
                                infoText = null
                                captionTracks = emptyList()
                                selectedCaption = null
                                isFavorite = repo.isFavorite(item.id)
                                nowTitle = streamTitle
                                nowDetail = "Text / TTS • $id (0 video/audio bytes)"
                                showPlayer = false
                                playerStatus.value = "Text / TTS"
                                exo.pause(); exo.stop(); exo.clearMediaItems()
                                lastResolvedUrl = ""
                                lastResolvedHost = ""
                                lastPlayable = null
                                repo.addRecent(item)
                                lib.addWatched(item)
                                status = "Captions loaded (${text.length} chars, no media bytes). Reading aloud via phone TTS."
                                startTts(text)
                                toast("📄 Captions ready — reading aloud (0 video bytes)")
                                loading = false
                                return@launch
                            }
                            status = "No auto-captions found; falling back to audio-only stream..."
                        }
                        // Companion mode: never resolve/fetch normal-quality streams on this phone.
                        // The friend's server fetches the lowest source and sends a tiny MPEG-TS stream.
                        if (mode == PlaybackMode.COMPANION) {
                            if (gen != playGeneration) return@launch
                            val cHost = CompanionWire.inviteHost(companionUrl)
                            val cPort = CompanionWire.invitePort(companionUrl)
                            val cSecret = CompanionWire.inviteSecret(companionUrl)
                            val cTier = CompanionWire.inviteTier(companionUrl)
                            if (cHost.isBlank() || cSecret.isBlank()) {
                                status = "Companion needs an address + code. Open the Companion tab."
                                toast(status); loading = false; showPlayer = false; return@launch
                            }
                            val uri = CompanionWire.streamUri(cHost, cPort, cSecret, cTier, id)
                            lastResolvedUrl = uri
                            lastResolvedHost = "companion:$cHost:$cPort"
                            lastPlayable = null
                            streamTitle = item.title.ifBlank { "Video $id" }
                            streamDesc = ""
                            captionTracks = emptyList(); selectedCaption = null
                            isFavorite = repo.isFavorite(item.id)
                            infoText = null
                            transcriptText = ""
                            nowTitle = streamTitle
                            nowDetail = "Companion ${CompanionTiers.byId(cTier).label} • ${CompanionTiers.byId(cTier).width}×${CompanionTiers.byId(cTier).height}"
                            PlaybackService.start(this@HomeActivity)
                            exo.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                            exo.prepare()
                            exo.playWhenReady = true
                            repo.addRecent(item.copy(title = streamTitle))
                            lib.addWatched(item.copy(title = streamTitle))
                            status = "Connecting to Companion ${cHost}:${cPort} (${CompanionTiers.byId(cTier).label})..."
                            updatePlaybackNotification(true)
                            loading = false
                            return@launch
                        }
                        val directUrl = if (item.url.startsWith("http") && repo.extractVideoId(item.url) == null) item.url else null
                        if (directUrl != null) {
                            // Be honest about plain web links: verify content type before trying to play.
                            val problem = withContext(Dispatchers.IO) { repo.probeDirectMedia(directUrl) }
                            if (gen != playGeneration) return@launch
                            if (problem != null) {
                                status = "Cannot play this link: $problem. Use 'Open in browser' for webpages."
                                toast("Not a playable video file - open in browser")
                                showPlayer = false
                                loading = false
                                return@launch
                            }
                        }
                        val info = if (directUrl != null) {
                            StreamInfo(directUrl, directUrl, item.title)
                        } else {
                            repo.fetchStreams(id)
                        }
                        if (info == null) {
                            if (gen != playGeneration) return@launch
                            status = "Could not resolve stream. Details: ${repo.resolveDiagnostics()}"
                            toast("Could not resolve stream - see details above")
                            loading = false
                            return@launch
                        }
                        // Cruise forces 144p + EVERY_2ND frame skip for data savings,
                        // overriding the active profile's resolution/frameSkip choices.
                        val profile = if (cruiseActiveState.value) {
                            ContentProfile(
                                mode = activeProfile.mode,
                                captions = activeProfile.captions,
                                audioOnly = activeProfile.audioOnly,
                                resolution = ResolutionMode.P144,
                                renderMode = activeProfile.renderMode,
                                frameSkip = FrameSkip.EVERY_2ND,
                                speed = activeProfile.speed,
                                audioCodec = activeProfile.audioCodec,
                                preset = activeProfile.preset,
                            )
                        } else {
                            activeProfile
                        }
                        val playable = repo.resolvePlayable(info, profile)
                        val picked = playable.primaryUrl
                        if (picked == null) {
                            status = "No playable stream found for this video."
                            toast(status)
                            loading = false
                            return@launch
                        }
                        val relayed = playable.copy(
                            videoUrl = playable.videoUrl?.let { repo.applyRelay(it, profile, relayUrl, companionUrl) },
                            audioUrl = playable.audioUrl?.let { repo.applyRelay(it, profile, relayUrl, companionUrl) },
                        )
                        // Verify signed URLs before playback; on 403 switch to a verified fresh source.
                        val finalPlayable = withContext(Dispatchers.IO) {
                            repo.verifyPlayableForStart(id, relayed, profile) ?: relayed
                        }
                        if (gen != playGeneration) return@launch
                        val finalUrl = finalPlayable.primaryUrl ?: picked
                        lastResolvedUrl = finalUrl
                        lastResolvedHost = runCatching { Uri.parse(finalUrl).host ?: "" }.getOrDefault("")
                        lastPlayable = finalPlayable
                        TvLog.add("PLAY", "resolve playable label=${finalPlayable.label} merged=${finalPlayable.isMerged} audioOnly=${finalPlayable.audioOnly} audio=${finalPlayable.audioUrl != null} host=$lastResolvedHost")
                        streamTitle = info.title.ifBlank { item.title }
                        streamDesc = info.description.take(1200)
                        captionTracks = info.captions
                        selectedCaption = null
                        isFavorite = repo.isFavorite(item.id)
                        infoText = VideoRepository.VideoInfoText(
                            info.title, info.description, info.captions,
                            hasVideo = info.videoUrl != null || info.adaptiveVideo.isNotEmpty(),
                            hasAudio = info.audioUrl != null || info.adaptiveAudio.isNotEmpty(),
                            uploader = info.uploader,
                            views = info.views,
                            published = info.published,
                            publishedAt = info.publishedAt,
                        )
                        // Enrich the "Now Playing" row with the freshly resolved date/uploader when the
                        // list item did not already carry them (e.g. played from favourites/history).
                        nowPlaying = item.copy(
                            uploader = item.uploader.ifBlank { info.uploader },
                            views = item.views.ifBlank { info.views },
                            published = item.published.ifBlank { info.published },
                            publishedAt = if (item.publishedAt > 0L) item.publishedAt else info.publishedAt,
                        )
                        transcriptText = ""
                        nowTitle = streamTitle
                        nowDetail = if (finalPlayable.audioOnly) "Audio only • ${info.title.take(40)}" else "Video • ${finalPlayable.label}"
                        playResolved(repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id, finalPlayable, profile)
                        repo.addRecent(nowPlaying ?: item.copy(title = streamTitle))
                        status = "Playing: $streamTitle (${if (finalPlayable.audioOnly) "audio" else finalPlayable.label.ifBlank { "video" }})"
                        updatePlaybackNotification(true)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        if (gen != playGeneration) return@launch
                        val msg = e.message ?: "unknown error"
                        TvLog.add("PLAY", "exception ${e.javaClass.simpleName}: ${msg.take(160)}")
                        // One automatic retry for transient/stale-URL 403s (YouTube direct mode only).
                        val canRetry = msg.contains("403") && (item.url.contains("youtube.com/watch") || item.url.startsWith("/") || repo.extractVideoId(item.url) != null)
                        if (canRetry) {
                            status = "Got 403, refreshing stream URL once..."
                            TvLog.add("PLAY", "retrying resolve after 403")
                            try {
                                val vid = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                                val profile2 = repo.currentProfile()
                                val info2 = repo.fetchStreams(vid)
                                if (gen != playGeneration) return@launch
                                val playable2 = info2?.let { repo.resolvePlayable(it, profile2) }
                                if (playable2?.primaryUrl != null) {
                                    val finalPlayable2 = playable2.copy(
                                        videoUrl = playable2.videoUrl?.let { repo.applyRelay(it, profile2, relayUrl, companionUrl) },
                                        audioUrl = playable2.audioUrl?.let { repo.applyRelay(it, profile2, relayUrl, companionUrl) },
                                    )
                                    val final2 = finalPlayable2.primaryUrl ?: error("empty")
                                    lastResolvedUrl = final2
                                    lastResolvedHost = runCatching { Uri.parse(final2).host ?: "" }.getOrDefault("")
                                    TvLog.add("PLAY", "retry finalHost=$lastResolvedHost merged=${finalPlayable2.isMerged} len=${final2.length}")
                                    playResolved(vid, finalPlayable2, profile2)
                                    status = "Retrying playback after 403..."
                                } else {
                                    status = "Play failed after 403 retry: no stream. ${repo.resolveDiagnostics()}"
                                    toast(status)
                                }
                            } catch (e2: Exception) {
                                if (e2 is kotlinx.coroutines.CancellationException) throw e2
                                TvLog.add("PLAY", "retry exception ${e2.javaClass.simpleName}: ${e2.message?.take(120)}")
                                status = "Play failed: $msg (retry: ${e2.message?.take(80)})"
                                toast(status)
                            }
                        } else {
                            status = "Play failed: $msg"
                            toast(status)
                        }
                    } finally {
                        if (gen == playGeneration) loading = false
                    }
                }
            }

            fun playCompanion(videoId: String, tier: CompanionTier, streamUri: String) {
                scope.launch {
                    loading = true
                    playbackFailed = false
                    playerStatus.value = ""
                    status = "Connecting to Companion (${tier.label})..."
                    showPlayer = true
                    tab = Tab.HOME
                    nowPlaying = VideoItem(videoId, "Companion stream $videoId", "Companion", "", null, "/watch?v=$videoId")
                    streamTitle = "Companion stream $videoId"
                    streamDesc = ""
                    transcriptText = ""
                    infoText = null
                    captionTracks = emptyList(); selectedCaption = null
                    lastResolvedUrl = streamUri
                    lastResolvedHost = "companion"
                    nowTitle = "Companion $videoId"
                    nowDetail = "Companion ${tier.label} • ${tier.width}×${tier.height}"
                    try {
                        PlaybackService.start(this@HomeActivity)
                        exo.setMediaItem(MediaItem.fromUri(Uri.parse(streamUri)))
                        exo.prepare()
                        exo.playWhenReady = true
                        status = "Streaming via Companion ${tier.label} (${tier.width}×${tier.height} @ ${tier.fps} fps)"
                        updatePlaybackNotification(true)
                        lib.addWatched(VideoItem(videoId, "Companion $videoId", "Companion", "", null, "/watch?v=$videoId"))
                    } catch (e: Exception) {
                        status = "Companion play failed: ${e.message?.take(120)}"
                        toast(status)
                    } finally { loading = false }
                }
            }

            fun doWebSearch() {
                val raw = query.trim()
                if (raw.isBlank()) { toast("Enter a search term"); return }
                searchGeneration++
                val sGen = searchGeneration
                searchJob?.cancel()
                searchJob = scope.launch {
                    loading = true
                    status = "Searching web for playable video/audio links..."
                    try {
                        val res = repo.searchWebVideoLinks(raw)
                        if (sGen != searchGeneration) return@launch
                        results = res.playable
                        webPages = res.pages
                        webNote = res.message
                        status = res.message
                        if (res.playable.isEmpty()) toast(res.message)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        if (sGen != searchGeneration) return@launch
                        status = "Web search failed: ${e.message?.take(120)}"
                        toast(status)
                    } finally {
                        if (sGen == searchGeneration) loading = false
                    }
                }
            }

            /** Starts 🎢 Cruise (reels-style) from the current search results, or a history-based starter mix. */
            fun startCruise() {
                val pool = results.filter { repo.extractVideoId(it.url) != null }
                cruiseItems = if (pool.isNotEmpty()) pool.take(20) else emptyList()
                cruiseStart = 0
                cruiseAdvanceState.value = 0
                cruiseActiveState.value = true
            }

            fun doSearch(q: String = query) {
                val qq = q.trim()
                if (qq.isBlank()) { toast("Enter a search query"); return }
                searchGeneration++
                val sGen = searchGeneration
                searchJob?.cancel()
                searchJob = scope.launch {
                    loading = true
                    hasSearched = true
                    searchDiag = ""
                    status = "Searching..."
                    try {
                        val r = repo.search(qq, searchMode, searchAge)
                        if (sGen != searchGeneration) return@launch
                        results = r
                        webPages = emptyList()
                        webNote = ""
                        searchDiag = repo.searchDiagnostics()
                        repo.addSearchHistory(qq, searchMode)
                        status = if (r.isEmpty()) {
                            "No results${if (searchDiag.isNotBlank()) " ($searchDiag)" else ". Try another query or mode."}"
                        } else {
                            "Found ${r.size} results${if (searchAge != AgeFilter.ANY) " (${searchAge.label})" else ""}."
                        }
                        if (r.isEmpty()) toast("No results — check status/Doctor for details")
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        if (sGen != searchGeneration) return@launch
                        searchDiag = e.message ?: e.javaClass.simpleName
                        status = "Search failed: $searchDiag"
                        toast(status)
                    } finally {
                        if (sGen == searchGeneration) loading = false
                    }
                }
            }

            fun dlKeyFor(item: VideoItem): String =
                repo.extractVideoId(item.url) ?: item.url.ifBlank { repo.extractVideoId(item.id) ?: item.id }

            fun promptDownload(item: VideoItem, stayOnTab: Boolean = false) {
                pendingDownloadTarget = item
                downloadStayOnCurrentTab = stayOnTab
                dlWantText = true
                dlWantAudio = preset != "Text / TTS"
                dlWantVideo = preset == "Normal"
            }

            /** Downloads only the offline assets the user ticked; audio-only never fetches video bytes. */
            fun startDownload(
                item: VideoItem,
                wantText: Boolean,
                wantAudio: Boolean,
                wantVideo: Boolean,
                stayOnTab: Boolean = false,
            ) {
                if (!wantText && !wantAudio && !wantVideo) {
                    toast("Select at least one track to download")
                    return
                }
                val id = dlKeyFor(item)
                val title = (if (nowPlaying?.id == item.id && streamTitle.isNotBlank()) streamTitle else item.title)
                    .ifBlank { "Video $id" }
                scope.launch {
                    preparingDownloadIds = preparingDownloadIds + id
                    status = "Preparing download: ${title.take(36)}…"
                    try {
                        var transcript = if (nowPlaying?.id == item.id) transcriptText else ""
                        if (wantText && (transcript.isBlank() || transcript.startsWith("("))) {
                            transcript = runCatching { repo.fetchTranscript(id, asrFirst = true) }.getOrDefault("")
                        }
                        val usableText = transcript.takeIf { it.isNotBlank() && !it.startsWith("(") }.orEmpty()
                        if (!wantAudio && !wantVideo) {
                            if (usableText.isBlank()) {
                                toast("No captions/transcript available for this video")
                                status = "No captions found — tick Audio or Video instead."
                                return@launch
                            }
                            val tf = lib.transcriptFileFor(id, "Transcript")
                            tf.writeText(usableText)
                            lib.addDownload(LibraryItem(
                                id = java.util.UUID.randomUUID().toString(),
                                title = title, file = tf.absolutePath, sizeBytes = tf.length(),
                                createdAt = System.currentTimeMillis(),
                                sourceUrl = if (id.startsWith("http://") || id.startsWith("https://")) id
                                    else "https://www.youtube.com/watch?v=$id",
                                tier = "Transcript", isAudio = false, transcriptFile = tf.absolutePath,
                            ))
                            toast("📄 Transcript saved offline")
                            status = "📄 Transcript saved (${formatBytes(tf.length())}) to Library → Saved."
                            if (!stayOnTab) {
                                tab = Tab.LIBRARY
                                librarySection = "downloads"
                            }
                            return@launch
                        }
                        val directUrl = if (item.url.startsWith("http") && repo.extractVideoId(item.url) == null) item.url else null
                        if (directUrl != null) {
                            val problem = withContext(Dispatchers.IO) { repo.probeDirectMedia(directUrl) }
                            if (problem != null) {
                                status = "Cannot download this link: $problem."
                                toast("Not a downloadable media file")
                                return@launch
                            }
                        }
                        val info = if (directUrl != null) {
                            StreamInfo(directUrl, directUrl, title)
                        } else {
                            repo.fetchStreams(id)
                        }
                        if (info == null) {
                            status = "Could not resolve streams for download. ${repo.resolveDiagnostics()}"
                            toast(status)
                            return@launch
                        }
                        val resolvedTitle = info.title.ifBlank { title }
                        val profile = repo.currentProfile()
                        val adjusted = profile.copy(
                            audioOnly = !wantVideo,
                            resolution = if (wantVideo) {
                                if (profile.resolution == ResolutionMode.AUDIO_ONLY) ResolutionMode.P144 else profile.resolution
                            } else ResolutionMode.AUDIO_ONLY,
                        )
                        val playable = repo.resolvePlayable(info, adjusted)
                        val pUrl = playable.primaryUrl
                        if (pUrl == null) {
                            status = if (wantAudio) "No audio-only stream available for this video." else "No video stream found."
                            toast(status)
                            return@launch
                        }
                        val pPath = (Uri.parse(pUrl).path ?: "").lowercase()
                        if (pPath.endsWith(".m3u8") || pPath.endsWith(".m3u") || pUrl.contains(".m3u8", ignoreCase = true)) {
                            status = "HLS playlists (.m3u8) cannot be downloaded as single offline files yet — stream them directly."
                            toast("HLS playlists (.m3u8) are stream-only")
                            return@launch
                        }
                        val tier = if (!wantVideo) "audio" else playable.label.ifBlank { "video" } +
                            (if (wantAudio) "" else " (video)")
                        val job = dl.enqueue(id, resolvedTitle, playable, tier, usableText)
                        if (job == null) { toast("No playable stream to download"); return@launch }
                        toast("📥 Queued in Library → Active (${resolvedTitle.take(28)})")
                        status = "📥 Download queued (${tier}${if (usableText.isNotBlank()) " + text" else ""}) — see Library → ⬇️ Active."
                        if (!stayOnTab) {
                            tab = Tab.LIBRARY
                            librarySection = "active"
                            fullDownloadManager = false
                        }
                        cacheSize = repo.chunkCache.sizeBytes()
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        status = "Download prepare failed: ${e.message?.take(120)}"
                        toast(status)
                    } finally {
                        preparingDownloadIds = preparingDownloadIds - id
                    }
                }
            }

            /** Plays already downloaded bytes from .part files while a download is paused or failed. */
            fun playLocalFiles(paths: List<java.io.File>, label: String) {
                val valid = paths.filter { it.exists() && it.length() > 0L }
                if (valid.isEmpty()) { toast("No partial data available yet"); return }
                val source: MediaSource = if (valid.size == 1) {
                    buildSource(Uri.fromFile(valid[0]).toString())
                } else {
                    MergingMediaSource(*valid.map { buildSource(Uri.fromFile(it).toString()) }.toTypedArray())
                }
                PlaybackService.start(this@HomeActivity)
                exo.setMediaSource(source)
                exo.prepare()
                exo.playWhenReady = true
                showPlayer = true
                tab = Tab.HOME
                status = "📺 Playing $label (${formatBytes(valid.sumOf { it.length() })} on device)"
            }

            fun playPart(job: DownloadJob) {
                if (job.videoPath.isNotBlank() && job.audioPath.isNotBlank()) {
                    val v = MediaDownloader.partFileFor(job.videoPath)
                    val a = MediaDownloader.partFileFor(job.audioPath)
                    if (v.exists() && v.length() > 0 && a.exists() && a.length() > 0) {
                        playLocalFiles(listOf(v, a), "partial download"); return
                    }
                }
                playLocalFiles(job.playableParts, "partial download")
            }

            fun playSaved(item: LibraryItem) {
                val files = listOfNotNull(
                    java.io.File(item.file).takeIf { it.exists() },
                    item.audioFile.takeIf { it.isNotBlank() }?.let { java.io.File(it).takeIf { f -> f.exists() } },
                )
                playLocalFiles(files, "offline download")
            }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF7DD3FC),
                secondary = Color(0xFF86EFAC),
                background = Color(0xFF0B1220),
                surface = Color(0xFF121B2E),
                onBackground = Color(0xFFE6EDF7),
                onSurface = Color(0xFFE6EDF7),
            )) {
              Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220))) {
                val isFs = isFullscreenState.value
                BackHandler(enabled = isFs) { setFullscreen(false) }
                val cruiseOn = cruiseActive
                BackHandler(enabled = cruiseOn) {
                    cruiseActiveState.value = false
                    cruiseProgress.floatValue = 0f
                    exo.stop()
                    exo.clearMediaItems()
                    cruiseItems = emptyList()
                    status = "🎢 Cruise exited — playback stopped to save data."
                }
                if (cruiseOn && cruiseItems.isNotEmpty()) {
                    val cruiseProgressValue by cruiseProgress
                    val cruiseAuto by cruiseAutoAdvanceState
                    val cruiseLoop by cruiseLoopState
                    val activeModeLabel = buildString {
                        append(when {
                            preset == "Text / TTS" -> "📄 Text / TTS"
                            audioOnly || resolution == ResolutionMode.AUDIO_ONLY -> "🎵 Audio only"
                            preset == "Tricklenet 💦" -> "💦 Trickle"
                            preset == "Normal" -> "⚡ Normal"
                            else -> "📺 144p (2G)"
                        })
                        append(" • ${resolution.label} • ${renderMode.label}")
                    }
                    CruiseScreen(
                        items = cruiseItems,
                        exo = exo,
                        playerStatus = playerStatus.value,
                        isPlaying = isPlayingState.value,
                        wantsPlay = wantsPlayState.value,
                        progress = cruiseProgressValue,
                        startIndex = cruiseStart,
                        advanceTick = cruiseAdvance,
                        autoAdvance = cruiseAuto,
                        loopCurrent = cruiseLoop,
                        activeModeLabel = activeModeLabel,
                        transcriptText = transcriptText,
                        onToggleAutoAdvance = {
                            cruiseAutoAdvanceState.value = !cruiseAutoAdvanceState.value
                            if (cruiseAutoAdvanceState.value) cruiseLoopState.value = false
                        },
                        onToggleLoop = {
                            cruiseLoopState.value = !cruiseLoopState.value
                            if (cruiseLoopState.value) cruiseAutoAdvanceState.value = false
                        },
                        onPlayIndex = { idx ->
                            val nextItem = cruiseItems.getOrNull(idx)
                            if (nextItem != null) {
                                cruiseProgress.floatValue = 0f
                                playItem(nextItem)
                            }
                        },
                        onTogglePlayPause = {
                            if (exo.playWhenReady) exo.pause() else if (exo.playbackState != Player.STATE_IDLE) exo.play()
                        },
                        onExit = {
                            cruiseActiveState.value = false
                            cruiseProgress.floatValue = 0f
                            exo.stop()
                            exo.clearMediaItems()
                            cruiseItems = emptyList()
                            status = "🎢 Cruise exited — playback stopped to save data."
                        }
                    )
                } else if (cruiseOn) {
                    // Opening Cruise without results: load a starter mix from search history/recents.
                    LaunchedEffect(Unit) {
                        status = "🎢 Loading Cruise videos…"
                        val seedQuery = history.firstOrNull()?.query?.takeIf { it.isNotBlank() } ?: "trending"
                        val list = runCatching { repo.search(seedQuery, SearchMode.NAME, AgeFilter.ANY) }.getOrDefault(emptyList())
                        if (list.isEmpty()) {
                            cruiseActiveState.value = false
                            cruiseItems = emptyList()
                            toast("🎢 Cruise needs a few videos. Search for a topic first, then tap 🎢 Cruise.")
                            status = "Cruise: no videos found for \"$seedQuery\"."
                        } else {
                            cruiseItems = list.take(20)
                            cruiseStart = 0
                            status = "🎢 Cruise ready: ${cruiseItems.size} videos (lowest data, one at a time)."
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🎢", fontSize = 40.sp)
                            Text("Loading Cruise videos one at a time…", color = Color(0xFF9FB0C9), fontSize = 13.sp)
                            OutlinedButton(onClick = { cruiseActiveState.value = false; cruiseItems = emptyList() }) { Text("Cancel") }
                        }
                    }
                } else if (!isFs) Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text("Tricklenet Planetary TV 🌍🪐📺", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text("2G-friendly YouTube/Video • series: Tricklenet", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                                }
                            },
                            actions = {
                                val dataSaverLabel = when {
                                    preset == "Text / TTS" -> "📄 Text/TTS"
                                    preset == "Tricklenet 💦" -> "💦 Tricklenet"
                                    audioOnly || resolution == ResolutionMode.AUDIO_ONLY -> "🎧 Audio only"
                                    preset == "2G" -> "📶 2G saver"
                                    else -> "⚡ Normal"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1E3A5F))
                                        .clickable { tab = Tab.SETTINGS }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) { Text("$dataSaverLabel ⚙️", fontSize = 10.sp, color = Color(0xFF9BE7A8), maxLines = 1) }
                                IconButton(onClick = { tab = Tab.HELP }) { Text("💡", fontSize = 18.sp) }
                                IconButton(onClick = { tab = Tab.DOCTOR }) { Text("🩺", fontSize = 18.sp) }
                                IconButton(onClick = { tab = Tab.ABOUT }) { Text("ℹ️", fontSize = 18.sp) }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF121B2E))
                        )
                    },
                    bottomBar = {
                        val activeDlCount = dlJobs.count { it.status == DlStatus.RUNNING || it.status == DlStatus.QUEUED }
                        NavigationBar(containerColor = Color(0xFF121B2E)) {
                            NavigationBarItem(selected = tab == Tab.HOME, onClick = { tab = Tab.HOME }, icon = { Text("🏠", fontSize = 18.sp) }, label = { Text("Home", fontSize = 11.sp) })
                            NavigationBarItem(selected = tab == Tab.SEARCH, onClick = { tab = Tab.SEARCH }, icon = { Text("🔎", fontSize = 18.sp) }, label = { Text("Search", fontSize = 11.sp) })
                            NavigationBarItem(
                                selected = tab == Tab.LIBRARY,
                                onClick = { tab = Tab.LIBRARY; fullDownloadManager = false; cacheSize = repo.chunkCache.sizeBytes() },
                                icon = {
                                    BadgedBox(badge = { if (activeDlCount > 0) Badge { Text(activeDlCount.toString()) } }) {
                                        Text("📚", fontSize = 18.sp)
                                    }
                                },
                                label = { Text("Library", fontSize = 11.sp) }
                            )
                            NavigationBarItem(selected = tab == Tab.COMPANION, onClick = { tab = Tab.COMPANION }, icon = { Text("📡", fontSize = 18.sp) }, label = { Text("Companion", fontSize = 11.sp) })
                            NavigationBarItem(selected = tab == Tab.SETTINGS, onClick = { tab = Tab.SETTINGS }, icon = { Text("⚙️", fontSize = 18.sp) }, label = { Text("Modes", fontSize = 11.sp) })
                        }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .padding(padding)
                            .fillMaxSize()
                            .background(Color(0xFF0B1220))
                    ) {
                        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        // Status strip
                        Text(
                            if (playerStatus.value.isNotBlank()) "${playerStatus.value} | ${status.take(120)}" else status,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFF9BE7A8)
                        )
                        // Advisory only from measured cache-miss throughput; never auto-upgrades.
                        linkSuggestion?.let { (msg, suggestedPreset) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(msg, fontSize = 11.sp, color = Color(0xFFFDE68A), modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    scope.launch { repo.applyPreset(suggestedPreset); status = "Mode applied: $suggestedPreset" }
                                    linkSuggestion = null
                                }) { Text("Apply", fontSize = 11.sp) }
                                TextButton(onClick = { linkSuggestion = null }) { Text("✖", fontSize = 11.sp) }
                            }
                        }

                        when (tab) {
                            Tab.HOME -> HomeTab(
                                preset = preset,
                                loading = loading,
                                playbackFailed = playbackFailed,
                                statusText = status,
                                onApplyPreset = { name -> scope.launch { repo.applyPreset(name); status = "Mode: $name" } },
                                showPlayer = showPlayer,
                                exo = exo,
                                playerPlaying = wantsPlayState.value,
                                playerStateText = playerStatus.value,
                                nowPlaying = nowPlaying,
                                streamTitle = streamTitle,
                                streamDesc = streamDesc,
                                infoText = infoText,
                                transcriptText = transcriptText,
                                transcriptLoading = transcriptLoading,
                                captionTracks = captionTracks,
                                selectedCaption = selectedCaption,
                                audioOnly = audioOnly || resolution == ResolutionMode.AUDIO_ONLY,
                                onFullscreen = { setFullscreen(it) },
                                renderMode = renderMode,
                                isFavorite = isFavorite,
                                onToggleFavorite = {
                                    val item = nowPlaying ?: return@HomeTab
                                    scope.launch { repo.toggleFavorite(item); isFavorite = repo.isFavorite(item.id) }
                                },
                                onSelectCaption = { track ->
                                    selectedCaption = track.code
                                    val lang = track.code
                                    scope.launch { repo.setCaptions(true, lang) }
                                    toast("Caption selected: ${track.label}. Fetch transcript to view text.")
                                },
                                onFetchInfo = {
                                    val item = nowPlaying ?: return@HomeTab
                                    scope.launch {
                                        loading = true
                                        status = "Fetching video info..."
                                        val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                                        val info = repo.fetchVideoInfoOnly(id)
                                        if (info != null) {
                                            infoText = info
                                            captionTracks = info.captions
                                            streamDesc = info.description.take(1200)
                                            status = "Info loaded. Captions: ${info.captions.size}"
                                        } else {
                                            status = "Could not fetch video info."
                                            toast(status)
                                        }
                                        loading = false
                                    }
                                },
                                onFetchTranscript = {
                                    val item = nowPlaying
                                    if (item == null) { toast("Play/select a video first"); return@HomeTab }
                                    val track = captionTracks.firstOrNull { it.code == selectedCaption } ?: captionTracks.firstOrNull()
                                    scope.launch {
                                        transcriptLoading = true
                                        status = "Fetching full transcript${if (track!=null) " (${track.label})" else ""}..."
                                        val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                                        // Just-in-time timedtext (auto-generated kind=asr) first: a few KB,
                                        // no heavy Innertube metadata fetch; metadata tracks only if that fails.
                                        transcriptText = repo.fetchTranscript(id, track, asrFirst = true)
                                        transcriptLoading = false
                                        status = if (transcriptText.startsWith("(")) "Transcript not available" else "Transcript loaded (${transcriptText.length} chars)"
                                    }
                                },
                                ttsStatus = ttsStatus.value,
                                ttsPaused = ttsPaused,
                                ttsActive = ttsActive.value,
                                onReadAloud = {
                                    val item = nowPlaying
                                    if (transcriptText.isBlank() && item != null) {
                                        scope.launch {
                                            transcriptLoading = true
                                            status = "Fetching auto-generated captions for read-aloud..."
                                            val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                                            val text = runCatching { repo.fetchTranscript(id, asrFirst = true) }.getOrDefault("")
                                            transcriptLoading = false
                                            if (text.isNotBlank() && !text.startsWith("(")) transcriptText = text
                                            val speak = transcriptText.ifBlank { streamDesc }
                                            if (speak.isBlank()) toast("No transcript/description to read")
                                            else { startTts(speak); toast("🔊 Reading via phone TTS (offline engine)") }
                                        }
                                    } else {
                                        val text = transcriptText.ifBlank { streamDesc }
                                        if (text.isBlank()) { toast("No transcript/description to read") }
                                        else { startTts(text); toast("🔊 Reading via phone TTS (offline engine)") }
                                    }
                                },
                                onPauseResumeTts = { if (ttsPaused) resumeTts() else pauseTts() },
                                onStopReadAloud = { stopTts(); toast("TTS stopped") },
                                onTtsBack = { ttsBack15s() },
                                onTtsForward = { ttsForward15s() },
                                onOpenExternal = {
                                    val item = nowPlaying ?: return@HomeTab
                                    val url = "https://m.youtube.com${if (item.url.startsWith("/")) item.url else "/watch?v=${item.id}"}"
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                onShare = {
                                    val item = nowPlaying ?: return@HomeTab
                                    val url = if (item.url.startsWith("http://") || item.url.startsWith("https://")) {
                                        item.url
                                    } else {
                                        "https://www.youtube.com${if (item.url.startsWith("/")) item.url else "/watch?v=${item.id}"}"
                                    }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, item.title)
                                        putExtra(Intent.EXTRA_TEXT, "${item.title}\n$url")
                                    }
                                    runCatching { ctx.startActivity(Intent.createChooser(send, "Share video link")) }
                                },
                                downloadBusy = downloadBusy,
                                downloadProgress = downloadProgress,
                                onDownload = {
                                    val item = nowPlaying
                                    if (item == null) toast("Play/select a video first, then download.")
                                    else promptDownload(item, stayOnTab = false)
                                },
                                onDownloadItem = { promptDownload(it, stayOnTab = true) },
                                onRetryDownload = { key -> dl.retry(key); toast("Retrying download…") },
                                dlJobs = dlJobs,
                                savedItems = libraryItems,
                                preparingDownloadIds = preparingDownloadIds,
                                lastResolvedUrl = lastResolvedUrl,
                                repo = repo,
                                recents = recents,
                                onPlay = { playItem(it) },
                                onRetryCurrent = { nowPlaying?.let { playItem(it) } },
                                onRetryAudioOnly = {
                                    val target = nowPlaying ?: return@HomeTab
                                    scope.launch {
                                        repo.applyPreset("Audio only")
                                        status = "Mode: Audio only"
                                        playItem(target)
                                    }
                                },
                                onOpenDoctor = { tab = Tab.DOCTOR },
                                onStartCruise = { startCruise() },
                                onStopPlayback = {
                                    exo.pause()
                                    exo.stop()
                                    exo.clearMediaItems()
                                    showPlayer = false
                                    playerStatus.value = "Stopped"
                                }
                            )
                            Tab.SEARCH -> SearchTab(
                                query = query,
                                onQuery = { query = it },
                                searchMode = searchMode,
                                onMode = { searchMode = it },
                                searchAge = searchAge,
                                onAge = { searchAge = it },
                                loading = loading,
                                hasSearched = hasSearched,
                                searchDiag = searchDiag,
                                onSearch = { doSearch() },
                                onWebSearch = { doWebSearch() },
                                results = results,
                                webPages = webPages,
                                webNote = webNote,
                                history = history,
                                onHistoryClick = { query = it.query; searchMode = it.mode; doSearch(it.query) },
                                onClearHistory = { scope.launch { repo.clearHistory(); toast("History cleared") } },
                                onPlay = { playItem(it) },
                                onDownload = { promptDownload(it, stayOnTab = true) },
                                onRetryDownload = { key -> dl.retry(key); toast("Retrying download…") },
                                dlJobs = dlJobs,
                                savedItems = libraryItems,
                                preparingDownloadIds = preparingDownloadIds,
                                repo = repo,
                                onStartCruise = { startCruise() },
                                onOpenPage = { url ->
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                        .onFailure { toast("No browser available to open this link") }
                                }
                            )
                            Tab.LIBRARY -> if (fullDownloadManager) {
                                Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1322))) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { fullDownloadManager = false }) { Text("← Library") }
                                        Text("📥 Full download manager", fontSize = 13.sp, color = Color(0xFF9BE7A8))
                                    }
                                    DownloadsTab(
                                        jobs = dlJobs,
                                        saved = libraryItems,
                                        cacheSize = cacheSize,
                                        onPause = { dl.pause(it) },
                                        onResume = { dl.resume(it); cacheSize = repo.chunkCache.sizeBytes() },
                                        onCancel = { dl.cancel(it); toast("Download cancelled") },
                                        onRetry = { dl.retry(it); toast("Retrying download…") },
                                        onDismiss = { dl.dismiss(it) },
                                        onPlayPart = { playPart(it) },
                                        onPlaySaved = { playSaved(it) },
                                        onDeleteSaved = { item -> scope.launch { lib.removeDownload(item.id); toast("Deleted ${item.title.take(30)}") } },
                                        onClearCache = { repo.chunkCache.clear(); cacheSize = 0L; toast("🧹 Playback cache cleared (saved downloads kept)") },
                                    )
                                }
                            } else LibraryTab(
                                section = librarySection,
                                onSection = { librarySection = it },
                                items = libraryItems,
                                watched = watchedItems,
                                onPlayFile = { file, audioFile ->
                                    scope.launch {
                                        val videoUri = Uri.fromFile(java.io.File(file)).toString()
                                        lastResolvedUrl = videoUri
                                        lastResolvedHost = "local"
                                        lastPlayable = null
                                        streamTitle = java.io.File(file).name
                                        nowTitle = streamTitle
                                        nowDetail = "Offline download • Tricklenet TV"
                                        playbackFailed = false
                                        val src: MediaSource = if (audioFile.isNotBlank() && java.io.File(audioFile).exists()) {
                                            MergingMediaSource(buildSource(videoUri), buildSource(Uri.fromFile(java.io.File(audioFile)).toString()))
                                        } else {
                                            buildSource(videoUri)
                                        }
                                        PlaybackService.start(this@HomeActivity)
                                        exo.setMediaSource(src)
                                        exo.prepare()
                                        exo.playWhenReady = true
                                        showPlayer = true
                                        tab = Tab.HOME
                                        playerStatus.value = "Playing offline file"
                                    }
                                },
                                onPlayWatched = { v ->
                                    val id = repo.extractVideoId(v.url) ?: repo.extractVideoId(v.id) ?: v.id
                                    playItem(v)
                                },
                                onDeleteDownload = { item -> scope.launch { lib.removeDownload(item.id); toast("Deleted ${item.title.take(30)}") } },
                                onDeleteWatched = { v -> scope.launch { lib.removeWatched(v.id); toast("Removed from Library") } },
                                onClearWatched = { scope.launch { lib.clearWatched(); toast("Watched list cleared") } },
                                onOpenFolder = {
                                    toast("Downloads folder: ${lib.downloadsDir().absolutePath}")
                                },
                                dlJobs = dlJobs,
                                cacheSize = cacheSize,
                                onOpenDownloads = { fullDownloadManager = true; cacheSize = repo.chunkCache.sizeBytes() },
                                onPauseDownload = { dl.pause(it.key) },
                                onResumeDownload = { dl.resume(it.key); cacheSize = repo.chunkCache.sizeBytes() },
                                onCancelDownload = { dl.cancel(it.key); toast("Download cancelled") },
                                onRetryDownload = { dl.retry(it.key); toast("Retrying download…") },
                                onPlayPart = { playPart(it) },
                                onClearCache = { repo.chunkCache.clear(); cacheSize = 0L; toast("🧹 Playback cache cleared (saved downloads kept)") },
                            )
                            Tab.COMPANION -> CompanionTab(
                                companionUrl = companionUrl,
                                onCompanionUrl = { scope.launch { repo.setCompanionUrl(it); scope.launch { repo.setPlaybackMode(PlaybackMode.COMPANION) } } },
                                onWatchViaCompanion = { vid, tier, streamUri -> playCompanion(vid, tier, streamUri) },
                                onToast = { toast(it) },
                            )
                            Tab.SETTINGS -> SettingsTab(
                                mode, preset, captions, audioOnly, resolution, renderMode, frameSkip, speed, audioCodec, relayUrl, companionUrl,
                                onApplyPreset = { scope.launch { repo.applyPreset(it); status = "Preset applied: $it" } },
                                onMode = { scope.launch { repo.setPlaybackMode(it) } },
                                onCaptions = { en, lang -> scope.launch { repo.setCaptions(en, lang) } },
                                onAudioOnly = { scope.launch { repo.setAudioOnly(it) } },
                                onResolution = { scope.launch { repo.setResolution(it) } },
                                onRenderMode = { scope.launch { repo.setRenderMode(it) } },
                                onFrameSkip = { scope.launch { repo.setFrameSkip(it) } },
                                onSpeed = { scope.launch { repo.setSpeed(it) } },
                                onAudioCodec = { scope.launch { repo.setAudioCodec(it) } },
                                onRelayUrl = { scope.launch { repo.setRelayUrl(it) } },
                                onCompanionUrl = { raw ->
                                    val host = CompanionWire.inviteHost(raw)
                                    val p = CompanionWire.invitePort(raw)
                                    val secret = CompanionWire.inviteSecret(raw)
                                    val tier = CompanionWire.inviteTier(raw)
                                    // Always persist a full invite URI (host, port, secret, tier) when
                                    // those fields are available, so Companion playback never loses the code.
                                    val saved = if (host.isNotBlank() && secret.isNotBlank()) CompanionWire.inviteUri(host, p, secret, tier) else raw
                                    scope.launch { repo.setCompanionUrl(saved) }
                                },
                                ttsSettings = ttsSettings,
                                ttsVoiceLabels = ttsVoiceLabels.toList(),
                                ttsVoiceNames = ttsVoiceNames.toList(),
                                ttsVoicesRevision = ttsVoicesRevision,
                                onTtsPitch = { scope.launch { repo.setTtsPitch(it) } },
                                onTtsRate = { scope.launch { repo.setTtsRate(it) } },
                                onTtsVoice = { scope.launch { repo.setTtsVoice(it) } },
                                onTtsPauseMs = { scope.launch { repo.setTtsPauseMs(it) } },
                                onTtsChunkChars = { scope.launch { repo.setTtsChunkChars(it) } },
                                onTtsPreview = { startTts("This is how your reading voice sounds. Short sentences, natural pauses, and a comfortable pace.") },
                                ttsChunkPreview = { splitTtsChunks(it) },
                                favorites = favorites,
                                onPlayFavorite = { playItem(it) },
                            )
                            Tab.DOCTOR -> DoctorTab(
                                diagnostics = repo.resolveDiagnostics(),
                                logText = TvLog.tail(120),
                                lastResolvedHost = lastResolvedHost,
                                lastResolvedUrl = lastResolvedUrl,
                                probeResult = probeResult,
                                onProbe = {
                                    val u = lastResolvedUrl
                                    if (u.isBlank()) {
                                        probeResult = "No resolved URL yet. Play a video first."
                                        toast(probeResult)
                                    } else {
                                        scope.launch {
                                            probeResult = "Probing..."
                                            val r = repo.probeUrl(u)
                                            probeResult = "HTTP ${r.httpCode} ok=${r.ok} type=${r.contentType} len=${r.contentLength} host=${r.finalHost} ${r.error}"
                                            status = probeResult
                                        }
                                    }
                                },
                                onCopy = {
                                    val text = repo.exportDebugReport() + "\n\nlastResolvedUrl=${lastResolvedUrl}\nlastResolvedHost=${lastResolvedHost}\nprobe=${probeResult}\napp=${packageManager.getPackageInfo(packageName,0).versionName}\n"
                                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                                    cm?.setPrimaryClip(ClipData.newPlainText("Tricklenet TV debug", text))
                                    toast("Debug report copied")
                                },
                                onClear = { TvLog.clear(); probeResult = ""; toast("Logs cleared") },
                                onOpenVlc = {
                                    val u = lastResolvedUrl
                                    if (u.isBlank()) { toast("No resolved URL yet. Play a video first.") }
                                    else {
                                        val ok = openInVlc(ctx, u)
                                        toast(if (ok) "Opened in VLC" else "Could not open VLC (is it installed?)")
                                    }
                                },
                                onCopyUrl = {
                                    val u = lastResolvedUrl
                                    if (u.isBlank()) { toast("No resolved URL yet.") }
                                    else {
                                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("Tricklenet TV stream URL", u))
                                        toast("Stream URL copied")
                                    }
                                },
                            )
                            Tab.ABOUT -> AboutTab()
                            Tab.HELP -> HelpTab()
                        }
                    }
                }
                // True fullscreen: drawn at the Activity root, outside the Scaffold padding/bars,
                // so the video really fills the whole display. Video is stretched with RESIZE_MODE_FILL.
                if (isFs) {
                    val fsFill = fullscreenFillState.value
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        AndroidView(
                            factory = { c ->
                                PlayerView(c).apply {
                                    this.player = exo
                                    useController = true
                                    keepScreenOn = true
                                    resizeMode = if (fsFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    setFullscreenButtonClickListener { setFullscreen(false) }
                                }
                            },
                            update = { v ->
                                v.player = exo
                                v.resizeMode = if (fsFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                            },
                            onRelease = { v -> v.player = null },
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                if (fsFill) "Fit" else "Fill",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xAA000000))
                                    .clickable { toggleFullscreenFill() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                            Text(
                                "⤡ Exit fullscreen",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xAA000000))
                                    .clickable { setFullscreen(false) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                pendingDownloadTarget?.let { target ->
                    AlertDialog(
                        onDismissRequest = { pendingDownloadTarget = null },
                        title = { Text("⬇️ Save offline: ${target.title.take(36)}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Tick only what you need — unchecked parts download 0 bytes.", fontSize = 12.sp, color = Color(0xFF9FB0C9))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = dlWantText, onCheckedChange = { dlWantText = it })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("📄 Transcript / captions", fontSize = 13.sp)
                                        Text("Auto-generated (kind=asr) text, few KB, readable & TTS offline", fontSize = 10.sp, color = Color(0xFF9FB0C9))
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = dlWantAudio,
                                        enabled = !dlWantVideo,
                                        onCheckedChange = { dlWantAudio = it },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("🎵 Audio only", fontSize = 13.sp)
                                        Text(
                                            if (dlWantVideo) "Included automatically with video" else "Compact Opus/audio stream — never pulls video bytes",
                                            fontSize = 10.sp,
                                            color = Color(0xFF9FB0C9),
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = dlWantVideo, onCheckedChange = {
                                        dlWantVideo = it
                                        if (it) dlWantAudio = true
                                    })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("🎬 Video", fontSize = 13.sp)
                                        Text("Uses current resolution (e.g. 144p/360p); muxed streams include audio", fontSize = 10.sp, color = Color(0xFF9FB0C9))
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = dlWantText || dlWantAudio || dlWantVideo,
                                onClick = {
                                    pendingDownloadTarget = null
                                    startDownload(target, dlWantText, dlWantAudio, dlWantVideo, stayOnTab = downloadStayOnCurrentTab)
                                }
                            ) { Text("Download") }
                        },
                        dismissButton = { TextButton(onClick = { pendingDownloadTarget = null }) { Text("Cancel") } }
                    )
                }
              }
            }
        }
    }

    private fun applySystemBars(fullscreen: Boolean) {
        val w = window
        val controller = WindowCompat.getInsetsController(w, w.decorView)
        if (fullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun preferredFullscreenOrientation(): Int {
        val w = videoWidthState.intValue
        val h = videoHeightState.intValue
        return when {
            w > 0 && h > 0 && h > w -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            w > 0 && h > 0 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR
        }
    }

    private fun setFullscreen(fullscreen: Boolean) {
        if (isFullscreenState.value == fullscreen) return
        isFullscreenState.value = fullscreen
        applySystemBars(fullscreen)
        requestedOrientation = if (fullscreen) preferredFullscreenOrientation() else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun toggleFullscreenFill() {
        fullscreenFillState.value = !fullscreenFillState.value
    }

    private fun setFullscreenNoLock(fullscreen: Boolean) {
        if (isFullscreenState.value == fullscreen) return
        isFullscreenState.value = fullscreen
        applySystemBars(fullscreen)
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun enterPipIfPossible(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return false
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        val p = player ?: return false
        if (p.videoFormat == null) return false
        return try {
            enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().build())
        } catch (_: Exception) { false }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val p = player ?: return
        if (p.isPlaying && p.videoFormat != null) enterPipIfPossible()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotating the phone while fullscreen: keep the fullscreen state but let the screen stay landscape.
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) {
            isFullscreenState.value = false
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            playerStatus.value = "Picture-in-Picture"
        } else {
            applySystemBars(false)
            playerStatus.value = "Back in app"
        }
    }

    override fun onStop() {
        super.onStop()
        // Intentionally do not pause here: allows background audio when user leaves app/screen off.
        // (Full foreground-service notification playback is a future hardening step.)
    }


@Composable
private fun HomeTab(
    preset: String,
    loading: Boolean,
    playbackFailed: Boolean,
    statusText: String,
    onApplyPreset: (String) -> Unit,
    showPlayer: Boolean,
    exo: ExoPlayer,
    /** Desired play/pause state (playWhenReady), so buffering is still pausable. */
    playerPlaying: Boolean,
    playerStateText: String,
    nowPlaying: VideoItem?,
    streamTitle: String,
    streamDesc: String,
    infoText: VideoRepository.VideoInfoText?,
    transcriptText: String,
    transcriptLoading: Boolean,
    captionTracks: List<CaptionTrack>,
    selectedCaption: String?,
    audioOnly: Boolean,
    onFullscreen: (Boolean) -> Unit,
    renderMode: RenderMode,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSelectCaption: (CaptionTrack) -> Unit,
    onFetchInfo: () -> Unit,
    onFetchTranscript: () -> Unit,
    ttsStatus: String,
    ttsPaused: Boolean,
    ttsActive: Boolean,
    onReadAloud: () -> Unit,
    onPauseResumeTts: () -> Unit,
    onStopReadAloud: () -> Unit,
    onTtsBack: () -> Unit,
    onTtsForward: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    downloadBusy: Boolean,
    downloadProgress: String,
    onDownload: () -> Unit,
    onDownloadItem: (VideoItem) -> Unit,
    onRetryDownload: (String) -> Unit,
    dlJobs: List<DownloadJob>,
    savedItems: List<LibraryItem>,
    preparingDownloadIds: Set<String>,
    lastResolvedUrl: String,
    repo: VideoRepository,
    recents: List<VideoItem>,
    onPlay: (VideoItem) -> Unit,
    onRetryCurrent: () -> Unit,
    onRetryAudioOnly: () -> Unit,
    onOpenDoctor: () -> Unit,
    onStartCruise: () -> Unit,
    onStopPlayback: () -> Unit,
) {
    val context = LocalContext.current
    val dateLabel = remember(nowPlaying?.publishedAt, nowPlaying?.published, infoText?.publishedAt, infoText?.published) {
        val at = infoText?.publishedAt?.takeIf { it > 0L } ?: nowPlaying?.publishedAt ?: 0L
        val raw = infoText?.published?.ifBlank { null } ?: nowPlaying?.published ?: ""
        VideoAge.label(raw, at)
    }
    val absoluteDate = remember(dateLabel, nowPlaying?.publishedAt, infoText?.publishedAt) {
        val at = infoText?.publishedAt?.takeIf { it > 0L } ?: nowPlaying?.publishedAt ?: 0L
        if (at > 0L) java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.US).format(java.util.Date(at)) else ""
    }
    // True fullscreen is rendered at the Activity root (outside Scaffold), so no fullscreen
    // branch belongs here. setFullscreen(true) uses sensor-driven orientation.
    val savedIds = remember(savedItems) {
        savedItems.flatMap { listOfNotNull(repo.extractVideoId(it.sourceUrl), it.sourceUrl.takeIf { s -> s.isNotBlank() }, it.id) }.toSet()
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Now Playing", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF7DD3FC), modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onStartCruise, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("🎢 Cruise", fontSize = 12.sp)
                }
            }
            Text("Cruise = reels-style swipe flow; autoplay / loop / active mode. One video at a time (no prefetch).", fontSize = 10.sp, color = Color(0xFF64748B))
        }
        item {
            Text("Quick mode (equally useful on 2G and fast Wi-Fi)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFF9BE7A8))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(
                    "Text / TTS" to "📄 Text/TTS",
                    "Audio only" to "🎵 Audio",
                    "2G" to "📺 144p",
                    "Tricklenet 💦" to "💦 Trickle",
                ).forEach { (name, label) ->
                    FilterChip(selected = preset == name, onClick = { onApplyPreset(name) }, label = { Text(label, fontSize = 11.sp) })
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E)), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showPlayer && !audioOnly) {
                        Box(modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
                            AndroidView(
                                factory = { c ->
                                    PlayerView(c).apply {
                                        this.player = exo
                                        useController = true
                                        keepScreenOn = true
                                        setFullscreenButtonClickListener { onFullscreen(true) }
                                    }
                                },
                                update = { it.player = exo },
                                onRelease = { it.player = null },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (loading) {
                                Box(
                                    modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                                        Text(statusText.ifBlank { "Resolving stream…" }, fontSize = 12.sp, color = Color(0xFFE6EDF7), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            FilledTonalIconButton(
                                onClick = { onFullscreen(true) },
                                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(38.dp)
                            ) { Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = Color.White) }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A0F1A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Tv, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    when {
                                        !showPlayer -> "Search and play a video"
                                        audioOnly -> "Audio-only mode (saving data)"
                                        renderMode == RenderMode.DOTMATRIX -> "Dot-matrix mode: audio playing + low-data placeholder"
                                        renderMode == RenderMode.UNICODE -> "Unicode/ASCII mode: audio playing + text view"
                                        renderMode == RenderMode.BW -> "B/W mode (player filter limited on this build; audio/video plays)"
                                        else -> "Playing"
                                    },
                                    color = Color(0xFF9FB0C9), fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Text(nowPlaying?.title ?: "No video selected", fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (nowPlaying != null) {
                        Text(
                            listOf(
                                nowPlaying.uploader.ifBlank { infoText?.uploader.orEmpty() },
                                nowPlaying.duration,
                                nowPlaying.views.ifBlank { infoText?.views.orEmpty() },
                            ).filter { it.isNotBlank() }.joinToString("  "),
                            fontSize = 12.sp, color = Color(0xFF9FB0C9)
                        )
                        if (dateLabel.isNotBlank()) {
                            Text(
                                "🗓️ Published: ${if (absoluteDate.isNotBlank()) "$absoluteDate  ($dateLabel)" else dateLabel}",
                                fontSize = 12.sp, color = Color(0xFFFDE68A), maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text("🗓️ Publish date not found for this video/source.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                        }
                    }
                    val controlsEnabled = showPlayer && (exo.mediaItemCount > 0 || exo.playbackState != Player.STATE_IDLE)
                    val isBuffering = playerStateText.contains("Buffering", ignoreCase = true) ||
                        (controlsEnabled && exo.playbackState == Player.STATE_BUFFERING)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = {
                            Text(
                                when {
                                    isBuffering && playerPlaying -> "● Buffering..."
                                    playerPlaying -> "● Playing"
                                    else -> "● Paused/Ready"
                                }
                            )
                        })
                        AssistChip(onClick = {}, label = { Text(if (audioOnly) "Audio-only" else "Video") })
                    }
                    PlaybackSeekBar(exo = exo, showPlayer = controlsEnabled, buffering = isBuffering && playerPlaying)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { val d = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE; exo.seekTo((exo.currentPosition - 15_000L).coerceIn(0L, d)) }, enabled = controlsEnabled, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) { Text("-15s") }
                        Button(
                            onClick = { if (exo.playWhenReady) exo.pause() else exo.play() },
                            enabled = controlsEnabled,
                            modifier = Modifier.weight(1.1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (playerPlaying) Color(0xFF1D4ED8) else Color(0xFF2563EB),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(if (playerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (playerPlaying) "Pause" else "Play", maxLines = 1)
                        }
                        OutlinedButton(onClick = { val d = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE; exo.seekTo((exo.currentPosition + 15_000L).coerceIn(0L, d)) }, enabled = controlsEnabled, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) { Text("+15s") }
                        OutlinedButton(
                            onClick = onStopPlayback,
                            enabled = controlsEnabled,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) { Text("■", maxLines = 1) }
                    }
                    if (nowPlaying != null && !loading && (playbackFailed || statusText.startsWith("Play failed") || statusText.startsWith("Could not resolve"))) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ActionPill("🔄 Retry play", onRetryCurrent)
                            if (!audioOnly) ActionPill("🎧 Audio only", onRetryAudioOnly)
                            ActionPill("⬇️ Download", onDownload)
                            ActionPill("🩺 Doctor", onOpenDoctor)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = onToggleFavorite,
                            enabled = nowPlaying != null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp)); Text(if (isFavorite) "Saved" else "Save", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onShare,
                            enabled = nowPlaying != null,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) { Text("🔗 Share", maxLines = 1) }
                        OutlinedButton(
                            onClick = onOpenExternal,
                            enabled = nowPlaying != null,
                            modifier = Modifier.weight(0.8f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                        ) { Text("▶️ YT", maxLines = 1) }
                    }
                    Text("📝 Text-first (best for 10–20 kbps)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color(0xFF9BE7A8))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ActionPill("ℹ️ Info", onFetchInfo, enabled = nowPlaying != null)
                        ActionPill(if (transcriptLoading) "⏳ Fetching..." else "📄 Transcript", onFetchTranscript, enabled = nowPlaying != null && !transcriptLoading)
                        ActionPill("🔊 Read aloud", onReadAloud, enabled = transcriptText.isNotBlank() || streamDesc.isNotBlank())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ActionPill("⏪ Back", onTtsBack, enabled = ttsActive || ttsPaused || transcriptText.isNotBlank())
                        ActionPill(if (ttsPaused) "▶️ Resume" else "⏸ Pause", onPauseResumeTts, enabled = ttsActive || ttsPaused)
                        ActionPill("⏩ Forward", onTtsForward, enabled = ttsActive || ttsPaused || transcriptText.isNotBlank())
                        ActionPill("⏹ Stop", onStopReadAloud, enabled = ttsActive || ttsPaused)
                    }
                    if (nowPlaying != null) {
                        val knownDur = nowPlaying.duration.ifBlank { if ((exo.duration.takeIf { it > 0 } ?: 0L) > 0) formatMs(exo.duration) else "" }
                        val est = remember(lastResolvedUrl, nowPlaying?.id) { mutableStateOf<String?>(null) }
                        val estBusy = remember(lastResolvedUrl, nowPlaying?.id) { mutableStateOf(false) }
                        val scopeLocal = rememberCoroutineScope()
                        val sizeLabel = est.value
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("⏱ Length: ${knownDur.ifBlank { "unknown" }}", fontSize = 12.sp, color = Color(0xFFB8C7DD))
                            Text("•", fontSize = 12.sp, color = Color(0xFF64748B))
                            Text("📦 Size: ${sizeLabel ?: "not checked"}", fontSize = 12.sp, color = Color(0xFFB8C7DD), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionPill(if (estBusy.value) "⏳ Estimating..." else "📦 Estimate size", onClick = {
                                if (lastResolvedUrl.isBlank()) { est.value = "no stream URL yet" ; return@ActionPill }
                                estBusy.value = true
                                scopeLocal.launch {
                                    val p = withContext(Dispatchers.IO) { repo.probeUrl(lastResolvedUrl) }
                                    val bytes = p.contentLength
                                    est.value = when {
                                        bytes > 0 -> formatBytes(bytes) + if (p.acceptRanges.contains("bytes", true)) " (range)" else ""
                                        p.httpCode > 0 -> "unknown (HTTP ${p.httpCode})"
                                        else -> "unknown"
                                    }
                                    estBusy.value = false
                                }
                            }, enabled = !estBusy.value && lastResolvedUrl.isNotBlank())
                        }
                    }
                    Button(
                        onClick = onDownload,
                        enabled = nowPlaying != null && !downloadBusy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534), contentColor = Color.White)
                    ) {
                        Text(if (downloadBusy) "⏳ Downloading…" else "⬇️ Download this video to Library (offline)")
                    }
                    if (downloadProgress.isNotBlank()) {
                        Text(downloadProgress, fontSize = 11.sp, color = Color(0xFF9BE7A8))
                    }
                    Text("Tip: Download saves the same stream you are playing (after Play). Saved files appear in Library → Saved and re-play offline with no data.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                    Text("TTS: ${ttsStatus} • Uses your phone's TTS engine (offline if an offline voice is installed).", fontSize = 11.sp, color = Color(0xFFB8C7DD))
                    if (streamDesc.isNotBlank()) {
                        Text("Description", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(streamDesc, fontSize = 12.sp, color = Color(0xFFD7E2F2), maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                    if (infoText != null) {
                        Text("Video info (text)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Title: ${infoText.title}", fontSize = 12.sp, color = Color(0xFFD7E2F2))
                        if (infoText.uploader.isNotBlank() || infoText.views.isNotBlank()) {
                            Text(listOf(infoText.uploader, infoText.views).filter { it.isNotBlank() }.joinToString(" • "), fontSize = 11.sp, color = Color(0xFF9FB0C9))
                        }
                        if (infoText.publishedAt > 0L || infoText.published.isNotBlank()) {
                            val iso = if (infoText.publishedAt > 0L) java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.US).format(java.util.Date(infoText.publishedAt)) else ""
                            Text("🗓️ Published: ${listOf(iso, VideoAge.shortAge(infoText.publishedAt)).filter { it.isNotBlank() }.joinToString(" (") + if (iso.isNotBlank() && infoText.publishedAt > 0L) ")" else ""} ${infoText.published.takeIf { it.isNotBlank() && it != iso }?.let { "• $it" } ?: ""}", fontSize = 11.sp, color = Color(0xFFFDE68A))
                        }
                        Text("Audio: ${infoText.hasAudio} • Video: ${infoText.hasVideo} • Captions: ${infoText.captions.size}", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                    }
                    if (transcriptText.isNotBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Transcript (${transcriptText.length} chars)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            TextButton(onClick = {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                cm?.setPrimaryClip(ClipData.newPlainText("transcript", transcriptText))
                                Toast.makeText(context, "Transcript copied", Toast.LENGTH_SHORT).show()
                            }) { Text("Copy") }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 80.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A1222))
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        ) {
                            Text(transcriptText, fontSize = 12.sp, color = Color(0xFFD7E2F2), lineHeight = 18.sp)
                        }
                        Text("Tip: on 10–20 kbps, transcript/info is the cheapest way to understand a video before playing.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                    }
                }
            }
        }

        if (captionTracks.isNotEmpty()) {
            item { Text("Captions / Language", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    captionTracks.take(12).forEach { track ->
                        val selected = selectedCaption == track.code
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCaption(track) },
                            label = { Text("${track.label} (${track.code})") }
                        )
                    }
                    Text("Tip: caption selection is saved in profile. Low-data mode may prefer audio-only.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)); Text("Recent", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        if (recents.isEmpty()) {
            item { Text("No recent videos yet. Search and play something.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
        } else {
            itemsIndexed(recents.take(10), key = { idx, it -> "rec:$idx:${it.id}:${it.url}" }) { _, item ->
                val vid = repo.extractVideoId(item.url) ?: item.url.ifBlank { repo.extractVideoId(item.id) ?: item.id }
                val dlJob = dlJobs.firstOrNull {
                    it.videoId == vid && it.status != DlStatus.DONE && it.status != DlStatus.CANCELLED
                }
                VideoRow(
                    item = item,
                    onPlay = { onPlay(item) },
                    onDownload = {
                        if (dlJob?.status == DlStatus.ERROR) onRetryDownload(dlJob.key)
                        else onDownloadItem(item)
                    },
                    activeDownload = dlJob,
                    isSaved = vid in savedIds || item.url in savedIds,
                    isPreparingDownload = vid in preparingDownloadIds,
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun VideoRow(
    item: VideoItem,
    onPlay: () -> Unit,
    onDownload: (() -> Unit)? = null,
    activeDownload: DownloadJob? = null,
    isSaved: Boolean = false,
    isPreparingDownload: Boolean = false,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onPlay() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF16233A)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF22314F)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.PlayArrow, null, tint = Color(0xFF7DD3FC)) }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    listOf(item.uploader, item.duration, item.views).filter { it.isNotBlank() }.joinToString(" • "),
                    fontSize = 11.sp, color = Color(0xFF9FB0C9), maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                val age = VideoAge.label(item.published, item.publishedAt)
                if (age.isNotBlank()) {
                    Text("🗓️ $age", fontSize = 11.sp, color = Color(0xFFFDE68A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val isYouTube = item.url.startsWith("/watch") || item.url.contains("youtube.com") ||
                    item.url.contains("youtu.be") || item.url.matches(Regex("^[A-Za-z0-9_-]{11}$"))
                val secs = parseDurationSeconds(item.duration)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isYouTube) "▶ YouTube" else "📄 Direct File",
                        fontSize = 10.sp, color = Color(0xFF7DD3FC), maxLines = 1
                    )
                    if (secs > 0) {
                        // 2G / Tricklenet 💦 audio-first profile is ~16 kbps (~2 KB/s).
                        Text(
                            "💦 ~${formatBytes(secs.toLong() * 2_000L)} @ 16 kbps (2G)",
                            fontSize = 10.sp, color = Color(0xFF9BE7A8), maxLines = 1
                        )
                    }
                    if (isSaved) {
                        Text("✅ Saved", fontSize = 10.sp, color = Color(0xFF86EFAC), maxLines = 1)
                    }
                }
                if (activeDownload != null) {
                    val pct = if (activeDownload.totalBytes > 0L) " ${(activeDownload.progress * 100).toInt()}%" else ""
                    Text(
                        "${activeDownload.status.label}$pct • ${formatBytes(activeDownload.bytes)}",
                        fontSize = 10.sp,
                        color = if (activeDownload.status == DlStatus.ERROR) Color(0xFFFFB4A2) else Color(0xFF9BE7A8),
                        maxLines = 1
                    )
                }
            }
            if (onDownload != null) {
                Spacer(Modifier.width(6.dp))
                FilledTonalButton(
                    onClick = onDownload,
                    enabled = !isPreparingDownload,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.defaultMinSize(minWidth = 44.dp, minHeight = 36.dp)
                ) {
                    if (isPreparingDownload) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            when {
                                activeDownload?.status == DlStatus.RUNNING || activeDownload?.status == DlStatus.QUEUED -> "⏳"
                                activeDownload?.status == DlStatus.ERROR -> "🔄"
                                isSaved -> "✓⬇️"
                                else -> "⬇️"
                            },
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTab(
    section: String,
    onSection: (String) -> Unit,
    items: List<LibraryItem>,
    watched: List<VideoItem>,
    onPlayFile: (String, String) -> Unit,
    onPlayWatched: (VideoItem) -> Unit,
    onDeleteDownload: (LibraryItem) -> Unit,
    onDeleteWatched: (VideoItem) -> Unit,
    onClearWatched: () -> Unit,
    onOpenFolder: () -> Unit,
    dlJobs: List<DownloadJob>,
    cacheSize: Long,
    onOpenDownloads: () -> Unit,
    onPauseDownload: (DownloadJob) -> Unit,
    onResumeDownload: (DownloadJob) -> Unit,
    onCancelDownload: (DownloadJob) -> Unit,
    onRetryDownload: (DownloadJob) -> Unit,
    onPlayPart: (DownloadJob) -> Unit,
    onClearCache: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("📚 Library", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF7DD3FC))
            Text("Re-watch without re-downloading. Downloads are saved videos/streams on this phone; open one to play it offline.", fontSize = 12.sp, color = Color(0xFF9FB0C9))
        }
        item {
            val activeDlCount = dlJobs.count { it.status != DlStatus.DONE && it.status != DlStatus.CANCELLED }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = section == "downloads", onClick = { onSection("downloads") }, label = { Text("⬇️ Saved (${items.size})") })
                FilterChip(selected = section == "active", onClick = { onSection("active") }, label = { Text("⏳ Active ($activeDlCount)") })
                FilterChip(selected = section == "watched", onClick = { onSection("watched") }, label = { Text("👀 Watching (${watched.size})") })
            }
        }
        if (section == "active") {
            val activeJobs = dlJobs.filter { it.status != DlStatus.DONE && it.status != DlStatus.CANCELLED }
            item {
                val activeDlCount = activeJobs.size
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Active downloads ($activeDlCount) • ♻️ cache ${formatBytes(cacheSize)}", fontSize = 12.sp, color = Color(0xFF9BE7A8), modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenDownloads) { Text("📥 Full manager") }
                    TextButton(onClick = onClearCache) { Text("🧹 Cache") }
                }
            }
            if (activeJobs.isEmpty()) {
                item { Text("No active downloads. Tap ⬇️ on any Search result or on Home to save offline.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                itemsIndexed(activeJobs, key = { idx, j -> "job:$idx:${j.key}" }) { _, j ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF16233A)), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(j.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val sizeHint = if (j.totalBytes > 0) "/${formatBytes(j.totalBytes)}" else ""
                            Text("${j.status.label} • ${formatBytes(j.bytes)}$sizeHint${if (j.cachedBytes > 0) " • ♻️ ${formatBytes(j.cachedBytes)} cache" else ""}", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                            if (j.status == DlStatus.RUNNING || j.status == DlStatus.QUEUED) {
                                LinearProgressIndicator(progress = { j.progress }, modifier = Modifier.fillMaxWidth().height(4.dp))
                            }
                            if (j.error.isNotBlank()) Text(j.error.take(140), fontSize = 11.sp, color = Color(0xFFFFD38A))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (j.status) {
                                    DlStatus.RUNNING, DlStatus.QUEUED -> OutlinedButton(onClick = { onPauseDownload(j) }) { Text("⏸ Pause") }
                                    DlStatus.PAUSED -> Button(onClick = { onResumeDownload(j) }) { Text("▶️ Resume") }
                                    DlStatus.ERROR -> Button(onClick = { onRetryDownload(j) }) { Text("🔄 Retry") }
                                    else -> {}
                                }
                                OutlinedButton(onClick = { onPlayPart(j) }) { Text("📺 Play part") }
                                TextButton(onClick = { onCancelDownload(j) }) { Text("✕") }
                            }
                        }
                    }
                }
            }
        } else if (section == "downloads") {
            item {
                val total = items.sumOf { it.sizeBytes }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Saved: ${items.size} files • ${formatBytes(total)}", fontSize = 12.sp, color = Color(0xFF9BE7A8), modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenFolder) { Text("📂 Folder") }
                }
            }
            if (items.isEmpty()) {
                item { Text("No downloads yet. Tap ⬇️ on any Search result or on Home (or Save a Companion stream from the Companion tab).", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                itemsIndexed(items, key = { idx, d -> "saved:$idx:${d.id}" }) { _, d ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF16233A)), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(d.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${d.tier.ifBlank { "stream" }} • ${formatBytes(d.sizeBytes)} • ${java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.US).format(java.util.Date(d.createdAt))}", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onPlayFile(d.file, d.audioFile) }) { Text("▶️ Play offline") }
                                OutlinedButton(onClick = { onDeleteDownload(d) }) { Text("🗑 Delete") }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                if (watched.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Watching history (re-watch from source or Companion)", fontSize = 12.sp, color = Color(0xFF9FB0C9), modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearWatched) { Text("Clear") }
                    }
                }
            }
            if (watched.isEmpty()) {
                item { Text("Nothing watched yet. Videos you play are remembered here.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                itemsIndexed(watched, key = { idx, v -> "wat:$idx:${v.id}:${v.url}" }) { _, v ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF16233A)), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).clickable { onPlayWatched(v) }) {
                                Text(v.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(listOf(v.uploader, v.duration).filter { it.isNotBlank() }.joinToString(" • "), fontSize = 11.sp, color = Color(0xFF9FB0C9))
                                val age = VideoAge.label(v.published, v.publishedAt)
                                if (age.isNotBlank()) Text("🗓️ $age", fontSize = 11.sp, color = Color(0xFFFDE68A))
                            }
                            TextButton(onClick = { onDeleteWatched(v) }) { Text("✕") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

internal fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> "%.2f GB".format(b / 1_000_000_000.0)
    b >= 1_000_000 -> "%.1f MB".format(b / 1_000_000.0)
    b >= 1_000 -> "%.1f KB".format(b / 1_000.0)
    else -> "$b B"
}

@Composable
private fun PlaybackSeekBar(exo: ExoPlayer, showPlayer: Boolean, buffering: Boolean = false) {
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(showPlayer, exo) {
        while (true) {
            if (showPlayer) {
                dur = exo.duration.takeIf { it > 0 } ?: 0L
                buffered = exo.bufferedPosition.coerceAtLeast(0L)
                if (!scrubbing) pos = exo.currentPosition.coerceAtLeast(0L)
            } else {
                pos = 0L; dur = 0L; buffered = 0L
            }
            kotlinx.coroutines.delay(500)
        }
    }

    val shownPos = if (scrubbing) scrubPos else pos
    val safeDur = dur.coerceAtLeast(0L)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (safeDur > 0L) {
            Slider(
                value = shownPos.coerceIn(0L, safeDur).toFloat(),
                onValueChange = {
                    scrubbing = true
                    scrubPos = it.toLong().coerceIn(0L, safeDur)
                },
                onValueChangeFinished = {
                    exo.seekTo(scrubPos.coerceIn(0L, safeDur))
                    pos = scrubPos
                    scrubbing = false
                },
                valueRange = 0f..safeDur.toFloat(),
                enabled = showPlayer
            )
        } else if (buffering) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Color(0xFF7DD3FC),
                trackColor = Color(0xFF1E293B),
            )
        } else {
            LinearProgressIndicator(
                progress = { 0f },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = Color(0xFF334155),
                trackColor = Color(0xFF1E293B),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(shownPos), fontSize = 11.sp, color = Color(0xFFB8C7DD))
            val right = when {
                safeDur > 0L -> formatMs(safeDur)
                showPlayer -> "live/unknown length"
                else -> "--:--"
            }
            Text(right, fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }
        if (safeDur > 0L && buffered > 0L) {
            Text("Buffered ${formatMs(buffered.coerceAtMost(safeDur))}", fontSize = 10.sp, color = Color(0xFF64748B))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTab(
    query: String,
    onQuery: (String) -> Unit,
    searchMode: SearchMode,
    onMode: (SearchMode) -> Unit,
    searchAge: AgeFilter,
    onAge: (AgeFilter) -> Unit,
    loading: Boolean,
    hasSearched: Boolean,
    searchDiag: String,
    onSearch: () -> Unit,
    onWebSearch: () -> Unit,
    results: List<VideoItem>,
    webPages: List<VideoItem>,
    webNote: String,
    history: List<SearchEntry>,
    onHistoryClick: (SearchEntry) -> Unit,
    onClearHistory: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    onDownload: (VideoItem) -> Unit,
    onRetryDownload: (String) -> Unit,
    dlJobs: List<DownloadJob>,
    savedItems: List<LibraryItem>,
    preparingDownloadIds: Set<String>,
    repo: VideoRepository,
    onOpenPage: (String) -> Unit,
    onStartCruise: () -> Unit,
) {
    val savedIds = remember(savedItems) {
        savedItems.flatMap { listOfNotNull(repo.extractVideoId(it.sourceUrl), it.sourceUrl.takeIf { s -> s.isNotBlank() }, it.id) }.toSet()
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("🔎 Search videos", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF7DD3FC)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                SearchMode.entries.forEach { m ->
                    FilterChip(selected = searchMode == m, onClick = { onMode(m) }, label = { Text(m.label) })
                }
            }
        }
        item {
            Text("🗓️ Video age (filter search by upload time)", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AgeFilter.entries.forEach { a ->
                    FilterChip(selected = searchAge == a, onClick = { onAge(a) }, label = { Text(a.label) })
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                label = { Text("Search / URL") }, placeholder = { Text(searchMode.hint) }, singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        TextButton(onClick = { onQuery("") }) { Text("✕") }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (!loading) onSearch() })
            )
        }
        item {
            Button(onClick = onSearch, enabled = !loading && query.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, null); Spacer(Modifier.width(6.dp))
                Text(if (loading) "⏳ Searching..." else "▶ Search (YouTube/URL)")
            }
        }
        item {
            OutlinedButton(onClick = onWebSearch, enabled = !loading && query.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text("🌐 Find non-YouTube video links (web)")
            }
        }
        item {
            OutlinedButton(onClick = onStartCruise, modifier = Modifier.fillMaxWidth()) {
                Text("🎢 Cruise (reels-style, lowest data — uses results or recent searches)")
            }
        }
        item {
            Text("Tap any result to play, or tap ⬇️ on a card to download directly (Transcript / Audio / Video). Webpages open in browser only.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }
        if (webNote.isNotBlank()) {
            item { Text(webNote, fontSize = 12.sp, color = Color(0xFFFFD38A)) }
        }
        if (history.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent searches", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClearHistory) { Text("Clear") }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    history.take(6).forEach { h ->
                        AssistChip(onClick = { onHistoryClick(h) }, label = { Text("${h.mode.label}: ${h.query}", maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (results.isEmpty()) "Results" else "Results (${results.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (!loading && results.isNotEmpty() && searchDiag.isNotBlank()) {
                    Text("• $searchDiag", fontSize = 10.sp, color = Color(0xFF9FB0C9), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Searching low-data endpoints…", fontSize = 12.sp, color = Color(0xFF9BE7A8))
                }
            }
        } else if (results.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (!hasSearched) "No results yet."
                        else "No results found.${if (searchDiag.isNotBlank()) "\nDetails: $searchDiag" else ""}",
                        fontSize = 12.sp,
                        color = if (hasSearched && searchDiag.isNotBlank()) Color(0xFFFFD38A) else Color(0xFF9FB0C9)
                    )
                    if (hasSearched && query.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onSearch) { Text("🔄 Retry") }
                            OutlinedButton(onClick = onWebSearch) { Text("🌐 Web search") }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(results, key = { idx, item -> "res:$idx:${item.id}:${item.url}" }) { _, item ->
                val vid = repo.extractVideoId(item.url) ?: item.url.ifBlank { repo.extractVideoId(item.id) ?: item.id }
                val dlJob = dlJobs.firstOrNull {
                    it.videoId == vid && it.status != DlStatus.DONE && it.status != DlStatus.CANCELLED
                }
                VideoRow(
                    item = item,
                    onPlay = { onPlay(item) },
                    onDownload = {
                        if (dlJob?.status == DlStatus.ERROR) onRetryDownload(dlJob.key)
                        else onDownload(item)
                    },
                    activeDownload = dlJob,
                    isSaved = vid in savedIds || item.url in savedIds,
                    isPreparingDownload = vid in preparingDownloadIds,
                )
            }
        }
        if (webPages.isNotEmpty()) {
            item { Text("🌐 Webpages (browser only, not playable here)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF9FB0C9)) }
            itemsIndexed(webPages, key = { idx, page -> "page:$idx:${page.id}" }) { _, page ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPage(page.url) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(page.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("🌐 ${page.uploader} • opens in browser (0 playback data)", fontSize = 10.sp, color = Color(0xFF9FB0C9))
                    }
                    Text("↗", fontSize = 16.sp, color = Color(0xFF7DD3FC))
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTab(
    mode: PlaybackMode,
    preset: String,
    captions: CaptionProfile,
    audioOnly: Boolean,
    resolution: ResolutionMode,
    renderMode: RenderMode,
    frameSkip: FrameSkip,
    speed: Float,
    audioCodec: AudioCodecPref,
    relayUrl: String,
    companionUrl: String,
    onApplyPreset: (String) -> Unit,
    onMode: (PlaybackMode) -> Unit,
    onCaptions: (Boolean, String) -> Unit,
    onAudioOnly: (Boolean) -> Unit,
    onResolution: (ResolutionMode) -> Unit,
    onRenderMode: (RenderMode) -> Unit,
    onFrameSkip: (FrameSkip) -> Unit,
    onSpeed: (Float) -> Unit,
    onAudioCodec: (AudioCodecPref) -> Unit,
    onRelayUrl: (String) -> Unit,
    onCompanionUrl: (String) -> Unit,
    ttsSettings: VideoRepository.TtsSettings,
    ttsVoiceLabels: List<String>,
    ttsVoiceNames: List<String>,
    ttsVoicesRevision: Int,
    onTtsPitch: (Float) -> Unit,
    onTtsRate: (Float) -> Unit,
    onTtsVoice: (String) -> Unit,
    onTtsPauseMs: (Int) -> Unit,
    onTtsChunkChars: (Int) -> Unit,
    onTtsPreview: () -> Unit,
    ttsChunkPreview: (String) -> List<String>,
    favorites: List<VideoItem>,
    onPlayFavorite: (VideoItem) -> Unit,
) {
    var relayText by remember(relayUrl) { mutableStateOf(relayUrl) }
    var companionText by remember(companionUrl) { mutableStateOf(companionUrl) }
    var langText by remember(captions.language) { mutableStateOf(captions.language) }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Modes & Tricklenet 💦 options", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF7DD3FC)) }

        item { SectionCard("Preset (quick setup)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("Text / TTS", "Audio only", "2G", "Normal", "Tricklenet 💦").forEach { p ->
                    FilterChip(selected = preset == p, onClick = { onApplyPreset(p) }, label = { Text(p) })
                }
            }
            Text("Text/TTS = auto-captions (kind=asr) + phone TTS, 0 media bytes. 2G = 144p default. Normal = direct browser-like fetch, lowest 144p video + lowest audio by default for fastest start. Tricklenet 💦 = max data saving. Any setting below is editable per need.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        } }

        item { SectionCard("Playback mode (3 ways)") {
            PlaybackMode.entries.forEach { m ->
                Row(modifier = Modifier.fillMaxWidth().clickable { onMode(m) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = mode == m, onClick = { onMode(m) })
                    Column { Text(m.label, fontWeight = FontWeight.Medium); Text(m.desc, fontSize = 11.sp, color = Color(0xFF9FB0C9)) }
                }
            }
        } }

        if (mode == PlaybackMode.GSHELL_WIZARD) {
            item { GshellSetupWizard(relayText, { relayText = it }, onRelayUrl) }
        }

        if (mode == PlaybackMode.COMPANION) {
            item { SectionCard("Companion server (companion APK/phone)") {
                Text("1) Install Tricklenet companion server APK on another phone.", fontSize = 12.sp)
                Text("2) Connect both phones (hotspot/Tailscale/LAN).", fontSize = 12.sp)
                Text("3) Start server on companion and copy its URL.", fontSize = 12.sp)
                Text("4) Paste it below. Companion compresses & sends only requested content.", fontSize = 12.sp)
                OutlinedTextField(value = companionText, onValueChange = { companionText = it }, label = { Text("Companion invite (tricklenet://companion?host=...&port=...&secret=...&tier=...)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { onCompanionUrl(companionText) }) { Text("Save companion invite") }
                Text("Companion server APK is a separate module (same Tricklenet series). This app can use it now by URL.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            } }
        }

        item { SectionCard("Captions / Language") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Captions preference (saved)", modifier = Modifier.weight(1f))
                Switch(checked = captions.enabled, onCheckedChange = { onCaptions(it, langText) })
            }
            OutlinedTextField(value = langText, onValueChange = { langText = it; onCaptions(captions.enabled, it) }, label = { Text("Language (English / hindi / others)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Note: in this build caption language is saved and transcript text can be fetched on Home. Rendered subtitle overlay on the video player is still limited.", fontSize = 11.sp, color = Color(0xFFFFD38A))
        } }

        item { SectionCard("Audio / Data saving") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Audio only", modifier = Modifier.weight(1f))
                Switch(checked = audioOnly, onCheckedChange = onAudioOnly)
            }
            Text("Audio codec preference", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AudioCodecPref.entries.forEach { c -> FilterChip(selected = audioCodec == c, onClick = { onAudioCodec(c) }, label = { Text(c.label) }) }
            }
            Text("Speed: ${"%.2f".format(speed)}x", fontSize = 12.sp)
            Slider(value = speed, onValueChange = onSpeed, valueRange = 0.5f..2.0f, steps = 5)
        } }

        item { SectionCard("Resolution / Rendering / Frame skip") {
            Text("Resolution", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ResolutionMode.entries.forEach { r -> FilterChip(selected = resolution == r, onClick = { onResolution(r) }, label = { Text(r.label) }) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Render mode (Tricklenet 💦)", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                RenderMode.entries.forEach { r -> FilterChip(selected = renderMode == r, onClick = { onRenderMode(r) }, label = { Text(r.label) }) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Frame skip", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FrameSkip.entries.forEach { f -> FilterChip(selected = frameSkip == f, onClick = { onFrameSkip(f) }, label = { Text(f.label) }) }
            }
            Text("Note: dot-matrix/unicode are low-data render modes (audio-first placeholder in this build). Full server-side transform works best with gshell/companion relay.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Text("Audio-only mode is the most reliable data-saver now. Background play/PiP is best-effort (PiP on supported Android; audio may continue when screen is off depending on device).", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        } }

        item { SectionCard("🔊 TTS read-aloud settings (natural pacing)") {
            Text("Uses your phone's built-in Google/offline TTS engine — these controls tune it.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Text("Pitch: ${"%.2f".format(ttsSettings.pitch)}  •  Speed: ${"%.2f".format(ttsSettings.rate)}x", fontSize = 12.sp)
            Text("Pitch (0.5 low – 2.0 high)", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Slider(value = ttsSettings.pitch, onValueChange = onTtsPitch, valueRange = 0.5f..2.0f)
            Text("Speed (0.5 slow – 2.0 fast)", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Slider(value = ttsSettings.rate, onValueChange = onTtsRate, valueRange = 0.5f..2.0f)
            Text("Breath pause between sentences: ${ttsSettings.sentencePauseMs} ms", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Slider(
                value = ttsSettings.sentencePauseMs.toFloat(),
                onValueChange = { onTtsPauseMs(it.toInt()) },
                valueRange = 0f..1000f, steps = 9
            )
            Text("Max spoken chunk: ${ttsSettings.maxChunkChars} chars (smaller = more pauses, better for unpunctuated captions)", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            Slider(
                value = ttsSettings.maxChunkChars.toFloat(),
                onValueChange = { onTtsChunkChars(it.toInt()) },
                valueRange = 140f..700f, steps = 6
            )
            Text("Voice", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            if (ttsVoiceLabels.isEmpty()) {
                Text("Loading voices… (your device TTS engine may not be ready yet)", fontSize = 11.sp, color = Color(0xFFFFD38A))
            } else {
                key(ttsVoicesRevision) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ttsVoiceLabels.forEachIndexed { i, label ->
                            val name = ttsVoiceNames.getOrElse(i) { "" }
                            FilterChip(selected = ttsSettings.voiceName == name, onClick = { onTtsVoice(name) }, label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                }
                Text("⬇️ = installed offline voice (works with no data)  •  ☁️ = network voice (uses data)", fontSize = 10.sp, color = Color(0xFF9FB0C9))
            }
            Spacer(Modifier.height(4.dp))
            val previewText = "hello friends welcome to tricklenet world tv today we are testing natural reading pace for long captions without much punctuation and this sentence keeps going so you can see how each chunk pauses for breath before the next one"
            val allPreviewChunks = ttsChunkPreview(previewText)
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF16233A)), shape = RoundedCornerShape(10.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Live chunk preview • ⏸ [${ttsSettings.sentencePauseMs}ms] pause", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF7DD3FC))
                    Text(
                        allPreviewChunks.take(6).joinToString("\n⏸ [${ttsSettings.sentencePauseMs}ms]\n") { "• $it" } +
                            if (allPreviewChunks.size > 6) "\n⏸ …" else "",
                        fontSize = 10.sp, color = Color(0xFFD7E2F2)
                    )
                }
            }
            Button(onClick = onTtsPreview) { Text("▶ Test voice") }
            Text("Pacing tip: transcripts without punctuation are automatically split at clauses/words and given a short pause per sentence.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        } }

        item { SectionCard("Favorites") {
            if (favorites.isEmpty()) Text("No favorites saved.", fontSize = 12.sp, color = Color(0xFF9FB0C9))
            else favorites.take(10).forEach { v ->
                Text("• ${v.title}", modifier = Modifier.fillMaxWidth().clickable { onPlayFavorite(v) }.padding(vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

internal fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val sec = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

@Composable
internal fun ActionPill(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(text, fontSize = 12.sp) }
}

@Composable
internal fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E)), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Color(0xFFE6EDF7))
            content()
        }
    }
}

@Composable
private fun DoctorTab(
    diagnostics: String,
    logText: String,
    lastResolvedHost: String,
    lastResolvedUrl: String,
    probeResult: String,
    onProbe: () -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit,
    onOpenVlc: () -> Unit,
    onCopyUrl: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Doctor / Debug", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF7DD3FC))
            Text("Use this when playback fails. Probe tests the exact resolved URL with the same client. Copy report and send it back.", fontSize = 12.sp, color = Color(0xFF9FB0C9))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onProbe) { Text("Probe URL") }
                OutlinedButton(onClick = onCopy) { Text("Copy report") }
                OutlinedButton(onClick = onClear) { Text("Clear") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenVlc) { Text("Open in VLC") }
                OutlinedButton(onClick = onCopyUrl) { Text("Copy URL") }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Last resolved host", fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(lastResolvedHost.ifBlank { "(none)" }, color = Color(0xFF9BE7A8), fontSize = 12.sp)
                    Text("Probe result", fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(probeResult.ifBlank { "(not probed)" }, color = Color(0xFFE5E7EB), fontSize = 12.sp)
                    Text("Resolver diagnostics", fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(diagnostics.ifBlank { "(none)" }, color = Color(0xFFB8C7DD), fontSize = 11.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recent logs", fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(logText, color = Color(0xFFB8C7DD), fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Resolved URL (debug)", fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(if (lastResolvedUrl.isBlank()) "(none)" else lastResolvedUrl.take(500) + if (lastResolvedUrl.length > 500) "..." else "", color = Color(0xFF93A8C3), fontSize = 10.sp)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun TipBox(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF10261C)).padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("💡", fontSize = 14.sp)
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, color = Color(0xFFB8F5CC))
    }
}

@Composable
private fun HelpTab() {
    val context = LocalContext.current
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("💡 Help & Tips (beginner guide)", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF7DD3FC)) }
        item { TipBox("Start here: keep the 2G preset on. On 10–20 kbps, audio-only or Transcript is far cheaper than video.") }
        item { SectionCard("1. Find a video") {
            Text("Open 🔎 Search. Type a title or topic, pick a mode (Name / Channel / URL) and tap “▶ Search”. Pasting a full YouTube link or video ID in URL mode also works.")
            Text("Use the 🗓️ Video age filter to show only videos uploaded in the past hour, today, this week, month or year — handy for fresh news.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("2. Play it (low-data)") {
            Text("Tap a result. The app picks the smallest stream for your preset. Tap ⬇️ on any Search result card or on Home to save audio, video, or transcript offline.")
            Text("Audio-only toggle in ⚙️ Modes saves the most data. Speed and frame skip are also there.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("3. Read instead of watch") {
            Text("On the Home tab, tap ℹ️ Info for title/description/publish date, 📄 Transcript for text captions, then 🔊 Read aloud to hear it via the phone's TTS engine. Use ⏪ / ⏸ / ⏩ / ⏹ to control reading; the same buttons appear in the notification shade.")
        } }
        item { SectionCard("4. Fullscreen") {
            Text("Tap the ⛶ fullscreen button (or the ⤢ overlay button). The video rotates to landscape and stretches to fill the whole screen. Tap “⤡ Exit fullscreen” or press Back to return.")
        } }
        item { SectionCard("5. Three ways to play") {
            Text("• Direct — phone talks to YouTube directly.\n• gshell route — send through your own relay node.\n• Companion — a second phone/server fetches the lowest source and sends a tiny re-compressed stream (16–36 kbps) for dial-up speeds.")
            Text("Switch in ⚙️ Modes → Playback mode. Companion needs an address + code from the Companion tab.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("6. Library & Downloads") {
            Text("📚 Library → Saved lists downloaded files (size, date, Play offline, Delete). Tap ⬇️ right on any Search result card or on Home to download. 👀 Watching remembers videos you played so you can re-open them without searching again.")
        } }
        item { SectionCard("🎢 Cruise & 🔊 TTS") {
            Text("Cruise (reels-style): play/search something, then tap “🎢 Cruise” on Home or Search. Swipe up for the next video (only one video is loaded at a time). Tap ✖ Exit or press Back to stop and save data.")
            Text("TTS: tap 🔊 Read aloud on Home, then use ⏪ ⏸ ⏩ ⏹ (also in the notification). Tune pitch, speed, voice and sentence pauses in ⚙️ Modes → 🔊 TTS read-aloud settings.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("7. If playback fails") {
            Text("Open 🩺 Doctor. Tap “Probe URL” to test the exact link, “Copy report” to share it, or “Open in VLC” to try another player. A 403 (link expired) is retried automatically by switching server edge or refreshing the link.")
            Text("💡 Tip: switching Wi-Fi ↔ mobile data changes your IP; a fresh Play usually fixes a stubborn 403.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("More beginner tips") {
            TipBox("Lower the resolution in ⚙️ Modes → Resolution (144p or Audio only) if video stalls.")
            Spacer(Modifier.height(6.dp))
            TipBox("Download while on Wi-Fi, then watch offline later — no data at all.")
            Spacer(Modifier.height(6.dp))
            TipBox("Search results show 🗓️ age; older videos are usually not breaking news.")
            Spacer(Modifier.height(6.dp))
            TipBox("Use PiP or lock the screen to keep audio playing while you do something else.")
        } }
        item { SectionCard("Check for updates") {
            OutlinedButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ImmortalBeggar/tricklenet-world-tv/releases")))
                } catch (_: Exception) {}
            }) { Text("🌐 Open releases page") }
            Text("Updates are never installed silently — you choose when to download.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AboutTab() {
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    val versionCode = remember {
        runCatching {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        }.getOrDefault(0L)
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("About Tricklenet Planetary TV 🌍🪐📺", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF7DD3FC)) }
        item { SectionCard("Version") {
            Text("Version $versionName  (build $versionCode)", fontWeight = FontWeight.SemiBold)
            Text("Package: com.tricklenet.tv • Series: Tricklenet", fontSize = 12.sp, color = Color(0xFF9FB0C9))
        } }
        item { SectionCard("Fixed in 1.0.38") {
            Text("• 🪐 Rebranded to Tricklenet Planetary TV with the new planetary network launcher icon.")
            Text("• 🔎 11-letter search fix: words like 'documentary' in Name/Channel mode now search properly instead of being treated as YouTube video IDs (bare IDs require URL mode).")
            Text("• ⬇️ Direct URL & HLS downloads: non-YouTube URLs get unique download IDs, real sourceUrl tracking for Saved badges, and HLS (.m3u8) links are clearly kept stream-only instead of saving broken text files.")
            Text("• 🔄 Queue & recovery polish: Audio-only failure recovery applies its preset before retrying; Search/Recents 🔄 button retries failed jobs directly; PAUSED jobs resume on enqueue; exact 256 KB EOF on un-sized streams no longer 416-fails; HLS segments won't collide in cache.")
            Text("• 🛡️ Concurrency & lifecycle: guarded loading spinners across overlapping searches/switches, index-safe DownloadsTab keys, Cruise PlayerView detach, and scoped TLS 1.2 fallback (only on TLS/handshake timeouts, not normal reads).")
        } }
        item { SectionCard("Fixed in 1.0.37") {
            Text("• 💥 Fixed post-search playback crash: restored Android WAKE_LOCK permission required by ExoPlayer's C.WAKE_MODE_NETWORK, deduplicated search/web results + added index-safe Compose LazyColumn keys, detached PlayerView cleanly on tab switch, and skipped chunk-caching .m3u8 playlists.")
            Text("• ⬇️ Direct download from Search & Recents: every result card now has a ⬇️ Download button (Transcript / Audio / Video picker) with live queue progress & Saved badges, without interrupting current playback.")
            Text("• ✨ Search & Player UX: added query Clear (✕) button, result count & endpoint badge, inline resolving spinner over the player, and 1-tap Retry / Audio-only / Download / Doctor recovery actions if a stream fails.")
        } }
        item { SectionCard("Fixed in 1.0.36") {
            Text("• 🛡️ Slow-network TLS 1.2 fallback: automatically switches from large TLS 1.3 ClientHellos to compact TLS 1.2 when restricted/2G links drop or stall handshakes.")
            Text("• 🔎 Fast low-data Search: skips dead Piped/Invidious mirrors, remembers working instances, prefers lightweight ~18 KB search on 2G presets, fixes Channel/URL/live-link search, adds keyboard Search key + inline diagnostics/retry.")
            Text("• 📺 Fixed 256 KB cutoff in 2G / Audio / Tricklenet presets: CachedStreamDataSource now returns the true stream length and seamlessly chains 256 KB chunks without premature EOF.")
            Text("• ⚡ Faster playback startup on slow links: pre-playback probes only re-resolve on HTTP 403/410 (not timeouts), Piped/Invidious fallback preserves audio+video merging, HLS (.m3u8) probing works, and ExoPlayer starts with a 2G-tuned buffer.")
            Text("• ⬇️ Download queue fix: retrying/re-enqueuing failed jobs now restarts the pump immediately and discovers length from Content-Range.")
        } }
        item { SectionCard("Fixed in 1.0.35") {
            Text("• 🎢 Cruise mode: readable light text on the dark background; swiping the video or info block switches the video immediately (old stream is stopped right away, no lag).")
            Text("• ⚡ Normal preset: direct browser-like uncapped fetch with full ExoPlayer buffering, ad-free, locked to the lowest 144p video + lowest audio by default to cut buffering.")
            Text("• 📥 Download queue: finished/cancelled jobs now leave the active queue; completed files stay in Library → Saved.")
            Text("• 🧭 Setup wizard: step 4 no longer loops back to step 1; clean Finish summary screen with Run again / Close, and consent-gated provisioning commands.")
            Text("• 🛡️ Companion hardening: safer streaming handshake, bounded client threads, constant-time invite check, bounded source reads, complete TS CRC, and cleaner codec/socket cleanup.")
        } }
        item { SectionCard("Fixed in 1.0.31") {
            Text("• 🛠️ Critical fixes: TTS settings now apply immediately; Cruise fully stops playback on exit and only mounts the current page; dead fullscreen branch removed; 416 Range probe retries with plain GET; Companion saves the complete invite URI (host/port/secret/tier); TTS requests and releases audio focus and pauses on focus loss.")
            Text("• 📚 Simpler navigation: 5-tab bottom bar — Downloads lives inside Library → ⬇️ Active with a live badge; tap the data-saver pill in the top bar to jump to Modes.")
            Text("• 🎢 Cruise: tap video to play/pause, thin progress bar, dismissible '⏭ Next video in 2s… (Cancel)' auto-advance banner.")
            Text("• 🏷️ Search results show YouTube vs Direct File badge and an estimated 2G (16 kbps) data footprint when duration is known.")
        } }
        item { SectionCard("Fixed in 1.0.30") {
            Text("• 🌐 Web search is honest now: playable video/audio links and YouTube hits are listed separately from ordinary webpages (which open in the browser, never in the player).")
            Text("• 🔊 Smarter TTS pacing: unpunctuated transcripts are split at clauses/conjunctions/words with a short breath pause per sentence.")
            Text("• 🎛️ TTS settings in Modes: pitch, speed, voice picker (offline ⬇️ vs network ☁️), sentence pause, max chunk size, and voice test.")
            Text("• 🎢 Cruise mode: data-safe reels-style swipe flow — only the current video loads, 144p, no prefetch, auto-advance on finish, stops on exit.")
        } }
        item { SectionCard("Fixed in 1.0.29") {
            Text("• 📥 Proper Downloads manager: Pause / Resume / Cancel / Retry / Dismiss, one transfer at a time, byte-range resume via .part files, and jobs survive app restarts as Paused.")
            Text("• ♻️ No more double-downloading: playback and Downloads share a persistent 256 KB byte-range cache, so bytes already watched are reused with zero network traffic.")
            Text("• 📺 Play partial downloads from .part files while paused or failed; finished downloads still play offline from Library.")
            Text("• 🛡️ A 403 during a background download refreshes the signed URL and resumes without discarding partial progress.")
        } }
        item { SectionCard("Fixed in 1.0.28") {
            Text("• 🎚️ Seek bar with elapsed/total time and buffered hint, plus -15s/+15s buttons and notification seek actions.")
            Text("• 📏 Video length + 'Estimate size' before downloading; portrait-aware fullscreen with Fit/Fill toggle.")
        } }
        item { SectionCard("Fixed in 1.0.27") {
            Text("• 📂 Offline downloads now play from Library: local file:// downloads use Media3's file data source instead of the HTTP/OkHttp stream client (which rejected 'file' URLs).")
            Text("• 🎬 Merged video+audio offline downloads also play back together correctly.")
        } }
        item { SectionCard("Fixed in 1.0.26") {
            Text("• 🛡️ Root-cause 403 fix: streams now resolve via YouTube's current non-PO-gated IOS_PRODUCER client (H.264/mp4a), whose signed URLs accept bounded and mid-file Range requests — instead of PO-token-gated ANDROID URLs that 403 after ~256 KB.")
            Text("• 🔎 Pre-playback verification checks both the head and a mid-file 1 KB range, so a stream that would die a few seconds in is replaced before playback starts.")
            Text("• 📦 Playback and Downloads use matching 256 KB Range chunks, matching User-Agent and manual redirect handling; 302 with no Location now triggers fresh-link recovery.")
            Text("• 🛟 Recovery profiles include IOS_PRODUCER, VISIONOS, ANDROID and bounded mirrors; captions and video publish date are still preserved.")
        } }
        item { SectionCard("Fixed in 1.0.25") {
            Text("• 🛡️ Stream URL verification before playback plus multi-client/mirror 403 recovery and mid-stream link refresh.")
            Text("• ⛶ Fullscreen fills the screen; real Download; video publish date/age + upload-time search filter; Help & Tips (from 1.0.24).")
        } }
        item { SectionCard("Fixed in 1.0.24") {
            Text("• ⛶ Fullscreen now truly fills the screen (rotates to landscape and stretches the video edge-to-edge instead of just rotating the window).")
            Text("• ⬇️ Real Download button on the Home player — saves the stream you are playing to Library for offline re-watch.")
            Text("• 🛡️ Mid-stream HTTP 403s no longer stop playback: the app switches to another server edge and refreshes the link automatically; audio-only and normal video keep going.")
            Text("• 🗓️ Video publish date and age now shown in Now Playing, Info, Search results and Library, with an upload-time filter in Search.")
            Text("• 💡 New Help & Tips page with a beginner guide, plus contextual tips throughout the app.")
            Text("• ℹ️ About page updated: version, this changelog, and the correct TV releases link.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("What this is") {
            Text("An independent Tricklenet-series Android app for YouTube/Internet videos on slow networks (2G/unstable). It is separate from Tricklenet Planetary Radio.")
            Text("Modes: Direct • gshell routing • Companion relay (compress & send only requested content).", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("Credits") {
            Text("Android app by Gorky Abrol (pen name: Immortal Beggar).")
            Text("Tricklenet/tnet inspiration: TrickleNet 4.0.0 workflow (nodes/gshell/relay concept).")
            Text("Radio sibling inspired by TERA by Shinichi Okada (MIT) — same series spirit.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { SectionCard("Update / source") {
            Text("TV releases and source:")
            Text("https://github.com/ImmortalBeggar/tricklenet-world-tv/releases", color = Color(0xFF7DD3FC), fontSize = 12.sp)
            OutlinedButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ImmortalBeggar/tricklenet-world-tv/releases")))
                } catch (_: Exception) {}
            }) { Text("🌐 Open releases page") }
            Text("The update checker only opens this page — it never installs an update by itself.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        } }
        item { SectionCard("Safety / honesty") {
            Text("This build uses public Piped/Invidious APIs for search/stream resolution when available. Availability depends on those instances/network. Direct/relay modes are provided for flexibility; use only on networks/services you own or have permission to use.", fontSize = 12.sp, color = Color(0xFFD7E2F2))
        } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}


    /** Cached TTS settings loaded from DataStore (updated whenever the Settings flows emit). */
    private var ttsSettings = VideoRepository.TtsSettings()
    /** Available TTS voices + a mapping from display label to engine voice name. */
    private val ttsVoiceLabels = mutableListOf<String>()
    private val ttsVoiceNames = mutableListOf<String>()
    /** Bumped on every TTS (re)start/seek/stop so delayed "next chunk" runnables can detect staleness. */
    private var ttsEpoch: Int = 0
    /** Cruise (reels-style) mode state shared with the player listener. */
    private val cruiseActiveState = mutableStateOf(false)
    private val cruiseAdvanceState = mutableIntStateOf(0)
    private val cruiseAutoAdvanceState = mutableStateOf(true)
    private val cruiseLoopState = mutableStateOf(false)
    /** Bumped whenever the voice list is refreshed, so Compose recomposes the TTS voice chips. */
    private val ttsVoicesVersion = mutableIntStateOf(0)
    /** Audio focus held only while TTS is speaking; ducked so notifications/maps are not drowned out. */
    private var audioManager: AudioManager? = null
    private var ttsFocusRequest: AudioFocusRequest? = null
    private val ttsFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
        ) {
            if (ttsSpeaking && !ttsPaused) {
                pauseTts()
                ttsStatus.value = "⏸ TTS paused (audio focus lost)"
                updateTtsNotification()
            }
        }
    }

    private fun requestTtsAudioFocus(): Boolean {
        val am = audioManager ?: getSystemService(AudioManager::class.java).also { audioManager = it }
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(ttsFocusListener)
            .build()
        ttsFocusRequest = req
        return am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonTtsAudioFocus() {
        val am = audioManager ?: return
        ttsFocusRequest?.let { am.abandonAudioFocusRequest(it) }
        ttsFocusRequest = null
    }

    private fun refreshTtsVoices() {
        val engine = tts ?: return
        try {
            val list = engine.voices ?: return
            val loc = Locale.getDefault()
            val sorted = list
                .filter { it.locale.language == loc.language }
                .sortedWith(compareByDescending<android.speech.tts.Voice> { it.locale.country == loc.country }.thenByDescending { it.quality })
                .ifEmpty { list.sortedByDescending { it.quality } }
            ttsVoiceLabels.clear(); ttsVoiceNames.clear()
            ttsVoiceLabels.add("System default"); ttsVoiceNames.add("")
            sorted.take(14).forEach { v ->
                val label = "${v.locale.displayName} • ${v.name.substringAfterLast('#').take(22)}" +
                    if (v.isNetworkConnectionRequired) " ☁️" else " ⬇️"
                ttsVoiceLabels.add(label); ttsVoiceNames.add(v.name)
            }
        } catch (_: Exception) {}
    }

    /**
     * Splits a transcript into natural, speakable chunks. Unlike the old punctuation-only
     * splitter, transcripts with little or no punctuation (auto-captions) are also split at
     * clause words and, as a last resort, at word boundaries, so TTS pauses for breath instead
     * of rushing the entire text. Each chunk ends with terminal punctuation so the engine
     * applies natural sentence intonation and a short pause.
     */
    private fun splitTtsChunks(text: String): List<String> {
        var cleaned = text.replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
            .replace(Regex("\\[[^\\]]{1,40}\\]|\\([^)]{0,40}\\)"), " ")
            .replace(Regex("\\s+"), " ").trim()
        if (cleaned.isBlank()) return emptyList()
        // Keep pause lengths consistent with the configured pace (commas already pause a bit).
        val max = ttsSettings.maxChunkChars.coerceIn(140, 700)
        // Split on sentence punctuation OR on newlines that survived; keep the punctuation.
        val rough = Regex("(?<=[.!?…।॥])\\s+").split(cleaned)
        // Soft break points inside long unpunctuated runs: clause punctuation, conjunctions,
        // then any whitespace.
        val softBreak = Regex("(?<=[,;:—–\\-])\\s+")

        val out = mutableListOf<String>()
        fun pushSentence(raw: String) {
            val s = raw.trim()
            if (s.isEmpty()) return
            if (s.length <= max) { out.add(ensureTerminal(s)); return }
            // Break at clause punctuation first.
            val clauses = softBreak.split(s).flatMap { it.split(Regex("\\s+(?=(?:and|but|so|because|which|while|then|that|when|if|however|also|plus|or|as)\\b)", RegexOption.IGNORE_CASE)) }
            val buf = StringBuilder()
            for (c in clauses) {
                val part = c.trim()
                if (part.isEmpty()) continue
                if (buf.isEmpty()) buf.append(part)
                else if (buf.length + 1 + part.length <= max) { buf.append(' '); buf.append(part) }
                else { out.add(ensureTerminal(buf.toString())); buf.setLength(0); buf.append(part) }
                // Clause itself too long -> split at word boundaries.
                if (buf.length > max) {
                    val words = buf.toString().split(' ')
                    buf.setLength(0)
                    for (w in words) {
                        if (buf.length + 1 + w.length > max && buf.isNotEmpty()) { out.add(ensureTerminal(buf.toString())); buf.setLength(0) }
                        if (buf.isNotEmpty()) buf.append(' ')
                        buf.append(w)
                    }
                }
            }
            if (buf.isNotEmpty()) out.add(ensureTerminal(buf.toString()))
        }
        for (r in rough) pushSentence(r)
        if (out.isEmpty()) {
            var i = 0
            while (i < cleaned.length) {
                var end = minOf(cleaned.length, i + max)
                if (end < cleaned.length) {
                    val sp = cleaned.lastIndexOf(' ', end)
                    if (sp > i + max / 2) end = sp
                }
                out.add(ensureTerminal(cleaned.substring(i, end).trim()))
                i = end
            }
        }
        return out.filter { it.isNotBlank() }
    }

    /** Adds a period when a chunk has no terminal punctuation, so the engine pauses naturally. */
    private fun ensureTerminal(s: String): String {
        val t = s.trim()
        if (t.isEmpty()) return t
        val last = t.last()
        return if (last in ".!?…।॥\"')]" && t.any { it.isLetter() }) t else "$t."
    }

    private fun applyTtsParams() {
        try {
            val engine = tts ?: return
            engine.setPitch(ttsSettings.pitch.coerceIn(0.5f, 2.0f))
            engine.setSpeechRate(ttsSettings.rate.coerceIn(0.5f, 2.0f))
            val wanted = ttsSettings.voiceName
            if (wanted.isNotBlank()) {
                engine.voices?.firstOrNull { it.name == wanted }?.let { v -> engine.voice = v }
            }
        } catch (_: Exception) {}
    }

    private fun startTts(text: String) {
        val chunks = splitTtsChunks(text)
        if (chunks.isEmpty()) { Toast.makeText(this, "No text to read", Toast.LENGTH_SHORT).show(); return }
        if (!requestTtsAudioFocus()) {
            ttsStatus.value = "⏸ TTS paused (audio focus unavailable)"
            ttsActive.value = true
            updateTtsNotification()
            return
        }
        ttsEpoch++
        ttsChunks = chunks
        ttsIndex = 0
        ttsSpeaking = true
        ttsPaused = false
        try { tts?.language = Locale.getDefault() } catch (_: Exception) {}
        applyTtsParams()
        ttsStatus.value = "🔊 Reading ${ttsIndex + 1}/${ttsChunks.size}"
        ttsActive.value = true
        updateTtsNotification()
        speakNextChunk(flush = true)
    }

    private fun speakNextChunk(flush: Boolean = true) {
        val engine = tts ?: return
        if (ttsIndex < 0) ttsIndex = 0
        if (ttsIndex >= ttsChunks.size) {
            ttsSpeaking = false; ttsPaused = false; ttsActive.value = false
            abandonTtsAudioFocus()
            ttsStatus.value = "✅ TTS finished"
            updateTtsNotification()
            return
        }
        val id = "tv_tts_${ttsIndex}_${System.currentTimeMillis()}"
        val params = Bundle()
        val chunk = ttsChunks[ttsIndex]
        applyTtsParams()
        ttsStatus.value = if (ttsPaused) "⏸ TTS paused ${ttsIndex + 1}/${ttsChunks.size}" else "🔊 Reading ${ttsIndex + 1}/${ttsChunks.size}"
        ttsActive.value = true
        updateTtsNotification()
        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val res = engine.speak(chunk, queueMode, params, id)
        if (res == TextToSpeech.ERROR) {
            ttsSpeaking = false; ttsPaused = false; ttsActive.value = false
            abandonTtsAudioFocus()
            ttsStatus.value = "TTS failed on this device"
            updateTtsNotification()
            Toast.makeText(this, "TTS failed on this device", Toast.LENGTH_SHORT).show()
            return
        }
        engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                runOnUiThread {
                    if (!ttsSpeaking || ttsPaused) return@runOnUiThread
                    ttsIndex++
                    if (ttsIndex < ttsChunks.size) {
                        // Short breathing pause between chunks (configurable) for natural pacing.
                        val gap = ttsSettings.sentencePauseMs
                        if (gap >= 80) {
                            val myEpoch = ttsEpoch
                            // Keep ttsSpeaking=true so pause/stop still react during the gap, but
                            // the runnable refuses to fire if a seek/pause/stop bumped the epoch.
                            notifTickHandler.postDelayed({
                                if (myEpoch != ttsEpoch || ttsPaused || ttsIndex >= ttsChunks.size) return@postDelayed
                                speakNextChunk(flush = true)
                            }, gap.toLong())
                        } else speakNextChunk(flush = true)
                    } else {
                        ttsSpeaking = false; ttsPaused = false; ttsActive.value = false
                        abandonTtsAudioFocus()
                        ttsStatus.value = "✅ TTS finished"
                        updateTtsNotification()
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { runOnUiThread { ttsSpeaking = false; ttsPaused = false; ttsActive.value = false; abandonTtsAudioFocus(); ttsStatus.value = "TTS error"; updateTtsNotification() } }
            override fun onError(utteranceId: String?, errorCode: Int) { runOnUiThread { ttsSpeaking = false; ttsPaused = false; ttsActive.value = false; abandonTtsAudioFocus(); ttsStatus.value = "TTS error ($errorCode)"; updateTtsNotification() } }
        })
    }

    private fun pauseTts() {
        if (!ttsSpeaking || ttsPaused) return
        ttsEpoch++
        ttsPaused = true
        ttsSpeaking = false
        try { tts?.stop() } catch (_: Exception) {}
        abandonTtsAudioFocus()
        ttsStatus.value = "⏸ TTS paused ${minOf(ttsIndex + 1, maxOf(1, ttsChunks.size))}/${ttsChunks.size}"
        updateTtsNotification()
    }

    private fun resumeTts() {
        if (ttsChunks.isEmpty()) return
        if (!ttsPaused && ttsSpeaking) return
        if (!requestTtsAudioFocus()) {
            ttsStatus.value = "⏸ TTS paused (audio focus unavailable)"
            updateTtsNotification()
            return
        }
        ttsEpoch++
        ttsPaused = false
        ttsSpeaking = true
        if (ttsIndex >= ttsChunks.size) ttsIndex = maxOf(0, ttsChunks.size - 1)
        ttsStatus.value = "🔊 Reading ${ttsIndex + 1}/${ttsChunks.size}"
        updateTtsNotification()
        speakNextChunk(flush = true)
    }

    private fun ttsBack15s() {
        if (ttsChunks.isEmpty()) return
        ttsEpoch++
        // chunk-based "back a little" (~one chunk ~= short paragraph). Move back 1 chunk.
        ttsIndex = maxOf(0, ttsIndex - 1)
        ttsStatus.value = "⏪ Back to ${ttsIndex + 1}/${ttsChunks.size}"
        if (ttsPaused) { updateTtsNotification(); return }
        val wasSpeaking = ttsSpeaking || ttsActive.value
        ttsSpeaking = true
        ttsPaused = false
        if (wasSpeaking) {
            if (requestTtsAudioFocus()) speakNextChunk(flush = true)
            else { ttsSpeaking = false; ttsPaused = true; ttsStatus.value = "⏸ TTS paused (audio focus unavailable)"; updateTtsNotification() }
        } else updateTtsNotification()
    }

    private fun ttsForward15s() {
        if (ttsChunks.isEmpty()) return
        ttsEpoch++
        ttsIndex = minOf(ttsChunks.size - 1, ttsIndex + 1)
        ttsStatus.value = "⏩ Forward to ${ttsIndex + 1}/${ttsChunks.size}"
        if (ttsPaused) { updateTtsNotification(); return }
        val wasSpeaking = ttsSpeaking || ttsActive.value
        ttsSpeaking = true
        ttsPaused = false
        if (wasSpeaking) {
            if (requestTtsAudioFocus()) speakNextChunk(flush = true)
            else { ttsSpeaking = false; ttsPaused = true; ttsStatus.value = "⏸ TTS paused (audio focus unavailable)"; updateTtsNotification() }
        } else updateTtsNotification()
    }

    private fun stopTts() {
        ttsEpoch++
        ttsSpeaking = false
        ttsPaused = false
        ttsActive.value = false
        try { tts?.stop() } catch (_: Exception) {}
        abandonTtsAudioFocus()
        ttsStatus.value = "⏹ TTS stopped"
        NotificationManagerCompat.from(this).cancel(TTS_NOTIF_ID)
    }

    private fun copyDebugReport() {
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "" }.getOrDefault("")
        val report = VideoRepository(this).exportDebugReport(ver)
        val cm = getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText("Tricklenet TV debug report", report))
        Toast.makeText(this, "Debug report copied. Paste it here.", Toast.LENGTH_SHORT).show()
    }

    private fun seekByMs(deltaMs: Long) {
        val p = player ?: return
        val dur = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (p.currentPosition + deltaMs).coerceIn(0L, dur)
        p.seekTo(target)
        TvLog.add("PLAYER", "seek delta=${deltaMs}ms pos=${p.currentPosition} -> $target dur=${p.duration}")
        updatePlaybackNotification(p.isPlaying)
    }

    private fun createNotifChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(TV_NOTIF_CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tricklenet Planetary TV playback controls"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(ch)
            val ttsCh = NotificationChannel(TTS_NOTIF_CHANNEL, "TTS Read Aloud", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Transcript read-aloud controls"
                setShowBadge(false)
            }
            nm?.createNotificationChannel(ttsCh)
        }
    }

    private fun updateTtsNotification() {
        val openIntent = Intent(this, HomeActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val openPi = PendingIntent.getActivity(this, 20, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun bcast(action: String, req: Int): PendingIntent = PendingIntent.getBroadcast(this, req, Intent(action).setPackage(packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pauseResume = bcast(TTS_ACTION_PAUSE_RESUME, 21)
        val stop = bcast(TTS_ACTION_STOP, 22)
        val back = bcast(TTS_ACTION_BACK, 23)
        val fwd = bcast(TTS_ACTION_FORWARD, 24)
        val pauseLabel = if (ttsPaused) "Resume" else "Pause"
        val pauseIcon = if (ttsPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
        val body = if (ttsChunks.isEmpty()) "No transcript loaded" else "Chunk ${minOf(ttsIndex + 1, ttsChunks.size)}/${ttsChunks.size} • ${ttsStatus.value}"
        val notif = NotificationCompat.Builder(this, TTS_NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("🔊 Tricklenet TTS")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .setOngoing(ttsSpeaking || ttsPaused)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_rew, "Back", back)
            .addAction(pauseIcon, pauseLabel, pauseResume)
            .addAction(android.R.drawable.ic_media_ff, "Forward", fwd)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stop)
            .build()
        try { NotificationManagerCompat.from(this).notify(TTS_NOTIF_ID, notif) } catch (_: SecurityException) {}
    }

    /**
     * Playback notifications are owned by Media3's MediaNotificationManager inside
     * [PlaybackService] (MediaSessionService + DefaultMediaNotificationProvider).
     * Legacy notification broadcasts are no longer emitted; TTS keeps its own notification.
     */
    private fun updatePlaybackNotification(@Suppress("UNUSED_PARAMETER") isPlaying: Boolean) = Unit


    override fun onDestroy() {
        notifTickHandler.removeCallbacks(notifTick)
        playerListener?.let { l -> runCatching { player?.removeListener(l) } }
        playerListener = null
        playJob?.cancel()
        try { unregisterReceiver(notifActionReceiver) } catch (_: Exception) {}
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        abandonTtsAudioFocus()
        try { NotificationManagerCompat.from(this).cancel(TV_NOTIF_ID) } catch (_: Exception) {}
        // Player lives in PlaybackService: do NOT release it here, so lockscreen controls survive.
        // If the service already died, this drops the last reference to the shared player.
        PlaybackService.detachActivity()
        super.onDestroy()
    }
}

private fun openInVlc(context: android.content.Context, url: String): Boolean {
    val uri = android.net.Uri.parse(url)
    for (pkg in listOf("org.videolan.vlc", "org.videolan.vlc.debug")) {
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setPackage(pkg)
                setDataAndTypeAndNormalize(uri, "video/*")
                putExtra("title", "Tricklenet Planetary TV")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Exception) {}
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setPackage(pkg)
                data = uri
                putExtra("title", "Tricklenet Planetary TV")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Exception) {}
    }
    return try {
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Open stream with").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) { false }
}
