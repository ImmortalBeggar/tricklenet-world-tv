# Tricklenet World TV — CODEBASE_BUNDLE.md

Single plain-text review bundle for `com.tricklenet.tv` (snapshot; current release v1.0.34, versionCode 34 — see repository source for latest per-file sources).

Purpose: let an external AI reviewer read the directory tree, AndroidManifest.xml, build configuration, and the complete source of the Cruise mode player, TTS controller, web search classifier, and UI screens without cloning the repo.

Note: the UI is written entirely in Jetpack Compose, so there are no `app/src/main/res/layout/*.xml` files. Full sources of all modules (data, companion, service, player, ui) live directly on the `master` and `main` branches.

---

## Directory tree (tracked source files)

```text

.
├── app/
    ├── src/
        ├── main/
            ├── java/
                ├── com/
                    ├── tricklenet/
                        ├── tv/
                            ├── companion/
                                CompanionDownloader.kt
                                CompanionProtocol.kt
                                CompanionTranscoder.kt
                                HttpMediaDataSource.kt
                                TsMuxer.kt
                            ├── data/
                                DownloadManager.kt
                                LibraryRepository.kt
                                MediaChunkCache.kt
                                MediaDownloader.kt
                                PeerVideoDataSource.kt
                                VideoRepository.kt
                            ├── player/
                                PlaybackService.kt
                            ├── service/
                                CompanionService.kt
                            ├── ui/
                                CompanionScreen.kt
                                CruiseScreen.kt
                                DownloadsTab.kt
                                HomeActivity.kt
            ├── res/
                ├── drawable/
                    ic_launcher_background.xml
                    ic_launcher_foreground.xml
                    ic_tv.xml
                ├── mipmap-anydpi-v26/
                    ic_launcher.xml
                    ic_launcher_round.xml
                ├── mipmap-hdpi/
                    ic_launcher.png
                    ic_launcher_round.png
                ├── mipmap-mdpi/
                    ic_launcher.png
                    ic_launcher_round.png
                ├── mipmap-xhdpi/
                    ic_launcher.png
                    ic_launcher_round.png
                ├── mipmap-xxhdpi/
                    ic_launcher.png
                    ic_launcher_foreground.png
                    ic_launcher_round.png
                ├── mipmap-xxxhdpi/
                    ic_launcher.png
                    ic_launcher_round.png
                ├── values/
                    ic_launcher_colors.xml
                    strings.xml
                    themes.xml
                ├── xml/
                    network_security_config.xml
            AndroidManifest.xml
    build.gradle.kts
    proguard-rules.pro
├── gradle/
    ├── wrapper/
        gradle-wrapper.jar
        gradle-wrapper.properties
    libs.versions.toml
├── video/
    build.gradle.kts
.gitignore
LICENSE
README.md
build.gradle.kts
gradle.properties
gradlew
gradlew.bat
settings.gradle.kts

```

---

## app/src/main/AndroidManifest.xml

File: `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <application
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.TricklenetTV"
        android:usesCleartextTraffic="true"
        android:networkSecurityConfig="@xml/network_security_config">
        <activity
            android:name=".ui.HomeActivity"
            android:exported="true"
            android:launchMode="singleTop"
            android:supportsPictureInPicture="true"
            android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".service.CompanionService"
            android:exported="false"
            android:foregroundServiceType="mediaPlayback" />
    </application>

</manifest>
```

---

## app/build.gradle.kts

File: `app/build.gradle.kts`

```xml
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

import java.util.Properties

val keystoreProperties = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.tricklenet.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tricklenet.tv"
        minSdk = 26
        targetSdk = 37
        versionCode = 31
        versionName = "1.0.31-debug"
    }

    signingConfigs {
        create("release") {
            val store = keystoreProperties.getProperty("storeFile")
            if (!store.isNullOrBlank()) {
                storeFile = rootProject.file(store)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val store = keystoreProperties.getProperty("storeFile")
            signingConfig = if (!store.isNullOrBlank()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
```

---

## build.gradle.kts

File: `build.gradle.kts`

```xml
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
```

---

## settings.gradle.kts

File: `settings.gradle.kts`

```xml
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "TricklenetInternetTV"
include(":app")
```

---

## gradle/libs.versions.toml

File: `gradle/libs.versions.toml`

```toml
[versions]
agp = "9.5.1"
kotlin = "2.4.21"
composeBom = "2026.09.00"
activityCompose = "1.13.0"
coreKtx = "1.19.1"
lifecycle = "2.11.0"
datastore = "1.1.1"
coroutines = "1.9.0"
okhttp = "4.12.0"
media3 = "1.6.0"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
media3-exoplayer = { group = "androidx.media3", name = "media3-exoplayer", version.ref = "media3" }
media3-exoplayer-hls = { group = "androidx.media3", name = "media3-exoplayer-hls", version.ref = "media3" }
media3-session = { group = "androidx.media3", name = "media3-session", version.ref = "media3" }
media3-ui = { group = "androidx.media3", name = "media3-ui", version.ref = "media3" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
```

---

## Cruise mode player

### File: `app/src/main/java/com/tricklenet/tv/ui/CruiseScreen.kt`

```kotlin
package com.tricklenet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tricklenet.tv.data.VideoItem
import kotlinx.coroutines.delay

/**
 * 🎢 Cruise mode — a doom-scroll-style vertical flow adapted for 10–20 kbps links.
 * Data-safe rules baked in:
 *  - only the settled page mounts a PlayerView; neighbours never touch the shared player
 *  - always plays the lowest resolution (144p / audio-only as configured)
 *  - stops automatically when you leave the screen; session item cap to bound data use
 *  - auto-advance to the next item only after the current one finishes playing
 */
@Composable
fun CruiseScreen(
    items: List<VideoItem>,
    exo: ExoPlayer,
    playerStatus: String,
    isPlaying: Boolean,
    progress: Float,
    startIndex: Int,
    /** Incremented by the player when the current video finished -> auto-advance to the next. */
    advanceTick: Int,
    onPlayIndex: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onExit: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    var cancelledAdvance by remember { mutableIntStateOf(-1) }
    var showAdvanceBanner by remember { mutableStateOf(false) }
    // Play when a page settles (and not while the user is mid-swipe).
    LaunchedEffect(pagerState.settledPage) {
        showAdvanceBanner = false
        if (items.isNotEmpty()) onPlayIndex(pagerState.settledPage)
    }
    // Show a dismissible 2-second countdown banner before auto-advancing (no prefetch).
    LaunchedEffect(advanceTick, cancelledAdvance) {
        if (advanceTick <= 0 || cancelledAdvance == advanceTick) return@LaunchedEffect
        showAdvanceBanner = true
        delay(2_000)
        if (pagerState.currentPage + 1 < items.size) {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
        }
        showAdvanceBanner = false
    }
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050A12))) {
        VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 0) { page ->
            val item = items[page]
            val isSettled = page == pagerState.settledPage
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎢 Cruise", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF7DD3FC), modifier = Modifier.weight(1f))
                    Text("${page + 1}/${items.size}", fontSize = 12.sp, color = Color(0xFF9FB0C9))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "✖ Exit",
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1E293B))
                            .clickable { onExit() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color.Black), shape = RoundedCornerShape(14.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .background(Color.Black)
                            .then(if (isSettled) Modifier.clickable { onTogglePlayPause() } else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSettled) {
                            AndroidView(
                                factory = { c ->
                                    PlayerView(c).apply {
                                        this.player = exo
                                        useController = true
                                        keepScreenOn = true
                                    }
                                },
                                update = { it.player = exo },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!isPlaying) {
                                Text(
                                    "▶️",
                                    fontSize = 40.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(Color(0x990B1322))
                                        .padding(horizontal = 18.dp, vertical = 8.dp)
                                )
                            }
                        } else {
                            // Neighbour / off-screen page: no PlayerView, no data fetch, just a dark placeholder.
                            Text("▶", fontSize = 34.sp, color = Color(0xFF334155))
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { if (isSettled) progress.coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = Color(0xFF86EFAC),
                    trackColor = Color(0xFF1E293B)
                )
                if (showAdvanceBanner && isSettled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E3A5F))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⏭ Next video in 2s…", fontSize = 12.sp, color = Color(0xFF9BE7A8), modifier = Modifier.weight(1f))
                        Text(
                            "(Cancel)",
                            fontSize = 12.sp,
                            color = Color(0xFFFFD38A),
                            modifier = Modifier.clickable { cancelledAdvance = advanceTick; showAdvanceBanner = false }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (isPlaying) "● Playing" else "● Paused / loading",
                        fontSize = 12.sp,
                        color = if (isPlaying) Color(0xFF86EFAC) else Color(0xFFFFD38A)
                    )
                    Text("• 144p / lowest data • tap video to play / pause", fontSize = 12.sp, color = Color(0xFF9FB0C9))
                }
                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(item.uploader, item.duration, item.views, item.published).filter { it.isNotBlank() }.joinToString("  •  "),
                    fontSize = 12.sp, color = Color(0xFF9FB0C9)
                )
                if (playerStatus.isNotBlank()) {
                    Text(playerStatus.take(160), fontSize = 12.sp, color = Color(0xFF9BE7A8), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.weight(1f))
                Text("⬆️ Swipe up for the next video  •  only the current item is loaded (no prefetch).\nAuto-advances when a video finishes. Exit anytime to stop data use.", fontSize = 11.sp, color = Color(0xFF64748B))
            }
        }
    }
}

/** Parses "m:ss" / "h:mm:ss" duration text into seconds; -1 if unknown. */
fun parseDurationSeconds(text: String): Int {
    val parts = text.trim().split(':').mapNotNull { it.toIntOrNull() }
    return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> -1
    }
}
```

### File: `app/src/main/java/com/tricklenet/tv/player/PlaybackService.kt`

```kotlin
package com.tricklenet.tv.player

import android.app.Service
import android.content.Intent
import android.os.IBinder

class PlaybackService : Service() {
    private var exoPlayer = null

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()
    }
}
```

---

## UI screens (Jetpack Compose — includes TTS controller, Cruise wiring, web search UI, Settings/Help/Downloads/Library)

### File: `app/src/main/java/com/tricklenet/tv/ui/HomeActivity.kt`

```kotlin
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.tricklenet.tv.service.CompanionService
import kotlinx.coroutines.Dispatchers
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
    private val isFullscreenState = mutableStateOf(false)
    private val fullscreenFillState = mutableStateOf(false)
    private val cruiseProgress = mutableFloatStateOf(0f)
    private val videoWidthState = mutableIntStateOf(0)
    private val videoHeightState = mutableIntStateOf(0)
    private var playbackFailed = false
    private var autoRetryCount = 0
    private var nowTitle: String = "Tricklenet World TV"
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
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(repo.mediaDataSourceFactory()))
            .build()
        exo.setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK)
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
        if (Build.VERSION.SDK_INT >= 33) {
            try { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101) } catch (_: Exception) {}
        }
        val filter = IntentFilter().apply {
            addAction(TV_ACTION_PLAY_PAUSE); addAction(TV_ACTION_STOP)
            addAction(TV_ACTION_BACK_15); addAction(TV_ACTION_FORWARD_15)
            addAction(TTS_ACTION_PAUSE_RESUME); addAction(TTS_ACTION_STOP); addAction(TTS_ACTION_BACK); addAction(TTS_ACTION_FORWARD)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(notifActionReceiver, filter, RECEIVER_NOT_EXPORTED) else registerReceiver(notifActionReceiver, filter)
        exo.addListener(object : Player.Listener {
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
                                val v = fresh.videoUrl
                                val a = fresh.audioUrl
                                val src: MediaSource = when {
                                    !fresh.audioOnly && fresh.isMerged && v != null && a != null ->
                                        MergingMediaSource(
                                            ProgressiveMediaSource.Factory(r.mediaDataSourceFactory()).createMediaSource(MediaItem.fromUri(Uri.parse(v))),
                                            ProgressiveMediaSource.Factory(r.mediaDataSourceFactory()).createMediaSource(MediaItem.fromUri(Uri.parse(a)))
                                        )
                                    fresh.primaryUrl != null ->
                                        ProgressiveMediaSource.Factory(r.mediaDataSourceFactory()).createMediaSource(MediaItem.fromUri(Uri.parse(fresh.primaryUrl)))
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
            override fun onPlaybackStateChanged(state: Int) {
                if (!playbackFailed) playerStatus.value = when (state) {
                    Player.STATE_BUFFERING -> "Buffering..."
                    Player.STATE_READY -> if (exo.isPlaying) "Playing" else "Paused / Ready"
                    Player.STATE_ENDED -> {
                        cruiseProgress.floatValue = 0f
                        if (cruiseActiveState.value) {
                            cruiseAdvanceState.value++
                            "🎢 Cruise: next video…"
                        } else "Playback finished"
                    }
                    else -> "Player idle"
                }
                updatePlaybackNotification(exo.isPlaying)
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
        })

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
            val cruiseActive by cruiseActiveState
            val cruiseAdvance by cruiseAdvanceState

            fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

            fun buildSource(url: String): MediaSource =
                ProgressiveMediaSource.Factory(repo.mediaDataSourceFactory())
                    .createMediaSource(MediaItem.fromUri(Uri.parse(url)))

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
                exo.setMediaSource(source)
                exo.prepare()
                exo.playWhenReady = true
                exo.playbackParameters = androidx.media3.common.PlaybackParameters(profile.speed)
            }

            fun playItem(item: VideoItem) {
                scope.launch {
                    loading = true
                    playerStatus.value = ""
                    playbackFailed = false
                    this@HomeActivity.autoRetryCount = 0
                    status = "Resolving streams..."
                    nowPlaying = item
                    showPlayer = true
                    if (!cruiseActiveState.value) tab = Tab.HOME
                    try {
                        val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                        // Companion mode: never resolve/fetch normal-quality streams on this phone.
                        // The friend's server fetches the lowest source and sends a tiny MPEG-TS stream.
                        if (mode == PlaybackMode.COMPANION) {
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
                            status = "Could not resolve stream. Details: ${repo.resolveDiagnostics()}"
                            toast("Could not resolve stream - see details above")
                            loading = false
                            return@launch
                        }
                        val profile = if (cruiseActiveState.value) {
                            // Cruise is a low-data mode: always cap at 144p and skip frames.
                            repo.currentProfile().copy(resolution = ResolutionMode.P144, frameSkip = FrameSkip.EVERY_2ND)
                        } else repo.currentProfile()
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
                        val msg = e.message ?: "unknown error"
                        TvLog.add("PLAY", "exception ${e.javaClass.simpleName}: ${msg.take(160)}")
                        // One automatic retry for transient/stale-URL 403s (YouTube direct mode only).
                        val canRetry = msg.contains("403") && (item.url.contains("youtube.com/watch") || item.url.startsWith("/") || repo.extractVideoId(item.url) != null)
                        if (canRetry) {
                            status = "Got 403, refreshing stream URL once..."
                            TvLog.add("PLAY", "retrying resolve after 403")
                            try {
                                val vid = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                                val profile2 = if (cruiseActiveState.value) repo.currentProfile().copy(resolution = ResolutionMode.P144, frameSkip = FrameSkip.EVERY_2ND) else repo.currentProfile()
                                val info2 = repo.fetchStreams(vid)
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
                                TvLog.add("PLAY", "retry exception ${e2.javaClass.simpleName}: ${e2.message?.take(120)}")
                                status = "Play failed: $msg (retry: ${e2.message?.take(80)})"
                                toast(status)
                            }
                        } else {
                            status = "Play failed: $msg"
                            toast(status)
                        }
                    } finally {
                        loading = false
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
                scope.launch {
                    loading = true
                    status = "Searching web for playable video/audio links..."
                    try {
                        val res = repo.searchWebVideoLinks(raw)
                        results = res.playable
                        webPages = res.pages
                        webNote = res.message
                        status = res.message
                        if (res.playable.isEmpty()) toast(res.message)
                    } catch (e: Exception) {
                        status = "Web search failed: ${e.message?.take(120)}"
                        toast(status)
                    } finally { loading = false }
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
                scope.launch {
                    loading = true
                    status = "Searching..."
                    try {
                        val r = repo.search(qq, searchMode, searchAge)
                        results = r
                        webPages = emptyList()
                        webNote = ""
                        repo.addSearchHistory(qq, searchMode)
                        status = if (r.isEmpty()) "No results. Try another query or mode." else "Found ${r.size} results${if (searchAge != AgeFilter.ANY) " (${searchAge.label})" else ""}."
                        if (r.isEmpty()) toast(status)
                    } catch (e: Exception) {
                        status = "Search failed: ${e.message}"
                        toast(status)
                    } finally {
                        loading = false
                    }
                }
            }

            fun startDownload() {
                val initialPlan = lastPlayable ?: run { toast("Play a video first, then download the same stream."); return }
                val item = nowPlaying ?: run { toast("Play a video first, then download."); return }
                val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                val tier = if (initialPlan.audioOnly) "audio" else initialPlan.label.ifBlank { "video" }
                val job = dl.enqueue(id, streamTitle.ifBlank { item.title }, initialPlan, tier)
                if (job == null) { toast("No playable stream to download"); return }
                toast("📥 Added to Library → Active • reuses playback cache")
                status = "📥 Download queued — see Library → ⬇️ Active for pause / resume."
                tab = Tab.LIBRARY
                librarySection = "active"
                fullDownloadManager = false
                cacheSize = repo.chunkCache.sizeBytes()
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
                    CruiseScreen(
                        items = cruiseItems,
                        exo = exo,
                        playerStatus = playerStatus.value,
                        isPlaying = isPlayingState.value,
                        progress = cruiseProgressValue,
                        startIndex = cruiseStart,
                        advanceTick = cruiseAdvance,
                        onPlayIndex = { idx ->
                            val it = cruiseItems.getOrNull(idx)
                            if (it != null && (nowPlaying?.id != it.id || exo.playbackState == Player.STATE_IDLE || exo.playbackState == Player.STATE_ENDED)) {
                                cruiseProgress.floatValue = 0f
                                playItem(it)
                            }
                        },
                        onTogglePlayPause = {
                            if (exo.isPlaying) exo.pause() else if (exo.playbackState != Player.STATE_IDLE) exo.play()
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
                                    Text("Tricklenet World TV 🌍💦📺", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text("2G-friendly YouTube/Video • series: Tricklenet", fontSize = 11.sp, color = Color(0xFF9FB0C9))
                                }
                            },
                            actions = {
                                val dataSaverLabel = when {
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

                        when (tab) {
                            Tab.HOME -> HomeTab(
                                showPlayer = showPlayer,
                                exo = exo,
                                playerPlaying = isPlayingState.value,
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
                                        transcriptText = repo.fetchTranscript(id, track)
                                        transcriptLoading = false
                                        status = if (transcriptText.startsWith("(")) "Transcript not available" else "Transcript loaded (${transcriptText.length} chars)"
                                    }
                                },
                                ttsStatus = ttsStatus.value,
                                ttsPaused = ttsPaused,
                                ttsActive = ttsActive.value,
                                onReadAloud = {
                                    val text = transcriptText.ifBlank { streamDesc }
                                    if (text.isBlank()) { toast("No transcript/description to read") }
                                    else { startTts(text); toast("🔊 Reading via phone TTS (offline engine)") }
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
                                downloadBusy = downloadBusy,
                                downloadProgress = downloadProgress,
                                onDownload = { startDownload() },
                                lastResolvedUrl = lastResolvedUrl,
                                repo = repo,
                                recents = recents,
                                onPlay = { playItem(it) },
                                onStartCruise = { startCruise() }
                            )
                            Tab.SEARCH -> SearchTab(
                                query = query,
                                onQuery = { query = it },
                                searchMode = searchMode,
                                onMode = { searchMode = it },
                                searchAge = searchAge,
                                onAge = { searchAge = it },
                                onSearch = { doSearch() },
                                onWebSearch = { doWebSearch() },
                                results = results,
                                webPages = webPages,
                                webNote = webNote,
                                history = history,
                                onHistoryClick = { query = it.query; searchMode = it.mode; doSearch(it.query) },
                                onClearHistory = { scope.launch { repo.clearHistory(); toast("History cleared") } },
                                onPlay = { playItem(it) },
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
    showPlayer: Boolean,
    exo: ExoPlayer,
    playerPlaying: Boolean,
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
    downloadBusy: Boolean,
    downloadProgress: String,
    onDownload: () -> Unit,
    lastResolvedUrl: String,
    repo: VideoRepository,
    recents: List<VideoItem>,
    onPlay: (VideoItem) -> Unit,
    onStartCruise: () -> Unit,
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
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Now Playing", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF7DD3FC), modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onStartCruise, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                    Text("🎢 Cruise", fontSize = 12.sp)
                }
            }
            Text("Cruise = reels-style swipe flow using the lowest data, one video at a time (no prefetch).", fontSize = 10.sp, color = Color(0xFF64748B))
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
                                modifier = Modifier.fillMaxSize()
                            )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = {}, label = { Text(if (playerPlaying) "● Playing" else "● Paused/Ready") })
                        AssistChip(onClick = {}, label = { Text(if (audioOnly) "Audio-only" else "Video") })
                    }
                    PlaybackSeekBar(exo = exo, showPlayer = showPlayer)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { val d = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE; exo.seekTo((exo.currentPosition - 15_000L).coerceIn(0L, d)) }, enabled = showPlayer, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) { Text("-15s") }
                        Button(
                            onClick = { if (exo.isPlaying) exo.pause() else exo.play() },
                            enabled = showPlayer,
                            modifier = Modifier.weight(1.1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (playerPlaying) Color(0xFF1D4ED8) else Color(0xFF2563EB))
                        ) {
                            Icon(if (playerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (playerPlaying) "Pause" else "Play", maxLines = 1)
                        }
                        OutlinedButton(onClick = { val d = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE; exo.seekTo((exo.currentPosition + 15_000L).coerceIn(0L, d)) }, enabled = showPlayer, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) { Text("+15s") }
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
                            onClick = onOpenExternal,
                            enabled = nowPlaying != null,
                            modifier = Modifier.weight(1f),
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
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF166534))
                    ) {
                        Text(if (downloadBusy) "⏳ Downloading…" else "⬇️ Download this video to Library (offline)")
                    }
                    if (downloadProgress.isNotBlank()) {
                        Text(downloadProgress, fontSize = 11.sp, color = Color(0xFF9BE7A8))
                    }
                    Text("Tip: Download saves the same stream you are playing (after Play). Saved files appear in Library → Downloads and re-play offline with no data.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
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
            items(recents.take(10), key = { it.id + it.url }) { item ->
                VideoRow(item = item, onPlay = { onPlay(item) })
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun VideoRow(item: VideoItem, onPlay: () -> Unit) {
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
            val activeDlCount = dlJobs.count { it.status == DlStatus.RUNNING || it.status == DlStatus.QUEUED }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = section == "downloads", onClick = { onSection("downloads") }, label = { Text("⬇️ Downloads (${items.size})") })
                FilterChip(selected = section == "active", onClick = { onSection("active") }, label = { Text("⬇️ Active ($activeDlCount)") })
                FilterChip(selected = section == "watched", onClick = { onSection("watched") }, label = { Text("👀 Watching (${watched.size})") })
            }
        }
        if (section == "active") {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Downloads queue • ♻️ cache ${formatBytes(cacheSize)}", fontSize = 12.sp, color = Color(0xFF9BE7A8), modifier = Modifier.weight(1f))
                    TextButton(onClick = onOpenDownloads) { Text("📥 Full manager") }
                    TextButton(onClick = onClearCache) { Text("🧹 Cache") }
                }
            }
            if (dlJobs.isEmpty()) {
                item { Text("No active downloads. Play a video, then tap “⬇️ Download this video to Library” on the Home tab.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                items(dlJobs, key = { it.key }) { j ->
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
                item { Text("No downloads yet. Play a video, then tap “⬇️ Download this video to Library” on the Home tab (or Save a Companion stream from the Companion tab).", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                items(items, key = { it.id }) { d ->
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
                items(watched, key = { it.id + it.url }) { v ->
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
private fun PlaybackSeekBar(exo: ExoPlayer, showPlayer: Boolean) {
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
    onSearch: () -> Unit,
    onWebSearch: () -> Unit,
    results: List<VideoItem>,
    webPages: List<VideoItem>,
    webNote: String,
    history: List<SearchEntry>,
    onHistoryClick: (SearchEntry) -> Unit,
    onClearHistory: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    onOpenPage: (String) -> Unit,
    onStartCruise: () -> Unit,
) {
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
                label = { Text("Search / URL") }, placeholder = { Text(searchMode.hint) }, singleLine = true
            )
        }
        item {
            Button(onClick = onSearch, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, null); Spacer(Modifier.width(6.dp)); Text("▶ Search (YouTube/URL)")
            }
        }
        item {
            OutlinedButton(onClick = onWebSearch, modifier = Modifier.fillMaxWidth()) {
                Text("🌐 Find non-YouTube video links (web)")
            }
        }
        item {
            OutlinedButton(onClick = onStartCruise, modifier = Modifier.fillMaxWidth()) {
                Text("🎢 Cruise (reels-style, lowest data — uses results or recent searches)")
            }
        }
        item {
            Text("Web search separates real video/audio files and YouTube links (playable) from ordinary webpages (browser only). Webpages are never sent to the player.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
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
        item { Text("Results", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        if (results.isEmpty()) {
            item { Text("No results yet.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
        } else {
            items(results, key = { it.id + it.url }) { item -> VideoRow(item, onPlay = { onPlay(item) }) }
        }
        if (webPages.isNotEmpty()) {
            item { Text("🌐 Webpages (browser only, not playable here)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF9FB0C9)) }
            items(webPages, key = { "page:" + it.id }) { page ->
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
                listOf("Normal", "2G", "Tricklenet 💦").forEach { p ->
                    FilterChip(selected = preset == p, onClick = { onApplyPreset(p) }, label = { Text(p) })
                }
            }
            Text("2G is default. Tricklenet 💦 = max data saving (audio/unicode/skip).", fontSize = 11.sp, color = Color(0xFF9FB0C9))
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
            item { SectionCard("gshell routing wizard (newbie-friendly)") {
                Text("1) Install Termux + gshell/tnet on a relay device (or this phone).", fontSize = 12.sp)
                Text("2) Make sure the node can fetch YouTube (run tnet on the node).", fontSize = 12.sp)
                Text("3) Start a simple relay endpoint that accepts ?url=... (your tnet/gshell node).", fontSize = 12.sp)
                Text("4) Paste relay base URL below. The app will send requested media URL + low-data options.", fontSize = 12.sp)
                OutlinedTextField(value = relayText, onValueChange = { relayText = it }, label = { Text("Relay base URL (e.g. http://100.x.x.x:8080, omit /fetch)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { onRelayUrl(relayText) }) { Text("Save relay URL") }
                Text("Tip: use Tailscale/gshell address. Leave blank to fall back to direct.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
            } }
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
            Text("Tap a result. The app picks the smallest stream for your preset. “⬇️ Download” in the player saves the exact stream you are playing to Library so you can watch again offline.")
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
            Text("📚 Library → Downloads lists saved files (size, date, Play offline, Delete). 👀 Watching remembers videos you played so you can re-open them without searching again.")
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
        item { Text("About Tricklenet World TV 🌍💦📺", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF7DD3FC)) }
        item { SectionCard("Version") {
            Text("Version $versionName  (build $versionCode)", fontWeight = FontWeight.SemiBold)
            Text("Package: com.tricklenet.tv • Series: Tricklenet", fontSize = 12.sp, color = Color(0xFF9FB0C9))
        } }
        item { SectionCard("Fixed in this version (1.0.31)") {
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
    /** Cruise (reels-style) mode: low-data-only browsing state shared with the player listener. */
    private val cruiseActiveState = mutableStateOf(false)
    private val cruiseAdvanceState = mutableIntStateOf(0)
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
                description = "Tricklenet World TV playback controls"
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

    private fun updatePlaybackNotification(isPlaying: Boolean) {
        val openIntent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(this, 10, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val playPauseIntent = Intent(TV_ACTION_PLAY_PAUSE).setPackage(packageName)
        val stopIntent = Intent(TV_ACTION_STOP).setPackage(packageName)
        val playPausePi = PendingIntent.getBroadcast(this, 11, playPauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopPi = PendingIntent.getBroadcast(this, 12, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val actionIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val backIntent = Intent(TV_ACTION_BACK_15).setPackage(packageName)
        val backPi = PendingIntent.getBroadcast(this, 6, backIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val fwdIntent = Intent(TV_ACTION_FORWARD_15).setPackage(packageName)
        val fwdPi = PendingIntent.getBroadcast(this, 7, fwdIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val actionText = if (isPlaying) "Pause" else "Play"
        val pos = player?.currentPosition ?: 0L
        val dur = player?.duration?.takeIf { it > 0 } ?: -1L
        val progressText = if (dur > 0) "${formatMs(pos)} / ${formatMs(dur)}" else formatMs(pos)
        val notif = NotificationCompat.Builder(this, TV_NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(nowTitle.ifBlank { "Tricklenet World TV" })
            .setContentText((nowDetail.ifBlank { if (isPlaying) "Playing" else "Paused" }) + " • " + progressText)
            .setSubText(playerStatus.value.take(60))
            .setContentIntent(openPi)
            .setOngoing(isPlaying)
            .addAction(android.R.drawable.ic_media_rew, "-15s", backPi)
            .addAction(actionIcon, actionText, playPausePi)
            .addAction(android.R.drawable.ic_media_ff, "+15s", fwdPi)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPi)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        try { NotificationManagerCompat.from(this).notify(TV_NOTIF_ID, notif) } catch (_: SecurityException) {}
    }


    override fun onDestroy() {
        notifTickHandler.removeCallbacks(notifTick)
        try { unregisterReceiver(notifActionReceiver) } catch (_: Exception) {}
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        abandonTtsAudioFocus()
        try { NotificationManagerCompat.from(this).cancel(TV_NOTIF_ID) } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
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
                putExtra("title", "Tricklenet World TV")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Exception) {}
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setPackage(pkg)
                data = uri
                putExtra("title", "Tricklenet World TV")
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
```

### File: `app/src/main/java/com/tricklenet/tv/ui/DownloadsTab.kt`

```kotlin
package com.tricklenet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tricklenet.tv.data.DlStatus
import com.tricklenet.tv.data.DownloadJob
import com.tricklenet.tv.data.LibraryItem

@Composable
internal fun DownloadsTab(
    jobs: List<DownloadJob>,
    saved: List<LibraryItem>,
    cacheSize: Long,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onPlayPart: (DownloadJob) -> Unit,
    onPlaySaved: (LibraryItem) -> Unit,
    onDeleteSaved: (LibraryItem) -> Unit,
    onClearCache: () -> Unit,
) {
    val active = jobs.filter { it.status != DlStatus.DONE && it.status != DlStatus.CANCELLED }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220)),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DlSectionCard("📥 Currently downloading") {
                Text(
                    "Reuses bytes already buffered during playback — no double download. " +
                        "One transfer at a time to protect your 10–20 kbps link.",
                    fontSize = 12.sp, color = Color(0xFF9FB0C9),
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💾 Playback cache: ${dlFormatBytes(cacheSize)}", fontSize = 12.sp, color = Color(0xFF86EFAC))
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onClearCache) { Text("🧹 Clear cache", fontSize = 11.sp) }
                }
                if (active.isEmpty()) {
                    Text("No active downloads. Play a video, then tap ⬇️ Download in the player.",
                        fontSize = 12.sp, color = Color(0xFF9FB0C9), modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        items(active, key = { it.key }) { job ->
            DlSectionCard(job.title.ifBlank { "Video ${job.videoId}" }) {
                val badge = when (job.status) {
                    DlStatus.RUNNING -> "⬇️ Downloading"
                    DlStatus.QUEUED -> "⏳ Queued"
                    DlStatus.PAUSED -> "⏸ Paused"
                    DlStatus.ERROR -> "⚠️ Failed"
                    else -> job.status.label
                }
                Text("$badge • ${job.tierLabel}", fontSize = 11.sp,
                    color = if (job.status == DlStatus.ERROR) Color(0xFFFFB4A2) else Color(0xFF7DD3FC))
                Spacer(Modifier.height(4.dp))
                if (job.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { job.progress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFF86EFAC),
                        trackColor = Color(0xFF24324B),
                    )
                    Spacer(Modifier.height(4.dp))
                }
                val cachedNote = if (job.cachedBytes > 0L) " • ♻️ ${dlFormatBytes(job.cachedBytes)} from cache" else ""
                Text("${dlFormatBytes(job.bytes)} / ${if (job.totalBytes > 0L) dlFormatBytes(job.totalBytes) else "?"}$cachedNote",
                    fontSize = 11.sp, color = Color(0xFF9FB0C9))
                if (job.error.isNotBlank()) {
                    Text("⚠️ ${job.error}", fontSize = 11.sp, color = Color(0xFFFFB4A2), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                val hasParts = job.playableParts.isNotEmpty()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (job.status) {
                        DlStatus.RUNNING, DlStatus.QUEUED -> {
                            DlActionPill("⏸ Pause") { onPause(job.key) }
                            DlActionPill("✖️ Cancel") { onCancel(job.key) }
                        }
                        DlStatus.PAUSED -> {
                            DlActionPill("▶️ Resume") { onResume(job.key) }
                            if (hasParts) DlActionPill("📺 Play partial") { onPlayPart(job) }
                            DlActionPill("✖️ Cancel") { onCancel(job.key) }
                        }
                        DlStatus.ERROR -> {
                            DlActionPill("🔄 Retry") { onRetry(job.key) }
                            if (hasParts) DlActionPill("📺 Play partial") { onPlayPart(job) }
                            DlActionPill("✖️ Remove") { onDismiss(job.key) }
                        }
                        else -> {}
                    }
                }
            }
        }
        item {
            DlSectionCard("📚 Saved downloads (offline, no re-download)") {
                if (saved.isEmpty()) {
                    Text("Nothing saved yet. Downloads appear here when finished.",
                        fontSize = 12.sp, color = Color(0xFF9FB0C9))
                } else {
                    Text("Total: ${dlFormatBytes(saved.sumOf { it.sizeBytes })} • ${saved.size} file(s)",
                        fontSize = 12.sp, color = Color(0xFF86EFAC))
                }
            }
        }
        items(saved, key = { it.id }) { item ->
            DlSectionCard(item.title) {
                Text("${if (item.isAudio) "🎧 Audio" else "📺 Video"} • ${item.tier} • ${dlFormatBytes(item.sizeBytes)}",
                    fontSize = 11.sp, color = Color(0xFF9FB0C9))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DlActionPill("▶️ Play offline") { onPlaySaved(item) }
                    DlActionPill("🗑 Delete") { onDeleteSaved(item) }
                }
            }
        }
    }
}

@Composable
private fun DlActionPill(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Text(text, fontSize = 12.sp)
    }
}

@Composable
private fun DlSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E)), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Color(0xFFE6EDF7))
            content()
        }
    }
}

private fun dlFormatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> "%.2f GB".format(b / 1_000_000_000.0)
    b >= 1_000_000 -> "%.1f MB".format(b / 1_000_000.0)
    b >= 1_000 -> "%.1f KB".format(b / 1_000.0)
    else -> "$b B"
}
```

### File: `app/src/main/java/com/tricklenet/tv/ui/CompanionScreen.kt`

```kotlin
package com.tricklenet.tv.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tricklenet.tv.companion.CompanionDownloader
import com.tricklenet.tv.companion.CompanionTier
import com.tricklenet.tv.companion.CompanionTiers
import com.tricklenet.tv.companion.CompanionWire
import com.tricklenet.tv.data.LibraryRepository
import com.tricklenet.tv.service.CompanionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * In-app Companion page:
 *  - SERVER (friend on fast internet): Start/Stop server, shows address + code to share.
 *  - CLIENT (user on 10–20 kbps): enter friend's address + code (or paste invite), pick
 *    tier, and "Watch" any video through the friend's compressor.
 *
 * The server only fetches lowest-quality streams and re-encodes to the tier; the
 * restricted-network phone never downloads normal-quality video.
 */
@Composable
fun CompanionTab(
    companionUrl: String,
    onCompanionUrl: (String) -> Unit,
    onWatchViaCompanion: (videoId: String, tier: CompanionTier, streamUri: String) -> Unit,
    onToast: (String) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var role by remember { mutableStateOf("client") } // client | server
    var secret by remember { mutableStateOf(CompanionService.storedSecret(ctx).ifBlank { CompanionWire.randomSecret() }) }
    var addr by remember { mutableStateOf(CompanionWire.inviteHost(companionUrl)) }
    var port by remember { mutableStateOf(CompanionWire.invitePort(companionUrl).toString()) }
    var code by remember { mutableStateOf(CompanionWire.inviteSecret(companionUrl)) }
    var tierId by remember { mutableStateOf("low") }
    var videoRef by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(CompanionService.isRunning()) }
    var status by remember { mutableStateOf(CompanionService.lastEventText()) }
    var saving by remember { mutableStateOf(false) }
    var saveBytes by remember { mutableStateOf(0L) }
    var saveMsg by remember { mutableStateOf("") }
    val tier = CompanionTiers.byId(tierId)
    val scope = rememberCoroutineScope()
    val lib = remember { LibraryRepository(ctx.applicationContext) }

    // poll service state occasionally
    LaunchedEffect(Unit) {
        while (true) {
            running = CompanionService.isRunning()
            status = CompanionService.lastEventText()
            kotlinx.coroutines.delay(1200)
        }
    }

    val sectionColor = Color(0xFF121B2E)
    val headerColor = Color(0xFF7DD3FC)

    Column(modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("📡 Companion", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = headerColor)
        Text("One friend on fast Wi-Fi runs the Companion server; phone on 2G just receives tiny video. No second APK.", fontSize = 12.sp, color = Color(0xFF9FB0C9))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = role == "client", onClick = { role = "client" }, label = { Text("📥 I'm on slow internet") })
            FilterChip(selected = role == "server", onClick = { role = "server" }, label = { Text("📤 I'm the friend (fast)") })
        }

        if (role == "server") {
            CompanionCard("Run Companion server on THIS phone") {
                Text("You only need normal Wi-Fi/4G. The server fetches the lowest-quality YouTube source and re-compresses it super tiny for your friend.", fontSize = 12.sp, color = Color(0xFFB8C7DD))
                Text("Share this code and your address (same Wi-Fi/hotspot, Tailscale or port-forward):", fontSize = 12.sp, color = Color(0xFF9FB0C9))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = secret, onValueChange = { secret = it.filter { c -> c.isLetterOrDigit() }.take(16) }, label = { Text("Companion code") }, modifier = Modifier.weight(1f), singleLine = true)
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { secret = CompanionWire.randomSecret() }) { Text("🔄") }
                }
                Text("Addresses on this phone:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                val addrs = CompanionService.lanAddressesStatic()
                if (addrs.isEmpty()) Text("(no LAN IPv4 found — connect to Wi-Fi)") else addrs.forEach { a -> Text("• $a:${CompanionWire.PORT}", fontSize = 13.sp, color = Color(0xFF9BE7A8)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (secret.length < 4) { onToast("Code too short (min 4)"); return@Button }
                        if (!running) CompanionService.start(ctx, secret)
                        running = true
                        status = "Starting server..."
                    }, enabled = !running, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))) {
                        Text("▶️ Start server")
                    }
                    OutlinedButton(onClick = { CompanionService.stop(ctx); running = false; status = "Stopped" }) { Text("⏹ Stop") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val host0 = CompanionService.lanAddressesStatic().firstOrNull().orEmpty()
                        val inv = CompanionWire.inviteUri(host0, CompanionWire.PORT, secret, tierId)
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("Companion invite", inv))
                        Toast.makeText(ctx, "Invite copied: $inv", Toast.LENGTH_SHORT).show()
                    }) { Text("📋 Copy invite") }
                    Text(if (running) "● Server running (${CompanionService.clients()} client)" else "○ Server stopped", fontSize = 12.sp, color = if (running) Color(0xFF9BE7A8) else Color(0xFF9FB0C9))
                }
                Text("Status: $status", fontSize = 11.sp, color = Color(0xFFB8C7DD))
                Text("Note: first stream takes ~5–20 s while the server downloads the smallest source & sets up the encoder. Keep screen on / app open the first time.", fontSize = 11.sp, color = Color(0xFFFFD38A))
            }
        }

        CompanionCard("Connect to your friend's Companion server") {
            OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Friend's address (IP / hostname)") }, placeholder = { Text("192.168.43.1") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = port, onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) }, label = { Text("Port") }, modifier = Modifier.width(90.dp), singleLine = true)
                OutlinedTextField(value = code, onValueChange = { code = it.filter { c -> c.isLetterOrDigit() }.take(16) }, label = { Text("Code") }, modifier = Modifier.weight(1f), singleLine = true, visualTransformation = PasswordVisualTransformation())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    val txt = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    val parsed = CompanionWire.parseInvite(txt)
                    if (parsed != null) {
                        addr = parsed.first; port = parsed.second; code = parsed.third
                        onCompanionUrl(CompanionWire.inviteUri(parsed.first, parsed.second.toIntOrNull() ?: CompanionWire.PORT, parsed.third, tierId))
                        onToast("Invite pasted")
                    } else onToast("Clipboard has no Companion invite")
                }) { Text("📋 Paste invite") }
                OutlinedButton(onClick = {
                    val p = port.toIntOrNull() ?: CompanionWire.PORT
                    val inv = CompanionWire.inviteUri(addr.trim(), p, code.trim(), tierId)
                    onCompanionUrl(inv)
                    onToast("Saved Companion invite")
                }) { Text("💾 Save") }
            }
            Text("Tip: both phones on the same hotspot/Wi-Fi, or Tailscale VPN (100.x.y.z), or a port-forward. HTTP not required — this app talks its own small TCP protocol.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }

        CompanionCard("Stream quality tier (total kbps is tiny)") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CompanionTiers.all.forEach { t ->
                    val selected = tierId == t.id
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { tierId = t.id },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected, onClick = { tierId = t.id })
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${t.label} — ${t.width}×${t.height} • ${t.fps} fps", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(t.note, fontSize = 11.sp, color = Color(0xFF9FB0C9))
                        }
                    }
                }
            }
            Text("Lower tier = less data; playback will look extremely blocky — that's expected for tricklenet.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }

        CompanionCard("Watch a video through Companion") {
            OutlinedTextField(value = videoRef, onValueChange = { videoRef = it }, label = { Text("YouTube URL or video ID") }, placeholder = { Text("dQw4w9WgXcQ or https://youtu.be/...") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val id = extractVideoIdFromText(videoRef)
                    if (id == null) { onToast("Enter a valid YouTube URL or 11-char video ID"); return@Button }
                    if (code.isBlank()) { onToast("Enter the companion code"); return@Button }
                    val host = addr.trim()
                    if (host.isBlank() && !running && role == "client") { onToast("Enter friend's address"); return@Button }
                    val h = if (host.isNotBlank()) host else "127.0.0.1"
                    val p = port.toIntOrNull() ?: CompanionWire.PORT
                    val streamUri = CompanionWire.streamUri(h, p, code, tier.id, id)
                    onWatchViaCompanion(id, tier, streamUri)
                }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))) {
                    Text("▶️ Watch via Companion (${tier.label})")
                }
                OutlinedButton(
                    enabled = !saving,
                    onClick = {
                        val id = extractVideoIdFromText(videoRef)
                        if (id == null) { onToast("Enter a valid YouTube URL or 11-char video ID"); return@OutlinedButton }
                        if (code.isBlank()) { onToast("Enter the companion code"); return@OutlinedButton }
                        val host = addr.trim()
                        if (host.isBlank() && !running) { onToast("Enter friend's address"); return@OutlinedButton }
                        val h = if (host.isNotBlank()) host else "127.0.0.1"
                        val p = port.toIntOrNull() ?: CompanionWire.PORT
                        saving = true; saveBytes = 0L; saveMsg = "Connecting to Companion…"
                        scope.launch(Dispatchers.IO) {
                            val res = CompanionDownloader.download(
                                repo = lib,
                                req = CompanionDownloader.DownloadRequest(h, p, code, tier, id, "Companion $id"),
                                onProgress = { bytes -> saveBytes = bytes },
                            )
                            saving = false
                            saveMsg = if (res.ok) "Saved to Library (${res.bytes / 1024} KB) — play offline from Library" else "Save failed: ${res.error}"
                        }
                    }
                ) { Text(if (saving) "⏳" else "💾 Save") }
            }
            if (saveMsg.isNotBlank()) Text(saveMsg + if (saving) " • ${saveBytes / 1024} KB" else "", fontSize = 11.sp, color = if (saveMsg.startsWith("Saved")) Color(0xFF9BE7A8) else Color(0xFFFFD38A))
            Text("If this phone is running the server itself, leave address blank to loop back (127.0.0.1).", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }

        CompanionCard("How it works / safety") {
            Text("• Server side: fetches the lowest-bandwidth source stream of the requested video, decodes it, re-encodes H.264 video + AAC audio at the tier (e.g. 32×24 @ 3 fps, ~8 kbps), and streams MPEG-TS over TCP on port 8765.", fontSize = 11.sp, color = Color(0xFFB8C7DD))
            Text("• Client side: ExoPlayer reads that tiny MPEG-TS stream directly. Nothing else is downloaded by the slow phone.", fontSize = 11.sp, color = Color(0xFFB8C7DD))
            Text("• Only trusted devices should know your code. Choose a non-default port in router/Tailscale; port 8765 is the default.", fontSize = 11.sp, color = Color(0xFFB8C7DD))
            Text("• Use only on networks/services you own or have permission to use.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Extract an 11-char YouTube ID from URL / raw text. */
fun extractVideoIdFromText(input: String): String? {
    val t = input.trim()
    if (t.matches(Regex("^[A-Za-z0-9_-]{11}$"))) return t
    val pats = listOf(
        Regex("[?&]v=([A-Za-z0-9_-]{11})"),
        Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
        Regex("/shorts/([A-Za-z0-9_-]{11})"),
        Regex("/embed/([A-Za-z0-9_-]{11})"),
        Regex("/live/([A-Za-z0-9_-]{11})"),
    )
    for (p in pats) p.find(t)?.groupValues?.getOrNull(1)?.let { return it }
    return null
}

@Composable
private fun CompanionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E)), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Color(0xFFE6EDF7))
            content()
        }
    }
}
```

---

## Web search classifier & TTS settings persistence

### File: `app/src/main/java/com/tricklenet/tv/data/VideoRepository.kt`

```kotlin
package com.tricklenet.tv.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import okhttp3.Call
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSource
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URLEncoder
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit

/**
 * Bounded Range window for probes, playback and downloads.
 * YouTube's PO-token-gated Android URLs return 403 for large/open-ended or mid-file ranges;
 * 256 KB bounded chunks stay inside the permitted window and keep seeks resumable.
 */
const val STREAM_CHUNK_BYTES: Long = 262_144L

/** Matches the current logged-out IOS_PRODUCER Innertube client (H.264/mp4a, no PO token gate). */
const val STREAM_USER_AGENT =
    "com.google.ios.youtubeproducer/0.147.945 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"

const val INNER_TUBE_CLIENT_VERSION = "20.10.38"


/**
 * Media3 DataSource backed by the same OkHttpClient that resolves the stream.
 * YouTube's signed URLs are bound to the client IP; using one client keeps
 * resolution and playback on the same IP/route and avoids HTTP 403.
 */

internal fun resolveLocationUrl(currentUrl: String, location: String): String? = try {
    val base = Uri.parse(currentUrl)
    val ref = Uri.parse(location)
    val resolved = if (ref.isAbsolute) ref else {
        // Resolve relative against base
        Uri.parse(java.net.URI(currentUrl).resolve(location).toString())
    }
    resolved.toString()
} catch (_: Exception) { null }
/** rr3---sn-xxxx.googlevideo.com -> the same signed URL on other rrN edges (signature stays valid). */
private fun alternateEdgeUrls(url: String): List<String> {
    val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return emptyList()
    val m = Regex("^rr(\\d+)(---.+)$").find(host) ?: return emptyList()
    val cur = m.groupValues[1]
    val rest = m.groupValues[2]
    return listOf("1", "2", "3", "4", "5").filter { it != cur }.map { n -> url.replaceFirst("://$host", "://rr$n$rest") }
}

class TricklenetOkHttpDataSource(
    private val client: OkHttpClient,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val refreshUrl: ((String) -> String?)? = null
) : DataSource {
    private var call: Call? = null
    private var response: Response? = null
    private var source: BufferedSource? = null
    private var uri: Uri? = null
    private var remaining = C.LENGTH_UNSET.toLong()

    override fun addTransferListener(transferListener: TransferListener) {}

    override fun open(dataSpec: DataSpec): Long {
        close()
        val initialUrl = dataSpec.uri.toString()
        var currentUrl = initialUrl
        uri = dataSpec.uri
        remaining = dataSpec.length
        var lastCode = -1
        var lastHost = runCatching { dataSpec.uri.host }.getOrNull() ?: "?"
        var refreshes = 0
        val tried = mutableSetOf<String>()
        val badHosts = mutableSetOf<String>()
        var attempts = 0
        var redirects = 0
        val originUrl = initialUrl
        while (attempts < 12) {
            attempts++
            val clen = Regex("(?<=[?&])clen=(\\d+)").find(currentUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
            val maxChunk = STREAM_CHUNK_BYTES
            val end = run {
                val requestedEnd = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                    dataSpec.position + dataSpec.length - 1
                } else {
                    dataSpec.position + maxChunk - 1L
                }
                val cappedEnd = minOf(requestedEnd, dataSpec.position + maxChunk - 1L)
                if (clen != null && clen > 0) minOf(cappedEnd, clen - 1) else cappedEnd
            }
            val rangeHdr = "bytes=${dataSpec.position}-$end"
            TvLog.add("PLAYER", "open pos=${dataSpec.position} len=${dataSpec.length} host=${runCatching { Uri.parse(currentUrl).host }.getOrNull() ?: "?"} range=$rangeHdr")

            val rb = Request.Builder().url(currentUrl)
            rb.header("User-Agent", STREAM_USER_AGENT)
            rb.header("Accept-Encoding", "identity")
            extraHeaders.forEach { (k, v) -> rb.header(k, v) }
            dataSpec.httpRequestHeaders.forEach { (k, v) -> rb.header(k, v) }
            rb.header("Range", rangeHdr)

            val newCall = client.newCall(rb.build())
            call = newCall
            var resp: Response? = null
            try {
                val r = newCall.execute()
                resp = r
                val code = r.code
                val finalHost = r.request.url.host
                lastHost = finalHost
                lastCode = code
                if (code in 300..399) {
                    val loc = r.header("Location")
                    r.close(); resp = null; response = null
                    val next = loc?.let { resolveLocationUrl(currentUrl, it) }
                    if (next != null && redirects < 5) {
                        redirects++
                        TvLog.add("PLAYER", "redirect $code -> host=${runCatching { Uri.parse(next).host }.getOrNull()}")
                        currentUrl = next
                        continue
                    }
                    TvLog.add("PLAYER", "redirect $code with no usable Location")
                } else if (r.isSuccessful) {
                    val cr = r.header("Content-Range")
                    val bodyLen = r.body?.contentLength() ?: -1L
                    // Server ignored Range and sent the whole file from byte 0: skip to requested position.
                    if (code == 200 && dataSpec.position > 0) {
                        val body = r.body ?: throw java.io.IOException("Empty stream body")
                        skipFully(body.source(), dataSpec.position)
                    }
                    val body = r.body ?: throw java.io.IOException("Empty stream body")
                    response = r
                    source = body.source()
                    uri = Uri.parse(r.request.url.toString())
                    val resultLen = when {
                        bodyLen >= 0 && code == 206 -> bodyLen
                        bodyLen >= 0 && code == 200 -> (bodyLen - dataSpec.position).coerceAtLeast(0)
                        else -> (end - dataSpec.position + 1).coerceAtLeast(0)
                    }
                    remaining = resultLen
                    TvLog.add("PLAYER", "opened http=$code host=$finalHost range=$cr bodyLen=$bodyLen remaining=$resultLen")
                    return resultLen
                } else {
                    val errBody = runCatching { r.body?.string()?.take(120) }.getOrNull().orEmpty().replace("\n", " ")
                    TvLog.add("PLAYER", "http=$code host=$finalHost range=$rangeHdr body=${errBody.take(100)}")
                    r.close(); resp = null; response = null
                }
                if (code == 403 || code == 410 || code in 300..399) {
                    tried += currentUrl
                    badHosts += finalHost
                    redirects = 0
                    // Prefer a freshly verified signed URL mapped to this role; rrN hopping alone
                    // rarely helps when the signature itself is gated.
                    var next: String? = null
                    val refresh = refreshUrl
                    if (refresh != null && refreshes < 4) {
                        refreshes++
                        try { Thread.sleep(if (refreshes == 1) 250L else 700L) } catch (_: InterruptedException) {}
                        val fresh = runCatching { refresh.invoke(currentUrl) }.getOrNull()
                        if (!fresh.isNullOrBlank() && fresh != currentUrl && fresh !in tried) {
                            val freshHost = runCatching { Uri.parse(fresh).host }.getOrNull()
                            if (freshHost == null || freshHost !in badHosts) {
                                next = fresh
                                TvLog.add("PLAYER", "$code -> re-resolved URL newHost=$freshHost")
                            } else {
                                TvLog.add("PLAYER", "$code -> re-resolved host also bad ($freshHost), will try alternate edge")
                            }
                        }
                    }
                    if (next == null) {
                        next = alternateEdgeUrls(originUrl).firstOrNull { u ->
                            u !in tried && (runCatching { Uri.parse(u).host }.getOrNull() !in badHosts)
                        }
                    }
                    if (next != null && next != currentUrl) {
                        currentUrl = next
                        TvLog.add("PLAYER", "$code -> retrying host=${runCatching { Uri.parse(next).host }.getOrNull()}")
                        try { Thread.sleep(200) } catch (_: InterruptedException) {}
                        continue
                    }
                }
                break
            } catch (e: Exception) {
                try { resp?.close() } catch (_: Exception) {}
                lastCode = if (lastCode > 0) lastCode else -1
                TvLog.add("PLAYER", "open exception ${e.javaClass.simpleName}: ${e.message?.take(80)}")
                break
            }
        }
        throw java.io.IOException("HTTP $lastCode while opening stream (host=$lastHost)")
    }

    private fun skipFully(source: BufferedSource, count: Long) {
        var left = count
        val buf = okio.Buffer()
        while (left > 0) {
            val read = source.read(buf, minOf(left, 64L * 1024L))
            if (read == -1L) break
            buf.clear()
            left -= read
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val want = if (remaining == C.LENGTH_UNSET.toLong()) length else minOf(length.toLong(), remaining).toInt()
        val n = source?.read(buffer, offset, want) ?: throw java.io.IOException("Stream closed")
        if (n == -1) return C.RESULT_END_OF_INPUT
        if (remaining != C.LENGTH_UNSET.toLong()) remaining -= n
        return n
    }

    override fun getUri(): Uri? = uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        response?.headers?.toMultimap() ?: emptyMap()

    override fun close() {
        try { source?.close() } catch (_: Exception) {}
        try { response?.close() } catch (_: Exception) {}
        try { call?.cancel() } catch (_: Exception) {}
        source = null
        response = null
        call = null
        uri = null
        remaining = C.LENGTH_UNSET.toLong()
    }
}

class TricklenetOkHttpDataSourceFactory(
    private val client: OkHttpClient,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val refreshUrl: ((String) -> String?)? = null
) : DataSource.Factory {
    override fun createDataSource(): DataSource = TricklenetOkHttpDataSource(client, extraHeaders, refreshUrl)
}

/**
 * Picks the right DataSource per URI scheme:
 *   tricklenet://companion/...  -> PeerVideoDataSource (Companion tiny stream over TCP)
 *   file:// or content://       -> DefaultDataSource (offline Library downloads; OkHttp rejects file URIs)
 *   everything else             -> TricklenetOkHttpDataSource (normal direct/http stream)
 */
class TricklenetPlaybackDataSourceFactory(
    private val context: Context,
    private val client: OkHttpClient,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val refreshUrl: ((String) -> String?)? = null,
    private val cache: MediaChunkCache? = null,
    private val keyHint: () -> String? = { null },
) : DataSource.Factory {
    override fun createDataSource(): DataSource = SwitchingDataSource(context, client, extraHeaders, refreshUrl, cache, keyHint)
}

private class SwitchingDataSource(
    context: Context,
    client: OkHttpClient,
    extraHeaders: Map<String, String>,
    refreshUrl: ((String) -> String?)? = null,
    cache: MediaChunkCache? = null,
    keyHint: () -> String? = { null },
) : DataSource {
    private var active: DataSource? = null
    private val rawHttp = TricklenetOkHttpDataSource(client, extraHeaders, refreshUrl)
    private val http: DataSource = if (cache != null) CachedStreamDataSource(rawHttp, cache, keyHint) else rawHttp
    private val local = DefaultDataSource(context, false)
    private val peer = PeerVideoDataSource()

    override fun addTransferListener(transferListener: TransferListener) {
        http.addTransferListener(transferListener)
        peer.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val u = dataSpec.uri
        active = when {
            u.scheme == "tricklenet" && u.host == "companion" -> peer
            u.scheme == "file" || u.scheme == "content" -> local
            else -> http
        }
        return active!!.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        active?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()

    override fun close() {
        active?.close()
        active = null
    }
}


object TvLog {
    private val buf = ArrayDeque<String>(400)
    @Synchronized fun add(tag: String, msg: String) {
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val line = "[$ts] $tag: $msg"
        buf.addLast(line)
        while (buf.size > 400) buf.removeFirst()
    }
    @Synchronized fun dump(): String = if (buf.isEmpty()) "(no logs yet)" else buf.joinToString("\n")
    @Synchronized fun clear() { buf.clear() }
    @Synchronized fun tail(n: Int = 40): String = buf.takeLast(n).joinToString("\n").ifBlank { "(no logs yet)" }
}

private val Context.videoDataStore by preferencesDataStore(name = "tricklenet_video")

enum class SearchMode(val label: String, val hint: String) {
    NAME("Name", "Video title or topic"),
    CHANNEL("Channel", "Channel or uploader name"),
    URL("URL", "Paste YouTube/Video URL or ID"),
}

/** YouTube upload-date filter for search (useful to screen old vs. fresh news/clips). */
enum class AgeFilter(val label: String, val params: String?) {
    ANY("Any time", null),
    HOUR("Past hour", "EgIIAQ=="),
    TODAY("Today", "EgIIAg=="),
    WEEK("This week", "EgIIAw=="),
    MONTH("This month", "EgIIBA=="),
    YEAR("This year", "EgIIBQ=="),
}

enum class PlaybackMode(val label: String, val desc: String) {
    DIRECT("Direct", "Play from YouTube/other video service directly to phone"),
    GSHELL_WIZARD("gshell route", "Route through your gshell/tnet node (compressed relay)"),
    COMPANION("Companion", "Use companion phone APK as relay/compressor server"),
}

data class CaptionProfile(val enabled: Boolean, val language: String)
object Captions {
    val OFF = CaptionProfile(false, "Off")
    fun on(lang: String) = CaptionProfile(true, lang)
}

enum class ResolutionMode(val label: String, val maxHeight: Int) {
    P144("144p (2G)", 144),
    P240("240p", 240),
    P360("360p", 360),
    P480("480p", 480),
    AUDIO_ONLY("Audio only", 0),
}

enum class RenderMode(val label: String) {
    NORMAL("Normal video"),
    BW("Black & white"),
    DOTMATRIX("Dot-matrix (low data)"),
    UNICODE("Unicode/ASCII (lowest)"),
    COMPRESSED("Compressed stream"),
}

enum class FrameSkip(val label: String, val n: Int) {
    NONE("None", 1),
    EVERY_2ND("Every 2nd", 2),
    EVERY_4TH("Every 4th", 4),
}

enum class AudioCodecPref(val label: String) {
    OPUS_16K("Opus 16k (smallest)"),
    AAC_LC("AAC LC"),
    HE_AAC_V2("HE-AAC v2"),
    ANY("Any"),
}

data class ContentProfile(
    val mode: PlaybackMode = PlaybackMode.DIRECT,
    val captions: CaptionProfile = Captions.OFF,
    val audioOnly: Boolean = false,
    val resolution: ResolutionMode = ResolutionMode.P144,
    val renderMode: RenderMode = RenderMode.NORMAL,
    val frameSkip: FrameSkip = FrameSkip.NONE,
    val speed: Float = 1.0f,
    val audioCodec: AudioCodecPref = AudioCodecPref.OPUS_16K,
    val preset: String = "2G",
)

val normalProfile = ContentProfile(
    preset = "Normal",
    mode = PlaybackMode.DIRECT,
    captions = Captions.OFF,
    audioOnly = false,
    resolution = ResolutionMode.P360,
    renderMode = RenderMode.NORMAL,
    frameSkip = FrameSkip.NONE,
    speed = 1.0f,
    audioCodec = AudioCodecPref.ANY,
)

val twoGProfile = ContentProfile(
    preset = "2G",
    mode = PlaybackMode.DIRECT,
    captions = Captions.OFF,
    audioOnly = false,
    resolution = ResolutionMode.P144,
    renderMode = RenderMode.NORMAL,
    frameSkip = FrameSkip.NONE,
    speed = 0.75f,
    audioCodec = AudioCodecPref.OPUS_16K,
)

val tricklenetProfile = ContentProfile(
    preset = "Tricklenet 💦",
    mode = PlaybackMode.DIRECT,
    captions = Captions.OFF,
    audioOnly = true,
    resolution = ResolutionMode.AUDIO_ONLY,
    renderMode = RenderMode.UNICODE,
    frameSkip = FrameSkip.EVERY_4TH,
    speed = 1.0f,
    audioCodec = AudioCodecPref.OPUS_16K,
)

data class VideoItem(
    val id: String,
    val title: String,
    val uploader: String,
    val duration: String,
    val thumbnailUrl: String?,
    val url: String, // /watch?v=...
    val views: String = "",
    /** Human "how old" text as reported by the source, e.g. "2 days ago", "Oct 24, 2009", or a parsed ISO date. */
    val published: String = "",
    /** Epoch millis of publication/upload when known (0 = unknown). Lets us sort newest-first and filter by age. */
    val publishedAt: Long = 0L,
)

/** Helpers for turning YouTube-style relative/absolute dates into an age and epoch millis. */
object VideoAge {
    private val unitMs: Map<String, Long> = mapOf(
        "second" to 1_000L, "sec" to 1_000L, "minute" to 60_000L, "min" to 60_000L,
        "hour" to 3_600_000L, "day" to 86_400_000L, "week" to 7 * 86_400_000L,
        "month" to 30 * 86_400_000L, "year" to 365 * 86_400_000L,
    )

    /** Parses "22 hours ago", "Streamed 2 days ago", "1 day ago", "Oct 24, 2009" etc. into epoch millis. Returns 0 if unknown. */
    fun parseToMillis(text: String, now: Long = System.currentTimeMillis()): Long {
        val t = text.trim().lowercase()
        if (t.isBlank()) return 0L
        Regex("(\\d+)\\s*(second|sec|minute|min|hour|day|week|month|year)s?\\s+ago").find(t)?.let { m ->
            val n = m.groupValues[1].toLongOrNull() ?: return@let
            val unit = unitMs[m.groupValues[2]] ?: return@let
            return now - n * unit
        }
        val formats = listOf("MMM d, yyyy", "MMM dd, yyyy", "d MMM yyyy", "dd MMM yyyy")
        for (f in formats) {
            try {
                val d = java.text.SimpleDateFormat(f, java.util.Locale.US).apply { isLenient = true }.parse(text.trim())
                if (d != null) return d.time
            } catch (_: Exception) {}
        }
        // ISO-8601 (2026-12-22T15:15:24-08:00)
        runCatching {
            return java.time.OffsetDateTime.parse(text.trim()).toInstant().toEpochMilli()
        }
        runCatching {
            return java.time.Instant.parse(text.trim()).toEpochMilli()
        }
        return 0L
    }

    /** Short human age ("3 h ago", "2 d ago", "3 mo ago", "5 y ago") from epoch millis. */
    fun shortAge(publishedAt: Long, now: Long = System.currentTimeMillis()): String {
        if (publishedAt <= 0L) return ""
        val diff = (now - publishedAt).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L
        return when {
            mins < 1 -> "just now"
            mins < 60 -> "$mins min ago"
            hours < 24 -> "$hours h ago"
            days < 14 -> "$days d ago"
            days < 60 -> "${days / 7} wk ago"
            days < 365 -> "${days / 30} mo ago"
            else -> "${days / 365} y ago"
        }
    }

    /** Combined label: relative age when known, otherwise the raw source text. */
    fun label(published: String, publishedAt: Long, now: Long = System.currentTimeMillis()): String {
        val age = shortAge(publishedAt, now)
        return when {
            age.isNotBlank() && published.isNotBlank() && age != published -> "$age • $published"
            age.isNotBlank() -> age
            else -> published
        }
    }
}

data class MediaVariant(val url: String, val height: Int, val bitrate: Int, val mime: String = "")

data class StreamInfo(
    val videoUrl: String?,
    val audioUrl: String?,
    val title: String,
    val description: String = "",
    val captions: List<CaptionTrack> = emptyList(),
    /** True when videoUrl already contains an audio track (progressive/muxed format). */
    val videoMuxed: Boolean = true,
    /** Adaptive video-only variants, so the player can pick a small resolution (144p/360p). */
    val adaptiveVideo: List<MediaVariant> = emptyList(),
    /** All audio-only variants (for choosing m4a over opus when needed). */
    val adaptiveAudio: List<MediaVariant> = emptyList(),
    val progressiveHeight: Int = 0,
    val progressiveBitrate: Int = 0,
    /** Raw date text ("22 hours ago", "Oct 24, 2009") when the source provided one. */
    val published: String = "",
    /** Publication/upload time in epoch millis (0 = unknown). */
    val publishedAt: Long = 0L,
    val uploader: String = "",
    val views: String = "",
)

/**
 * What the player should actually play.
 *  - Single URL: progressive video (video+audio) or audio-only.
 *  - Merged: adaptive video-only + audio-only played together via MergingMediaSource.
 */
data class PlayableSource(
    val videoUrl: String?,
    val audioUrl: String?,
    val audioOnly: Boolean,
    val merged: Boolean = false,
    val label: String = "",
) {
    val primaryUrl: String? get() = if (audioOnly) (audioUrl ?: videoUrl) else (videoUrl ?: audioUrl)
    val isMerged: Boolean get() = merged && videoUrl != null && audioUrl != null
}

data class CaptionTrack(val code: String, val label: String, val url: String)

data class SearchEntry(val query: String, val mode: SearchMode, val at: Long = System.currentTimeMillis())

class VideoRepository(private val context: Context) {
    /** Persistent byte-range cache shared by playback and downloads (saves mobile data). */
    val chunkCache = MediaChunkCache(context)

    fun mediaDataSourceFactory(): DataSource.Factory = TricklenetPlaybackDataSourceFactory(
        context,
        mediaClient,
        mapOf(
            "User-Agent" to STREAM_USER_AGENT,
            "Referer" to "https://www.youtube.com/"
        ),
        refreshUrl = { oldUrl -> refreshSignedUrl(oldUrl) },
        cache = chunkCache,
        keyHint = { currentVideoId }
    )

    // --- 403 recovery: remember what is currently playing so a stale/expired signed URL can be re-resolved ---
    @Volatile private var currentVideoId: String? = null
    @Volatile private var currentPlayable: PlayableSource? = null
    @Volatile private var activeProfile: ContentProfile? = null
    @Volatile private var lastRefreshAt: Long = 0L
    /** Cache fresh signed URLs so subsequent chunk opens don't re-trigger 403 storms. */
    private val freshUrlCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Cache a fresh PlayableSource per video to avoid re-resolving for every parallel stream. */
    @Volatile private var freshPlayableForId: Pair<String, PlayableSource>? = null
    /** Hosts that already 403'd for the current playback; avoid returning them again. */
    private val badHostsForPlayback = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun isCurrentVideo(videoId: String): Boolean = currentVideoId == videoId

    /** Re-resolve fresh verified streams for a background download whose signed URL expired. */
    fun reResolveForVideo(videoId: String, old: PlayableSource): PlayableSource? {
        val profile = activeProfile ?: runBlocking { currentProfile() }
        cachedCandidates = null
        return try {
            for (c in collectCandidates(videoId, profile)) {
                val wantVideo = !old.audioOnly && old.videoUrl != null
                val wantAudio = old.audioOnly || old.audioUrl != null || c.playable.isMerged
                var v: String? = null
                var a: String? = null
                if (wantVideo) for (u in c.video) { v = probePlayableUrl(u); if (v != null) break }
                if (wantAudio) for (u in c.audio) { a = probePlayableUrl(u); if (a != null) break }
                if (wantVideo && v == null) continue
                if (wantAudio && a == null) continue
                return when {
                    old.audioOnly || v == null -> PlayableSource(null, a, audioOnly = true, label = "Audio")
                    a != null -> PlayableSource(v, a, false, true, c.playable.label)
                    else -> PlayableSource(v, null, false, false, c.playable.label)
                }
            }
            null
        } catch (e: Exception) {
            TvLog.add("DOWNLOAD", "reResolve failed: ${e.message?.take(80)}")
            null
        }
    }

    fun rememberPlayback(videoId: String?, playable: PlayableSource?, profile: ContentProfile?) {
        currentVideoId = videoId
        currentPlayable = playable
        activeProfile = profile
        freshUrlCache.clear()
        freshPlayableForId = null
        cachedCandidates = null
        badHostsForPlayback.clear()
    }

    /**
     * Innertube client profiles. IOS_PRODUCER is primary: it needs no PO token, serves H.264/mp4a
     * (Android-friendly) and accepts arbitrary bounded Range requests. PO-token-gated ANDROID
     * URLs 403 past the first ~256 KB, so they are only a last resort.
     */
    private data class InnertubeProfile(
        val tag: String,
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val clientNumber: String,
        val contextExtras: Map<String, String> = emptyMap(),
        val requireVisitorData: Boolean = false,
    )

    @Volatile private var cachedVisitorData: String? = null

    private val iosProducerProfile = InnertubeProfile(
        tag = "IOS_PRODUCER",
        clientName = "IOS_PRODUCER",
        clientVersion = "0.147.945",
        userAgent = STREAM_USER_AGENT,
        clientNumber = "92",
        contextExtras = mapOf(
            "deviceMake" to "Apple",
            "deviceModel" to "iPhone16,2",
            "osName" to "iPhone",
            "osVersion" to "18.3.2.22D82",
        ),
    )

    private val visionOsProfile = InnertubeProfile(
        tag = "VISIONOS",
        clientName = "VISIONOS",
        clientVersion = "1.02",
        userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
        clientNumber = "101",
        contextExtras = mapOf(
            "deviceMake" to "Apple",
            "deviceModel" to "RealityDevice17,1",
            "osName" to "visionOS",
            "osVersion" to "26.5.23O471",
        ),
        requireVisitorData = true,
    )

    private val androidProfile = InnertubeProfile(
        tag = "ANDROID",
        clientName = "ANDROID",
        clientVersion = INNER_TUBE_CLIENT_VERSION,
        userAgent = "com.google.android.youtube/$INNER_TUBE_CLIENT_VERSION (Linux; U; Android 11) gzip",
        clientNumber = "3",
        contextExtras = mapOf("androidSdkVersion" to "30"),
    )

    private fun recoveryProfiles(): List<InnertubeProfile> = listOf(
        iosProducerProfile,
        visionOsProfile,
        androidProfile,
        InnertubeProfile(
            tag = "ANDROID_21", clientName = "ANDROID", clientVersion = "21.26.364",
            userAgent = "com.google.android.youtube/21.26.364 (Linux; U; Android 11) gzip",
            clientNumber = "3", contextExtras = mapOf("androidSdkVersion" to "30"),
        ),
        InnertubeProfile(
            tag = "TV_SAMSUNG", clientName = "TVHTML5", clientVersion = "5.20260707",
            userAgent = "Mozilla/5.0 (SMART-TV; Linux; Tizen 2.4.0) AppleWebKit/538.1 (KHTML, like Gecko) Version/2.4.0 TV Safari/538.1",
            clientNumber = "7",
            contextExtras = mapOf("deviceMake" to "Samsung", "deviceModel" to "UKS9800", "osName" to "Tizen", "osVersion" to "2.4.0"),
            requireVisitorData = true,
        ),
    )

    private fun profileContext(p: InnertubeProfile): JSONObject = JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", p.clientName)
            put("clientVersion", p.clientVersion)
            put("hl", "en")
            put("gl", "US")
            p.contextExtras.forEach { (k, v) -> put(k, v) }
        })
    }

    private fun profileHeaders(p: InnertubeProfile): Map<String, String> = buildMap {
        put("Content-Type", "application/json; charset=utf-8")
        put("User-Agent", p.userAgent)
        put("X-YouTube-Client-Name", p.clientNumber)
        put("X-YouTube-Client-Version", p.clientVersion)
        put("Origin", "https://www.youtube.com")
        if (p.requireVisitorData) {
            if (cachedVisitorData == null) ensureVisitorData()
            cachedVisitorData?.let { put("X-Goog-Visitor-Id", it) }
        }
    }

    /** Visitor data required by browser-like clients (VISIONOS / TV_SAMSUNG). */
    private fun ensureVisitorData() {
        cachedVisitorData = try {
            client.newCall(Request.Builder().url("https://www.youtube.com/")
                .header("User-Agent", "Mozilla/5.0").get().build()).execute().use { r ->
                val body = r.body?.string() ?: return@use null
                Regex("\"VISITOR_DATA\":\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)
            }
        } catch (_: Exception) { null }
    }

    private data class CandidateUrls(
        val audio: List<String>,
        val video: List<String>,
        val playable: PlayableSource
    )

    @Volatile private var cachedCandidates: Pair<String, List<CandidateUrls>>? = null

    /** Bounded third-party mirror lookup for 403 recovery (does not affect normal resolution). */
    private fun fetchMirrorStreams(videoId: String): StreamInfo? {
        val fast = client.newBuilder().callTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build()
        for (base in pipedInstances.take(3)) {
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                fast.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val o = JSONObject(resp.body?.string() ?: return@use)
                    val vids = mutableListOf<MediaVariant>()
                    val auds = mutableListOf<MediaVariant>()
                    val va = o.optJSONArray("videoStreams") ?: JSONArray()
                    for (i in 0 until va.length()) {
                        val v = va.optJSONObject(i) ?: continue
                        val u = v.optString("url").ifBlank { null } ?: continue
                        vids += MediaVariant(u, v.optInt("height", 144), v.optInt("bitrate", 200000), v.optString("mimeType", ""))
                    }
                    val aa = o.optJSONArray("audioStreams") ?: JSONArray()
                    for (i in 0 until aa.length()) {
                        val a = aa.optJSONObject(i) ?: continue
                        val u = a.optString("url").ifBlank { null } ?: continue
                        auds += MediaVariant(u, 0, a.optInt("bitrate", 64000), a.optString("mimeType", ""))
                    }
                    if (vids.isNotEmpty() || auds.isNotEmpty()) {
                        TvLog.add("PLAYER", "403 recovery mirror OK: ${base.removePrefix("https://")}")
                        return StreamInfo(
                            videoUrl = vids.firstOrNull { !it.mime.contains("video_only") }?.url ?: vids.firstOrNull()?.url,
                            audioUrl = auds.minByOrNull { it.bitrate }?.url,
                            title = o.optString("title", "Video"),
                            videoMuxed = vids.any { it.mime.contains("video/mp4") && it.mime.contains("audio/") },
                            adaptiveVideo = vids.sortedBy { it.bitrate },
                            adaptiveAudio = auds.sortedBy { it.bitrate },
                        )
                    }
                }
            } catch (e: Exception) {
                TvLog.add("PLAYER", "mirror ${base.removePrefix("https://")}: ${e.javaClass.simpleName}")
            }
        }
        for (base in invidiousInstances.take(3)) {
            try {
                val req = Request.Builder().url("$base/api/v1/videos/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                fast.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val o = JSONObject(resp.body?.string() ?: return@use)
                    val vids = mutableListOf<MediaVariant>()
                    val auds = mutableListOf<MediaVariant>()
                    val fs = o.optJSONArray("formatStreams") ?: JSONArray()
                    for (i in 0 until fs.length()) {
                        val v = fs.optJSONObject(i) ?: continue
                        val u = v.optString("url").ifBlank { null } ?: continue
                        vids += MediaVariant(u, v.optInt("height", 144), v.optString("bitrate").toIntOrNull() ?: 200000, v.optString("type", ""))
                    }
                    val aa = o.optJSONArray("adaptiveFormats") ?: JSONArray()
                    for (i in 0 until aa.length()) {
                        val a = aa.optJSONObject(i) ?: continue
                        val type = a.optString("type", "")
                        if (!type.startsWith("audio/")) continue
                        val u = a.optString("url").ifBlank { null } ?: continue
                        auds += MediaVariant(u, 0, a.optString("bitrate").toIntOrNull() ?: 64000, type)
                    }
                    if (vids.isNotEmpty() || auds.isNotEmpty()) {
                        TvLog.add("PLAYER", "403 recovery mirror OK: ${base.removePrefix("https://")}")
                        return StreamInfo(
                            videoUrl = vids.minByOrNull { it.height }?.url,
                            audioUrl = auds.minByOrNull { it.bitrate }?.url,
                            title = o.optString("title", "Video"),
                            videoMuxed = vids.any { it.mime.contains("audio/") },
                            adaptiveVideo = vids.sortedBy { it.bitrate },
                            adaptiveAudio = auds.sortedBy { it.bitrate },
                        )
                    }
                }
            } catch (e: Exception) {
                TvLog.add("PLAYER", "mirror ${base.removePrefix("https://")}: ${e.javaClass.simpleName}")
            }
        }
        return null
    }

    private fun collectCandidates(videoId: String, profile: ContentProfile): List<CandidateUrls> {
        val cache = cachedCandidates
        if (cache != null && cache.first == videoId) return cache.second
        val list = mutableListOf<CandidateUrls>()
        val seen = mutableSetOf<String>()
        fun add(info: StreamInfo?) {
            if (info == null) return
            val p = resolvePlayable(info, profile)
            val audio = (info.adaptiveAudio.sortedBy { it.bitrate }.map { it.url } + listOfNotNull(info.audioUrl))
                .distinct().filter { seen.add("a|$it") }
            val video = (info.adaptiveVideo.sortedBy { it.bitrate }.map { it.url } + listOfNotNull(info.videoUrl))
                .distinct().filter { seen.add("v|$it") }
            if (audio.isNotEmpty() || video.isNotEmpty()) list += CandidateUrls(audio, video, p)
        }
        for (p in recoveryProfiles()) {
            add(fetchInnertubeStreams(videoId, p, log = false))
        }
        // Last resort: mirrors sign/proxy URLs from their own egress IP, so they can work when
        // this device's IP is rejected by direct googlevideo URLs. Keep the list short for 2G.
        add(fetchMirrorStreams(videoId))
        TvLog.add("PLAYER", "403 recovery candidates: ${list.size} client responses, audio=${list.sumOf { it.audio.size }} video=${list.sumOf { it.video.size }}")
        cachedCandidates = videoId to list
        return list
    }

    /** Manual-redirect 1 KB range probe; returns the final URL that returned 2xx. */
    private fun probeRange(url: String, rangeHdr: String, tag: String): String? {
        var cur = url
        val seen = mutableSetOf<String>()
        for (hop in 0..4) {
            if (!seen.add(cur)) return null
            val req = Request.Builder().url(cur)
                .header("User-Agent", STREAM_USER_AGENT)
                .header("Referer", "https://www.youtube.com/")
                .header("Accept-Encoding", "identity")
                .header("Range", rangeHdr)
                .get().build()
            try {
                probeClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val final = resp.request.url.toString()
                        if (hop > 0) TvLog.add("PLAYER", "$tag ok http=${resp.code} after $hop redirect(s) host=${resp.request.url.host}")
                        return final
                    }
                    if (resp.code in 300..399) {
                        val loc = resp.header("Location") ?: run {
                            TvLog.add("PLAYER", "$tag redirect ${resp.code} with no usable Location")
                            return null
                        }
                        val next = resolveLocationUrl(cur, loc) ?: return null
                        TvLog.add("PLAYER", "$tag redirect ${resp.code} -> host=${runCatching { Uri.parse(next).host }.getOrNull()}")
                        cur = next
                        continue
                    }
                    TvLog.add("PLAYER", "$tag http=${resp.code} host=${resp.request.url.host} range=$rangeHdr")
                    badHostsForPlayback += resp.request.url.host
                    return null
                }
            } catch (e: Exception) {
                TvLog.add("PLAYER", "$tag ${e.javaClass.simpleName}: ${e.message?.take(60)}")
                return null
            }
        }
        return null
    }

    /**
     * Verifies the head AND a mid-file 1 KB range (following googlevideo 302s manually).
     * PO-token-gated ANDROID URLs pass a head probe but 403 on mid-file ranges, which kills
     * playback a few seconds in; checking both before starting ExoPlayer catches that early.
     */
    private fun probePlayableUrl(url: String): String? {
        val final = probeRange(url, "bytes=0-1023", "PROBE") ?: return null
        val clen = Regex("(?<=[?&])clen=(\\d+)").find(final)
            ?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (clen != null && clen > 16_384L) {
            val mid = clen / 2L
            if (probeRange(final, "bytes=$mid-${mid + 1023}", "PROBE-mid") == null) {
                TvLog.add("PLAYER", "PROBE: mid-file range rejected, URL cannot sustain playback")
                return null
            }
        }
        return final
    }

    /**
     * Verifies direct googlevideo URLs before playback starts. If the signed URLs 403 on this
     * device's egress IP, switch immediately to a verified fresh source (multi-client innertube
     * or mirror) so ExoPlayer never starts on a known-broken URL.
     */
    fun verifyPlayableForStart(
        videoId: String?,
        playable: PlayableSource,
        profile: ContentProfile
    ): PlayableSource? {
        if (videoId == null) return playable
        rememberPlayback(videoId, playable, profile)
        val v = playable.videoUrl
        val a = playable.audioUrl
        val isGoogle = { u: String -> runCatching { Uri.parse(u).host }.getOrNull().orEmpty().contains("googlevideo") }
        if (listOfNotNull(v, a).none(isGoogle)) return playable
        val nv = v?.let { if (isGoogle(it)) probePlayableUrl(it) else it }
        if (v != null && nv == null) return retryFreshForCurrent()
        val na = a?.let { if (isGoogle(it)) probePlayableUrl(it) else it }
        if (a != null && na == null) return retryFreshForCurrent()
        val updated = playable.copy(videoUrl = nv, audioUrl = na)
        currentPlayable = updated
        freshPlayableForId = videoId to updated
        return updated
    }

    /** Called from the player error listener: re-resolves and verifies fresh URLs for the whole source. */
    fun retryFreshForCurrent(): PlayableSource? {
        val id = currentVideoId ?: return null
        val profile = activeProfile ?: runBlocking { currentProfile() } ?: normalProfile
        cachedCandidates = null
        return try {
            val old = currentPlayable
            for (c in collectCandidates(id, profile)) {
                var v: String? = null
                var a: String? = null
                if (old?.audioOnly == true || (old?.videoUrl == null && old?.audioUrl != null)) {
                    for (u in c.audio) { a = probePlayableUrl(u); if (a != null) break }
                    if (a != null) {
                        val p = PlayableSource(null, a, audioOnly = true, label = "Audio")
                        currentPlayable = p; freshPlayableForId = id to p; lastRefreshAt = System.currentTimeMillis()
                        return p
                    }
                    continue
                }
                for (u in c.video) { v = probePlayableUrl(u); if (v != null) break }
                if (v == null) continue
                if (old?.isMerged == true || c.playable.isMerged) {
                    for (u in c.audio) { a = probePlayableUrl(u); if (a != null) break }
                    if (a == null) continue
                }
                val p = if (a != null) PlayableSource(v, a, false, true, c.playable.label)
                        else PlayableSource(v, null, false, false, c.playable.label)
                currentPlayable = p; freshPlayableForId = id to p; lastRefreshAt = System.currentTimeMillis()
                old?.videoUrl?.let { freshUrlCache[it] = v }
                old?.audioUrl?.let { a?.let { na -> freshUrlCache[it] = na } }
                TvLog.add("PLAYER", "auto-retry verified: merged=${p.isMerged} host=${runCatching { Uri.parse(v).host }.getOrNull()}")
                return p
            }
            null
        } catch (e: Exception) {
            TvLog.add("PLAYER", "retryFreshForCurrent failed: ${e.javaClass.simpleName} ${e.message?.take(60)}")
            null
        }
    }

    /** Called from the player thread on HTTP 403. Re-resolves and verifies a fresh URL for the same role. */
    @Synchronized
    private fun refreshSignedUrl(oldUrl: String): String? {
        val id = currentVideoId ?: return null
        val oldHost = runCatching { Uri.parse(oldUrl).host }.getOrNull()
        if (oldHost != null) badHostsForPlayback += oldHost
        // A previously verified URL for this exact stale URL is the fastest recovery.
        freshUrlCache[oldUrl]?.let { cached ->
            if (cached != oldUrl && runCatching { Uri.parse(cached).host }.getOrNull() !in badHostsForPlayback) return cached
        }
        val old = currentPlayable
        val role = when {
            old?.audioUrl != null && (oldUrl == old.audioUrl || sameSignedStream(oldUrl, old.audioUrl)) -> "audio"
            old?.videoUrl != null && (oldUrl == old.videoUrl || sameSignedStream(oldUrl, old.videoUrl)) -> "video"
            else -> "any"
        }
        val profile = activeProfile ?: normalProfile
        val tried = mutableSetOf<String>(oldUrl)
        for (c in collectCandidates(id, profile)) {
            val pool = when (role) {
                "audio" -> c.audio
                "video" -> c.video
                else -> c.video + c.audio
            }
            for (u in pool) {
                if (u in tried || runCatching { Uri.parse(u).host }.getOrNull() in badHostsForPlayback) continue
                tried += u
                val verified = probePlayableUrl(u) ?: continue
                if (verified in tried) continue
                tried += verified
                freshUrlCache[oldUrl] = verified
                if (role == "audio") old?.audioUrl?.let { freshUrlCache[it] = verified }
                if (role == "video") old?.videoUrl?.let { freshUrlCache[it] = verified }
                currentPlayable = when (role) {
                    "audio" -> c.playable.copy(audioUrl = verified)
                    "video" -> c.playable.copy(videoUrl = verified)
                    else -> c.playable
                }
                freshPlayableForId = id to (currentPlayable ?: c.playable)
                lastRefreshAt = System.currentTimeMillis()
                TvLog.add("PLAYER", "403 -> verified fresh URL role=$role host=${runCatching { Uri.parse(verified).host }.getOrNull()}")
                return verified
            }
        }
        TvLog.add("PLAYER", "403 recovery: no verified URL available for role=$role")
        return null
    }

    private fun mapFreshUrl(oldUrl: String, old: PlayableSource?, fresh: PlayableSource): String? {
        return when {
            old?.audioUrl != null && oldUrl == old.audioUrl -> fresh.audioUrl ?: fresh.primaryUrl
            old?.videoUrl != null && oldUrl == old.videoUrl -> fresh.videoUrl ?: fresh.primaryUrl
            old?.audioUrl != null && sameSignedStream(oldUrl, old.audioUrl) -> fresh.audioUrl ?: fresh.primaryUrl
            old?.videoUrl != null && sameSignedStream(oldUrl, old.videoUrl) -> fresh.videoUrl ?: fresh.primaryUrl
            else -> fresh.primaryUrl
        }
    }

    /** Same stream identity ignoring rrN host differences. */
    private fun sameSignedStream(a: String, b: String): Boolean {
        if (a == b) return true
        return try {
            val ua = Uri.parse(a); val ub = Uri.parse(b)
            ua.path == ub.path && ua.getQueryParameter("id") == ub.getQueryParameter("id") && ua.getQueryParameter("itag") == ub.getQueryParameter("itag")
        } catch (_: Exception) { false }
    }

    // YouTube signs stream URLs with the requesting IP. Pin OkHttp to IPv4 so the
    // API call and the media fetch use the same address family and avoid 403s.
    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            return all.filter { it.address.size == 4 }.ifEmpty { all }
        }
    }

    private val client = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // Media playback client: pinned IPv4, NO automatic redirect following (we handle redirects
    // manually in the DataSource so a redirect to a bad/blocked edge doesn't become a silent 403).
    // callTimeout disabled: a throttled 2G media read must never be killed mid-body.
    val mediaClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // Short-lived client for verifying candidate URLs before playback (fail fast on 2G).
    private val probeClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    // YouTube's own player/search API - avoids unreliable public Piped/Invidious mirrors.
    private val innerTubeKey = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    private val innerTubeClientVersion = "20.10.38"
    @Volatile private var resolveLogText = ""
    fun resolveDiagnostics(): String = resolveLogText.take(400)
    private fun logResolve(msg: String) {
        resolveLogText = (resolveLogText + " • " + msg).take(600)
        TvLog.add("RESOLVE", msg)
    }

    // Public Piped/Invidious instances (fallback chain). Order matters; dead instances are skipped.
    private val pipedInstances = listOf(
        "https://api.piped.private.coffee",
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.darkness.services",
        "https://pipedapi.in.projectsegfau.lt",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.drgns.space",
        "https://pipedapi.reallyaweso.me",
        "https://api.piped.yt",
    )
    private val invidiousInstances = listOf(
        "https://invidious.nerdvpn.de",
        "https://inv.nadeko.net",
        "https://yewtu.be",
        "https://invidious.fdn.fr",
        "https://invidious.privacyredirect.com",
        "https://vid.puffyan.us",
        "https://invidious.io.lol",
    )

    // --- Settings keys ---
    private val modeKey = stringPreferencesKey("playback_mode")
    private val presetKey = stringPreferencesKey("preset")
    private val captionsOnKey = booleanPreferencesKey("captions_on")
    private val captionsLangKey = stringPreferencesKey("captions_lang")
    private val audioOnlyKey = booleanPreferencesKey("audio_only")
    private val resolutionKey = stringPreferencesKey("resolution")
    private val renderModeKey = stringPreferencesKey("render_mode")
    private val frameSkipKey = stringPreferencesKey("frame_skip")
    private val speedKey = floatPreferencesKey("speed")
    private val audioCodecKey = stringPreferencesKey("audio_codec")
    private val relayUrlKey = stringPreferencesKey("relay_url")
    private val companionUrlKey = stringPreferencesKey("companion_url")
    private val ttsPitchKey = floatPreferencesKey("tts_pitch")
    private val ttsRateKey = floatPreferencesKey("tts_rate")
    private val ttsVoiceKey = stringPreferencesKey("tts_voice")
    private val ttsPauseKey = intPreferencesKey("tts_pause_ms")
    private val ttsChunkKey = intPreferencesKey("tts_chunk_chars")
    private val recentsKey = stringPreferencesKey("recents_json")
    private val favoritesKey = stringPreferencesKey("favorites_json")
    private val historyKey = stringPreferencesKey("search_history_json")

    val playbackMode: Flow<PlaybackMode> = context.videoDataStore.data.map { p ->
        PlaybackMode.entries.firstOrNull { it.name == p[modeKey] } ?: PlaybackMode.DIRECT
    }
    val preset: Flow<String> = context.videoDataStore.data.map { it[presetKey] ?: "2G" }
    val captions: Flow<CaptionProfile> = context.videoDataStore.data.map { p ->
        CaptionProfile(p[captionsOnKey] ?: false, p[captionsLangKey] ?: "English")
    }
    val audioOnly: Flow<Boolean> = context.videoDataStore.data.map { it[audioOnlyKey] ?: false }
    val resolution: Flow<ResolutionMode> = context.videoDataStore.data.map { p ->
        ResolutionMode.entries.firstOrNull { it.name == p[resolutionKey] } ?: ResolutionMode.P144
    }
    val renderMode: Flow<RenderMode> = context.videoDataStore.data.map { p ->
        RenderMode.entries.firstOrNull { it.name == p[renderModeKey] } ?: RenderMode.NORMAL
    }
    val frameSkip: Flow<FrameSkip> = context.videoDataStore.data.map { p ->
        FrameSkip.entries.firstOrNull { it.name == p[frameSkipKey] } ?: FrameSkip.NONE
    }
    val speed: Flow<Float> = context.videoDataStore.data.map { it[speedKey] ?: 0.75f }
    val audioCodec: Flow<AudioCodecPref> = context.videoDataStore.data.map { p ->
        AudioCodecPref.entries.firstOrNull { it.name == p[audioCodecKey] } ?: AudioCodecPref.OPUS_16K
    }
    val relayUrl: Flow<String> = context.videoDataStore.data.map { it[relayUrlKey] ?: "" }
    val companionUrl: Flow<String> = context.videoDataStore.data.map { it[companionUrlKey] ?: "" }

    /** TTS settings: pitch, rate, preferred voice name ("" = system default), pause between sentences, max chunk chars. */
    data class TtsSettings(
        val pitch: Float = 1.0f,
        val rate: Float = 1.0f,
        val voiceName: String = "",
        val sentencePauseMs: Int = 220,
        val maxChunkChars: Int = 320,
    )
    val ttsSettings: Flow<TtsSettings> = context.videoDataStore.data.map { p ->
        TtsSettings(
            pitch = p[ttsPitchKey] ?: 1.0f,
            rate = p[ttsRateKey] ?: 1.0f,
            voiceName = p[ttsVoiceKey] ?: "",
            sentencePauseMs = p[ttsPauseKey] ?: 220,
            maxChunkChars = p[ttsChunkKey] ?: 320,
        )
    }

    val favorites: Flow<List<VideoItem>> = context.videoDataStore.data.map { prefs ->
        parseVideoList(prefs[favoritesKey] ?: "[]")
    }
    val recents: Flow<List<VideoItem>> = context.videoDataStore.data.map { prefs ->
        parseVideoList(prefs[recentsKey] ?: "[]")
    }
    val searchHistory: Flow<List<SearchEntry>> = context.videoDataStore.data.map { prefs ->
        parseHistory(prefs[historyKey] ?: "[]")
    }

    suspend fun setPlaybackMode(mode: PlaybackMode) = context.videoDataStore.edit { it[modeKey] = mode.name }
    suspend fun setPreset(name: String) = context.videoDataStore.edit { it[presetKey] = name }
    suspend fun setCaptions(enabled: Boolean, lang: String) = context.videoDataStore.edit {
        it[captionsOnKey] = enabled; it[captionsLangKey] = lang
    }
    suspend fun setAudioOnly(v: Boolean) = context.videoDataStore.edit { it[audioOnlyKey] = v }
    suspend fun setResolution(v: ResolutionMode) = context.videoDataStore.edit { it[resolutionKey] = v.name }
    suspend fun setRenderMode(v: RenderMode) = context.videoDataStore.edit { it[renderModeKey] = v.name }
    suspend fun setFrameSkip(v: FrameSkip) = context.videoDataStore.edit { it[frameSkipKey] = v.name }
    suspend fun setSpeed(v: Float) = context.videoDataStore.edit { it[speedKey] = v.coerceIn(0.25f, 2.0f) }
    suspend fun setAudioCodec(v: AudioCodecPref) = context.videoDataStore.edit { it[audioCodecKey] = v.name }
    suspend fun setRelayUrl(v: String) = context.videoDataStore.edit { it[relayUrlKey] = v.trim() }
    suspend fun setCompanionUrl(v: String) = context.videoDataStore.edit { it[companionUrlKey] = v.trim() }
    suspend fun setTtsPitch(v: Float) = context.videoDataStore.edit { it[ttsPitchKey] = v.coerceIn(0.5f, 2.0f) }
    suspend fun setTtsRate(v: Float) = context.videoDataStore.edit { it[ttsRateKey] = v.coerceIn(0.5f, 2.0f) }
    suspend fun setTtsVoice(name: String) = context.videoDataStore.edit { it[ttsVoiceKey] = name }
    suspend fun setTtsPauseMs(ms: Int) = context.videoDataStore.edit { it[ttsPauseKey] = ms.coerceIn(0, 1200) }
    suspend fun setTtsChunkChars(chars: Int) = context.videoDataStore.edit { it[ttsChunkKey] = chars.coerceIn(140, 700) }

    suspend fun applyPreset(name: String) {
        val p = when (name) {
            "Normal" -> normalProfile
            "Tricklenet 💦" -> tricklenetProfile
            else -> twoGProfile
        }
        context.videoDataStore.edit {
            it[presetKey] = p.preset
            it[modeKey] = p.mode.name
            it[captionsOnKey] = p.captions.enabled
            it[captionsLangKey] = p.captions.language
            it[audioOnlyKey] = p.audioOnly
            it[resolutionKey] = p.resolution.name
            it[renderModeKey] = p.renderMode.name
            it[frameSkipKey] = p.frameSkip.name
            it[speedKey] = p.speed
            it[audioCodecKey] = p.audioCodec.name
        }
    }

    suspend fun currentProfile(): ContentProfile {
        val p = context.videoDataStore.data.first()
        return ContentProfile(
            mode = PlaybackMode.entries.firstOrNull { it.name == p[modeKey] } ?: PlaybackMode.DIRECT,
            captions = CaptionProfile(p[captionsOnKey] ?: false, p[captionsLangKey] ?: "English"),
            audioOnly = p[audioOnlyKey] ?: false,
            resolution = ResolutionMode.entries.firstOrNull { it.name == p[resolutionKey] } ?: ResolutionMode.P144,
            renderMode = RenderMode.entries.firstOrNull { it.name == p[renderModeKey] } ?: RenderMode.NORMAL,
            frameSkip = FrameSkip.entries.firstOrNull { it.name == p[frameSkipKey] } ?: FrameSkip.NONE,
            speed = p[speedKey] ?: 0.75f,
            audioCodec = AudioCodecPref.entries.firstOrNull { it.name == p[audioCodecKey] } ?: AudioCodecPref.OPUS_16K,
            preset = p[presetKey] ?: "2G",
        )
    }

    private fun parseVideoList(json: String): List<VideoItem> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            VideoItem(
                id = o.optString("id"),
                title = o.optString("title"),
                uploader = o.optString("uploader"),
                duration = o.optString("duration"),
                thumbnailUrl = o.optString("thumbnailUrl").ifBlank { null },
                url = o.optString("url"),
                views = o.optString("views"),
                published = o.optString("published"),
                publishedAt = o.optLong("publishedAt"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private fun parseHistory(json: String): List<SearchEntry> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            SearchEntry(
                query = o.optString("query"),
                mode = SearchMode.entries.firstOrNull { it.name == o.optString("mode") } ?: SearchMode.NAME,
                at = o.optLong("at"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private suspend fun saveVideoList(key: androidx.datastore.preferences.core.Preferences.Key<String>, list: List<VideoItem>) {
        val arr = JSONArray()
        list.take(50).forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id); put("title", v.title); put("uploader", v.uploader)
                put("duration", v.duration); put("thumbnailUrl", v.thumbnailUrl ?: "")
                put("url", v.url); put("views", v.views)
                put("published", v.published); put("publishedAt", v.publishedAt)
            })
        }
        context.videoDataStore.edit { it[key] = arr.toString() }
    }

    suspend fun addRecent(item: VideoItem) {
        val current = parseVideoList(context.videoDataStore.data.first()[recentsKey] ?: "[]")
            .filterNot { it.id == item.id }.toMutableList()
        current.add(0, item)
        saveVideoList(recentsKey, current)
    }
    suspend fun toggleFavorite(item: VideoItem) {
        val current = parseVideoList(context.videoDataStore.data.first()[favoritesKey] ?: "[]").toMutableList()
        if (current.any { it.id == item.id }) current.removeAll { it.id == item.id } else current.add(0, item)
        saveVideoList(favoritesKey, current)
    }
    suspend fun isFavorite(id: String): Boolean =
        parseVideoList(context.videoDataStore.data.first()[favoritesKey] ?: "[]").any { it.id == id }

    suspend fun addSearchHistory(query: String, mode: SearchMode) {
        val cur = parseHistory(context.videoDataStore.data.first()[historyKey] ?: "[]")
            .filterNot { it.query.equals(query, true) && it.mode == mode }.toMutableList()
        cur.add(0, SearchEntry(query, mode))
        val arr = JSONArray()
        cur.take(20).forEach { e -> arr.put(JSONObject().apply { put("query", e.query); put("mode", e.mode.name); put("at", e.at) }) }
        context.videoDataStore.edit { it[historyKey] = arr.toString() }
    }
    suspend fun clearHistory() = context.videoDataStore.edit { it[historyKey] = "[]" }

    // --- Search / resolve ---
    fun extractVideoId(input: String): String? {
        val t = input.trim()
        if (t.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) return t
        val patterns = listOf(
            Regex("[?&]v=([a-zA-Z0-9_-]{11})"),
            Regex("youtu\\.be/([a-zA-Z0-9_-]{11})"),
            Regex("/shorts/([a-zA-Z0-9_-]{11})"),
            Regex("/embed/([a-zA-Z0-9_-]{11})"),
        )
        for (p in patterns) p.find(t)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    suspend fun search(query: String, mode: SearchMode, age: AgeFilter = AgeFilter.ANY): List<VideoItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        if (mode == SearchMode.URL) {
            val id = extractVideoId(q)
            if (id != null) {
                val info = fetchStreams(id)
                return@withContext listOf(
                    VideoItem(id, info?.title ?: "Video $id", info?.uploader ?: "", "", "https://i.ytimg.com/vi/$id/hqdefault.jpg", "/watch?v=$id",
                        views = info?.views ?: "", published = info?.published ?: "", publishedAt = info?.publishedAt ?: 0L)
                )
            }
            // non-youtube direct URL: return as a direct playable item
            if (q.startsWith("http://") || q.startsWith("https://")) {
                return@withContext listOf(VideoItem("direct", q.substringAfterLast('/').ifBlank { "Direct video" }, "Direct URL", "", null, q))
            }
        }

        val searchQuery = when (mode) {
            SearchMode.CHANNEL -> "$q channel"
            else -> q
        }

        // YouTube's own search first: supports the upload-date filter and returns "publishedTimeText".
        val directResults = searchDirect(q, age)
        if (directResults.isNotEmpty()) return@withContext directResults

        // Try Piped instances
        for (base in pipedInstances) {
            try {
                val url = "$base/search?q=${URLEncoder.encode(searchQuery, "UTF-8")}&filter=videos"
                val req = Request.Builder().url(url).header("User-Agent", "TricklenetWorldTV/1.0").build()
                mediaClient.newBuilder().followRedirects(false).build().newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val root = JSONObject(body)
                    val items = root.optJSONArray("items") ?: JSONArray()
                    val out = mutableListOf<VideoItem>()
                    for (i in 0 until items.length()) {
                        val o = items.optJSONObject(i) ?: continue
                        if (o.optString("type", "stream") != "stream") continue
                        val videoUrl = o.optString("url") // /watch?v=...
                        val id = extractVideoId("https://youtube.com$videoUrl") ?: videoUrl.substringAfter("v=").substringBefore("&")
                        val thumb = o.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" }
                        val durSec = o.optInt("duration", -1)
                        val uploadedText = o.optString("uploaded", "").ifBlank { o.optString("uploadedDate", "") }
                        out.add(
                            VideoItem(
                                id = id,
                                title = o.optString("title", "Untitled"),
                                uploader = o.optString("uploaderName", ""),
                                duration = formatDur(durSec),
                                thumbnailUrl = thumb,
                                url = if (videoUrl.startsWith("/")) videoUrl else "/watch?v=$id",
                                views = formatViews(o.optLong("views", -1)),
                                published = uploadedText,
                                publishedAt = VideoAge.parseToMillis(uploadedText),
                            )
                        )
                        if (out.size >= 25) break
                    }
                    if (out.isNotEmpty()) return@withContext out
                }
            } catch (_: Exception) { /* try next */ }
        }

        // Fallback: Invidious
        for (base in invidiousInstances) {
            try {
                val url = "$base/api/v1/search?q=${URLEncoder.encode(searchQuery, "UTF-8")}&type=video"
                val req = Request.Builder().url(url).header("User-Agent", "TricklenetWorldTV/1.0").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val arr = JSONArray(resp.body?.string() ?: return@use)
                    val out = mutableListOf<VideoItem>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("videoId")
                        if (id.isBlank()) continue
                        val pubSec = o.optLong("published", 0L)
                        val pubText = o.optString("publishedText", "")
                        out.add(
                            VideoItem(
                                id = id,
                                title = o.optString("title", "Untitled"),
                                uploader = o.optString("author", ""),
                                duration = formatDur(o.optInt("lengthSeconds", -1)),
                                thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                url = "/watch?v=$id",
                                views = formatViews(o.optLong("viewCount", -1)),
                                published = pubText,
                                publishedAt = if (pubSec > 0) pubSec * 1000L else VideoAge.parseToMillis(pubText),
                            )
                        )
                        if (out.size >= 25) break
                    }
                    if (out.isNotEmpty()) return@withContext out
                }
            } catch (_: Exception) { /* try next */ }
        }
        val fallbackResults = searchDirect(q, age)
        if (fallbackResults.isNotEmpty()) return@withContext fallbackResults
        emptyList()
    }

    /** Search YouTube directly; used when public Piped/Invidious mirrors are unreachable. */
    suspend fun searchDirect(query: String, age: AgeFilter = AgeFilter.ANY): List<VideoItem> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "ANDROID")
                        put("clientVersion", innerTubeClientVersion)
                        put("androidSdkVersion", 30)
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("query", query)
                age.params?.let { put("params", it) }
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?key=$innerTubeKey")
                .header("Content-Type", "application/json; charset=utf-8")
                .header("User-Agent", "com.google.android.youtube/$innerTubeClientVersion (Linux; U; Android 11) gzip")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val o = JSONObject(resp.body?.string() ?: return@withContext emptyList())
                val out = mutableListOf<VideoItem>()
                val sections = o.optJSONObject("contents")
                    ?.optJSONObject("sectionListRenderer")
                    ?.optJSONArray("contents") ?: JSONArray()
                for (s in 0 until sections.length()) {
                    val items = sections.optJSONObject(s)
                        ?.optJSONObject("itemSectionRenderer")
                        ?.optJSONArray("contents") ?: continue
                    for (i in 0 until items.length()) {
                        val v = items.optJSONObject(i)?.optJSONObject("compactVideoRenderer")
                            ?: items.optJSONObject(i)?.optJSONObject("videoRenderer") ?: continue
                        val id = v.optString("videoId", "")
                        if (id.isBlank()) continue
                        val title = v.optJSONObject("title")?.optJSONArray("runs")
                            ?.let { runs -> (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text", "") ?: "" } }
                            ?.ifBlank { v.optJSONObject("title")?.optString("simpleText", "Video") ?: "Video" }
                            ?: "Video"
                        val uploader = v.optJSONObject("longBylineText")?.optJSONArray("runs")
                            ?.let { runs -> (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text", "") ?: "" } }
                            ?: v.optJSONObject("ownerText")?.optJSONArray("runs")
                                ?.let { runs -> (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text", "") ?: "" } }
                                ?: ""
                        val dur = v.optJSONObject("lengthText")?.optString("simpleText", "")
                            ?: v.optJSONObject("lengthSeconds")?.optString("simpleText", "") ?: ""
                        val views = v.optJSONObject("viewCountText")?.optString("simpleText", "") ?: ""
                        val pt = v.optJSONObject("publishedTimeText")
                        val published = pt?.optString("simpleText", "")?.ifBlank { null }
                            ?: pt?.optJSONArray("runs")?.let { runs -> (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text", "") ?: "" } }?.ifBlank { null }
                            ?: v.optString("publishedTimeText", "")
                        out.add(VideoItem(id, title, uploader ?: "", dur ?: "", "https://i.ytimg.com/vi/$id/hqdefault.jpg", "/watch?v=$id", views,
                            published = published, publishedAt = VideoAge.parseToMillis(published)))
                        if (out.size >= 25) return@withContext out
                    }
                }
                return@withContext out
            }
        } catch (_: Exception) {}
        emptyList()
    }

    /** Resolve directly against YouTube's Innertube API (no third-party instances). */
    suspend fun fetchStreamsDirect(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        // IOS_PRODUCER is the primary signed-stream source: no GVS PO token required, H.264/mp4a,
        // and its URLs accept arbitrary bounded/mid-file Range requests (~9 KB response).
        var info = fetchInnertubeStreams(videoId, iosProducerProfile, log = true)
            ?: fetchInnertubeStreams(videoId, visionOsProfile, log = true)
            ?: return@withContext null
        // Tiny WEB player call supplies publishDate / uploadDate (and visitor data for recovery).
        val dateInfo = fetchUploadDateWeb(videoId)
        // IOS_PRODUCER returns no caption tracks; grab them from ANDROID only when captions are on.
        if (info.captions.isEmpty() && runCatching { currentProfile() }.getOrNull()?.captions?.enabled == true) {
            val capInfo = fetchInnertubeStreams(videoId, androidProfile, log = false)
            if (capInfo != null && capInfo.captions.isNotEmpty()) info = info.copy(captions = capInfo.captions)
        }
        info.copy(published = dateInfo.first, publishedAt = dateInfo.second)
    }

    /**
     * Lean Innertube player call for a chosen client profile. Used both for normal resolution and
     * for 403 recovery (where switching client/version yields a differently-signed URL).
     */
    private fun fetchInnertubeStreams(
        videoId: String,
        profile: InnertubeProfile,
        log: Boolean = false
    ): StreamInfo? = try {
        val payload = JSONObject().apply {
            put("context", profileContext(profile))
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }.toString()
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?key=$innerTubeKey")
            .apply { profileHeaders(profile).forEach { (k, v) -> header(k, v) } }
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                if (log) logResolve("YouTube direct HTTP ${resp.code}")
                return@use null
            }
            val o = JSONObject(resp.body?.string() ?: return@use null)
            o.optJSONObject("responseContext")?.optString("visitorData", "")?.let { vd ->
                if (vd.isNotBlank()) cachedVisitorData = vd
            }
            val play = o.optJSONObject("playabilityStatus")
            val status = play?.optString("status", "") ?: ""
            if (status != "OK") {
                if (log) logResolve("YouTube direct: $status ${play?.optString("reason", "")?.take(60).orEmpty()}")
                return@use null
            }
            parseInnertubePlayer(o, profile.tag, log)
        }
    } catch (e: Exception) {
        if (log) logResolve("YouTube direct: ${e.javaClass.simpleName} ${e.message?.take(60).orEmpty()}")
        null
    }

    private fun parseInnertubePlayer(o: JSONObject, clientName: String, log: Boolean = false): StreamInfo? {
        val vd = o.optJSONObject("videoDetails") ?: JSONObject()
        val title = vd.optString("title", "Video")
        val desc = vd.optString("shortDescription", "")
        val captions = mutableListOf<CaptionTrack>()
        val tracks = o.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks") ?: JSONArray()
        for (i in 0 until tracks.length()) {
            val t = tracks.optJSONObject(i) ?: continue
            val code = t.optString("languageCode", "")
            val name = t.optJSONObject("name")?.optString("simpleText", code) ?: code
            val url = t.optString("baseUrl", "")
            if (url.isNotBlank()) captions.add(CaptionTrack(code, name, url))
        }
        val sd = o.optJSONObject("streamingData") ?: JSONObject()

        // Progressive (video+audio) streams: prefer the smallest playable one for 2G.
        var videoUrl: String? = null
        var bestVideoScore = Int.MAX_VALUE
        var progressiveHeight = 0
        var progressiveBitrate = 0
        val formats = sd.optJSONArray("formats") ?: JSONArray()
        for (i in 0 until formats.length()) {
            val f = formats.optJSONObject(i) ?: continue
            val u = f.optString("url").ifBlank { null } ?: continue
            val br = f.optInt("bitrate", Int.MAX_VALUE)
            val h = f.optInt("height", 9999)
            val score = br + (h * 1000)
            if (score < bestVideoScore || videoUrl == null) {
                bestVideoScore = score
                videoUrl = u
                progressiveHeight = h
                progressiveBitrate = br
            }
        }
        val adaptive = sd.optJSONArray("adaptiveFormats") ?: JSONArray()

        val videoVariants = mutableListOf<MediaVariant>()
        val audioVariants = mutableListOf<MediaVariant>()
        for (i in 0 until adaptive.length()) {
            val f = adaptive.optJSONObject(i) ?: continue
            val type = f.optString("mimeType", "")
            val u = f.optString("url").ifBlank { null } ?: continue
            val br = f.optInt("bitrate", 500000)
            val h = f.optInt("height", 0)
            when {
                type.startsWith("video/") && h > 0 -> videoVariants += MediaVariant(u, h, br, type)
                type.startsWith("audio/") -> audioVariants += MediaVariant(u, 0, br, type)
            }
        }
        if (videoVariants.isEmpty() && videoUrl == null) {
            for (i in 0 until adaptive.length()) {
                val f = adaptive.optJSONObject(i) ?: continue
                if (!f.optString("mimeType", "").startsWith("video/")) continue
                val u = f.optString("url").ifBlank { null } ?: continue
                videoVariants += MediaVariant(u, f.optInt("height", 9999).takeIf { it > 0 } ?: 9999, f.optInt("bitrate", 500000), f.optString("mimeType", ""))
            }
        }
        if (videoUrl != null || videoVariants.isNotEmpty() || audioVariants.isNotEmpty()) {
            if (log) logResolve("YouTube direct OK (prog=${videoUrl != null} v=${videoVariants.size} a=${audioVariants.size})")
            return StreamInfo(
                videoUrl = videoUrl,
                audioUrl = audioVariants.minByOrNull { it.bitrate }?.url,
                title = title,
                description = desc,
                captions = captions,
                videoMuxed = videoUrl != null,
                adaptiveVideo = videoVariants,
                adaptiveAudio = audioVariants,
                progressiveHeight = progressiveHeight,
                progressiveBitrate = progressiveBitrate,
                uploader = vd.optString("author", ""),
                views = formatViews(vd.optString("viewCount", "").toLongOrNull() ?: -1L),
            )
        }
        if (log) logResolve("YouTube direct [$clientName]: no playable URLs")
        return null
    }

    /**
     * Publish/upload date from YouTube's WEB player response. The WEB client is "UNPLAYABLE" for
     * streaming but still returns microformat.publishDate (ISO-8601) in a ~5 KB gzipped body.
     * Returns (rawDateText, epochMillis); ("", 0) when unavailable.
     */
    private fun fetchUploadDateWeb(videoId: String): Pair<String, Long> {
        return try {
            val payload = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20240726.00.00")
                        put("hl", "en")
                        put("gl", "US")
                    })
                })
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }.toString()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?key=$innerTubeKey")
                .header("Content-Type", "application/json; charset=utf-8")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return Pair("", 0L)
                val o = JSONObject(resp.body?.string() ?: return Pair("", 0L))
                o.optJSONObject("responseContext")?.optString("visitorData", "")?.let { vd ->
                    if (vd.isNotBlank()) cachedVisitorData = vd
                }
                val mf = o.optJSONObject("microformat")?.optJSONObject("playerMicroformatRenderer")
                val iso = mf?.optString("publishDate", "")?.ifBlank { null }
                    ?: mf?.optString("uploadDate", "")?.ifBlank { null }
                    ?: ""
                if (iso.isBlank()) return Pair("", 0L)
                val ms = VideoAge.parseToMillis(iso)
                val pretty = runCatching {
                    java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.US).format(java.util.Date(ms))
                }.getOrNull().orEmpty()
                logResolve("uploadDate=$pretty")
                Pair(pretty.ifBlank { iso }, ms)
            }
        } catch (e: Exception) {
            TvLog.add("RESOLVE", "uploadDate lookup failed: ${e.javaClass.simpleName}")
            Pair("", 0L)
        }
    }

    suspend fun fetchStreams(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        resolveLogText = ""
        logResolve("Direct YouTube resolver")
        fetchStreamsDirect(videoId)?.let { return@withContext it }

        // Fallback 1: public Piped instances
        for (base in pipedInstances) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        logResolve("Piped $host: HTTP ${resp.code}")
                        return@use
                    }
                    val o = JSONObject(resp.body?.string() ?: return@use)
                    val title = o.optString("title", "Video")
                    val desc = o.optString("description", "")
                    val captions = mutableListOf<CaptionTrack>()
                    val subs = o.optJSONArray("subtitles") ?: JSONArray()
                    for (i in 0 until subs.length()) {
                        val s = subs.optJSONObject(i) ?: continue
                        captions.add(CaptionTrack(s.optString("code"), s.optString("name", s.optString("code")), s.optString("url")))
                    }
                    val audioStreams = o.optJSONArray("audioStreams") ?: JSONArray()
                    var audioUrl: String? = null
                    var bestAudioScore = Int.MAX_VALUE
                    for (i in 0 until audioStreams.length()) {
                        val a = audioStreams.optJSONObject(i) ?: continue
                        val u = a.optString("url").ifBlank { null } ?: continue
                        val br = a.optInt("bitrate", 500000)
                        val mime = a.optString("mimeType", "")
                        val score = br + if (mime.contains("webm") || mime.contains("opus")) 0 else 100000
                        if (score < bestAudioScore || audioUrl == null) { bestAudioScore = score; audioUrl = u }
                    }
                    val videoStreams = o.optJSONArray("videoStreams") ?: JSONArray()
                    var chosenVideo: String? = null
                    var chosenScore = Int.MAX_VALUE
                    for (i in 0 until videoStreams.length()) {
                        val v = videoStreams.optJSONObject(i) ?: continue
                        val u = v.optString("url").ifBlank { null } ?: continue
                        val h = v.optInt("height", 9999)
                        val progressive = !v.optBoolean("videoOnly", false)
                        val score = h + if (progressive) 0 else 100000
                        if (score < chosenScore || chosenVideo == null) { chosenScore = score; chosenVideo = u }
                    }
                    if (chosenVideo == null) chosenVideo = o.optString("hls").ifBlank { null }
                    if (chosenVideo != null || audioUrl != null) {
                        logResolve("Piped OK: $host")
                        return@withContext StreamInfo(chosenVideo, audioUrl, title, desc, captions)
                    }
                    logResolve("Piped $host: no streams")
                }
            } catch (e: Exception) {
                logResolve("Piped $host: ${e.javaClass.simpleName} ${e.message?.take(50).orEmpty()}")
            }
        }

        // Fallback 2: public Invidious instances
        for (base in invidiousInstances) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val urls = listOf("$base/api/v1/videos/$videoId?local=true", "$base/api/v1/videos/$videoId")
                var obj: JSONObject? = null
                for (u in urls) {
                    try {
                        val req = Request.Builder().url(u).header("User-Agent", "TricklenetWorldTV/1.0").build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) { logResolve("Invidious $host: HTTP ${resp.code}"); return@use }
                            val jo = JSONObject(resp.body?.string() ?: return@use)
                            if (jo.has("title") || jo.has("formatStreams") || jo.has("adaptiveFormats")) obj = jo
                        }
                        if (obj != null) break
                    } catch (e: Exception) {
                        logResolve("Invidious $host: ${e.javaClass.simpleName} ${e.message?.take(50).orEmpty()}")
                    }
                }
                val o = obj ?: continue
                val title = o.optString("title", "Video")
                val desc = o.optString("description", "")
                val captions = mutableListOf<CaptionTrack>()
                val caps = o.optJSONArray("captions") ?: JSONArray()
                for (i in 0 until caps.length()) {
                    val c = caps.optJSONObject(i) ?: continue
                    val code = c.optString("language_code", c.optString("languageCode", ""))
                    val url = c.optString("url").let { if (it.startsWith("/")) "$base$it" else it }
                    if (url.isNotBlank()) captions.add(CaptionTrack(code, c.optString("label", code), url))
                }
                var audioUrl: String? = null
                var bestAudioScore = Int.MAX_VALUE
                val adaptive = o.optJSONArray("adaptiveFormats") ?: JSONArray()
                for (i in 0 until adaptive.length()) {
                    val a = adaptive.optJSONObject(i) ?: continue
                    val type = a.optString("type", "")
                    if (!type.startsWith("audio/")) continue
                    val u = a.optString("url").ifBlank { null } ?: continue
                    val br = a.optString("bitrate").toIntOrNull() ?: 500000
                    val score = br + if (type.contains("opus")) 0 else 100000
                    if (score < bestAudioScore || audioUrl == null) { bestAudioScore = score; audioUrl = u }
                }
                var chosenVideo: String? = null
                var chosenScore = Int.MAX_VALUE
                val formats = o.optJSONArray("formatStreams") ?: JSONArray()
                for (i in 0 until formats.length()) {
                    val v = formats.optJSONObject(i) ?: continue
                    val u = v.optString("url").ifBlank { null } ?: continue
                    val q = v.optString("qualityLabel", v.optString("quality", ""))
                    val h = Regex("\\d+").find(q)?.value?.toIntOrNull() ?: 9999
                    if (h < chosenScore || chosenVideo == null) { chosenScore = h; chosenVideo = u }
                }
                if (chosenVideo == null) chosenVideo = o.optString("hlsUrl").ifBlank { null }
                if (chosenVideo == null) {
                    for (i in 0 until adaptive.length()) {
                        val a = adaptive.optJSONObject(i) ?: continue
                        if (!a.optString("type", "").startsWith("video/")) continue
                        val u = a.optString("url").ifBlank { null } ?: continue
                        chosenVideo = u
                        break
                    }
                }
                if (chosenVideo != null || audioUrl != null) {
                    logResolve("Invidious OK: $host")
                    return@withContext StreamInfo(chosenVideo, audioUrl, title, desc, captions)
                }
                logResolve("Invidious $host: no streams")
            } catch (e: Exception) {
                logResolve("Invidious $host: ${e.javaClass.simpleName} ${e.message?.take(50).orEmpty()}")
            }
        }
        logResolve("All resolvers failed")
        null
    }

    /**
     * Chooses what to play for the given profile.
     *  - Audio-only profile -> best audio stream (video URL as last resort).
     *  - Video profile:
     *      1. a progressive (muxed video+audio) format that fits the requested max height;
     *      2. otherwise adaptive video-only + audio-only merged (so both tracks always play);
     *      3. if no audio exists, the video alone.
     * Normal mode (360p) prefers progressive 360p (itag 18) which is the most reliable muxed format.
     */
    fun resolvePlayable(info: StreamInfo, pref: ContentProfile): PlayableSource {
        val wantsAudioOnly = pref.audioOnly || pref.resolution == ResolutionMode.AUDIO_ONLY
        val audio = info.adaptiveAudio.minByOrNull { it.bitrate }?.url ?: info.audioUrl
        val maxH = pref.resolution.maxHeight.takeIf { it > 0 } ?: 360

        if (wantsAudioOnly) {
            // Prefer a compact adaptive audio stream; fall back to any video URL if needed.
            return PlayableSource(videoUrl = null, audioUrl = audio ?: info.videoUrl, audioOnly = true, label = "Audio")
        }

        // 1) Progressive/muxed video+audio that fits the requested height.
        val prog = info.videoUrl
        val progFits = prog != null && info.videoMuxed &&
            (info.progressiveHeight <= 0 || info.progressiveHeight <= maxH || pref.preset == "Normal")
        if (progFits && pref.preset == "Normal") {
            // Normal mode: single muxed progressive stream (most reliable, audio+video together).
            return PlayableSource(videoUrl = prog, audioUrl = null, audioOnly = false, merged = false,
                label = "Video ${if (info.progressiveHeight > 0) "${info.progressiveHeight}p" else ""}".trim())
        }

        // 2) Adaptive video-only + audio-only merged: pick the smallest video that fits maxHeight.
        val chosenVideo = info.adaptiveVideo
            .filter { it.height <= maxH }
            .minByOrNull { it.bitrate }
            ?: info.adaptiveVideo.minByOrNull { it.bitrate }
        if (chosenVideo != null) {
            if (audio != null) {
                return PlayableSource(videoUrl = chosenVideo.url, audioUrl = audio, audioOnly = false, merged = true,
                    label = "Video ${chosenVideo.height}p + audio")
            }
            if (prog != null && info.videoMuxed) {
                return PlayableSource(videoUrl = prog, audioUrl = null, audioOnly = false, merged = false,
                    label = "Video ${if (info.progressiveHeight > 0) "${info.progressiveHeight}p" else ""}".trim())
            }
            return PlayableSource(videoUrl = chosenVideo.url, audioUrl = null, audioOnly = false, merged = false,
                label = "Video-only ${chosenVideo.height}p")
        }

        // 3) Progressive muxed fallback (may be taller than requested, still has both tracks).
        if (prog != null && info.videoMuxed) {
            return PlayableSource(videoUrl = prog, audioUrl = null, audioOnly = false, merged = false,
                label = "Video ${if (info.progressiveHeight > 0) "${info.progressiveHeight}p" else ""}".trim())
        }

        // 4) Whatever we have.
        if (prog != null) return PlayableSource(videoUrl = prog, audioUrl = audio, audioOnly = false, merged = audio != null)
        if (audio != null) return PlayableSource(videoUrl = null, audioUrl = audio, audioOnly = true, label = "Audio")
        return PlayableSource(videoUrl = null, audioUrl = null, audioOnly = true)
    }

    fun pickVideoUrl(info: StreamInfo, pref: ContentProfile): String? = resolvePlayable(info, pref).primaryUrl


    data class ProbeResult(
        val ok: Boolean,
        val httpCode: Int,
        val contentType: String,
        val contentLength: Long,
        val finalHost: String,
        val error: String = "",
        val acceptRanges: String = ""
    )

    suspend fun probeUrl(url: String): ProbeResult = withContext(Dispatchers.IO) {
        try {
            TvLog.add("PROBE", "probing host=${runCatching { java.net.URI(url).host }.getOrNull()}")
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "com.google.android.youtube/$innerTubeClientVersion (Linux; U; Android 11) gzip")
                .header("Referer", "https://www.youtube.com/")
                .header("Accept-Encoding", "identity")
                .header("Range", "bytes=0-1023")
                .get()
                .build()
            mediaClient.newBuilder().followRedirects(false).build().newCall(req).execute().use { resp ->
                val body = if (!resp.isSuccessful) runCatching { resp.body?.string()?.take(120) }.getOrNull().orEmpty() else ""
                val loc = resp.header("Location", "") ?: ""
                val locHost = runCatching { Uri.parse(loc).host ?: "" }.getOrNull().orEmpty()
                val errMsg = listOf(body.replace("\n"," ").take(120), if (loc.isNotBlank()) "locHost=$locHost" else "").filter { it.isNotBlank() }.joinToString(" | ")
                val contentRange = resp.header("Content-Range", "") ?: ""
                val totalLen = Regex("""/(\\d+)""").find(contentRange)?.groupValues?.get(1)?.toLongOrNull()
                val r = ProbeResult(
                    ok = resp.isSuccessful,
                    httpCode = resp.code,
                    contentType = resp.header("Content-Type", "") ?: "",
                    contentLength = totalLen ?: (resp.body?.contentLength() ?: -1L),
                    finalHost = resp.request.url.host,
                    error = errMsg.take(180),
                    acceptRanges = resp.header("Accept-Ranges", "") ?: ""
                )
                TvLog.add("PROBE", "http=${r.httpCode} type=${r.contentType} len=${r.contentLength} host=${r.finalHost} locHost=$locHost err=${body.replace("\n"," ").take(80)} hasN=${url.contains("&n=")} ip=${runCatching { Uri.parse(url).getQueryParameter("ip")?.take(18) }.getOrNull()}")
                r
            }
        } catch (e: Exception) {
            TvLog.add("PROBE", "exception ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            ProbeResult(false, -1, "", -1L, "", "${e.javaClass.simpleName}: ${e.message?.take(120)}")
        }
    }

    fun exportDebugReport(appVersion: String = ""): String = buildString {
        appendLine("Tricklenet World TV debug report ${appVersion}")
        appendLine("time=${java.util.Date()}")
        appendLine("resolve=${resolveDiagnostics()}")
        appendLine()
        appendLine(TvLog.dump())
    }

    data class VideoInfoText(
        val title: String,
        val description: String,
        val captions: List<CaptionTrack>,
        val transcript: String = "",
        val hasVideo: Boolean = false,
        val hasAudio: Boolean = false,
        val uploader: String = "",
        val views: String = "",
        val lengthSeconds: Int = 0,
        val published: String = "",
        val publishedAt: Long = 0L,
    )

    suspend fun fetchVideoInfoOnly(videoIdOrUrl: String): VideoInfoText? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrUrl) ?: videoIdOrUrl
        try {
            val reqBody = JSONObject().apply {
                put("context", JSONObject().put("client", JSONObject().apply {
                    put("clientName", "ANDROID"); put("clientVersion", innerTubeClientVersion)
                    put("androidSdkVersion", 30); put("hl", "en"); put("gl", "US")
                }))
                put("videoId", videoId); put("contentCheckOk", true); put("racyCheckOk", true)
            }.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?key=$innerTubeKey")
                .post(reqBody)
                .header("Content-Type", "application/json")
                .header("User-Agent", "com.google.android.youtube/$innerTubeClientVersion (Linux; U; Android 11) gzip")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string() ?: return@use
                    val o = JSONObject(body)
                    val details = o.optJSONObject("videoDetails") ?: JSONObject()
                    val title = details.optString("title", "Video")
                    val desc = details.optString("shortDescription", "")
                    val captions = mutableListOf<CaptionTrack>()
                    val tracks = o.optJSONObject("captions")?.optJSONObject("playerCaptionsTracklistRenderer")?.optJSONArray("captionTracks") ?: JSONArray()
                    for (i in 0 until tracks.length()) {
                        val tr = tracks.optJSONObject(i) ?: continue
                        val code = tr.optString("languageCode")
                        val name = tr.optJSONObject("name")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text") ?: code
                        val url = tr.optString("baseUrl")
                        if (url.isNotBlank()) captions.add(CaptionTrack(code, name, url))
                    }
                    val sd = o.optJSONObject("streamingData") ?: JSONObject()
                    val hasVideo = (sd.optJSONArray("formats")?.length() ?: 0) > 0 || (sd.optJSONArray("adaptiveFormats")?.length() ?: 0) > 0
                    val hasAudio = hasVideo
                    val dateInfo = fetchUploadDateWeb(videoId)
                    return@withContext VideoInfoText(
                        title, desc, captions, hasVideo = hasVideo, hasAudio = hasAudio,
                        uploader = details.optString("author", ""),
                        views = formatViews(details.optString("viewCount", "").toLongOrNull() ?: -1L),
                        lengthSeconds = details.optString("lengthSeconds", "0").toIntOrNull() ?: 0,
                        published = dateInfo.first,
                        publishedAt = dateInfo.second,
                    )
                }
            }
        } catch (e: Exception) {
            TvLog.add("INFO", "fetchVideoInfoOnly failed: ${e.javaClass.simpleName} ${e.message?.take(120)}")
        }
        for (base in pipedInstances.take(3)) {
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val o = JSONObject(resp.body?.string() ?: return@use)
                    val title = o.optString("title", "Video")
                    val desc = o.optString("description", "")
                    val captions = mutableListOf<CaptionTrack>()
                    val subs = o.optJSONArray("subtitles") ?: JSONArray()
                    for (i in 0 until subs.length()) {
                        val s = subs.optJSONObject(i) ?: continue
                        captions.add(CaptionTrack(s.optString("code"), s.optString("name", s.optString("code")), s.optString("url")))
                    }
                    val pubText = o.optString("uploadDate", "").ifBlank { o.optString("publishedText", "") }
                    return@withContext VideoInfoText(
                        title, desc, captions, hasVideo = true, hasAudio = true,
                        uploader = o.optString("uploader", ""),
                        views = formatViews(o.optLong("views", -1L)),
                        lengthSeconds = o.optInt("duration", 0),
                        published = pubText,
                        publishedAt = o.optLong("uploadDateTimestamp", 0L) * 1000L + VideoAge.parseToMillis(pubText),
                    )
                }
            } catch (_: Exception) {}
        }
        null
    }

    suspend fun fetchTranscript(videoIdOrUrl: String, preferred: CaptionTrack? = null): String = withContext(Dispatchers.IO) {
        fun cleanText(s: String): String = s
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
            .replace("&#xa0;", " ").replace("\\u0026", "&")
            .replace(Regex("<[^>]+>"), " ")
            .replace("\\n", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun parseJson3(body: String): String {
            val o = JSONObject(body)
            val events = o.optJSONArray("events") ?: JSONArray()
            val lines = mutableListOf<String>()
            for (i in 0 until events.length()) {
                val ev = events.optJSONObject(i) ?: continue
                val segs = ev.optJSONArray("segs") ?: continue
                val line = buildString {
                    for (j in 0 until segs.length()) append(segs.optJSONObject(j)?.optString("utf8", "") ?: "")
                }.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
                if (line.isNotBlank() && line != "[Music]" && line != "[Applause]" && line != "[Laughter]") lines.add(line)
            }
            val dedup = mutableListOf<String>()
            for (l in lines) {
                if (l.isBlank()) continue
                val prev = dedup.lastOrNull()
                if (prev == l) continue
                // skip tiny overlaps
                if (prev != null && l.startsWith(prev) && l.length - prev.length < 8) { dedup[dedup.lastIndex] = l; continue }
                dedup.add(l)
            }
            return dedup.joinToString("\n").trim()
        }

        fun parseXmlOrVtt(body: String): String {
            val xmlMatches = Regex("<text[^>]*>([\\s\\S]*?)</text>").findAll(body).map {
                cleanText(it.groupValues[1])
            }.filter { it.isNotBlank() }.toList()
            if (xmlMatches.isNotEmpty()) {
                val dedup = mutableListOf<String>()
                for (l in xmlMatches) {
                    if (l.isBlank()) continue
                    val prev = dedup.lastOrNull()
                    if (prev == l) continue
                    if (prev != null && l.startsWith(prev) && l.length - prev.length < 8) { dedup[dedup.lastIndex] = l; continue }
                    dedup.add(l)
                }
                return dedup.joinToString("\n").trim()
            }
            val lines = body.lines().map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("WEBVTT") && !it.startsWith("Kind:") && !it.startsWith("Language:") && !it.contains("-->") && !it.matches(Regex("^\\d+$")) }
                .map { cleanText(it) }
                .filter { it.isNotBlank() }
            val dedup = mutableListOf<String>()
            for (l in lines) {
                if (l.isBlank()) continue
                val prev = dedup.lastOrNull()
                if (prev == l) continue
                if (prev != null && l.startsWith(prev) && l.length - prev.length < 8) { dedup[dedup.lastIndex] = l; continue }
                dedup.add(l)
            }
            return dedup.joinToString("\n").trim()
        }

        fun fetchOne(url: String): String {
            val req = Request.Builder().url(url)
                .header("User-Agent", "com.google.android.youtube/$innerTubeClientVersion (Linux; U; Android 11) gzip")
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Accept-Encoding", "identity")
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                TvLog.add("CAPTION", "http=${resp.code} len=${body.length} fmt=${if(url.contains("fmt=json3")) "json3" else if(url.contains("fmt=srv3")) "srv3" else "raw"} host=${runCatching{Uri.parse(url).host}.getOrNull()}")
                if (!resp.isSuccessful) return ""
                val parsed = if (body.trimStart().startsWith("{")) parseJson3(body) else parseXmlOrVtt(body)
                return parsed
            }
        }

        val videoId = extractVideoId(videoIdOrUrl) ?: videoIdOrUrl
        val candidates = mutableListOf<String>()

        // 1) preferred track
        if (preferred != null && preferred.url.isNotBlank()) {
            val base = preferred.url
            if (base.contains("youtube.com/api/timedtext")) {
                val clean = base.replace(Regex("([&?])fmt=[^&]*"), "").trimEnd('&')
                candidates.add(clean + (if (clean.contains("?")) "&" else "?") + "fmt=json3")
                candidates.add(clean + (if (clean.contains("?")) "&" else "?") + "fmt=srv3")
                candidates.add(clean)
            } else {
                candidates.add(base)
            }
        }

        // 2) all caption tracks from metadata
        val info = runCatching { fetchVideoInfoOnly(videoId) }.getOrNull()
        val tracks = info?.captions.orEmpty()
        for (track in tracks) {
            val base = track.url
            if (base.isBlank()) continue
            if (base.contains("youtube.com/api/timedtext")) {
                val clean = base.replace(Regex("([&?])fmt=[^&]*"), "").trimEnd('&')
                candidates.add(clean + (if (clean.contains("?")) "&" else "?") + "fmt=json3")
                candidates.add(clean + (if (clean.contains("?")) "&" else "?") + "fmt=srv3")
                candidates.add(clean)
            } else candidates.add(base)
        }

        // 3) manual timedtext fallbacks (common YouTube pattern)
        val langs = listOf(preferred?.code, "en", "en-US", "en-GB", "hi", "hi-IN").filterNotNull().distinct()
        for (lang in langs) {
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&lang=$lang&fmt=json3")
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&lang=$lang&fmt=srv3")
            candidates.add("https://video.google.com/timedtext?lang=$lang&v=$videoId")
        }
        // ASR fallback
        candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&kind=asr&lang=en&fmt=json3")
        candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&kind=asr&lang=en&fmt=srv3")

        var best = ""
        var lastErr = ""
        val seen = mutableSetOf<String>()
        for (url in candidates) {
            val norm = url.trim()
            if (norm.isBlank() || !seen.add(norm)) continue
            try {
                val parsed = fetchOne(norm)
                if (parsed.length > best.length) best = parsed
                // if we got a decent transcript, stop early
                if (best.length >= 400) {
                    TvLog.add("CAPTION", "transcript accepted len=${best.length}")
                    return@withContext best
                }
                if (parsed.isBlank() && lastErr.isBlank()) lastErr = "empty"
            } catch (e: Exception) {
                lastErr = "${e.javaClass.simpleName}: ${e.message?.take(80)}"
                TvLog.add("CAPTION", "candidate failed: $lastErr")
            }
        }
        if (best.isNotBlank()) return@withContext best
        "(no transcript text found${if (lastErr.isNotBlank()) "; last=$lastErr" else ""}. This video may have no captions exposed.)"
    }

    fun applyRelay(url: String, profile: ContentProfile, relayBase: String, companionBase: String): String {
        val base = when (profile.mode) {
            PlaybackMode.DIRECT -> return url
            PlaybackMode.GSHELL_WIZARD -> relayBase
            PlaybackMode.COMPANION -> companionBase
        }.trim().removeSuffix("/")
        if (base.isBlank()) return url
        val sep = if (base.contains("?")) "&" else "?"
        val bw = if (profile.renderMode == RenderMode.BW) "1" else "0"
        val res = profile.resolution.maxHeight
        val fpsSkip = profile.frameSkip.n
        return "$base${sep}url=${URLEncoder.encode(url, "UTF-8")}&bw=$bw&res=$res&skip=$fpsSkip&audio=${profile.audioOnly}"
    }

    private fun formatDur(sec: Int): String {
        if (sec < 0) return ""
        val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
    private fun formatViews(v: Long): String {
        if (v < 0) return ""
        return when {
            v >= 1_000_000_000 -> "%.1fB views".format(v / 1_000_000_000.0)
            v >= 1_000_000 -> "%.1fM views".format(v / 1_000_000.0)
            v >= 1_000 -> "%.1fK views".format(v / 1_000.0)
            else -> "$v views"
        }
    }

    /**
     * Honest web search: classifies results into actually playable links (direct media files or
     * YouTube links) and ordinary webpages that can only be opened in a browser. Previously every
     * search hit was returned as a "video" and failed with a confusing playback error.
     */
    data class WebSearchResult(
        val playable: List<VideoItem> = emptyList(),
        val pages: List<VideoItem> = emptyList(),
        val message: String = "",
    )

    suspend fun searchWebVideoLinks(query: String): WebSearchResult = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext WebSearchResult()
        val url = "https://duckduckgo.com/html/?q=" + URLEncoder.encode("$q video mp4", "UTF-8")
        val req = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Android 11; Mobile) TricklenetWorldTV/1.0")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()
        try {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                TvLog.add("WEB", "ddg http=${resp.code} len=${body.length}")
                if (!resp.isSuccessful) {
                    return@withContext WebSearchResult(message = "Web search returned HTTP ${resp.code}. Try again later or use normal search.")
                }
                val playable = mutableListOf<VideoItem>()
                val pages = mutableListOf<VideoItem>()
                val seen = HashSet<String>()
                val rx = Regex("class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", RegexOption.IGNORE_CASE)
                for (m in rx.findAll(body)) {
                    var href = m.groupValues[1].replace("&amp;", "&")
                    val title = cleanText(m.groupValues[2]).ifBlank { continue }
                    val uddg = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.get(1)
                    if (uddg != null) href = java.net.URLDecoder.decode(uddg, "UTF-8")
                    if (!href.startsWith("http") || !seen.add(href)) continue
                    val host = runCatching { Uri.parse(href).host ?: "" }.getOrDefault("")
                    val ytId = extractVideoId(href)
                    if (ytId != null) {
                        playable.add(VideoItem(id = ytId, title = title, uploader = host, duration = "YouTube", thumbnailUrl = null, url = "/watch?v=$ytId", views = "YouTube link"))
                    } else if (isDirectMediaUrl(href)) {
                        playable.add(VideoItem(id = href, title = title, uploader = host, duration = "direct", thumbnailUrl = null, url = href, views = host))
                    } else {
                        pages.add(VideoItem(id = href, title = title, uploader = host, duration = "webpage", thumbnailUrl = null, url = href, views = host))
                    }
                }
                val msg = when {
                    playable.isEmpty() && pages.isEmpty() -> "No web results found for \"$q\"."
                    playable.isEmpty() -> "No direct video/audio files found (${pages.size} webpages only). Open a webpage below in your browser, or try normal YouTube search."
                    else -> "${playable.size} playable link(s) found; ${pages.size} webpage(s) are browser-only (listed below)."
                }
                TvLog.add("WEB", "classified playable=${playable.size} pages=${pages.size}")
                return@withContext WebSearchResult(playable.take(15), pages.take(8), msg)
            }
        } catch (e: Exception) {
            TvLog.add("WEB", "search failed: ${e.javaClass.simpleName} ${e.message?.take(120)}")
            return@withContext WebSearchResult(message = "Web search failed: ${e.message?.take(100) ?: e.javaClass.simpleName}")
        }
    }

    /** True only when the URL path looks like an actual audio/video file (not an HTML page). */
    private fun isDirectMediaUrl(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path ?: "" }.getOrDefault("").lowercase()
        return listOf(".mp4", ".webm", ".m4v", ".mkv", ".mov", ".ts", ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".flac", ".wav")
            .any { path.endsWith(it) }
    }

    /**
     * Tiny (~1 byte) probe before playing a direct web link. Returns null if it looks like
     * playable audio/video, otherwise a short honest reason for refusing to play it.
     */
    suspend fun probeDirectMedia(url: String): String? = withContext(Dispatchers.IO) {
        val ua = "Mozilla/5.0 (Android 11; Mobile) TricklenetWorldTV/1.0"
        fun classify(resp: Response): String? {
            val ct = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty().lowercase()
            if (!resp.isSuccessful && resp.code != 206) return "HTTP ${resp.code}"
            if (ct.startsWith("text/html") || ct.startsWith("application/xhtml") || ct.startsWith("text/plain")) {
                return "this is a webpage ($ct), not a video file"
            }
            return if (ct.startsWith("video/") || ct.startsWith("audio/") || ct == "application/octet-stream" || isDirectMediaUrl(url)) null
            else "unsupported content type ($ct)"
        }
        val req = Request.Builder().url(url)
            .header("Range", "bytes=0-0")
            .header("User-Agent", ua)
            .build()
        try {
            client.newCall(req).execute().use { resp ->
                if (resp.code == 416) {
                    // Some servers (dynamic generators, unknown content length) refuse a 1-byte
                    // Range with 416. Retry once with a plain GET and inspect only headers;
                    // .use closes the body immediately without downloading the media.
                    val getReq = Request.Builder().url(url).header("User-Agent", ua).build()
                    return@withContext client.newCall(getReq).execute().use { classify(it) }
                }
                classify(resp)
            }
        } catch (e: Exception) {
            "could not check link (${e.message?.take(60) ?: e.javaClass.simpleName})"
        }
    }

    private fun cleanText(s: String): String = s
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
```

---

