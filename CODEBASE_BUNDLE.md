# Tricklenet World TV — CODEBASE_BUNDLE.md

Single plain-text review bundle for `com.tricklenet.tv` (snapshot; current release v1.0.35, versionCode 35, release APK SHA-256 `82f95efd605b026f6dfc4bf6ac8947cc2e94ff290970199c4242b03aa05312c2`). Generated from the final v1.0.35 source tree.

Purpose: let an external AI reviewer read the directory tree, AndroidManifest.xml, build configuration, and the complete source of the data, companion, service and UI layers without cloning the repo.

Note: the UI is written entirely in Jetpack Compose, so there are no `app/src/main/res/layout/*.xml` files. Full sources of all modules (data, companion, service, player, ui) live directly on the `main` and `master` branches.

---

## Directory tree (tracked source files)

```text

.
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── java/
│   │       │   └── com/
│   │       │       └── tricklenet/
│   │       │           └── tv/
│   │       │               ├── companion/
│   │       │               │   ├── CompanionDownloader.kt
│   │       │               │   ├── CompanionProtocol.kt
│   │       │               │   ├── CompanionTranscoder.kt
│   │       │               │   ├── HttpMediaDataSource.kt
│   │       │               │   └── TsMuxer.kt
│   │       │               ├── data/
│   │       │               │   ├── DownloadManager.kt
│   │       │               │   ├── LibraryRepository.kt
│   │       │               │   ├── LinkMeter.kt
│   │       │               │   ├── MediaChunkCache.kt
│   │       │               │   ├── MediaDownloader.kt
│   │       │               │   ├── PeerVideoDataSource.kt
│   │       │               │   └── VideoRepository.kt
│   │       │               ├── player/
│   │       │               │   └── PlaybackService.kt
│   │       │               ├── service/
│   │       │               │   └── CompanionService.kt
│   │       │               └── ui/
│   │       │                   ├── CompanionScreen.kt
│   │       │                   ├── CruiseScreen.kt
│   │       │                   ├── DownloadsTab.kt
│   │       │                   ├── GshellSetupWizard.kt
│   │       │                   └── HomeActivity.kt
│   │       ├── res/
│   │       │   ├── drawable/
│   │       │   │   ├── ic_launcher_background.xml
│   │       │   │   ├── ic_launcher_foreground.xml
│   │       │   │   └── ic_tv.xml
│   │       │   ├── mipmap-anydpi-v26/
│   │       │   │   ├── ic_launcher.xml
│   │       │   │   └── ic_launcher_round.xml
│   │       │   ├── mipmap-hdpi/
│   │       │   │   ├── ic_launcher.png
│   │       │   │   └── ic_launcher_round.png
│   │       │   ├── mipmap-mdpi/
│   │       │   │   ├── ic_launcher.png
│   │       │   │   └── ic_launcher_round.png
│   │       │   ├── mipmap-xhdpi/
│   │       │   │   ├── ic_launcher.png
│   │       │   │   └── ic_launcher_round.png
│   │       │   ├── mipmap-xxhdpi/
│   │       │   │   ├── ic_launcher.png
│   │       │   │   ├── ic_launcher_foreground.png
│   │       │   │   └── ic_launcher_round.png
│   │       │   ├── mipmap-xxxhdpi/
│   │       │   │   ├── ic_launcher.png
│   │       │   │   └── ic_launcher_round.png
│   │       │   ├── values/
│   │       │   │   ├── ic_launcher_colors.xml
│   │       │   │   ├── strings.xml
│   │       │   │   └── themes.xml
│   │       │   └── xml/
│   │       │       └── network_security_config.xml
│   │       └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── gradle/
│   ├── wrapper/
│   │   ├── gradle-wrapper.jar
│   │   └── gradle-wrapper.properties
│   └── libs.versions.toml
├── .gitignore
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── LICENSE
├── README.md
└── settings.gradle.kts
```

---

## Manifest & build configuration

### File: `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <!-- Optional Termux:API handoff from the gshell auto-setup wizard. -->
    <uses-permission android:name="com.termux.permission.RUN_COMMAND" />

    <queries>
        <package android:name="com.termux" />
    </queries>

    <application
        android:allowBackup="false"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.TricklenetTV"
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
        <service
            android:name=".player.PlaybackService"
            android:exported="true"
            android:foregroundServiceType="mediaPlayback">
            <intent-filter>
                <action android:name="android.media.browse.MediaBrowserService" />
                <action android:name="android.media.session.MediaSessionService" />
            </intent-filter>
        </service>
    </application>

</manifest>
```

---

### File: `app/build.gradle.kts`

```kotlin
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
        versionCode = 35
        versionName = "1.0.35"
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

### File: `app/proguard-rules.pro`

```text
# Keep JSON/data models reflected by org.json and Compose/minified callers.
-keep class com.tricklenet.tv.data.** { *; }
# MediaSessionService callback and custom session commands are bound by Media3 via Binder.
-keep class com.tricklenet.tv.player.PlaybackService { *; }
-keep class com.tricklenet.tv.player.PlaybackService$** { *; }
-keep class androidx.media3.session.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.common.**
-dontwarn androidx.media3.**
```

---

### File: `build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
```

---

### File: `settings.gradle.kts`

```kotlin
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

### File: `gradle.properties`

```properties
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
```

---

### File: `gradle/libs.versions.toml`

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

### File: `app/src/main/res/xml/network_security_config.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <!-- Direct user-supplied radio/HLS URLs are commonly plain HTTP on 2G/legacy streams.
         Only system CAs are trusted; no user/debug CA is trusted. -->
    <base-config cleartextTrafficPermitted="true">
        <trust-anchors>
            <certificates src="system" />
        </trust-anchors>
    </base-config>
</network-security-config>
```

---

### File: `.gitignore`

```text
*.iml
.gradle
/local.properties
/.idea
.DS_Store
/build
/captures
.externalNativeBuild
.cxx
local.properties
/keystore
keystore.properties
/app/build

.kotlin
```

---

## Cruise mode player & playback service

### File: `app/src/main/java/com/tricklenet/tv/ui/CruiseScreen.kt`

```kotlin
package com.tricklenet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tricklenet.tv.data.VideoItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CRUISE_BG = Color(0xFF050A12)
private val CRUISE_TITLE = Color(0xFFF1F5F9)
private val CRUISE_META = Color(0xFFB6C6DC)
private val CRUISE_FOOTER = Color(0xFF9FB0C9)
private val CRUISE_ACCENT = Color(0xFF7DD3FC)
private val CRUISE_OK = Color(0xFF86EFAC)
private val CRUISE_WARN = Color(0xFFFFD38A)
private val CRUISE_CARD = Color(0xFF121B2E)
private val CRUISE_PILL = Color(0xFF1E293B)

/**
 * 🎢 Cruise mode — reels-style vertical swipe flow adapted for 10–20 kbps links.
 * Data-safe rules baked in:
 *  - ONE persistent PlayerView outside the pager is reused for every item (no surface teardown lag)
 *  - the outgoing stream is stopped immediately when the settled page changes
 *  - uses the active mode/preset (144p / audio / normal / trickle) instead of forcing 144p
 *  - autoplay (advance on finish) and loop-current toggles, both user controlled
 *  - swiping the player card or the info pager switches immediately; auto-advance captures its target
 *  - stops automatically when you leave the screen; session item cap bounds data use
 */
@Composable
fun CruiseScreen(
    items: List<VideoItem>,
    exo: ExoPlayer,
    playerStatus: String,
    isPlaying: Boolean,
    wantsPlay: Boolean,
    progress: Float,
    startIndex: Int,
    /** Incremented by the player when the current video finished -> auto-advance to the next. */
    advanceTick: Int,
    autoAdvance: Boolean,
    loopCurrent: Boolean,
    activeModeLabel: String,
    transcriptText: String,
    onToggleAutoAdvance: () -> Unit,
    onToggleLoop: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onExit: () -> Unit,
) {
    val lastIndex = (items.size - 1).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, lastIndex)) { items.size }
    var cancelledAdvance by remember { mutableIntStateOf(-1) }
    var showAdvanceBanner by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val dragThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }

    fun goTo(page: Int) {
        if (items.isEmpty() || page !in items.indices) return
        cancelledAdvance = -1
        showAdvanceBanner = false
        scope.launch { pagerState.animateScrollToPage(page) }
    }

    // Play when a page settles (beyondViewportPageCount = 0 means neighbours are never composed).
    LaunchedEffect(pagerState.settledPage, items.size) {
        showAdvanceBanner = false
        showInfo = false
        if (items.isNotEmpty()) onPlayIndex(pagerState.settledPage.coerceIn(0, lastIndex))
    }

    // Short countdown before auto-advancing. Capture the exact target page up-front so a
    // mid-countdown swipe or page settle can never strand the pager on a semi-settled page.
    LaunchedEffect(advanceTick, cancelledAdvance, autoAdvance, loopCurrent, items.size) {
        if (advanceTick <= 0 || cancelledAdvance == advanceTick || !autoAdvance || loopCurrent) {
            showAdvanceBanner = false
            return@LaunchedEffect
        }
        val target = pagerState.settledPage + 1
        if (target < 0 || target > lastIndex) {
            showAdvanceBanner = false
            return@LaunchedEffect
        }
        showAdvanceBanner = true
        delay(2_000)
        if (cancelledAdvance != advanceTick && !loopCurrent && autoAdvance) {
            pagerState.animateScrollToPage(target)
        }
        showAdvanceBanner = false
    }

    val shownPage = pagerState.currentPage.coerceIn(0, lastIndex)

    Box(modifier = Modifier.fillMaxSize().background(CRUISE_BG)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Header + exit.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🎢 Cruise", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = CRUISE_ACCENT)
                Text(
                    " ${shownPage + 1}/${items.size}",
                    fontSize = 12.sp,
                    color = CRUISE_META,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "✖ Exit",
                    fontSize = 12.sp,
                    color = CRUISE_TITLE,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CRUISE_PILL)
                        .clickable { onExit() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Reel controls.
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = autoAdvance,
                    onClick = onToggleAutoAdvance,
                    label = { Text(if (autoAdvance) "⏭ Auto ON" else "⏭ Auto OFF", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = loopCurrent,
                    onClick = onToggleLoop,
                    label = { Text(if (loopCurrent) "🔁 Loop ON" else "🔁 Loop OFF", fontSize = 11.sp) }
                )
                Text(
                    activeModeLabel,
                    fontSize = 11.sp,
                    color = CRUISE_OK,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            // ONE permanent player for all items. Swipe up/down here to change video instantly;
            // tap to toggle play/pause. The player is never torn down while Cruise is open.
            Card(
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                shape = RoundedCornerShape(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { dragAccum = 0f },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccum += dragAmount
                                },
                                onDragEnd = {
                                    val dx = dragAccum
                                    dragAccum = 0f
                                    when {
                                        dx < -dragThresholdPx -> goTo(pagerState.currentPage + 1)
                                        dx > dragThresholdPx -> goTo(pagerState.currentPage - 1)
                                    }
                                },
                                onDragCancel = { dragAccum = 0f }
                            )
                        }
                        .clickable { onTogglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { c ->
                            PlayerView(c).apply {
                                useController = false
                                keepScreenOn = true
                                setShutterBackgroundColor(android.graphics.Color.BLACK)
                                this.player = exo
                            }
                        },
                        update = { it.player = exo },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!wantsPlay) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(32.dp))
                                .background(Color(0xB30B1322))
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text("▶", fontSize = 30.sp, color = CRUISE_TITLE)
                        }
                    }
                    val overlay = when {
                        wantsPlay && exo.playbackState == Player.STATE_BUFFERING -> "Buffering…"
                        wantsPlay && exo.playbackState == Player.STATE_ENDED -> "Finished — swipe up for next"
                        else -> ""
                    }
                    if (overlay.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xB30B1322))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(overlay, fontSize = 11.sp, color = CRUISE_OK)
                        }
                    }
                    if (!wantsPlay && pagerState.isScrollInProgress.not()) {
                        // Keep the tap target discoverable without hiding the frame.
                        Text(
                            "tap to play",
                            fontSize = 10.sp,
                            color = CRUISE_META,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = CRUISE_OK,
                trackColor = Color(0xFF1E293B)
            )

            if (showAdvanceBanner) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E3A5F))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "⏭ Next video in 2s…",
                        fontSize = 12.sp,
                        color = CRUISE_OK,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "(Cancel)",
                        fontSize = 12.sp,
                        color = CRUISE_WARN,
                        modifier = Modifier
                            .clickable {
                                cancelledAdvance = advanceTick
                                showAdvanceBanner = false
                            }
                            .padding(4.dp)
                    )
                }
            }

            // Swipeable info pager: swipe up/down anywhere on the text block to switch too.
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                beyondViewportPageCount = 0,
                pageSpacing = 8.dp
            ) { page ->
                val item = items.getOrNull(page) ?: return@VerticalPager
                val isSettled = page == pagerState.settledPage
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        item.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = CRUISE_TITLE,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOf(item.uploader, item.duration, item.views, item.published)
                        .filter { it.isNotBlank() }
                        .joinToString("  •  ")
                        .ifBlank { "No metadata for this item" }
                    Text(
                        meta,
                        fontSize = 12.sp,
                        color = CRUISE_META,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val stateLabel = when {
                            isSettled && wantsPlay && exo.playbackState == Player.STATE_BUFFERING -> "● Buffering…"
                            isSettled && wantsPlay && exo.playbackState == Player.STATE_READY -> "● Playing"
                            isSettled && wantsPlay -> "● Starting…"
                            isSettled -> "● Paused"
                            else -> "● Swipe"
                        }
                        Text(
                            stateLabel,
                            fontSize = 12.sp,
                            color = if (isSettled && wantsPlay) CRUISE_OK else CRUISE_WARN
                        )
                        Text(
                            if (isSettled && playerStatus.isNotBlank()) playerStatus.take(90) else "swipe up/down or tap the video to play / pause",
                            fontSize = 11.sp,
                            color = CRUISE_META,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CruisePill("⏮ Prev", enabled = page > 0) { goTo(page - 1) }
                        CruisePill(if (isSettled && wantsPlay) "⏸ Pause" else "▶ Play", primary = true) {
                            if (isSettled) onTogglePlayPause() else goTo(page)
                        }
                        CruisePill("⏭ Next", enabled = page < lastIndex) { goTo(page + 1) }
                        CruisePill(if (showInfo && isSettled) "▴ Hide text" else "📄 Text", green = true) {
                            if (isSettled) showInfo = !showInfo
                        }
                    }
                    if (showInfo && isSettled) {
                        val text = transcriptText.ifBlank { "No transcript loaded for this item. Use 📄 Transcript on the Home tab." }
                        Text(
                            text,
                            fontSize = 11.sp,
                            color = Color(0xFFD7E2F2),
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F172A))
                                .padding(8.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "⬆️ Swipe up for next  •  ${if (loopCurrent) "repeats current video" else if (autoAdvance) "autoplays next when finished" else "autoplay off"}  •  only the current item is loaded.",
                        fontSize = 11.sp,
                        color = CRUISE_FOOTER,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CruisePill(
    text: String,
    enabled: Boolean = true,
    primary: Boolean = false,
    green: Boolean = false,
    onClick: () -> Unit,
) {
    val bg = when {
        !enabled -> Color(0xFF111827)
        primary -> Color(0xFF1D4ED8)
        green -> Color(0xFF166534)
        else -> CRUISE_PILL
    }
    val fg = if (enabled) CRUISE_TITLE else Color(0xFF64748B)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 12.sp, color = fg, maxLines = 1)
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

---

### File: `app/src/main/java/com/tricklenet/tv/player/PlaybackService.kt`

```kotlin
package com.tricklenet.tv.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.tricklenet.tv.R
import com.tricklenet.tv.data.VideoRepository
import com.tricklenet.tv.ui.HomeActivity

@Volatile
private var sharedPlayer: ExoPlayer? = null

/**
 * Hosts the app's ExoPlayer inside a MediaSessionService so lockscreen, headset,
 * Android TV remote and assistant media controls work even when the Activity is gone.
 *
 * Media3 owns the playback notification and foreground promotion: [addSession] is mandatory,
 * otherwise MediaNotificationManager never starts the service in the foreground and Android
 * kills the app with ForegroundServiceDidNotStartInTimeException.
 *
 * The player is created synchronously via [obtain] so HomeActivity can attach
 * PlayerViews during onCreate without waiting for an asynchronous service bind.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(ACTION_BACK_15, Bundle.EMPTY))
                .add(SessionCommand(ACTION_FWD_15, Bundle.EMPTY))
                .add(SessionCommand(ACTION_STOP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                .setMediaButtonPreferences(customNotificationButtons())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            val p = sharedPlayer
            when (customCommand.customAction) {
                ACTION_BACK_15 -> if (p != null) {
                    p.seekTo((p.currentPosition - 15_000L).coerceAtLeast(0L))
                }
                ACTION_FWD_15 -> if (p != null) {
                    val limit = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                    p.seekTo((p.currentPosition + 15_000L).coerceAtMost(limit))
                }
                ACTION_STOP -> {
                    p?.pause()
                    p?.clearMediaItems()
                    stopSelf()
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    @UnstableApi
    override fun onCreate() {
        super.onCreate()
        isActive = true
        val player = obtain(applicationContext)
        val openIntent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this, 40, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(PLAYBACK_NOTIF_ID)
            .setChannelId("tv_media_session")
            .setChannelName(R.string.tv_media_session_channel)
            .build()
        // App vector icon (white glyph) works as a status-bar small icon on every OEM.
        provider.setSmallIcon(R.drawable.ic_tv)
        setMediaNotificationProvider(provider)
        val buttons = customNotificationButtons()
        val mediaSession = MediaSession.Builder(this, player)
            .setId("com.tricklenet.tv.playback")
            .setSessionActivity(openPi)
            .setMediaButtonPreferences(buttons)
            .setCustomLayout(buttons)
            .setCallback(sessionCallback)
            .build()
        session = mediaSession
        // Mandatory: registers the notification controller and enables Media3 foreground promotion.
        addSession(mediaSession)
    }

    @UnstableApi
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    @UnstableApi
    override fun onDestroy() {
        isActive = false
        session?.let { removeSession(it) }
        session?.release()
        session = null
        // Release the process-wide player once nothing is attached to it (avoids leaking it
        // forever after the service is destroyed with the Activity already gone).
        if (activityRefs == 0) releaseSharedPlayer()
        super.onDestroy()
    }

    @UnstableApi
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = sharedPlayer
        // Keep playing while playWhenReady (including buffering) so a swipe-away does not kill audio.
        if (p == null || !p.playWhenReady ||
            p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED
        ) {
            pauseAllPlayersAndStopSelf()
        }
    }

    companion object {
        private const val PLAYBACK_NOTIF_ID = 2203
        private const val ACTION_BACK_15 = "com.tricklenet.tv.session.BACK_15"
        private const val ACTION_FWD_15 = "com.tricklenet.tv.session.FWD_15"
        private const val ACTION_STOP = "com.tricklenet.tv.session.STOP"

        @Volatile
        var isActive: Boolean = false
            private set

        /** Number of live HomeActivity instances holding the shared player. */
        @Volatile
        private var activityRefs: Int = 0

        /** HomeActivity calls this in onCreate after [obtain] so the player survives until it dies. */
        fun attachActivity() {
            synchronized(this) { activityRefs++ }
        }

        /** HomeActivity calls this in onDestroy; releases the player if the service is already gone. */
        fun detachActivity() {
            val release = synchronized(this) {
                activityRefs = (activityRefs - 1).coerceAtLeast(0)
                activityRefs == 0 && !isActive
            }
            if (release) releaseSharedPlayer()
        }

        private fun releaseSharedPlayer() {
            synchronized(this) {
                val p = sharedPlayer ?: return
                sharedPlayer = null
                runCatching { p.release() }
            }
        }

        /**
         * Custom notification buttons. Media3 only keeps CommandButtons whose
         * SessionCommand.commandCode == 0, so all custom actions must be built with
         * SessionCommand(action, Bundle.EMPTY) and advertised in onConnect.
         */
        private fun customNotificationButtons(): List<CommandButton> = listOf(
            CommandButton.Builder(CommandButton.ICON_SKIP_BACK_15)
                .setSessionCommand(SessionCommand(ACTION_BACK_15, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_media_rew)
                .setDisplayName("-15s")
                .setSlots(CommandButton.SLOT_BACK)
                .build(),
            CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_15)
                .setSessionCommand(SessionCommand(ACTION_FWD_15, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_media_ff)
                .setDisplayName("+15s")
                .setSlots(CommandButton.SLOT_FORWARD)
                .build(),
            CommandButton.Builder(CommandButton.ICON_STOP)
                .setSessionCommand(SessionCommand(ACTION_STOP, Bundle.EMPTY))
                .setIconResId(android.R.drawable.ic_menu_close_clear_cancel)
                .setDisplayName("Stop")
                .setSlots(CommandButton.SLOT_OVERFLOW)
                .build(),
        )

        /** Single process-wide player, shared between the Activity and the MediaSessionService. */
        @UnstableApi
        fun obtain(context: Context): ExoPlayer {
            sharedPlayer?.let { return it }
            synchronized(this) {
                sharedPlayer?.let { return it }
                val app = context.applicationContext
                val repo = VideoRepository(app)
                val player = ExoPlayer.Builder(app)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(repo.mediaDataSourceFactory()))
                    .build()
                    .apply { setWakeMode(C.WAKE_MODE_NETWORK) }
                sharedPlayer = player
                return player
            }
        }

        /**
         * Start the session service when playback begins. Plain [Context.startService] is used on
         * purpose: startForegroundService() with a bare Intent would leave MediaSessionService
         * without an immediate startForeground() call and crash on Android 8+. Media3 calls
         * startForeground() itself through MediaNotificationManager once the player engages.
         */
        @UnstableApi
        fun start(context: Context) {
            try {
                // Plain startService from a visible Activity: Media3 promotes the service to the
                // foreground itself once playback engages. Swallow background-start rejections.
                @Suppress("DEPRECATION")
                context.startService(Intent(context, PlaybackService::class.java))
            } catch (_: Exception) {
                // Background start not allowed (Android 8+); playback UI will start it next time.
            }
        }
    }
}
```

---

## UI screens (Jetpack Compose — Home/TTS, Cruise wiring, Downloads, Companion, Setup wizard)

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
    private var playerListener: Player.Listener? = null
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
            var showDownloadPicker by remember { mutableStateOf(false) }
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
                val isHls = pathLower.endsWith(".m3u8") || pathLower.endsWith(".m3u")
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

            /** Downloads only the offline assets the user ticked; audio-only never fetches video bytes. */
            fun startDownload(wantText: Boolean, wantAudio: Boolean, wantVideo: Boolean) {
                val item = nowPlaying ?: run { toast("Play/select a video first, then download."); return }
                val id = repo.extractVideoId(item.url) ?: repo.extractVideoId(item.id) ?: item.id
                val title = streamTitle.ifBlank { item.title }
                scope.launch {
                    loading = true
                    status = "Preparing offline download..."
                    try {
                        var transcript = transcriptText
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
                                sourceUrl = "https://www.youtube.com/watch?v=$id",
                                tier = "Transcript", isAudio = false, transcriptFile = tf.absolutePath,
                            ))
                            toast("📄 Transcript saved offline")
                            status = "📄 Transcript saved (${formatBytes(tf.length())}) to Library → Downloads."
                            tab = Tab.LIBRARY
                            librarySection = "downloads"
                            return@launch
                        }
                        val directUrl = if (item.url.startsWith("http") && repo.extractVideoId(item.url) == null) item.url else null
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
                        val profile = repo.currentProfile()
                        val adjusted = profile.copy(
                            audioOnly = !wantVideo,
                            resolution = if (wantVideo) {
                                if (profile.resolution == ResolutionMode.AUDIO_ONLY) ResolutionMode.P144 else profile.resolution
                            } else ResolutionMode.AUDIO_ONLY,
                        )
                        val playable = repo.resolvePlayable(info, adjusted)
                        if (playable.primaryUrl == null) {
                            status = if (wantAudio) "No audio-only stream available for this video." else "No video stream found."
                            toast(status)
                            return@launch
                        }
                        val tier = if (!wantVideo) "audio" else playable.label.ifBlank { "video" } +
                            (if (wantAudio) "" else " (video)")
                        val job = dl.enqueue(id, title, playable, tier, usableText)
                        if (job == null) { toast("No playable stream to download"); return@launch }
                        toast("📥 Added to Library → Active • reuses playback cache")
                        status = "📥 Download queued (${tier}${if (usableText.isNotBlank()) " + text" else ""}) — see Library → ⬇️ Active for pause / resume."
                        tab = Tab.LIBRARY
                        librarySection = "active"
                        fullDownloadManager = false
                        cacheSize = repo.chunkCache.sizeBytes()
                    } catch (e: Exception) {
                        status = "Download prepare failed: ${e.message?.take(120)}"
                        toast(status)
                    } finally {
                        loading = false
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
                                    Text("Tricklenet World TV 🌍💦📺", fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
                                    if (nowPlaying == null) toast("Play/select a video first, then download.")
                                    else {
                                        dlWantText = true
                                        dlWantAudio = preset != "Text / TTS"
                                        dlWantVideo = preset == "Normal"
                                        showDownloadPicker = true
                                    }
                                },
                                lastResolvedUrl = lastResolvedUrl,
                                repo = repo,
                                recents = recents,
                                onPlay = { playItem(it) },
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
                if (showDownloadPicker) {
                    AlertDialog(
                        onDismissRequest = { showDownloadPicker = false },
                        title = { Text("⬇️ What to save offline?") },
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
                                    Checkbox(checked = dlWantAudio, onCheckedChange = { dlWantAudio = it })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("🎵 Audio only", fontSize = 13.sp)
                                        Text("Compact Opus/audio stream — never pulls video bytes", fontSize = 10.sp, color = Color(0xFF9FB0C9))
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
                            TextButton(onClick = {
                                showDownloadPicker = false
                                startDownload(dlWantText, dlWantAudio, dlWantVideo)
                            }) { Text("Download") }
                        },
                        dismissButton = { TextButton(onClick = { showDownloadPicker = false }) { Text("Cancel") } }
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
    lastResolvedUrl: String,
    repo: VideoRepository,
    recents: List<VideoItem>,
    onPlay: (VideoItem) -> Unit,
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
                item { Text("No active downloads. Play a video, then tap “⬇️ Download this video to Library” on the Home tab.", fontSize = 12.sp, color = Color(0xFF9FB0C9)) }
            } else {
                items(activeJobs, key = { it.key }) { j ->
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

---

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
import androidx.compose.runtime.getValue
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
    var expandedTranscript by remember { mutableStateOf<Pair<String, String>?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B1220)),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DlSectionCard("📥 Active download queue") {
                Text(
                    "Reuses bytes already buffered during playback — no double download. " +
                        "One transfer at a time to protect your link; finished downloads move to Saved below.",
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
            val textOnly = item.file.endsWith(".txt", ignoreCase = true)
            DlSectionCard(item.title) {
                Text("${if (textOnly) "📄 Transcript" else if (item.isAudio) "🎧 Audio" else "📺 Video"} • ${item.tier} • ${dlFormatBytes(item.sizeBytes)}",
                    fontSize = 11.sp, color = Color(0xFF9FB0C9))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!textOnly) DlActionPill("▶️ Play offline") { onPlaySaved(item) }
                    if (item.transcriptFile.isNotBlank()) {
                        DlActionPill(if (expandedTranscript?.first == item.id) "▴ Hide text" else "📄 Read text") {
                            expandedTranscript = if (expandedTranscript?.first == item.id) null else {
                                val txt = runCatching { java.io.File(item.transcriptFile).readText() }.getOrDefault("(could not read transcript)")
                                item.id to txt
                            }
                        }
                    }
                    DlActionPill("🗑 Delete") { onDeleteSaved(item) }
                }
                if (expandedTranscript?.first == item.id) {
                    Text(
                        expandedTranscript?.second.orEmpty(),
                        fontSize = 11.sp, color = Color(0xFFD7E2F2), maxLines = 10,
                        overflow = TextOverflow.Ellipsis,
                    )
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

---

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

### File: `app/src/main/java/com/tricklenet/tv/ui/GshellSetupWizard.kt`

```kotlin
package com.tricklenet.tv.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class NodeRole(val label: String, val desc: String) {
    LOCAL("Local phone (default)", "No account, no setup. Works for YouTube directly."),
    CLOUDSHELL("Cloud Shell relay (opt-in)", "HLS / plain URLs only. NOT YouTube (datacenter IP gets 403)."),
    COMPANION("Companion phone (TLNT1)", "Second device compresses to 16–36 kbps over LAN/Tailscale.")
}

private data class WizardStep(val title: String, val body: String, val commands: List<String>)

private val EMAIL_RX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
private val NODE_RX = Regex("^[A-Za-z0-9_-]{1,32}$")

internal fun isValidAccountEmail(s: String): Boolean = EMAIL_RX.matches(s.trim())
internal fun isValidNodeName(s: String): Boolean = NODE_RX.matches(s.trim())
internal fun isValidRelayBaseUrl(s: String): Boolean {
    val t = s.trim()
    if (!t.startsWith("http://") && !t.startsWith("https://")) return false
    return runCatching { java.net.URI(t) }.getOrNull()?.let { u ->
        (u.scheme == "http" || u.scheme == "https") && !u.host.isNullOrBlank()
    } ?: false
}

/** Shell-quote a validated single-token value (names/emails are already regex-restricted). */
private fun shellArg(s: String): String = "'" + s.trim().replace("'", "'\\''") + "'"

/**
 * Auto-setup wizard for the standalone TV release.
 *
 * The APK never stores Google credentials, never ships the Cloud SDK, and never
 * downloads anything silently: it composes and hands off the exact `tnet`/`gshell`
 * commands that run in Termux, showing real output and copy-command fallback.
 */
@Composable
internal fun GshellSetupWizard(
    relayText: String,
    onRelayText: (String) -> Unit,
    onRelayUrl: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var role by remember { mutableStateOf(NodeRole.LOCAL) }
    var step by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    var nodeName by remember { mutableStateOf("gorky") }
    var account by remember { mutableStateOf("") }
    var allowTermuxHandoff by remember { mutableStateOf(false) }
    var wifiConsent by remember { mutableStateOf(false) }
    var relayDraft by remember(relayText) { mutableStateOf(relayText) }

    val accountOk = isValidAccountEmail(account)
    val nodeOk = isValidNodeName(nodeName)

    fun copy(cmd: String) = copyText(ctx, cmd)
    fun run(cmd: String) = runInTermux(ctx, cmd)

    val steps: List<WizardStep> = when (role) {
        NodeRole.CLOUDSHELL -> {
            val preflight = buildList {
                add("bash ~/bin/gshell list")
                add("tnet doctor")
                if (accountOk && nodeOk) {
                    add("tnet add-node ${shellArg(nodeName)} --kind cloudshell --account ${shellArg(account)} --priority 10")
                }
            }
            val provision = if (!nodeOk) emptyList() else if (wifiConsent) listOf("tnet setup ${shellArg(nodeName)}") else emptyList()
            listOf(
                WizardStep(
                    "1 · Choose the node role",
                    "LOCAL_NODE is always available and is the only path that works for YouTube without a PO token. " +
                        "Cloud Shell is an on-demand relay for HLS/plain streams (news, radio): it costs no billing " +
                        "here but burns free-tier session time while attached, and it does NOT accelerate YouTube.",
                    emptyList()
                ),
                WizardStep(
                    "2 · Preflight + one-time Google auth",
                    "In Termux, gshell is a Bash script: run `bash ~/bin/gshell list` (never `python3 ~/bin/gshell`, which " +
                        "gives a SyntaxError; gshell has no `doctor` subcommand). Check tnet with `tnet doctor`, then " +
                        "authorize once in the browser when gcloud/gshell asks. Authorisation is NOT passed automatically " +
                        "by this app and no OAuth or account linking happens inside this APK.",
                    preflight
                ),
                WizardStep(
                    "3 · Provision the node (Wi-Fi + consent)",
                    "tnet setup ships the phone→node tar (~55 KB) over stdin via base64. " +
                        "Note: tnet setup may also download ~40 MB static ffmpeg on the node. " +
                        "It installs a durable static ffmpeg in ~/.tricklenet/bin because Cloud Shell recycles /usr/bin " +
                        "packages (exit 234 'Output file does not contain any stream'), then verifies by actually probing. " +
                        "The node's \$HOME needs free space (check `df -h ~` on the node); a full disk is reported clearly, " +
                        "never left half-installed.",
                    provision
                ),
                WizardStep(
                    "4 · Verify & stop the session",
                    "Check routing with tnet nodes / tnet doctor. Cloud Shell has no stop API, so stop the session " +
                        "manually when finished. Re-run tnet setup NAME after a VM recycle. " +
                        "Framed-bytes bridge to TV playback is still experimental via Termux.",
                    listOf("tnet nodes", "tnet doctor") + if (nodeOk && wifiConsent) listOf("tnet setup ${shellArg(nodeName)}") else emptyList()
                )
            )
        }
        NodeRole.COMPANION -> listOf(
            WizardStep(
                "1 · Choose the node role",
                "COMPANION uses a second phone running the built-in Companion server. It does not use Cloud Shell " +
                    "and needs no Google account. The high-bandwidth phone fetches the lowest source and sends a tiny " +
                    "MPEG-TS stream over TCP 8765 (LAN, hotspot or Tailscale).",
                emptyList()
            ),
            WizardStep(
                "2 · Companion setup",
                "Open the Companion tab. On the fast phone choose “I'm the friend (fast)” → Start server. " +
                    "On this phone choose “I'm on slow internet”, paste the invite (address + code) and pick a tier. " +
                    "No commands are needed here.",
                emptyList()
            )
        )
        NodeRole.LOCAL -> listOf(
            WizardStep(
                "1 · Choose the node role",
                "LOCAL uses this phone directly with no relay, no account and no setup. YouTube and direct links " +
                    "play straight from this device. Pick another role only if you need a relay.",
                emptyList()
            ),
            WizardStep(
                "2 · Optional environment check",
                "Nothing to install for local mode. If you already use Termux with tnet/gshell, you can run the " +
                    "checks below; otherwise just go back and play a video.",
                listOf("tnet doctor")
            )
        )
    }

    val safeStep = step.coerceIn(0, steps.lastIndex)
    val cur = steps[safeStep]

    WizardCard("gshell auto-setup wizard") {
        Text(
            "Runs in Termux via tnet / gshell · no account in APK · no always-on server · no billing",
            fontSize = 11.sp, color = Color(0xFF9FB0C9)
        )
        // Completed + closed: stay collapsed instead of resetting to step 1 (old loop bug).
        if (collapsed) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "✓ Setup wizard finished — your choices are saved.",
                    fontSize = 12.sp, color = Color(0xFF86EFAC), modifier = Modifier.weight(1f)
                )
                SmallPill("Reopen") { collapsed = false; finished = false; step = 0 }
            }
            return@WizardCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (finished) "✓ All ${steps.size} steps reviewed" else "Step ${safeStep + 1} of ${steps.size} · ${role.label}",
                fontSize = 11.sp, color = Color(0xFF9FB0C9), modifier = Modifier.weight(1f)
            )
            if (finished) SmallPill("Back to steps") { finished = false; step = safeStep }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            steps.indices.forEach { i ->
                FilterChip(
                    selected = !finished && safeStep == i,
                    onClick = { step = i; finished = false },
                    label = { Text("${i + 1}", fontSize = 12.sp) }
                )
            }
        }

        if (finished) {
            Text("You're all set", fontWeight = FontWeight.SemiBold, color = Color(0xFF7DD3FC), fontSize = 14.sp)
            Text(
                buildString {
                    appendLine("Role: ${role.label}")
                    if (role == NodeRole.CLOUDSHELL) {
                        appendLine("Node: ${nodeName.ifBlank { "(not set)" }}")
                        appendLine("Google account: ${account.ifBlank { "(not set)" }}")
                        appendLine("Wi-Fi transfer consent: ${if (wifiConsent) "given" else "not given"}")
                    }
                    append("Relay URL: ${relayDraft.trim().ifBlank { "(not set — direct fallback)" }}")
                },
                fontSize = 12.sp, color = Color(0xFFD7E2F2)
            )
            Text(
                when (role) {
                    NodeRole.CLOUDSHELL ->
                        "Next: in Termux run `bash ~/bin/gshell list` and `tnet doctor`, then copy the provision command from step 3. " +
                            "Only HLS/plain URLs route through Cloud Shell; YouTube stays direct."
                    NodeRole.COMPANION ->
                        "Next: open the Companion tab on both phones, start the server on the fast phone, paste its invite here, then pick a tier."
                    NodeRole.LOCAL ->
                        "Nothing else to configure. Go back and play any video directly on this phone."
                },
                fontSize = 12.sp, color = Color(0xFFD7E2F2)
            )
            if (relayDraft.isNotBlank() && !isValidRelayBaseUrl(relayDraft)) {
                Text(
                    "Relay URL is invalid (needs http(s)://host:port) — playback will use direct fallback.",
                    fontSize = 11.sp, color = Color(0xFFFFD38A)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPill("🔁 Run again") {
                    finished = false; step = 0; wifiConsent = false
                }
                Button(onClick = { finished = false; collapsed = true; step = 0 }) {
                    Text("Done — close wizard", fontSize = 12.sp)
                }
            }
            return@WizardCard
        }

        Text(cur.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF7DD3FC), fontSize = 14.sp)
        Text(cur.body, fontSize = 12.sp, color = Color(0xFFD7E2F2))

        if (safeStep == 0) {
            NodeRole.entries.forEach { r ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { role = r; step = 0; wifiConsent = false },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = role == r,
                        onClick = { role = r; step = 0; wifiConsent = false }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(r.desc, fontSize = 11.sp, color = Color(0xFF9FB0C9))
                    }
                }
            }
        }

        if (role == NodeRole.CLOUDSHELL && (safeStep == 1 || safeStep == 2 || safeStep == 3)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it.trim() },
                    label = { Text("Google account email (for gshell only)") },
                    isError = account.isNotBlank() && !accountOk,
                    supportingText = if (account.isNotBlank() && !accountOk) ({ Text("Enter a valid email address", fontSize = 10.sp) }) else null,
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = nodeName,
                    onValueChange = { nodeName = it.trim() },
                    label = { Text("Node nickname") },
                    isError = !nodeOk,
                    supportingText = if (!nodeOk) ({ Text("Use letters, digits, _ or - (1–32 chars)", fontSize = 10.sp) }) else null,
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                if (safeStep == 1 && (!accountOk || !nodeOk)) {
                    Text(
                        "Fill a valid email and node nickname to reveal the exact tnet add-node command.",
                        fontSize = 11.sp, color = Color(0xFFFFD38A)
                    )
                }
                Text(
                    "Only HLS/plain URLs. YouTube from Cloud Shell measured 403 on 3 of 4 probes.",
                    fontSize = 11.sp, color = Color(0xFFFFD38A)
                )
            }
        }

        if (safeStep == 2 && role == NodeRole.CLOUDSHELL) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = wifiConsent, onCheckedChange = { wifiConsent = it })
                Text(
                    "I am on Wi-Fi and consent to transferring ~55 KB to this node now",
                    fontSize = 12.sp, modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Estimated ~16s at 3 KB/s; tnet setup may also pull ~40 MB static ffmpeg on the node. " +
                    "The setup command appears only after consent.",
                fontSize = 11.sp, color = Color(0xFF9FB0C9)
            )
        }

        if (safeStep == 2 && role == NodeRole.CLOUDSHELL && !wifiConsent) {
            Text("Tick the Wi-Fi consent box to reveal `tnet setup`.", fontSize = 11.sp, color = Color(0xFFFFD38A))
        }
        if (safeStep == 3 && role == NodeRole.CLOUDSHELL && !wifiConsent) {
            Text(
                "Wi-Fi consent was not given in step 3, so `tnet setup` stays hidden here too. Go back to step 3 to enable it.",
                fontSize = 11.sp, color = Color(0xFFFFD38A)
            )
        }

        cur.commands.forEach { cmd ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    cmd, fontSize = 11.sp, color = Color(0xFFE6EDF7),
                    modifier = Modifier.weight(1f)
                )
                SmallPill("Copy") { copy(cmd) }
                if (allowTermuxHandoff) {
                    SmallPill("Run") { run(cmd) }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allowTermuxHandoff, onCheckedChange = { allowTermuxHandoff = it })
            Text(
                "Enable one-tap Termux:API handoff (requires allow-external-apps=true in .termux/termux.properties:21)",
                fontSize = 11.sp, modifier = Modifier.weight(1f)
            )
        }
        if (allowTermuxHandoff) {
            Text(
                "If Termux blocks external commands, use Copy and paste into Termux.",
                fontSize = 11.sp, color = Color(0xFFFFD38A)
            )
        }

        // Relay base URL (used by gshell relay playback mode).
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = relayDraft,
                onValueChange = { relayDraft = it; onRelayText(it) },
                label = { Text("Relay base URL (e.g. http://100.x.x.x:8080)") },
                isError = relayDraft.isNotBlank() && !isValidRelayBaseUrl(relayDraft),
                supportingText = if (relayDraft.isNotBlank() && !isValidRelayBaseUrl(relayDraft)) ({
                    Text("Must start with http:// or https:// and include a host", fontSize = 10.sp)
                }) else null,
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val v = relayDraft.trim()
                    if (v.isBlank()) {
                        onRelayUrl("")
                        Toast.makeText(ctx, "Relay URL cleared — direct fallback", Toast.LENGTH_SHORT).show()
                    } else if (isValidRelayBaseUrl(v)) {
                        onRelayUrl(v)
                        Toast.makeText(ctx, "Relay URL saved", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(ctx, "Invalid relay URL — use http(s)://host:port", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Save relay URL") }
                if (relayDraft.isNotBlank()) {
                    SmallPill("Clear") { relayDraft = ""; onRelayText(""); onRelayUrl("") }
                }
            }
            Text("Leave blank to fall back to direct playback.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (safeStep > 0) SmallPill("Back") { step = safeStep - 1 }
            if (safeStep < steps.lastIndex) {
                SmallPill("Next") { step = safeStep + 1 }
            } else {
                Button(onClick = { finished = true }) { Text("Finish ✓", fontSize = 12.sp) }
            }
            Spacer(Modifier.width(2.dp))
            if (safeStep < steps.lastIndex) {
                Text("Step ${safeStep + 1}/${steps.size}", fontSize = 10.sp, color = Color(0xFF9FB0C9))
            }
        }
    }
}

@Composable
private fun WizardCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B2E)), shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Color(0xFFE6EDF7))
            content()
        }
    }
}

@Composable
private fun SmallPill(text: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    ) { Text(text, fontSize = 12.sp) }
}

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("tnet command", text))
    Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

/** Optional Termux:API RUN_COMMAND handoff; falls back to copying the command. */
private fun runInTermux(ctx: Context, command: String) {
    try {
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            setClassName("com.termux", "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
            putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", command))
            putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
        }
        ctx.startService(intent)
        Toast.makeText(ctx, "Sent to Termux", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(ctx, "Termux handoff blocked — copied command instead", Toast.LENGTH_LONG).show()
        copyText(ctx, command)
    }
}
```

---

## Data, cache, downloads & stream resolution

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

/** Desktop-browser UA for the tiny WEB metadata call (upload date / publish date). */
private const val WEB_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"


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
    private val refreshUrl: ((String) -> String?)? = null,
    /** false = Normal preset: uncapped/open-ended direct fetch (large continuous ranges) instead of 256 KB windows. */
    private val useWindowCap: Boolean = true,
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
            val maxChunk = if (useWindowCap) STREAM_CHUNK_BYTES else C.LENGTH_UNSET.toLong()
            val end = run {
                val requestedEnd = when {
                    dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.position + dataSpec.length - 1
                    maxChunk != C.LENGTH_UNSET.toLong() -> dataSpec.position + maxChunk - 1L
                    else -> -1L // open-ended
                }
                val cappedEnd = if (requestedEnd >= 0 && maxChunk != C.LENGTH_UNSET.toLong()) {
                    minOf(requestedEnd, dataSpec.position + maxChunk - 1L)
                } else requestedEnd
                when {
                    cappedEnd >= 0 && clen != null && clen > 0 -> minOf(cappedEnd, clen - 1)
                    cappedEnd >= 0 -> cappedEnd
                    clen != null && clen > 0 -> clen - 1
                    else -> -1L
                }
            }
            val rangeHdr = if (end >= 0) "bytes=${dataSpec.position}-$end" else "bytes=${dataSpec.position}-"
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
                        end >= 0 -> (end - dataSpec.position + 1).coerceAtLeast(0)
                        else -> C.LENGTH_UNSET.toLong()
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
    private val refreshUrl: ((String) -> String?)? = null,
    private val useWindowCap: Boolean = true,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = TricklenetOkHttpDataSource(client, extraHeaders, refreshUrl, useWindowCap)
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
    private val useWindowCap: Boolean = true,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = SwitchingDataSource(context, client, extraHeaders, refreshUrl, cache, keyHint, useWindowCap)
}

private class SwitchingDataSource(
    context: Context,
    client: OkHttpClient,
    extraHeaders: Map<String, String>,
    refreshUrl: ((String) -> String?)? = null,
    cache: MediaChunkCache? = null,
    keyHint: () -> String? = { null },
    useWindowCap: Boolean = true,
) : DataSource {
    private var active: DataSource? = null
    private val rawHttp = TricklenetOkHttpDataSource(client, extraHeaders, refreshUrl, useWindowCap)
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
    // Normal preset is locked to the lowest video + lowest audio by default (less buffering, direct fetch).
    resolution = ResolutionMode.P144,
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

val audioOnlyProfile = ContentProfile(
    preset = "Audio only",
    mode = PlaybackMode.DIRECT,
    captions = Captions.OFF,
    audioOnly = true,
    resolution = ResolutionMode.AUDIO_ONLY,
    renderMode = RenderMode.NORMAL,
    frameSkip = FrameSkip.NONE,
    speed = 1.0f,
    audioCodec = AudioCodecPref.OPUS_16K,
)

/** Text-first mode: YouTube auto-generated (kind=asr) captions + phone TTS, no video/audio bytes. */
val captionAsrProfile = ContentProfile(
    preset = "Text / TTS",
    mode = PlaybackMode.DIRECT,
    captions = Captions.on("en"),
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
    /** Human duration ("3:21") from videoDetails.lengthSeconds when available. */
    val duration: String = "",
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

    fun mediaDataSourceFactory(useWindowCap: Boolean = true): DataSource.Factory = TricklenetPlaybackDataSourceFactory(
        context,
        mediaClient,
        mapOf(
            "User-Agent" to STREAM_USER_AGENT,
            "Referer" to "https://www.youtube.com/"
        ),
        refreshUrl = { oldUrl -> refreshSignedUrl(oldUrl) },
        // Normal preset uses uncapped direct fetch; the 256 KB chunk cache is only for capped presets/downloads.
        cache = if (useWindowCap) chunkCache else null,
        keyHint = { currentVideoId },
        useWindowCap = useWindowCap,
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
            probeClient.newCall(Request.Builder().url("https://www.youtube.com/")
                .header("User-Agent", WEB_USER_AGENT).get().build()).execute().use { r ->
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

    // Bounded third-party mirror lookup for 403 recovery (does not affect normal resolution).
    @Volatile private var mirrorClientCache: OkHttpClient? = null
    private fun mirrorClient(): OkHttpClient = mirrorClientCache ?: client.newBuilder()
        .callTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build().also { mirrorClientCache = it }

    /** Bounded third-party mirror lookup for 403 recovery (does not affect normal resolution). */
    private fun fetchMirrorStreams(videoId: String): StreamInfo? {
        val fast = mirrorClient()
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
        .readTimeout(60, TimeUnit.SECONDS)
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
            "Text / TTS" -> captionAsrProfile
            "Audio only" -> audioOnlyProfile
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
                    VideoItem(id, info?.title ?: "Video $id", info?.uploader ?: "", info?.duration ?: "", "https://i.ytimg.com/vi/$id/hqdefault.jpg", "/watch?v=$id",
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
                mediaClient.newCall(req).execute().use { resp ->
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
                        val dur = runsOrSimple(v.optJSONObject("lengthText"))
                            .ifBlank { runsOrSimple(v.optJSONObject("lengthSeconds")) }
                        val views = runsOrSimple(v.optJSONObject("viewCountText"))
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
                duration = formatDur(vd.optString("lengthSeconds", "0").toIntOrNull() ?: -1),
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
                .header("User-Agent", WEB_USER_AGENT)
                .header("Origin", "https://www.youtube.com")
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
     * Normal preset is locked to the lowest adaptive video + lowest audio (merged), with a
     * progressive muxed fallback; it also uses an uncapped direct DataSource fetch.
     */
    fun resolvePlayable(info: StreamInfo, pref: ContentProfile): PlayableSource {
        val wantsAudioOnly = pref.audioOnly || pref.resolution == ResolutionMode.AUDIO_ONLY
        val audio = info.adaptiveAudio.minByOrNull { it.bitrate }?.url ?: info.audioUrl
        val prog = info.videoUrl
        val maxH = pref.resolution.maxHeight.takeIf { it > 0 } ?: 360

        if (wantsAudioOnly) {
            // Never pull video bytes in audio-only mode (even as a fallback).
            return PlayableSource(videoUrl = null, audioUrl = audio, audioOnly = true, label = "Audio")
        }

        // 0) Normal preset: ad-free direct playback locked to the lowest video + lowest audio
        // by default (smallest adaptive video + smallest adaptive audio, merged). This avoids
        // large progressive files and starts fastest on good networks; progressive is fallback.
        if (pref.preset == "Normal") {
            val lowestVideo = info.adaptiveVideo
                .filter { it.height in 1..ResolutionMode.P144.maxHeight }
                .minByOrNull { it.bitrate }
                ?: info.adaptiveVideo.filter { it.height > 0 }.minByOrNull { it.bitrate }
            val lowestAudio = info.adaptiveAudio.minByOrNull { it.bitrate }?.url ?: info.audioUrl
            if (lowestVideo != null && lowestAudio != null) {
                return PlayableSource(videoUrl = lowestVideo.url, audioUrl = lowestAudio, audioOnly = false, merged = true,
                    label = "Video ${lowestVideo.height}p + audio")
            }
            if (prog != null && info.videoMuxed) {
                return PlayableSource(videoUrl = prog, audioUrl = null, audioOnly = false, merged = false,
                    label = "Video ${if (info.progressiveHeight > 0) "${info.progressiveHeight}p" else ""}".trim())
            }
            if (lowestVideo != null) {
                return PlayableSource(videoUrl = lowestVideo.url, audioUrl = null, audioOnly = false, merged = false,
                    label = "Video ${lowestVideo.height}p")
            }
            if (lowestAudio != null) {
                return PlayableSource(videoUrl = null, audioUrl = lowestAudio, audioOnly = true, label = "Audio")
            }
            return PlayableSource(videoUrl = null, audioUrl = null, audioOnly = true)
        }

        // 1) Progressive/muxed video+audio that fits the requested height.
        val progFits = prog != null && info.videoMuxed &&
            (info.progressiveHeight <= 0 || info.progressiveHeight <= maxH)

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
                .header("User-Agent", STREAM_USER_AGENT)
                .header("Referer", "https://www.youtube.com/")
                .header("Accept-Encoding", "identity")
                .header("Range", "bytes=0-1023")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                val body = if (!resp.isSuccessful) runCatching { resp.body?.string()?.take(120) }.getOrNull().orEmpty() else ""
                val loc = resp.header("Location", "") ?: ""
                val locHost = runCatching { Uri.parse(loc).host ?: "" }.getOrNull().orEmpty()
                val errMsg = listOf(body.replace("\n"," ").take(120), if (loc.isNotBlank()) "locHost=$locHost" else "").filter { it.isNotBlank() }.joinToString(" | ")
                val contentRange = resp.header("Content-Range", "") ?: ""
                // Kotlin raw string: use single backslash so /(\d+) matches digits after '/'.
                val totalLen = if (resp.code == 206) {
                    Regex("""/(\d+)""").find(contentRange)?.groupValues?.get(1)?.toLongOrNull()
                } else null
                // A 206 body is only the requested 1024-byte slice — never report it as total size.
                val size = if (resp.code == 206) totalLen ?: -1L else (resp.body?.contentLength() ?: -1L)
                val r = ProbeResult(
                    ok = resp.isSuccessful,
                    httpCode = resp.code,
                    contentType = resp.header("Content-Type", "") ?: "",
                    contentLength = size,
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

    /**
     * Fetches caption text (manual or YouTube auto-generated `kind=asr`).
     * With [asrFirst] the just-in-time timedtext endpoints are tried before any stream or
     * metadata fetch, so text-first / low-data playback never pays for video or audio bytes.
     */
    suspend fun fetchTranscript(
        videoIdOrUrl: String,
        preferred: CaptionTrack? = null,
        asrFirst: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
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

        // 0) Just-in-time ASR / manual timedtext: a few KB, no Innertube metadata or media fetch.
        if (asrFirst) {
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&kind=asr&lang=en&fmt=json3")
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&kind=asr&lang=en&fmt=srv3")
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&lang=en&fmt=json3")
            candidates.add("https://www.youtube.com/api/timedtext?v=$videoId&lang=en&fmt=srv3")
        }

        // 1) preferred track
        if (!asrFirst && preferred != null && preferred.url.isNotBlank()) {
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

        // 2) all caption tracks from metadata (skipped in asrFirst to avoid a heavy metadata fetch)
        if (!asrFirst) {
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

    /** Innertube text renderers use either simpleText or runs; read both. */
    private fun runsOrSimple(obj: JSONObject?): String {
        if (obj == null) return ""
        obj.optJSONArray("runs")?.let { runs ->
            val text = (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text", "") ?: "" }
            if (text.isNotBlank()) return text
        }
        return obj.optString("simpleText", "")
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
     * Honors both Content-Type and URL extension; avoids accepting application/octet-stream
     * without a matching extension as "playable".
     */
    suspend fun probeDirectMedia(url: String): String? = withContext(Dispatchers.IO) {
        val ua = "Mozilla/5.0 (Android 11; Mobile) TricklenetWorldTV/1.0"
        val knownExt = listOf(".mp4", ".webm", ".m4v", ".mkv", ".mov", ".ts", ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".flac", ".wav", ".amr").asSequence().map { it.lowercase() }.toSet()
        val urlLower = url.lowercase()
        fun knownExtenisonMatch(): Boolean = knownExt.any { urlLower.endsWith(it) }
        fun classify(resp: Response): String? {
            val ct = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty().lowercase()
            if (!resp.isSuccessful && resp.code != 206) return "HTTP ${resp.code}"
            if (ct.startsWith("text/html") || ct.startsWith("application/xhtml") || ct.startsWith("text/plain")) {
                return "this is a webpage ($ct), not a video file"
            }
            // Accept if Content-Type is video/audio, OR if URL has a known extension
            // (covers application/octet-stream with .mp4/.webm etc., and some servers miss CT).
            val ctOk = ct.startsWith("video/") || ct.startsWith("audio/") || ct == "application/octet-stream"
            val extOk = knownExtenisonMatch()
            if ((ctOk || extOk) && !((ct == "application/octet-stream") && !extOk)) return null
            return "unsupported content type ($ct)"
        }
        val req = Request.Builder().url(url)
            .header("Range", "bytes=0-0")
            .header("User-Agent", ua)
            .build()
        try {
            probeClient.newCall(req).execute().use { resp ->
                if (resp.code == 416) {
                    val getReq = Request.Builder().url(url).header("User-Agent", ua).build()
                    return@withContext probeClient.newCall(getReq).execute().use { classify(it) }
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

### File: `app/src/main/java/com/tricklenet/tv/data/DownloadManager.kt`

```kotlin
package com.tricklenet.tv.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.downloadJobsDataStore by preferencesDataStore(name = "tricklenet_download_jobs")

enum class DlStatus(val label: String) {
    QUEUED("Queued"), RUNNING("Downloading"), PAUSED("Paused"),
    DONE("Done"), ERROR("Failed"), CANCELLED("Cancelled"),
}

data class DownloadJob(
    val key: String,
    val videoId: String,
    val title: String,
    val tierLabel: String,
    val playable: PlayableSource,
    val status: DlStatus = DlStatus.QUEUED,
    val bytes: Long = 0L,
    val totalBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val error: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val videoPath: String = "",
    val audioPath: String = "",
    val libraryId: String = "",
    val transcript: String = "",
) {
    val progress: Float get() = if (totalBytes > 0L) (bytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val partFiles: List<File>
        get() = listOfNotNull(
            videoPath.takeIf { it.isNotBlank() }?.let { MediaDownloader.partFileFor(it) },
            audioPath.takeIf { it.isNotBlank() }?.let { MediaDownloader.partFileFor(it) },
        )
    val playableParts: List<File> get() = partFiles.filter { it.exists() && it.length() > 0L }
}

/**
 * Persistent, data-efficient download manager.
 *
 * - One active transfer at a time; all other jobs stay queued/paused so a slow link is never
 *   saturated by parallel downloads.
 * - Every chunk goes through [MediaChunkCache]: bytes already fetched during playback are reused
 *   with zero network traffic, and downloaded chunks are available instantly for playback.
 * - Jobs and `.part` files survive process death; on launch, interrupted jobs become PAUSED so the
 *   user explicitly decides when to spend more data.
 * - A finished job leaves the active queue immediately (the saved file lives in the Library's
 *   Saved section) so the queue never keeps showing completed items.
 * - A mid-stream 403 refreshes the signed URL and resumes without discarding partial progress.
 */
class DownloadManager(
    private val context: Context,
    private val repo: VideoRepository,
    private val lib: LibraryRepository,
    val cache: MediaChunkCache,
) {
    private val jobsKey = stringPreferencesKey("download_jobs_v1")
    val jobs = MutableStateFlow<List<DownloadJob>>(emptyList())
    private var scope: CoroutineScope? = null
    private var activeJob: Job? = null
    @Volatile private var activeKey: String? = null
    @Volatile private var pauseNow = false
    @Volatile private var cancelNow = false
    @Volatile private var stopPumping = false
    private val lock = Any()
    private val persistMutex = Mutex()
    @Volatile private var lastPersistAt = 0L

    fun attach(scope: CoroutineScope) { this.scope = scope }

    suspend fun load() = withContext(Dispatchers.IO) {
        val raw = context.downloadJobsDataStore.data.first()[jobsKey] ?: "[]"
        val parsed = parseJobs(raw)
        val loaded = parsed
            // Completed / cancelled jobs never belong in the active queue.
            .filterNot { it.status == DlStatus.DONE || it.status == DlStatus.CANCELLED }
            .map { j ->
                // Never auto-spend mobile data after a restart: interrupted jobs wait for a tap.
                if (j.status == DlStatus.RUNNING || j.status == DlStatus.QUEUED) j.copy(status = DlStatus.PAUSED) else j
            }
        synchronized(lock) { jobs.value = loaded }
        if (loaded != parsed) runCatching { persist() }
    }

    private suspend fun persist() = persistMutex.withLock {
        val snapshot = jobs.value
        val arr = JSONArray()
        snapshot.forEach { j ->
            arr.put(JSONObject().apply {
                put("key", j.key); put("videoId", j.videoId); put("title", j.title)
                put("tierLabel", j.tierLabel); put("status", j.status.name)
                put("bytes", j.bytes); put("totalBytes", j.totalBytes)
                put("cachedBytes", j.cachedBytes); put("error", j.error)
                put("createdAt", j.createdAt); put("updatedAt", j.updatedAt)
                put("videoPath", j.videoPath); put("audioPath", j.audioPath)
                put("libraryId", j.libraryId); put("transcript", j.transcript)
                put("playable", JSONObject().apply {
                    put("videoUrl", j.playable.videoUrl ?: "")
                    put("audioUrl", j.playable.audioUrl ?: "")
                    put("audioOnly", j.playable.audioOnly)
                    put("merged", j.playable.merged)
                    put("label", j.playable.label)
                })
            })
        }
        context.downloadJobsDataStore.edit { it[jobsKey] = arr.toString() }
    }

    private fun parseJobs(raw: String): List<DownloadJob> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val p = o.optJSONObject("playable")
            DownloadJob(
                key = o.optString("key"),
                videoId = o.optString("videoId"),
                title = o.optString("title"),
                tierLabel = o.optString("tierLabel"),
                playable = PlayableSource(
                    videoUrl = p?.optString("videoUrl")?.ifBlank { null },
                    audioUrl = p?.optString("audioUrl")?.ifBlank { null },
                    audioOnly = p?.optBoolean("audioOnly") ?: false,
                    merged = p?.optBoolean("merged") ?: false,
                    label = p?.optString("label") ?: "",
                ),
                status = runCatching { DlStatus.valueOf(o.optString("status")) }.getOrDefault(DlStatus.PAUSED),
                bytes = o.optLong("bytes"),
                totalBytes = o.optLong("totalBytes"),
                cachedBytes = o.optLong("cachedBytes"),
                error = o.optString("error"),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt"),
                videoPath = o.optString("videoPath"),
                audioPath = o.optString("audioPath"),
                libraryId = o.optString("libraryId"),
                transcript = o.optString("transcript"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private fun update(key: String, force: Boolean = true, transform: (DownloadJob) -> DownloadJob) {
        val changed = synchronized(lock) {
            var didChange = false
            jobs.value = jobs.value.map {
                if (it.key == key) {
                    val next = transform(it)
                    if (next != it) didChange = true
                    next
                } else it
            }
            didChange
        }
        if (changed) schedulePersist(force)
    }

    private fun schedulePersist(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPersistAt < 1_500L) return
        lastPersistAt = now
        scope?.launch { runCatching { persist() } }
    }

    private fun removeJob(key: String, force: Boolean = true) {
        val changed = synchronized(lock) {
            val before = jobs.value.size
            jobs.value = jobs.value.filterNot { it.key == key }
            before != jobs.value.size
        }
        if (changed) schedulePersist(force)
    }

    /** Enqueue a new download for the exact stream the player resolved, then run it. */
    fun enqueue(videoId: String, title: String, playable: PlayableSource, tierLabel: String, transcript: String = ""): DownloadJob? {
        if (playable.primaryUrl == null) return null
        val key = "$videoId|$tierLabel|${MediaDownloader.contentLengthFor(playable.primaryUrl!!)}"
        val existing = synchronized(lock) {
            val cur = jobs.value.firstOrNull { it.key == key && it.status != DlStatus.CANCELLED }
            if (cur != null && (cur.status == DlStatus.RUNNING || cur.status == DlStatus.QUEUED || cur.status == DlStatus.PAUSED)) {
                return cur
            }
            cur
        }
        val plan = MediaDownloader.planFor(videoId, playable, cache, lib, tierLabel)
        val job = DownloadJob(
            key = key, videoId = videoId, title = title, tierLabel = tierLabel,
            playable = playable, status = DlStatus.QUEUED, totalBytes = plan.totalBytes,
            videoPath = plan.videoPath, audioPath = plan.audioPath, transcript = transcript,
        )
        synchronized(lock) {
            jobs.value = listOf(job) + jobs.value.filterNot { it.key == key }
        }
        schedulePersist(true)
        if (existing == null) pump()
        return job
    }

    fun pause(key: String) {
        if (activeKey == key) { pauseNow = true; return }
        update(key) { it.copy(status = DlStatus.PAUSED, error = "") }
    }

    fun cancel(key: String) {
        if (activeKey == key) { cancelNow = true; return }
        // No active transfer: delete any stale .part immediately.
        jobs.value.firstOrNull { it.key == key }?.partFiles?.forEach { runCatching { it.delete() } }
        removeJob(key)
    }

    fun resume(key: String) {
        update(key) { it.copy(status = DlStatus.QUEUED, error = "") }
        pump(key)
    }

    fun retry(key: String) {
        update(key) { it.copy(status = DlStatus.QUEUED, error = "") }
        pump(key)
    }

    fun dismiss(key: String) {
        jobs.value.firstOrNull { it.key == key }?.partFiles?.forEach { runCatching { it.delete() } }
        removeJob(key)
    }

    /** Start the requested job (or the first queued job if none specified), unless one is active. */
    private fun pump(preferredKey: String? = null) {
        val next = synchronized(lock) {
            if (activeJob?.isActive == true) return
            val cur = jobs.value
            val candidate = cur.firstOrNull { it.key == preferredKey && (it.status == DlStatus.QUEUED || it.status == DlStatus.PAUSED) }
                ?: cur.firstOrNull { it.status == DlStatus.QUEUED }
                ?: return
            activeKey = candidate.key
            pauseNow = false
            cancelNow = false
            stopPumping = false
            candidate
        }
        activeJob = scope?.launch { run(next.key) }
    }

    private suspend fun run(key: String) {
        try {
            var job = jobs.value.firstOrNull { it.key == key } ?: return
            update(key) { it.copy(status = DlStatus.RUNNING, error = "") }
            var refreshed = false
            while (true) {
                val result = MediaDownloader.download(
                    baseClient = repo.mediaClient,
                    repo = lib,
                    cache = cache,
                    videoId = job.videoId,
                    title = job.title,
                    uploader = "",
                    playable = job.playable,
                    tierLabel = job.tierLabel,
                    transcript = job.transcript,
                    onProgress = { bytes, cachedBytes ->
                        // Persisted at most every ~1.5s while bytes stream in; never per chunk.
                        update(key, force = false) { prev ->
                            prev.copy(
                                bytes = bytes,
                                totalBytes = if (prev.totalBytes > 0L) maxOf(prev.totalBytes, bytes) else 0L,
                                cachedBytes = cachedBytes,
                            )
                        }
                    },
                    pause = { pauseNow },
                    cancel = { cancelNow },
                )
                if (result.ok) {
                    // Leave the active queue right away; the offline file lives in Library → Saved.
                    removeJob(key, force = true)
                    activeKey = null
                    break
                }
                if (result.paused) {
                    update(key) { it.copy(status = DlStatus.PAUSED, bytes = result.bytes, cachedBytes = result.cachedBytes, updatedAt = System.currentTimeMillis()) }
                    // Pausing is an explicit "stop spending data" action: don't auto-start the next job.
                    stopPumping = true
                    activeKey = null
                    break
                }
                if (result.cancelled) {
                    removeJob(key)
                    stopPumping = true
                    activeKey = null
                    break
                }
                // Signed URL expired: refresh once, keeping the same source format so .part stays valid.
                if (!refreshed && (result.error.contains("403") || result.error.contains("410"))) {
                    refreshed = true
                    val fresh = withContext(Dispatchers.IO) {
                        (if (repo.isCurrentVideo(job.videoId)) repo.retryFreshForCurrent() else null)
                            ?: repo.reResolveForVideo(job.videoId, job.playable)
                    }
                    if (fresh != null) {
                        val sameFormat = sameKeys(job.videoId, job.playable, fresh)
                        if (!sameFormat) {
                            // Different itag -> old .part belongs to a different byte stream; start clean.
                            job.partFiles.forEach { runCatching { it.delete() } }
                        }
                        val newPlan = MediaDownloader.planFor(job.videoId, fresh, cache, lib, job.tierLabel)
                        job = job.copy(playable = fresh, bytes = 0L, cachedBytes = 0L,
                            videoPath = newPlan.videoPath, audioPath = newPlan.audioPath)
                        update(key) { job.copy(status = DlStatus.RUNNING, totalBytes = newPlan.totalBytes, error = "") }
                        continue
                    }
                }
                update(key) { it.copy(status = DlStatus.ERROR, error = result.error.take(160), bytes = result.bytes, cachedBytes = result.cachedBytes, updatedAt = System.currentTimeMillis()) }
                stopPumping = true
                activeKey = null
                break
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            update(key) { it.copy(status = DlStatus.ERROR, error = (e.message ?: "download failed").take(160), updatedAt = System.currentTimeMillis()) }
            stopPumping = true
        } finally {
            activeKey = null
            activeJob = null
            schedulePersist(true)
            if (!stopPumping) pump()
        }
    }

    private fun sameKeys(videoId: String, a: PlayableSource, b: PlayableSource): Boolean {
        val ka = listOfNotNull(a.videoUrl, a.audioUrl).mapNotNull { cache.keyFor(it, videoId) }
        val kb = listOfNotNull(b.videoUrl, b.audioUrl).mapNotNull { cache.keyFor(it, videoId) }
        return ka.isNotEmpty() && ka == kb
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/data/MediaDownloader.kt`

```kotlin
package com.tricklenet.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Saves the stream the player already resolved straight to the app's downloads folder.
 *
 * Data-efficiency contract: every 256 KB chunk is read through [MediaChunkCache] first, so bytes
 * already fetched during playback are reused with ZERO network traffic; newly fetched chunks are
 * written into the cache for future playback. Downloads are resumable via persistent `.part` files
 * and can be paused/cancelled at any byte boundary.
 *
 * For a merged adaptive source two files are written (video + audio); the Library entry references
 * both and the player re-merges them on playback.
 */
object MediaDownloader {
    data class Result(
        val ok: Boolean,
        val item: LibraryItem? = null,
        val bytes: Long = 0,
        val cachedBytes: Long = 0,
        val error: String = "",
        val cancelled: Boolean = false,
        val paused: Boolean = false,
        val videoFile: String = "",
        val audioFile: String = "",
    )

    private class HttpFailure(val code: Int, val host: String) :
        java.io.IOException("HTTP $code (host=$host)")

    class PausedException : java.io.IOException("Paused")
    class CancelledException : java.io.IOException("Cancelled")

    private fun clientFor(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Opens one bounded Range chunk, following googlevideo 302s manually (same as playback). */
    private fun openChunk(client: OkHttpClient, initialUrl: String, rangeHdr: String): okhttp3.Response {
        var cur = initialUrl
        val seen = mutableSetOf<String>()
        for (hop in 0..5) {
            if (!seen.add(cur)) throw HttpFailure(-1, "?")
            val req = Request.Builder().url(cur)
                .header("User-Agent", STREAM_USER_AGENT)
                .header("Accept-Encoding", "identity")
                .header("Referer", "https://www.youtube.com/")
                .header("Range", rangeHdr)
                .get().build()
            val resp = client.newCall(req).execute()
            val code = resp.code
            val host = resp.request.url.host
            if (code in 300..399) {
                val next = resp.header("Location")?.let { resolveLocationUrl(cur, it) }
                resp.close()
                if (next != null && hop < 5) { cur = next; continue }
                throw HttpFailure(code, host)
            }
            if (code == 403 || code == 410 || !resp.isSuccessful) {
                resp.close()
                throw HttpFailure(code, host)
            }
            return resp
        }
        throw HttpFailure(-1, "?")
    }

    fun extFor(url: String, mimeHint: String = ""): String {
        val u = url.lowercase()
        val m = mimeHint.lowercase()
        return when {
            m.contains("webm") || u.contains("mime=video%2fwebm") || u.contains("mime=video/webm") || u.contains("mime=audio%2fwebm") || u.contains("mime=audio/webm") -> "webm"
            m.contains("audio/mp4") || m.contains("audio/m4a") || u.contains("mime=audio%2fmp4") || u.contains("mime=audio/mp4") -> "m4a"
            m.contains("video/mp4") || u.contains("mime=video%2fmp4") || u.contains("mime=video/mp4") -> "mp4"
            else -> "mp4"
        }
    }

    private fun alternateEdge(url: String, skip: Set<String>): String? {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return null
        val m = Regex("^rr(\\d+)(---.+)$").find(host) ?: return null
        val cur = m.groupValues[1]
        val rest = m.groupValues[2]
        return listOf("1", "2", "3", "4").filter { it != cur }
            .map { n -> url.replaceFirst("://$host", "://rr$n$rest") }
            .firstOrNull { it !in skip }
    }

    private fun partFor(dest: File): File = File(dest.parentFile, dest.name + ".part")

    /** Estimated total bytes for one URL from its clen query parameter, if present. */
    fun contentLengthFor(url: String): Long =
        Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L

    /**
     * Streams one URL to [dest] in cache-aligned 256 KB chunks.
     *  - Cached chunks are copied with zero network use.
     *  - Missing chunks are fetched once and saved into [cache].
     *  - `.part` persists across pause/resume; on resume, at most one partial chunk is re-requested.
     */
    private suspend fun fetchToFile(
        baseClient: OkHttpClient,
        cache: MediaChunkCache,
        cacheKey: String,
        url: String,
        dest: File,
        onProgress: (bytes: Long, fromCache: Long) -> Unit,
        pause: () -> Boolean,
        cancel: () -> Boolean,
    ): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val client = clientFor(baseClient)
        val tmp = partFor(dest)
        val clen = contentLengthFor(url)
        var written = if (tmp.exists()) tmp.length() else 0L
        // Align to cache chunk boundary (on resume, partially written tail chunk is re-fetched).
        val aligned = (written / MediaChunkCache.CHUNK) * MediaChunkCache.CHUNK
        if (written != aligned) {
            runCatching { RandomAccessFileCompat.truncate(tmp, aligned) }
            written = aligned
        }
        var cacheHits = 0L
        var currentUrl = url
        val triedEdges = mutableSetOf<String>()
        var attempt = 0

        try {
            while (true) {
                if (cancel()) throw CancelledException()
                if (pause()) throw PausedException()
                if (clen > 0L && written >= clen) break

                val idx = written / MediaChunkCache.CHUNK
                val chunkStart = idx * MediaChunkCache.CHUNK
                val chunkEnd = minOf(chunkStart + MediaChunkCache.CHUNK - 1L, if (clen > 0L) clen - 1L else Long.MAX_VALUE)
                val cached = cache.readChunk(cacheKey, idx, clen)

                BufferedOutputStream(FileOutputStream(tmp, written > 0), 64 * 1024).use { fos ->
                    if (cached != null) {
                        val from = (written - chunkStart).toInt().coerceIn(0, cached.size)
                        if (from < cached.size) {
                            fos.write(cached, from, cached.size - from)
                            written += (cached.size - from).toLong()
                            cacheHits += (cached.size - from).toLong()
                            onProgress(written, cacheHits)
                        }
                        attempt = 0
                        return@use
                    }

                    val rangeHdr = "bytes=$chunkStart-$chunkEnd"
                    attempt++
                    try {
                        openChunk(client, currentUrl, rangeHdr).use { resp ->
                            val body = resp.body ?: throw java.io.IOException("Empty body")
                            val src = body.byteStream()
                            val buf = ByteArray(32 * 1024)
                            val acc = ByteArrayOutputStream()
                            // If server ignored Range (200), drop the prefix before chunkStart.
                            if (resp.code == 200 && chunkStart > 0L) {
                                var drop = chunkStart
                                while (drop > 0L) {
                                    if (pause()) throw PausedException()
                                    if (cancel()) throw CancelledException()
                                    val n = src.read(buf, 0, minOf(drop, buf.size.toLong()).toInt())
                                    if (n < 0) break
                                    drop -= n
                                }
                            }
                            var seen = 0L
                            var eof = false
                            while (true) {
                                if (pause()) throw PausedException()
                                if (cancel()) throw CancelledException()
                                val n = src.read(buf)
                                if (n < 0) { eof = true; break }
                                if (n == 0) continue
                                acc.write(buf, 0, n)
                                seen += n
                                val streamOffset = chunkStart + seen
                                if (streamOffset > written) {
                                    val from = maxOf(0, (written - (streamOffset - n)).toInt())
                                    val len = minOf(n, (streamOffset - written).toInt()) - from
                                    if (len > 0) {
                                        fos.write(buf, from, len)
                                        written += len
                                        onProgress(written, cacheHits)
                                    }
                                }
                                if (clen > 0L && written >= clen) break
                            }
                            val full = eof || resp.code == 200 || seen < (chunkEnd - chunkStart + 1L)
                            if (acc.size() > 0) {
                                cache.writeChunk(cacheKey, idx, acc.toByteArray(), clen, full && (clen <= 0L || chunkEnd >= clen - 1L))
                            }
                        }
                        attempt = 0
                    } catch (e: PausedException) {
                        throw e
                    } catch (e: CancelledException) {
                        throw e
                    } catch (e: java.io.IOException) {
                        val code = (e as? HttpFailure)?.code ?: -1
                        val host = (e as? HttpFailure)?.host ?: "?"
                        TvLog.add("DOWNLOAD", "attempt $attempt http=$code host=$host range=$rangeHdr: ${e.message?.take(80)}")
                        if (code == 403 || code == 410 || code in 300..399 || code == -1) {
                            triedEdges += currentUrl
                            val alt = alternateEdge(currentUrl, triedEdges)
                            if (alt != null) {
                                TvLog.add("DOWNLOAD", "403 -> alt edge ${Uri.parse(alt).host}")
                                currentUrl = alt
                                continue
                            }
                        }
                        if (attempt >= 5) {
                            throw java.io.IOException("HTTP $code (stream link rejected - play the video first, then download)")
                        }
                        kotlinx.coroutines.delay(400L * attempt)
                    }
                }
                val expected = minOf(chunkEnd - chunkStart + 1L, if (clen > 0L) clen - chunkStart else Long.MAX_VALUE)
                if (written - chunkStart < expected && clen <= 0L) {
                    // Could be EOF on an un-sized stream; avoid an infinite loop.
                    val cachedNow = cache.readChunk(cacheKey, idx, -1L)
                    if (cachedNow != null && written - chunkStart >= cachedNow.size) break
                }
            }
            if (tmp.length() > 0L) {
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
            }
            TvLog.add("DOWNLOAD", "ok bytes=$written cachedReuse=$cacheHits file=${dest.name}")
            written to cacheHits
        } catch (e: PausedException) {
            TvLog.add("DOWNLOAD", "paused bytes=${tmp.length()} file=${dest.name}")
            throw e
        } catch (e: CancelledException) {
            tmp.delete()
            throw e }
        catch (e: Exception) {
            // Keep .part so the user can resume later (only delete on explicit cancel).
            TvLog.add("DOWNLOAD", "failed ${e.javaClass.simpleName}: ${e.message?.take(120)} (part kept: ${tmp.length()}B)")
            throw e
        }
    }

    /** Non-empty cache key shared by planFor and download so a blank key can never hit the cache root. */
    private fun downloadKey(cache: MediaChunkCache, url: String, videoId: String, kind: String): String =
        cache.keyFor(url, videoId)?.takeIf { it.isNotBlank() } ?: "dl-${videoId.take(24)}-$kind"

    /** Stable destination path for one track of a download. */
    fun fileFor(repo: LibraryRepository, videoId: String, tierLabel: String, kind: String, url: String): File =
        repo.fileForDownload(videoId, tierLabel, kind, extFor(url))

    /** Total estimated bytes, cache keys, and resumable destinations for a playable source. */
    fun planFor(
        videoId: String,
        playable: PlayableSource,
        cache: MediaChunkCache,
        repo: LibraryRepository,
        tierLabel: String,
    ): Plan {
        val v = playable.videoUrl
        val a = playable.audioUrl
        val single = playable.audioOnly || v == null
        val singleUrl = if (single) (a ?: v) else null
        return Plan(
            videoKey = if (!single && v != null) downloadKey(cache, v, videoId, "video") else "",
            audioKey = (if (single) singleUrl else a)?.let { downloadKey(cache, it, videoId, "audio") }.orEmpty(),
            // Audio-only jobs must never count (or fetch) video bytes.
            totalBytes = (if (single) listOfNotNull(singleUrl) else listOfNotNull(v, a))
                .sumOf { contentLengthFor(it).coerceAtLeast(0L) },
            videoPath = if (!single && v != null) fileFor(repo, videoId, tierLabel, "video", v).absolutePath else "",
            audioPath = fileFor(repo, videoId, tierLabel, "audio", (if (single) singleUrl else a) ?: "").takeIf {
                (if (single) singleUrl else a) != null
            }?.absolutePath.orEmpty(),
        )
    }

    data class Plan(
        val videoKey: String,
        val audioKey: String,
        val totalBytes: Long,
        val videoPath: String,
        val audioPath: String,
    )

    /**
     * Downloads the given playable source. Audio-only sources produce a single audio file; merged
     * sources produce a video file + audio file; a progressive source produces one file with both.
     */
    suspend fun download(
        baseClient: OkHttpClient,
        repo: LibraryRepository,
        cache: MediaChunkCache,
        videoId: String,
        title: String,
        uploader: String,
        playable: PlayableSource,
        tierLabel: String,
        transcript: String = "",
        onProgress: (bytes: Long, cachedBytes: Long) -> Unit = { _, _ -> },
        pause: () -> Boolean = { false },
        cancel: () -> Boolean = { false },
    ): Result = withContext(Dispatchers.IO) {
        val vUrl = playable.videoUrl
        val aUrl = playable.audioUrl
        if (vUrl == null && aUrl == null) return@withContext Result(false, error = "Nothing to download")
        val single = playable.audioOnly || (vUrl == null && aUrl != null)
        val singleUrl = (aUrl ?: vUrl).orEmpty()
        // Single-track sources always key under "audio" (matches planFor), whether the track is audio or video-only.
        val singleKey = if (single) downloadKey(cache, singleUrl, videoId, "audio") else ""
        val vKey = if (!single && vUrl != null) downloadKey(cache, vUrl, videoId, "video") else ""
        val aKey = if (!single && aUrl != null) downloadKey(cache, aUrl, videoId, "audio") else ""
        var total = 0L
        var reused = 0L
        var videoFile: File? = null
        var audioFile: File? = null
        try {
            if (single) {
                val url = singleUrl
                val f = fileFor(repo, videoId, tierLabel, "audio", url)
                val (b, c) = fetchToFile(baseClient, cache, singleKey, url, f,
                    { n, ch -> onProgress(n, ch) }, pause, cancel)
                total += b; reused += c
                audioFile = f
            } else {
                if (vUrl != null) {
                    val f = fileFor(repo, videoId, tierLabel, "video", vUrl)
                    val (b, c) = fetchToFile(baseClient, cache, vKey, vUrl, f,
                        { n, ch -> onProgress(n, ch) }, pause, cancel)
                    total += b; reused += c
                    videoFile = f
                }
                if (aUrl != null) {
                    val f = fileFor(repo, videoId, tierLabel, "audio", aUrl)
                    val (b, c) = fetchToFile(baseClient, cache, aKey, aUrl, f,
                        { n, ch -> onProgress(total + n, reused + ch) }, pause, cancel)
                    total += b; reused += c
                    audioFile = f
                }
            }
            val primary = videoFile ?: audioFile ?: return@withContext Result(false, error = "Nothing saved")
            val transcriptFile = if (transcript.isNotBlank() && !transcript.startsWith("(")) {
                val tf = repo.transcriptFileFor(videoId, tierLabel)
                runCatching { tf.writeText(transcript) }
                tf.absolutePath
            } else ""
            val item = LibraryItem(
                id = UUID.randomUUID().toString(),
                title = title.ifBlank { "Saved video" },
                file = primary.absolutePath,
                sizeBytes = total + if (transcriptFile.isNotBlank()) File(transcriptFile).length() else 0L,
                createdAt = System.currentTimeMillis(),
                sourceUrl = "https://www.youtube.com/watch?v=$videoId",
                tier = tierLabel +
                    (if (audioFile != null && videoFile != null) " • +audio" else "") +
                    (if (transcriptFile.isNotBlank()) " • +text" else ""),
                isAudio = playable.audioOnly || videoFile == null,
                audioFile = if (videoFile != null) (audioFile?.absolutePath ?: "") else "",
                transcriptFile = transcriptFile,
            )
            repo.addDownload(item)
            TvLog.add("DOWNLOAD", "saved '${title.take(30)}' bytes=$total cacheReused=$reused")
            Result(true, item = item, bytes = total, cachedBytes = reused,
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        } catch (e: PausedException) {
            Result(false, paused = true,
                bytes = listOfNotNull(videoFile, audioFile).sumOf { partFor(it).length() },
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        } catch (e: CancelledException) {
            listOfNotNull(videoFile, audioFile).forEach { partFor(it).delete() }
            Result(false, error = "Cancelled", cancelled = true)
        } catch (e: Exception) {
            TvLog.add("DOWNLOAD", "failed ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            Result(false, error = e.message ?: e.javaClass.simpleName,
                bytes = listOfNotNull(videoFile, audioFile).sumOf { partFor(it).length() },
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        }
    }

    fun partFileFor(destPath: String): File = partFor(File(destPath))
    fun isAudioFile(item: LibraryItem): Boolean = item.isAudio
}

private object RandomAccessFileCompat {
    fun truncate(f: File, length: Long) {
        if (length <= 0L) { f.writeBytes(ByteArray(0)); return }
        java.io.RandomAccessFile(f, "rw").use { it.setLength(length) }
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/data/MediaChunkCache.kt`

```kotlin
package com.tricklenet.tv.data

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent byte-range cache shared by playback and downloads.
 *
 * Every bounded 256 KB chunk fetched during playback is stored on disk; pressing "Download"
 * reuses those chunks with zero network traffic and only fetches the ranges not yet buffered.
 * Conversely, downloading populates the cache so playback of a partial download can start
 * immediately from cached bytes.
 *
 * Layout: <externalFilesDir>/TricklenetTV/chunks/<key>/
 *   meta   - "total=<bytes>\nlastUsed=<ms>\n"
 *   data   - sparse random-access byte store
 *   bits   - one bit per CHUNK-sized block (1 = block fully present)
 */
class MediaChunkCache(context: Context) {
    companion object {
        const val CHUNK: Long = STREAM_CHUNK_BYTES
        private const val MAX_BYTES = 180L * 1024 * 1024
    }

    private val root = File(context.getExternalFilesDir(null) ?: context.filesDir, "TricklenetTV/chunks")
    private val locks = ConcurrentHashMap<String, Any>()

    init { root.mkdirs() }

    private fun dirFor(key: String): File = File(root, key)

    /** Stable key for the same (video, format) across changing signed URLs. */
    fun keyFor(url: String, videoIdHint: String? = null): String? {
        if (url.isBlank()) return null
        val u = runCatching { Uri.parse(url) }.getOrNull()
        val ident = if (u != null && (u.scheme == "http" || u.scheme == "https")) {
            val itag = u.getQueryParameter("itag")
            if (itag != null) {
                val mime = u.getQueryParameter("mime") ?: ""
                val clen = u.getQueryParameter("clen") ?: ""
                "$itag|$mime|$clen"
            } else {
                // No itag (mirror / direct links): key on stable path + id, not on expiring query tokens.
                "u|${u.path.orEmpty()}|${u.getQueryParameter("id").orEmpty()}"
            }
        } else url
        val raw = listOf(videoIdHint.orEmpty(), ident).joinToString("|")
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun chunkIndex(offset: Long): Long = offset / CHUNK
    fun chunkStart(index: Long): Long = index * CHUNK

    private fun lockFor(key: String): Any = locks.computeIfAbsent(key) { Any() }

    private fun bitsFile(dir: File, total: Long): File = File(dir, "bits")
    private fun dataFile(dir: File): File = File(dir, "data")
    private fun metaFile(dir: File): File = File(dir, "meta")

    private data class Meta(var total: Long = -1L, var lastUsed: Long = 0L)

    private fun readMeta(dir: File): Meta {
        val f = metaFile(dir)
        if (!f.exists()) return Meta()
        val lines = runCatching { f.readLines() }.getOrDefault(emptyList())
        return Meta(
            total = lines.firstOrNull { it.startsWith("total=") }?.substringAfter("total=")?.toLongOrNull() ?: -1L,
            lastUsed = lines.firstOrNull { it.startsWith("lastUsed=") }?.substringAfter("lastUsed=")?.toLongOrNull() ?: 0L,
        )
    }

    private fun writeMeta(dir: File, meta: Meta) {
        metaFile(dir).writeText("total=${meta.total}\nlastUsed=${meta.lastUsed}\n")
    }

    @Synchronized
    fun totalFor(key: String): Long {
        val dir = dirFor(key)
        if (!dir.exists()) return -1L
        return synchronized(lockFor(key)) { readMeta(dir).total }
    }

    @Synchronized
    fun hasChunk(key: String, index: Long): Boolean {
        val dir = dirFor(key)
        if (!dir.exists()) return false
        return synchronized(lockFor(key)) {
            val bits = bitsFile(dir, -1L)
            if (!bits.exists()) false
            else {
                val byteIdx = (index / 8).toInt()
                val arr = bits.readBytes()
                byteIdx < arr.size && (arr[byteIdx].toInt() and (1 shl (index % 8).toInt())) != 0
            }
        }
    }

    /** Total bytes of fully cached chunks within [0, total). */
    fun cachedBytes(key: String, total: Long): Long {
        if (total <= 0L || !dirFor(key).exists()) return 0L
        val bits = bitsFile(dirFor(key), total)
        if (!bits.exists()) return 0L
        val arr = runCatching { bits.readBytes() }.getOrDefault(ByteArray(0))
        var bytes = 0L
        val lastIdx = chunkIndex(total - 1L)
        for (i in 0..lastIdx) {
            val b = (i / 8).toInt()
            if (b < arr.size && (arr[b].toInt() and (1 shl (i % 8).toInt())) != 0) {
                bytes += minOf(CHUNK, total - chunkStart(i))
            }
        }
        return bytes
    }

    /** Reads one complete cached chunk, or null if missing. */
    fun readChunk(key: String, index: Long, totalHint: Long = -1L): ByteArray? {
        if (key.isBlank()) return null
        val dir = dirFor(key)
        if (!dir.exists() || !hasChunk(key, index)) return null
        return synchronized(lockFor(key)) {
            val meta = readMeta(dir)
            val total = if (totalHint > 0) totalHint else meta.total
            val start = chunkStart(index)
            val len = if (total > start) minOf(CHUNK, total - start) else CHUNK
            val out = ByteArray(len.toInt())
            runCatching {
                RandomAccessFile(dataFile(dir), "r").use { raf ->
                    raf.seek(start)
                    raf.readFully(out)
                }
                writeMeta(dir, meta.copy(lastUsed = System.currentTimeMillis()))
                out
            }.getOrNull()
        }
    }

    /** Writes one chunk at [index]; marks it present only when complete. */
    fun writeChunk(key: String, index: Long, bytes: ByteArray, totalHint: Long = -1L, eof: Boolean = false) {
        if (key.isBlank() || bytes.isEmpty()) return
        val dir = dirFor(key).apply { mkdirs() }
        synchronized(lockFor(key)) {
            val meta = readMeta(dir)
            val start = chunkStart(index)
            var total = when {
                totalHint > 0L -> totalHint
                eof -> start + bytes.size
                meta.total > start + CHUNK -> meta.total
                else -> -1L
            }
            // Early EOF before the advertised length: shrink the logical total to what really exists
            // so the short final chunk is never padded with zero bytes.
            if (eof && total > start + bytes.size) total = start + bytes.size
            runCatching {
                RandomAccessFile(dataFile(dir), "rw").use { raf ->
                    if (total > 0L) {
                        if (raf.length() < total) raf.setLength(total)
                    } else if (raf.length() < start + bytes.size) {
                        raf.setLength(start + bytes.size)
                    }
                    raf.seek(start)
                    raf.write(bytes)
                }
                val expected = if (total > 0L) minOf(CHUNK, total - start).coerceAtLeast(0L) else bytes.size.toLong()
                val complete = when {
                    eof -> bytes.size.toLong() >= expected
                    total > 0L -> bytes.size.toLong() >= expected
                    else -> bytes.size >= CHUNK
                }
                if (complete) {
                    val bf = bitsFile(dir, total)
                    val arr = if (bf.exists()) bf.readBytes() else ByteArray(0)
                    val byteIdx = (index / 8).toInt()
                    val sized = if (arr.size <= byteIdx) arr.copyOf(byteIdx + 1) else arr
                    sized[byteIdx] = (sized[byteIdx].toInt() or (1 shl (index % 8).toInt())).toByte()
                    bf.writeBytes(sized)
                    if (total > 0L && meta.total != total) {
                        val lastIdx = chunkIndex(total - 1L)
                        for (i in 0 until sized.size) {
                            val bitPos = i * 8
                            var v = sized[i].toInt()
                            for (b in 0 until 8) {
                                if (bitPos + b > lastIdx) v = v and (1 shl b).inv()
                            }
                            sized[i] = v.toByte()
                        }
                        bf.writeBytes(sized)
                    }
                }
                writeMeta(dir, meta.copy(total = if (meta.total > 0) meta.total else total, lastUsed = System.currentTimeMillis()))
            }.onFailure { TvLog.add("CACHE", "write failed key=$key idx=$index: ${it.message?.take(80)}") }
        }
        evictIfNeeded()
    }

    /** Total on-disk size of the cache, in bytes. */
    fun sizeBytes(): Long = runCatching {
        root.listFiles()?.sumOf { dir ->
            dir.listFiles()?.sumOf { it.length() } ?: 0L
        } ?: 0L
    }.getOrDefault(0L)

    fun clear() {
        runCatching { root.listFiles()?.forEach { it.deleteRecursively() } }
    }

    private var lastEvict = 0L
    private fun evictIfNeeded() {
        val now = System.currentTimeMillis()
        if (now - lastEvict < 10_000L) return
        lastEvict = now
        val dirs = root.listFiles()?.toList().orEmpty()
        var used = dirs.sumOf { d -> d.listFiles()?.sumOf { it.length() } ?: 0L }
        if (used <= MAX_BYTES) return
        val ordered = dirs.map { d -> d to (readMeta(d).lastUsed.takeIf { it > 0 } ?: d.lastModified()) }
            .sortedBy { it.second }
        for ((d, _) in ordered) {
            if (used <= MAX_BYTES * 3 / 4) break
            used -= d.listFiles()?.sumOf { it.length() } ?: 0L
            d.deleteRecursively()
            locks.remove(d.name)
        }
        TvLog.add("CACHE", "evicted; size=${sizeBytes()}")
    }
}

/**
 * DataSource decorator that serves cached 256 KB chunks without touching the network, and
 * transparently stores every freshly fetched chunk for later playback / downloads.
 */
class CachedStreamDataSource(
    private val network: DataSource,
    private val cache: MediaChunkCache,
    private val keyHint: () -> String? = { null },
) : DataSource {
    private var uri: Uri? = null
    private var cacheBytes: ByteArrayInputStream? = null
    private var cacheRemaining = 0L
    private var tee: ChunkTee? = null

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        network.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val url = dataSpec.uri.toString()
        val key = cache.keyFor(url, keyHint())
        if (key == null) return network.open(dataSpec)
        uri = dataSpec.uri
        val totalHint = Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: cache.totalFor(key).takeIf { it > 0 } ?: -1L
        val idx = cache.chunkIndex(dataSpec.position)
        val cached = cache.readChunk(key, idx, totalHint)

        // Fast path: requested chunk already on disk -> zero data used.
        if (cached != null) {
            val skip = (dataSpec.position - cache.chunkStart(idx)).toInt().coerceIn(0, cached.size)
            val available = cached.size - skip
            val want = if (dataSpec.length == C.LENGTH_UNSET.toLong()) available.toLong()
                       else minOf(available.toLong(), dataSpec.length)
            cacheBytes = ByteArrayInputStream(cached, skip, want.toInt())
            cacheRemaining = want
            TvLog.add("CACHE", "HIT key=$key idx=$idx bytes=$want (saved mobile data)")
            return want
        }

        // Fetch the full aligned chunk so subsequent seeks inside it are also cached.
        val start = cache.chunkStart(idx)
        val skip = (dataSpec.position - start).toInt()
        var end = start + MediaChunkCache.CHUNK - 1L
        if (totalHint > 0L) end = minOf(end, totalHint - 1L)
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            end = minOf(end, dataSpec.position + dataSpec.length - 1L)
        }
        val alignedLen = (end - start + 1L).coerceAtLeast(1L)
        val spec = dataSpec.buildUpon().setPosition(start).setLength(alignedLen).build()
        val netLen = network.open(spec)
        tee = ChunkTee(cache, key, idx, totalHint, start, end)
        // Consume skipped prefix into the cache too (so the chunk stays contiguous).
        var left = skip
        val buf = ByteArray(16 * 1024)
        while (left > 0) {
            val t0 = System.nanoTime()
            val n = network.read(buf, 0, minOf(left, buf.size))
            if (n == C.RESULT_END_OF_INPUT || n <= 0) break
            tee!!.write(buf, 0, n)
            LinkMeter.sample(n.toLong(), (System.nanoTime() - t0) / 1_000_000L)
            left -= n
        }
        val result = (netLen - skip).coerceAtLeast(0L)
        TvLog.add("CACHE", "MISS key=$key idx=$idx fetch=$alignedLen return=$result")
        return result
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        cacheBytes?.let { cb ->
            if (cacheRemaining == 0L) return C.RESULT_END_OF_INPUT
            val n = cb.read(buffer, offset, minOf(length.toLong(), cacheRemaining).toInt())
            if (n <= 0) return C.RESULT_END_OF_INPUT
            cacheRemaining -= n
            return n
        }
        val t = tee ?: return network.read(buffer, offset, length)
        val t0 = System.nanoTime()
        val n = network.read(buffer, offset, length)
        if (n > 0) {
            t.write(buffer, offset, n)
            LinkMeter.sample(n.toLong(), (System.nanoTime() - t0) / 1_000_000L)
        } else if (n == C.RESULT_END_OF_INPUT) t.finish(eof = true)
        return n
    }

    override fun getUri(): Uri? = uri ?: network.uri
    override fun getResponseHeaders(): Map<String, List<String>> = network.responseHeaders

    override fun close() {
        tee?.finish(eof = false)
        tee = null
        cacheBytes = null
        cacheRemaining = 0L
        uri = null
        network.close()
    }

    private class ChunkTee(
        private val cache: MediaChunkCache,
        private val key: String,
        private val index: Long,
        private val totalHint: Long,
        private val start: Long,
        private val end: Long,
    ) {
        private val acc = ByteArrayOutputStream()
        private var offset = start

        fun write(buffer: ByteArray, offset: Int, length: Int) {
            if (this.offset + length <= end + 1L) acc.write(buffer, offset, length)
            this.offset += length
        }

        fun finish(eof: Boolean) {
            if (acc.size() == 0) return
            val bytes = acc.toByteArray()
            acc.reset()
            cache.writeChunk(key, index, bytes, totalHint, eof || (totalHint > 0L && start + bytes.size >= totalHint))
        }
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/data/LibraryRepository.kt`

```kotlin
package com.tricklenet.tv.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.libraryDataStore by preferencesDataStore(name = "tricklenet_library")

data class LibraryItem(
    val id: String,
    val title: String,
    val file: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val sourceUrl: String = "",
    val tier: String = "",
    val isAudio: Boolean = false,
    /** Second track (audio-only file) for a merged video+audio download; blank for single-file items. */
    val audioFile: String = "",
    /** Saved transcript/caption text (.txt) for offline reading / TTS; blank if not chosen. */
    val transcriptFile: String = "",
)

/**
 * Downloads manager + Library ("watching" list). Files live in
 * app-specific external files dir (no storage permission needed) under
 * Android/data/com.tricklenet.tv/files/TricklenetTV/.
 */
class LibraryRepository(private val context: Context) {
    private val itemsKey = stringPreferencesKey("library_items")       // JSON of saved streams
    private val watchedKey = stringPreferencesKey("watched_items")     // JSON of watched VideoItems

    val items: Flow<List<LibraryItem>> = context.libraryDataStore.data.map { prefs ->
        // parseItems checks File.exists() on disk, so keep it off the main thread.
        parseItems(prefs[itemsKey] ?: "[]")
    }.flowOn(Dispatchers.IO)

    val watched: Flow<List<VideoItem>> = context.libraryDataStore.data.map { prefs ->
        parseVideos(prefs[watchedKey] ?: "[]")
    }.flowOn(Dispatchers.IO)

    fun dir(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "TricklenetTV").apply { if (!exists()) mkdirs() }
    }

    fun downloadsDir(): File = File(dir(), "downloads").apply { if (!exists()) mkdirs() }

    private fun parseItems(json: String): List<LibraryItem> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            LibraryItem(
                id = o.optString("id"),
                title = o.optString("title"),
                file = o.optString("file"),
                sizeBytes = o.optLong("size"),
                createdAt = o.optLong("createdAt"),
                sourceUrl = o.optString("sourceUrl"),
                tier = o.optString("tier"),
                isAudio = o.optBoolean("audio", false),
                audioFile = o.optString("audioFile"),
                transcriptFile = o.optString("transcriptFile"),
            )
        }.filter { File(it.file).exists() && (it.audioFile.isBlank() || File(it.audioFile).exists()) }
    } catch (_: Exception) { emptyList() }

    private fun parseVideos(json: String): List<VideoItem> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            VideoItem(
                id = o.optString("id"), title = o.optString("title"), uploader = o.optString("uploader"),
                duration = o.optString("duration"), thumbnailUrl = o.optString("thumbnail").ifBlank { null },
                url = o.optString("url"), views = o.optString("views"),
                published = o.optString("published"), publishedAt = o.optLong("publishedAt"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private suspend fun saveItems(list: List<LibraryItem>) {
        val arr = JSONArray()
        list.forEach { it ->
            arr.put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("file", it.file)
                put("size", it.sizeBytes); put("createdAt", it.createdAt)
                put("sourceUrl", it.sourceUrl); put("tier", it.tier); put("audio", it.isAudio)
                put("audioFile", it.audioFile)
                put("transcriptFile", it.transcriptFile)
            })
        }
        context.libraryDataStore.edit { it[itemsKey] = arr.toString() }
    }

    private suspend fun saveWatched(list: List<VideoItem>) {
        val arr = JSONArray()
        list.take(100).forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id); put("title", v.title); put("uploader", v.uploader)
                put("duration", v.duration); put("thumbnail", v.thumbnailUrl ?: "")
                put("url", v.url); put("views", v.views)
                put("published", v.published); put("publishedAt", v.publishedAt)
            })
        }
        context.libraryDataStore.edit { it[watchedKey] = arr.toString() }
    }

    // ---- watched list (Library) ----

    suspend fun addWatched(item: VideoItem) {
        val cur = parseVideos(context.libraryDataStore.data.first()[watchedKey] ?: "[]")
            .filterNot { it.id == item.id }.toMutableList()
        cur.add(0, item)
        saveWatched(cur)
    }

    suspend fun removeWatched(id: String) {
        val cur = parseVideos(context.libraryDataStore.data.first()[watchedKey] ?: "[]")
            .filterNot { it.id == id }
        saveWatched(cur)
    }

    suspend fun clearWatched() = saveWatched(emptyList())

    // ---- downloads manager ----

    /** Register a finished download. Moves/copies nothing; [file] already written. */
    suspend fun addDownload(item: LibraryItem) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]").toMutableList()
        cur.removeAll { it.id == item.id || it.file == item.file }
        cur.add(0, item)
        saveItems(cur)
    }

    suspend fun removeDownload(id: String) = withContext(Dispatchers.IO) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]")
        cur.firstOrNull { it.id == id }?.let {
            runCatching { File(it.file).delete() }
            if (it.audioFile.isNotBlank()) runCatching { File(it.audioFile).delete() }
            if (it.transcriptFile.isNotBlank()) runCatching { File(it.transcriptFile).delete() }
        }
        saveItems(cur.filterNot { it.id == id })
    }

    suspend fun renameDownload(id: String, newTitle: String) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]").map {
            if (it.id == id) it.copy(title = newTitle.trim().ifBlank { it.title }) else it
        }
        saveItems(cur)
    }

    /** Delete rows whose files vanished. */
    suspend fun pruneMissing() {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]")
        saveItems(cur.filter { File(it.file).exists() })
    }

    fun newFileFor(videoId: String, tier: String, ext: String = "ts"): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val name = "TricklenetTV_${safeId}_${tier}_${System.currentTimeMillis()}.$ext"
        return File(downloadsDir(), name)
    }

    /**
     * Stable destination for a resumable download: the same (video, tier, track kind) always maps
     * to the same file so its `.part` sibling can be found after pause or process restart.
     */
    fun fileForDownload(videoId: String, tier: String, kind: String, ext: String = "mp4"): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val safeTier = tier.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "video" }
        val safeKind = kind.replace(Regex("[^A-Za-z0-9_-]"), "_").take(12).ifBlank { "media" }
        return File(downloadsDir(), "TricklenetTV_${safeId}_${safeTier}_${safeKind}.$ext")
    }

    /** Stable path for an offline transcript/captions text file. */
    fun transcriptFileFor(videoId: String, tier: String): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val safeTier = tier.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "transcript" }
        return File(downloadsDir(), "TricklenetTV_${safeId}_${safeTier}_transcript.txt")
    }

    fun readTranscript(item: LibraryItem): String =
        item.transcriptFile.takeIf { it.isNotBlank() }?.let { runCatching { File(it).readText() }.getOrNull() }.orEmpty()

    fun totalDownloadsBytes(items: List<LibraryItem>): Long = items.sumOf { it.sizeBytes }

    fun exportWatchedJson(list: List<VideoItem>): String = JSONArray().apply {
        list.forEach { v -> put(JSONObject().apply { put("id", v.id); put("title", v.title); put("url", v.url) }) }
    }.toString()
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/data/PeerVideoDataSource.kt`

```kotlin
package com.tricklenet.tv.data

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.tricklenet.tv.companion.CompanionTiers
import com.tricklenet.tv.companion.CompanionWire
import java.io.BufferedInputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * ExoPlayer DataSource that reads a Companion MPEG-TS stream over TCP.
 *
 * URI form:  tricklenet://companion/<host>:<port>/<videoId>?secret=...&tier=low
 *
 * A byte-stream connection is not seekable, so ExoPlayer treats it as a live-like
 * stream (best-effort); pausing playback keeps the socket open until the buffer fills.
 */
class PeerVideoDataSource : BaseDataSource(false) {
    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var uri: Uri? = null
    private var closed = false
    private var bytesRead = 0L
    private var openedAtMs = 0L

    companion object {
        /** Latest server handshake line ("OK|title|w|h|fps|audio"), published for status UI. */
        @Volatile @JvmField var lastHandshake: String = ""
        @Volatile @JvmField var lastMeasuredKbps: Double = 0.0
        @Volatile @JvmField var lastError: String = ""

        /** Human-readable real format + measured throughput, or null before handshake. */
        fun statusSummary(): String? {
            val hs = lastHandshake.split('|')
            if (hs.size < 6 || hs[0] != "OK") return null
            val w = hs[2]; val h = hs[3]; val fps = hs[4]; val audio = hs[5] == "1"
            val kbps = if (lastMeasuredKbps > 0.0) String.format(java.util.Locale.US, "%.1f", lastMeasuredKbps) else "…"
            return "Companion live: ${w}×${h} @ ${fps} fps, ${if (audio) "audio+video" else "video only"} • measured $kbps kbps"
        }
    }

    override fun open(dataSpec: DataSpec): Long {
        closeInternal()
        uri = dataSpec.uri
        val uriStr = dataSpec.uri.toString()
        val host = dataSpec.uri.getQueryParameter("host")?.trim().orEmpty().ifBlank {
            throw IOException("Companion: missing host")
        }
        val port = dataSpec.uri.getQueryParameter("port")?.toIntOrNull() ?: CompanionWire.PORT
        val videoId = dataSpec.uri.pathSegments.lastOrNull()?.takeIf { it.isNotBlank() }
            ?: throw IOException("Companion: missing video id")
        val secret = dataSpec.uri.getQueryParameter("secret").orEmpty()
        val tier = CompanionTiers.byId(dataSpec.uri.getQueryParameter("tier").orEmpty())
        // allow query overrides: videoId can be a full id, tier comes from settings
        bytesRead = 0
        closed = false
        openedAtMs = android.os.SystemClock.elapsedRealtime()
        lastHandshake = ""
        lastMeasuredKbps = 0.0
        lastError = ""
        val s = Socket()
        try {
            s.connect(InetSocketAddress(host, port), 8000)
            s.soTimeout = 30000
            s.tcpNoDelay = true
            s.sendBufferSize = 64 * 1024
            val out = s.getOutputStream()
            out.write("${CompanionWire.MAGIC}|${CompanionWire.sanitize(secret)}|${tier.id}|${videoId.trim()}\n".toByteArray(Charsets.UTF_8))
            out.flush()
            val inp = BufferedInputStream(s.getInputStream(), 32 * 1024)
            val line = CompanionWire.readLine(inp) ?: throw IOException("Companion server closed the connection")
            if (line.startsWith("ERR|")) { lastError = line.removePrefix("ERR|"); throw IOException("Companion: ${line.removePrefix("ERR|").take(160)}") }
            if (!line.startsWith("OK|")) throw IOException("Companion: unexpected handshake: ${line.take(80)}")
            lastHandshake = line
            socket = s
            input = inp
            transferStarted(dataSpec)
            return C.LENGTH_UNSET.toLong()
        } catch (e: Exception) {
            try { s.close() } catch (_: Exception) {}
            throw if (e is IOException) e else IOException("Companion connect failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (closed) return C.RESULT_END_OF_INPUT
        if (length == 0) return 0
        val inp = input ?: throw IOException("Companion: not open")
        return try {
            val n = inp.read(buffer, offset, length)
            if (n == -1) C.RESULT_END_OF_INPUT else {
                bytesRead += n
                val elapsedMs = android.os.SystemClock.elapsedRealtime() - openedAtMs
                if (elapsedMs >= 400L) {
                    lastMeasuredKbps = bytesRead * 8.0 / elapsedMs
                }
                bytesTransferred(n)
                n
            }
        } catch (e: SocketTimeoutException) {
            // No data for 30s: tell ExoPlayer to retry the open (reconnect / server may be restarting).
            lastError = "stream timed out"
            throw IOException("Companion stream timed out", e)
        } catch (e: IOException) {
            if (!closed) lastError = e.message ?: "io error"
            if (closed) C.RESULT_END_OF_INPUT else throw e
        }
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        closed = true
        closeInternal()
        transferEnded()
    }

    private fun closeInternal() {
        try { input?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        input = null
        socket = null
    }

    class Factory : DataSource.Factory {
        override fun createDataSource(): DataSource = PeerVideoDataSource()
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/data/LinkMeter.kt`

```kotlin
package com.tricklenet.tv.data

/**
 * Passive link-speed calibration from real cache-miss reads (bytes, elapsed time).
 * Advisory only: the app NEVER auto-upgrades quality or spends more data without consent.
 * Samples expire after 2 minutes so stale Wi-Fi speeds never override a 2G link.
 */
object LinkMeter {
    private const val EXPIRE_MS = 120_000L
    @Volatile private var smoothedKbps: Float = -1f
    @Volatile private var lastSampleAt: Long = 0L

    @Synchronized
    fun sample(bytes: Long, elapsedMs: Long) {
        if (bytes <= 0L || elapsedMs <= 0L) return
        val kbps = (bytes * 8_000f) / (elapsedMs * 1_000f)
        if (kbps <= 0f || kbps > 100_000f) return
        smoothedKbps = if (smoothedKbps < 0f) kbps else smoothedKbps * 0.7f + kbps * 0.3f
        lastSampleAt = System.currentTimeMillis()
    }

    /** Returns measured kbps, or -1 when no fresh sample is available. */
    fun kbps(): Float =
        if (System.currentTimeMillis() - lastSampleAt > EXPIRE_MS) -1f else smoothedKbps

    /**
     * "Intelligent best balance": suggests a profile based on measured link speed,
     * but only the user can apply it (one-tap consent). Null = no suggestion.
     */
    fun suggest(currentPreset: String, audioOnly: Boolean): Pair<String, String>? {
        val k = kbps()
        if (k < 0f) return null
        return when {
            k >= 1_200f && (currentPreset != "Normal" || audioOnly) ->
                "⚡ Fast link (~${k.toInt()} kbps) — switch to Normal (360p)?" to "Normal"
            k in 1f..45f && currentPreset in listOf("Normal", "2G") ->
                "🐢 Slow link (~${k.toInt()} kbps) — switch to Tricklenet 💦 (max saver)?" to "Tricklenet 💦"
            else -> null
        }
    }
}
```

---

## Companion transcoder & foreground service

### File: `app/src/main/java/com/tricklenet/tv/companion/CompanionTranscoder.kt`

```kotlin
package com.tricklenet.tv.companion

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.view.Surface
import com.tricklenet.tv.data.STREAM_USER_AGENT
import com.tricklenet.tv.data.TvLog
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Server-side "Companion" pipeline. Fetches the LOWEST quality source streams for a
 * YouTube video on this (high-bandwidth) phone, then re-encodes them down to the
 * requested tiny tier (e.g. 32x24 @ 3 fps, 8 kbps H.264 + 8 kbps AAC) and writes a
 * live MPEG-TS byte stream to [out].
 */
object CompanionTranscoder {
    private const val INNER_TUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    // Same logged-out IOS_PRODUCER client used for direct playback (H.264/mp4a, no PO token).
    private const val CLIENT_VERSION = "0.147.945"
    private const val UA = STREAM_USER_AGENT

    class Resolved(val title: String, val videoUrl: String?, val audioUrl: String?)

    private val ipv4FirstDns = object : okhttp3.Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = okhttp3.Dns.SYSTEM.lookup(hostname)
            return all.filter { it.address.size == 4 }.ifEmpty { all }
        }
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    /** Resolve lowest-quality video + audio source URLs using YouTube's own player API. */
    fun resolve(videoId: String): Resolved {
        val payload = JSONObject().apply {
            put("context", JSONObject().put("client", JSONObject().apply {
                put("clientName", "IOS_PRODUCER"); put("clientVersion", CLIENT_VERSION)
                put("deviceMake", "Apple"); put("deviceModel", "iPhone16,2")
                put("osName", "iPhone"); put("osVersion", "18.3.2.22D82")
                put("hl", "en"); put("gl", "US")
            }))
            put("videoId", videoId); put("contentCheckOk", true); put("racyCheckOk", true)
        }.toString()
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?key=$INNER_TUBE_KEY")
            .header("Content-Type", "application/json; charset=utf-8")
            .header("User-Agent", UA)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("YouTube player HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IOException("empty player response")
            val o = JSONObject(body)
            val status = o.optJSONObject("playabilityStatus")?.optString("status", "") ?: ""
            if (status != "OK") {
                val reason = o.optJSONObject("playabilityStatus")?.optString("reason", "").orEmpty()
                throw IOException("YouTube says $status ${reason.take(80)}")
            }
            val title = o.optJSONObject("videoDetails")?.optString("title", "Video") ?: "Video"
            val sd = o.optJSONObject("streamingData") ?: JSONObject()
            val adaptive = sd.optJSONArray("adaptiveFormats") ?: JSONArray()
            var videoUrl: String? = null
            var audioUrl: String? = null
            run {
                var best = Int.MAX_VALUE
                for (i in 0 until adaptive.length()) {
                    val f = adaptive.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    if (!mime.startsWith("video/mp4")) continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < best) { best = br; videoUrl = u }
                }
                if (videoUrl == null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        if (!f.optString("mimeType", "").startsWith("video/")) continue
                        val u = f.optString("url").ifBlank { null } ?: continue
                        val br = f.optInt("bitrate", Int.MAX_VALUE)
                        if (br < best) { best = br; videoUrl = u }
                    }
                }
            }
            run {
                var best = Int.MAX_VALUE
                var bestMp4 = Int.MAX_VALUE
                for (i in 0 until adaptive.length()) {
                    val f = adaptive.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    if (!mime.startsWith("audio/mp4")) continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < bestMp4) { bestMp4 = br; audioUrl = u }
                }
                if (audioUrl == null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        if (!f.optString("mimeType", "").startsWith("audio/")) continue
                        val u = f.optString("url").ifBlank { null } ?: continue
                        val br = f.optInt("bitrate", Int.MAX_VALUE)
                        if (br < best) { best = br; audioUrl = u }
                    }
                }
            }
            // Progressive fallback
            if (videoUrl == null) {
                val formats = sd.optJSONArray("formats") ?: JSONArray()
                var best = Int.MAX_VALUE
                for (i in 0 until formats.length()) {
                    val f = formats.optJSONObject(i) ?: continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < best) { best = br; videoUrl = u }
                }
            }
            if (videoUrl == null) throw IOException("No source stream available for this video")
            return Resolved(title, videoUrl, audioUrl)
        }
    }

    // ------------------------------------------------------------------ codecs

    private fun tryCreateVideoEncoder(w: Int, h: Int, tier: CompanionTier): MediaCodec? {
        val names = listOf("c2.android.avc.encoder", "OMX.google.h264.encoder", "c2.mtk.avc.encoder", "OMX.qcom.video.encoder.avc", "OMX.Exynos.avc.enc")
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, tier.videoKbps * 1000)
            setInteger(MediaFormat.KEY_FRAME_RATE, tier.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        }
        for (name in names + listOf<String?>(null)) {
            try {
                val c = if (name != null) MediaCodec.createByCodecName(name) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                // Let the Surface consume the configured frames.
                return c
            } catch (_: Exception) { }
        }
        return null
    }

    private fun tryCreateAudioEncoder(sampleRate: Int, channels: Int, tier: CompanionTier): MediaCodec? {
        val names = listOf("c2.android.aac.encoder", "OMX.google.aac.encoder", "c2.mtk.aac.encoder", null)
        val bitrates = listOf(tier.audioKbps * 1000, 16_000, 24_000, 32_000, 48_000).distinct()
        for (br in bitrates) {
            for (name in names) {
                try {
                    val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, br)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32_768)
                    }
                    val c = if (name != null) MediaCodec.createByCodecName(name) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    return c
                } catch (_: Exception) { }
            }
        }
        return null
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(prefix)) return i
        }
        return null
    }

    // ------------------------------------------------------------------ main

    /**
     * Core streaming entry. Opens [out]; if [headerLine] is non-null writes the OK line after setup.
     */
    fun stream(out: OutputStream, tier: CompanionTier, videoId: String, stop: () -> Boolean, onStarted: () -> Unit = {}) {
        val resolved = resolve(videoId)
        val videoUrl = resolved.videoUrl ?: throw IOException("No video source")

        var videoSrc: HttpMediaDataSource? = null
        var vExtractor: MediaExtractor? = null
        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var decoder: MediaCodec? = null
        var audioSrc: HttpMediaDataSource? = null
        var audioExtractor: MediaExtractor? = null
        var audioDecoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var audioThread: Thread? = null
        var muxer: TsMuxer? = null
        var encoderDoneLatch: java.util.concurrent.CountDownLatch? = null

        try {
            // --- video source ---
            val vs = HttpMediaDataSource(videoUrl, client, UA)
            videoSrc = vs
            val ve = MediaExtractor()
            vExtractor = ve
            ve.setDataSource(vs)
            val vTrack = findTrack(ve, "video/") ?: throw IOException("No video track in source")
            val vFmtIn = ve.getTrackFormat(vTrack)
            ve.selectTrack(vTrack)
            val srcW = runCatching { vFmtIn.getInteger(MediaFormat.KEY_WIDTH) }.getOrDefault(320)
            val srcH = runCatching { vFmtIn.getInteger(MediaFormat.KEY_HEIGHT) }.getOrDefault(240)
            val srcMime = vFmtIn.getString(MediaFormat.KEY_MIME) ?: MediaFormat.MIMETYPE_VIDEO_AVC

            var encW = tier.width
            var encH = tier.height
            var vEncoder = tryCreateVideoEncoder(encW, encH, tier)
            if (vEncoder == null) {
                val candidates = listOf(48 to 32, 64 to 48, 128 to 96, 160 to 120)
                for ((w, h) in candidates) {
                    vEncoder = tryCreateVideoEncoder(w, h, tier)
                    if (vEncoder != null) { encW = w; encH = h; break }
                }
            }
            if (vEncoder == null) throw IOException("This phone has no usable H.264 encoder")
            val enc = vEncoder
            encoder = enc
            val surface = enc.createInputSurface()
            inputSurface = surface

            // Prepare audio source lazily: don't abort streaming if it fails.
            run {
                val au = resolved.audioUrl ?: return@run
                var aSrc: HttpMediaDataSource? = null
                var ex: MediaExtractor? = null
                var dec: MediaCodec? = null
                var aEnc: MediaCodec? = null
                try {
                    aSrc = HttpMediaDataSource(au, client, UA)
                    ex = MediaExtractor()
                    ex.setDataSource(aSrc)
                    val tr = findTrack(ex, "audio/") ?: throw IOException("no audio track")
                    val fmt = ex.getTrackFormat(tr)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: throw IOException("no audio mime")
                    val sr = runCatching { fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44100)
                    val ch = runCatching { fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(1)
                    aEnc = tryCreateAudioEncoder(sr, ch, tier) ?: throw IOException("no audio encoder")
                    dec = MediaCodec.createDecoderByType(mime).also { it.configure(fmt, null, null, 0) }
                    ex.selectTrack(tr)
                    audioSrc = aSrc
                    audioExtractor = ex
                    audioDecoder = dec
                    audioEncoder = aEnc
                    // Ownership transferred to the stream-level cleanup fields.
                    aSrc = null; ex = null; dec = null; aEnc = null
                } catch (_: Exception) {
                    runCatching { aEnc?.release() }
                    runCatching { dec?.release() }
                    runCatching { ex?.release() }
                    runCatching { aSrc?.close() }
                    audioSrc = null; audioExtractor = null; audioDecoder = null; audioEncoder = null
                }
            }
            val hasAudio = audioEncoder != null

            val mux = TsMuxer(out)
            muxer = mux
            mux.declareTracks(true, hasAudio)

            // Send handshake OK now that we know sizes/audio (encoders are configured but not started).
            out.write("OK|${CompanionWire.sanitize(resolved.title)}|$encW|$encH|${tier.fps}|${if (hasAudio) 1 else 0}\n".toByteArray(Charsets.UTF_8))
            out.flush()
            onStarted()

            val encoderError = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
            val encoderDone = java.util.concurrent.CountDownLatch(1)
            encoderDoneLatch = encoderDone
            var csd0: ByteArray? = null
            var csd1: ByteArray? = null

            enc.setCallback(object : MediaCodec.Callback() {
                override fun onInputBufferAvailable(codec: MediaCodec, index: Int) {}
                override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
                    try {
                        val buf = codec.getOutputBuffer(index)
                        if (buf != null && info.size > 0) {
                            val data = ByteArray(info.size)
                            buf.position(info.offset)
                            buf.get(data, 0, info.size)
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                if (csd0 == null) { csd0 = data; mux.setVideoConfig(csd0, csd1) }
                            } else {
                                val key = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                                mux.writeVideo(data, info.presentationTimeUs, key)
                            }
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone.countDown()
                    } catch (t: Throwable) {
                        encoderError.set(t)
                        encoderDone.countDown()
                        try { codec.releaseOutputBuffer(index, false) } catch (_: Exception) {}
                    }
                }
                override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
                    encoderError.set(e)
                    encoderDone.countDown()
                }
                override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
                    val c0 = format.getByteBuffer("csd-0")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                    val c1 = format.getByteBuffer("csd-1")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                    if (c0 != null) { csd0 = c0; csd1 = c1; mux.setVideoConfig(c0, c1) }
                }
            })

            val dec = try {
                MediaCodec.createDecoderByType(srcMime).also { it.configure(vFmtIn, surface, null, 0) }
            } catch (e: Exception) {
                throw IOException("No decoder for $srcMime (${srcW}x${srcH}): ${e.message}")
            }
            decoder = dec

            enc.start()
            dec.start()

            // Start audio thread after video is ready.
            if (hasAudio) {
                val auEnc = audioEncoder!!
                val auDec = audioDecoder!!
                val auEx = audioExtractor!!
                val auDone = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
                auEnc.setCallback(object : MediaCodec.Callback() {
                    override fun onInputBufferAvailable(codec: MediaCodec, index: Int) {}
                    override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
                        try {
                            val buf = codec.getOutputBuffer(index)
                            if (buf != null && info.size > 0) {
                                val data = ByteArray(info.size)
                                buf.position(info.offset); buf.get(data, 0, info.size)
                                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                    mux.setAudioConfig(data)
                                } else if (data.size != 2 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    mux.writeAudio(data, info.presentationTimeUs)
                                }
                            }
                            codec.releaseOutputBuffer(index, false)
                        } catch (t: Throwable) {
                            auDone.set(t)
                        }
                    }
                    override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) { auDone.set(e) }
                    override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
                        val asc = format.getByteBuffer("csd-0")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                        if (asc != null && asc.isNotEmpty()) mux.setAudioConfig(asc)
                    }
                })
                auEnc.start()
                audioThread = Thread({
                    runAudioLoop(auEx, auDec, auEnc, auDone, stop)
                }, "companion-audio").apply { isDaemon = true; start() }
            }

            runVideoLoop(ve, dec, enc, encoderError, encoderDone, tier.fps, stop)
            val err = encoderError.get()
            if (err != null) throw IOException("Encoder: ${err.message ?: err.javaClass.simpleName}")
        } finally {
            try { encoder?.signalEndOfInputStream() } catch (_: Exception) {}
            try { encoderDoneLatch?.await(4, TimeUnit.SECONDS) } catch (_: Exception) {}
            audioThread?.let { runCatching { it.join(2500) } }
            runCatching { decoder?.stop() }; runCatching { decoder?.release() }
            runCatching { encoder?.stop() }; runCatching { encoder?.release() }
            audioDecoder?.let { runCatching { it.stop() }; runCatching { it.release() } }
            audioEncoder?.let { runCatching { it.stop() }; runCatching { it.release() } }
            audioExtractor?.let { runCatching { it.release() } }
            audioSrc?.let { runCatching { it.close() } }
            vExtractor?.let { runCatching { it.release() } }
            videoSrc?.let { runCatching { it.close() } }
            inputSurface?.let { runCatching { it.release() } }
            muxer?.let { runCatching { it.close() } }
            runCatching { out.close() }
        }
    }

    private fun runVideoLoop(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        encoder: MediaCodec,
        encoderError: java.util.concurrent.atomic.AtomicReference<Throwable?>,
        encoderDone: java.util.concurrent.CountDownLatch,
        targetFps: Int,
        stop: () -> Boolean,
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var lastPts = 0L
        // PTS-based frame dropping: the source is typically 24-60 fps while a tier
        // asks for 3/5/7 fps. Only render frames that fall on the tier's time grid
        // onto the encoder surface; the rest are dropped (released without render).
        val intervalUs = 1_000_000L / targetFps.coerceAtLeast(1)
        var nextKeepPtsUs = Long.MIN_VALUE
        var droppedFrames = 0
        var keptFrames = 0
        while (!outputDone && !stop() && encoderError.get() == null) {
            if (!inputDone) {
                val inIdx = decoder.dequeueInputBuffer(15_000)
                if (inIdx >= 0) {
                    val ib = decoder.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(ib, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        val pts = extractor.sampleTime.coerceAtLeast(0)
                        lastPts = pts
                        decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                        extractor.advance()
                    }
                }
            }
            // Drain decoder, render only on-grid frames onto the encoder's input surface.
            var drained = 0
            while (drained < 4) {
                val outIdx = decoder.dequeueOutputBuffer(info, 0)
                if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) continue
                if (outIdx == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) continue
                if (outIdx >= 0) {
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    var render = false
                    if (!eos && info.size > 0) {
                        val pts = info.presentationTimeUs
                        if (nextKeepPtsUs == Long.MIN_VALUE) {
                            nextKeepPtsUs = pts
                        }
                        if (pts + 2_000L >= nextKeepPtsUs) {
                            render = true
                            keptFrames++
                            // Advance grid past this PTS; if frames were dropped for a long
                            // pause, resync instead of emitting a burst to catch up.
                            while (nextKeepPtsUs <= pts) nextKeepPtsUs += intervalUs
                            if (pts - nextKeepPtsUs > intervalUs * 4) nextKeepPtsUs = pts + intervalUs
                        } else {
                            droppedFrames++
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, render)
                    drained++
                    if (eos) { outputDone = true; break }
                } else break
            }
            if (inputDone && encoderDone.count <= 1 && stop()) break
        }
        if (keptFrames + droppedFrames > 0) {
            TvLog.add("COMPANION", "fps throttle target=$targetFps kept=$keptFrames dropped=$droppedFrames")
        }
        if (outputDone) {
            try { encoder.signalEndOfInputStream() } catch (_: Exception) {}
            try { encoderDone.await(6, TimeUnit.SECONDS) } catch (_: Exception) {}
        } else if (stop()) {
            // unwound by caller
        }
        // silence unused warning
        if (lastPts < -1) encoderError.set(null)
    }

    private fun runAudioLoop(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        encoder: MediaCodec,
        done: java.util.concurrent.atomic.AtomicReference<Throwable?>,
        stop: () -> Boolean,
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        try {
            while (!outputDone && !stop() && done.get() == null) {
                // Encoder input: feed decoded PCM
                if (!inputDone) {
                    val decIn = decoder.dequeueInputBuffer(15_000)
                    if (decIn >= 0) {
                        val ib = decoder.getInputBuffer(decIn)!!
                        val size = extractor.readSampleData(ib, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(decIn, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(decIn, 0, size, extractor.sampleTime.coerceAtLeast(0), 0)
                            extractor.advance()
                        }
                    }
                }
                var outIdx = decoder.dequeueOutputBuffer(info, 0)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outIdx = decoder.dequeueOutputBuffer(info, 0)
                }
                if (outIdx >= 0) {
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (info.size > 0) {
                        // getOutputBuffer -> copy PCM into encoder input
                        val pcm = decoder.getOutputBuffer(outIdx)
                        if (pcm != null) {
                            pcm.position(info.offset)
                            pcm.limit(info.offset + info.size)
                            val bytes = ByteArray(info.size)
                            pcm.get(bytes)
                            try {
                                val encIn = encoder.dequeueInputBuffer(20_000)
                                if (encIn >= 0) {
                                    val eb = encoder.getInputBuffer(encIn)!!
                                    eb.clear()
                                    eb.put(bytes)
                                    encoder.queueInputBuffer(encIn, 0, bytes.size, info.presentationTimeUs, 0)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (eos) {
                        runCatching { encoder.signalEndOfInputStream() }
                        outputDone = true
                    }
                } else if (inputDone) {
                    // wait briefly for decoder EOS output
                    Thread.sleep(3)
                }
            }
        } catch (_: InterruptedException) {
        } catch (_: Exception) {
        }
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/companion/CompanionDownloader.kt`

```kotlin
package com.tricklenet.tv.companion

import com.tricklenet.tv.data.LibraryItem
import com.tricklenet.tv.data.LibraryRepository
import com.tricklenet.tv.data.TvLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Downloads a Companion stream (already ultra-low-bitrate MPEG-TS) straight to a file
 * on this phone so it can be re-watched from the Library without any network.
 */
object CompanionDownloader {

    data class DownloadRequest(
        val host: String,
        val port: Int,
        val secret: String,
        val tier: CompanionTier,
        val videoId: String,
        val title: String,
    )

    data class Result(val ok: Boolean, val item: LibraryItem? = null, val error: String = "", val bytes: Long = 0)

    suspend fun download(
        repo: LibraryRepository,
        req: DownloadRequest,
        onProgress: (bytes: Long) -> Unit = {},
        stop: () -> Boolean = { false },
    ): Result = withContext(Dispatchers.IO) {
        val file = repo.newFileFor(req.videoId, req.tier.id)
        val tmp = File(file.parentFile, file.name + ".part")
        var total = 0L
        var socket: Socket? = null
        try {
            socket = Socket()
            socket.connect(InetSocketAddress(req.host, req.port), 8000)
            socket.soTimeout = 30000
            socket.tcpNoDelay = true
            val out = socket.getOutputStream()
            out.write("${CompanionWire.MAGIC}|${CompanionWire.sanitize(req.secret)}|${req.tier.id}|${req.videoId}\n".toByteArray())
            out.flush()
            val inp = BufferedInputStream(socket.getInputStream(), 32 * 1024)
            val line = CompanionWire.readLine(inp) ?: return@withContext Result(false, error = "Server closed connection")
            if (line.startsWith("ERR|")) return@withContext Result(false, error = line.removePrefix("ERR|"))
            if (!line.startsWith("OK|")) return@withContext Result(false, error = "Unexpected handshake: ${line.take(60)}")
            val parts = line.split('|')
            val realTitle = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: req.title

            BufferedOutputStream(FileOutputStream(tmp), 32 * 1024).use { fos ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    if (stop()) throw IOException("Cancelled")
                    // A stalled socket is a failure, not EOF: never save a truncated .ts as complete.
                    val n = try {
                        inp.read(buf)
                    } catch (e: java.net.SocketTimeoutException) {
                        throw IOException("Stream timed out after ${(socket?.soTimeout ?: 30_000) / 1000}s")
                    }
                    if (n < 0) break
                    if (n == 0) continue
                    fos.write(buf, 0, n)
                    total += n
                    onProgress(total)
                }
            }
            if (total <= 0) {
                tmp.delete()
                return@withContext Result(false, error = "Empty download")
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true); tmp.delete()
            }
            val item = LibraryItem(
                id = java.util.UUID.randomUUID().toString(),
                title = realTitle,
                file = file.absolutePath,
                sizeBytes = total,
                createdAt = System.currentTimeMillis(),
                sourceUrl = req.videoId,
                tier = req.tier.id,
                isAudio = false,
            )
            repo.addDownload(item)
            TvLog.add("COMPANION", "download ok bytes=$total tier=${req.tier.id} file=${file.name}")
            Result(true, item = item, bytes = total)
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            TvLog.add("COMPANION", "download error ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            Result(false, error = e.message ?: e.javaClass.simpleName)
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/companion/CompanionProtocol.kt`

```kotlin
package com.tricklenet.tv.companion

import java.io.InputStream

/** A stream quality tier for the Companion link. Everything is tiny on purpose. */
data class CompanionTier(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val videoKbps: Int,
    val audioKbps: Int,
    val note: String,
)

object CompanionTiers {
    val DIAL_UP = CompanionTier("dialup", "Dial-up", 32, 24, 3, 8, 8, "~16 kbps total • 32×24 • 3 fps")
    val LOW = CompanionTier("low", "Low", 48, 32, 5, 12, 12, "~24 kbps total • 48×32 • 5 fps")
    val MEDIUM = CompanionTier("medium", "Medium", 64, 48, 7, 20, 16, "~36 kbps total • 64×48 • 7 fps")
    val all = listOf(DIAL_UP, LOW, MEDIUM)
    fun byId(id: String): CompanionTier = all.firstOrNull { it.id == id.trim() } ?: LOW
}

/**
 * Companion wire protocol (one TCP connection per video):
 *
 *   client -> server : "TLNT1|<secret>|<tierId>|<videoId>\n"
 *   server -> client : "OK|<title>|<width>|<height>|<fps>|<audio 0/1>\n"
 *                      or "ERR|<message>\n"
 *   server -> client : raw MPEG-TS byte stream (H.264 video + AAC-LC audio), paced
 *                      close to real time.
 *
 * MPEG-TS is self-describing, plays in ExoPlayer (TsExtractor) and VLC, and can be
 * saved as a .ts file for the Downloads/Library page without any remuxing.
 */
object CompanionWire {
    const val PORT = 8765
    const val MAGIC = "TLNT1"
    const val PREFS = "companion_prefs"
    const val SERVER_SECRET_KEY = "server_secret"
    const val TS_PACKET = 188

    fun readLine(input: InputStream, max: Int = 4096): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            if (b != '\r'.code) sb.append(b.toChar())
            if (sb.length > max) return null
        }
    }

    fun putInt(dst: ByteArray, off: Int, v: Int) {
        dst[off] = ((v ushr 24) and 0xff).toByte()
        dst[off + 1] = ((v ushr 16) and 0xff).toByte()
        dst[off + 2] = ((v ushr 8) and 0xff).toByte()
        dst[off + 3] = (v and 0xff).toByte()
    }

    fun getInt(src: ByteArray, off: Int): Int =
        ((src[off].toInt() and 0xff) shl 24) or
            ((src[off + 1].toInt() and 0xff) shl 16) or
            ((src[off + 2].toInt() and 0xff) shl 8) or
            (src[off + 3].toInt() and 0xff)

    fun sanitize(s: String): String = s.replace('|', ' ').replace('\n', ' ').replace('\r', ' ').take(180)

    fun randomSecret(len: Int = 10): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val r = java.security.SecureRandom()
        return (1..len).map { alphabet[r.nextInt(alphabet.length)] }.joinToString("")
    }

    // ---- invite / companion URL helpers ----
    // Saved "companionUrl" may be either:
    //   tricklenet://companion?host=1.2.3.4&port=8765&secret=abc&tier=low   (new)
    //   http://1.2.3.4:8765/                                                  (legacy relay base)

    fun inviteUri(host: String, port: Int, secret: String, tier: String = "low"): String =
        "tricklenet://companion?host=${java.net.URLEncoder.encode(host.trim(), "UTF-8")}&port=$port&secret=${java.net.URLEncoder.encode(secret.trim(), "UTF-8")}&tier=${java.net.URLEncoder.encode(tier, "UTF-8")}"

    fun inviteHost(url: String): String {
        if (url.startsWith("tricklenet://companion")) return parseInvite(url)?.first.orEmpty()
        return runCatching { android.net.Uri.parse(url).host ?: "" }.getOrDefault("")
    }

    fun invitePort(url: String): Int {
        if (url.startsWith("tricklenet://companion")) return parseInvite(url)?.second?.toIntOrNull() ?: PORT
        return runCatching { android.net.Uri.parse(url).port }.getOrDefault(-1).let { if (it > 0) it else PORT }
    }

    fun inviteSecret(url: String): String =
        if (url.startsWith("tricklenet://companion")) parseInvite(url)?.third.orEmpty() else ""

    fun inviteTier(url: String): String {
        if (!url.startsWith("tricklenet://companion")) return "low"
        return runCatching { android.net.Uri.parse(url).getQueryParameter("tier") }.getOrNull()?.takeIf { it.isNotBlank() } ?: "low"
    }

    /** Returns Triple(host, port, secret) from a tricklenet invite URL, or null. */
    fun parseInvite(text: String): Triple<String, String, String>? {
        val t = text.trim()
        val idx = t.indexOf("tricklenet://companion")
        if (idx < 0) return null
        val u = runCatching { android.net.Uri.parse(t.substring(idx).substringBefore('\n').trim()) }.getOrNull() ?: return null
        val host = u.getQueryParameter("host")?.trim().orEmpty()
        val port = (u.getQueryParameter("port") ?: PORT.toString()).trim()
        val secret = u.getQueryParameter("secret")?.trim().orEmpty()
        if (host.isBlank() || secret.isBlank()) return null
        return Triple(host, port, secret)
    }


    /** Builds the URI ExoPlayer's PeerVideoDataSource expects for a given video. */
    fun streamUri(host: String, port: Int, secret: String, tier: String, videoId: String): String =
        "tricklenet://companion/${java.net.URLEncoder.encode(videoId.trim(), "UTF-8")}?host=${java.net.URLEncoder.encode(host.trim(), "UTF-8")}&port=$port&secret=${java.net.URLEncoder.encode(secret.trim(), "UTF-8")}&tier=${java.net.URLEncoder.encode(tier, "UTF-8")}"
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/companion/HttpMediaDataSource.kt`

```kotlin
package com.tricklenet.tv.companion

import android.media.MediaDataSource
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Random-access (range) MediaDataSource over HTTP. Keeps a 512 KB sliding window so
 * MediaExtractor's many small reads don't each trigger a request.
 * Used by the Companion server to read the lowest-quality source streams.
 */
class HttpMediaDataSource(
    private val url: String,
    private val client: OkHttpClient,
    private val userAgent: String,
    private val referer: String = "https://www.youtube.com/",
) : MediaDataSource() {
    private val windowSize = 512 * 1024
    private var windowStart = -1L
    private var window = ByteArray(0)
    private var totalSize = -1L
    private var closed = false

    private fun knownSize(): Long {
        if (totalSize >= 0) return totalSize
        Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            if (it > 0) { totalSize = it; return it }
        }
        return -1
    }

    private fun fetch(start: Long, endInclusive: Long) {
        val req = Request.Builder().url(url)
            .header("User-Agent", userAgent)
            .header("Referer", referer)
            .header("Accept-Encoding", "identity")
            .header("Range", "bytes=$start-$endInclusive")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("source HTTP ${resp.code}")
            val cr = resp.header("Content-Range", "")
            Regex("/(\\d+)$").find(cr ?: "")?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { if (it > 0) totalSize = it }
            val body = resp.body ?: throw IOException("empty source body")
            val want = minOf((endInclusive - start + 1).coerceAtLeast(1L), windowSize.toLong()).toInt()
            val buf = ByteArray(want)
            var n = 0
            var skipped = 0L
            // A server that ignores Range responds 200 with the whole file from byte 0:
            // skip forward to the requested position instead of returning wrong bytes.
            val skip = if (resp.code == 200) start else 0L
            body.byteStream().use { ins ->
                while (skipped < skip) {
                    val r = ins.skip(skip - skipped)
                    if (r <= 0) break
                    skipped += r
                }
                while (n < want) {
                    val r = ins.read(buf, n, want - n)
                    if (r < 0) break
                    n += r
                }
            }
            if (n == 0 && skip == 0L) throw IOException("empty source body")
            window = if (n == buf.size) buf else buf.copyOf(n)
            if (skip > 0 && skipped < skip) {
                // 200 response ended before the requested offset: file is shorter than the window start.
                window = ByteArray(0)
                windowStart = start
                totalSize = skipped
                return@use
            }
            windowStart = start
            if (totalSize < 0) {
                val cl = body.contentLength()
                totalSize = when {
                    resp.code == 200 && cl > 0 -> cl
                    n < want -> start + n
                    else -> -1L
                }
            }
        }
    }

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (closed) throw IOException("closed")
        if (size <= 0) return 0
        val total = knownSize()
        if (total in 0..position) return -1
        if (position < windowStart || position >= windowStart + window.size) {
            val end = if (total > 0) minOf(position + windowSize - 1, total - 1) else position + windowSize - 1
            fetch(position, end)
        }
        val rel = (position - windowStart).toInt()
        if (rel < 0 || rel >= window.size) return -1
        val n = minOf(size, window.size - rel)
        System.arraycopy(window, rel, buffer, offset, n)
        return n
    }

    override fun getSize(): Long = knownSize()

    override fun close() {
        closed = true
        window = ByteArray(0)
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/companion/TsMuxer.kt`

```kotlin
package com.tricklenet.tv.companion

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Very small MPEG-TS muxer: one H.264 video stream + one AAC (ADTS) audio stream.
 * Output is a live, byte-unseekable TS stream that ExoPlayer / VLC can play progressively.
 * Writes are paced (roughly real time with a small lead) so a fast LAN can't make the
 * server encode a whole long video ahead of playback.
 */
class TsMuxer(private val out: OutputStream) {
    private val lock = Any()
    private val cc = IntArray(0x2000)

    @Volatile private var spsPps: ByteArray? = null
    @Volatile private var audioAsc: ByteArray? = null
    @Volatile private var hasVideo = false
    @Volatile private var hasAudio = false
    private var firstPtsUs = Long.MIN_VALUE
    private var startWallNs = 0L
    private var lastPatPmtMs = Long.MIN_VALUE
    private var lastPcr90 = Long.MIN_VALUE
    private var closed = false

    private val pendingVideo = ArrayList<Pair<Long, Pair<ByteArray, Boolean>>>()
    private val pendingAudio = ArrayList<Pair<Long, ByteArray>>()

    fun declareTracks(video: Boolean, audio: Boolean) {
        hasVideo = video
        hasAudio = audio
    }

    fun setVideoConfig(csd0: ByteArray?, csd1: ByteArray?) {
        if (csd0 == null || csd0.isEmpty()) return
        val a = if (csd1 != null && csd1.isNotEmpty()) csd0 + csd1 else csd0
        synchronized(lock) {
            spsPps = a
            for (p in pendingVideo) writeVideoLocked(p.second.first, p.first, p.second.second)
            pendingVideo.clear()
        }
    }

    fun setAudioConfig(asc: ByteArray) {
        if (asc.isEmpty()) return
        synchronized(lock) {
            audioAsc = asc
            for (p in pendingAudio) writeAudioLocked(p.second, p.first)
            pendingAudio.clear()
        }
    }

    fun writeVideo(avcc: ByteArray, ptsUs: Long, keyframe: Boolean) {
        synchronized(lock) {
            if (closed) return
            if (spsPps == null) {
                if (pendingVideo.size < 60) pendingVideo.add(ptsUs to (avcc to keyframe))
                return
            }
            writeVideoLocked(avcc, ptsUs, keyframe)
        }
    }

    fun writeAudio(raw: ByteArray, ptsUs: Long) {
        synchronized(lock) {
            if (closed) return
            if (audioAsc == null) {
                if (pendingAudio.size < 120) pendingAudio.add(ptsUs to raw)
                return
            }
            writeAudioLocked(raw, ptsUs)
        }
    }

    fun close() {
        synchronized(lock) {
            closed = true
            try { out.flush() } catch (_: Exception) {}
        }
    }

    // ---- internals (call with lock held) ----

    private fun writeVideoLocked(avcc: ByteArray, ptsUs: Long, keyframe: Boolean) {
        val annex = toAnnexB(avcc, keyframe)
        writePes(0x0100, 0xE0, annex, ptsUs, keyframe, paceIt = true)
    }

    private fun writeAudioLocked(raw: ByteArray, ptsUs: Long) {
        val asc = audioAsc ?: return
        val frame = ByteArray(7 + raw.size)
        buildAdtsHeader(frame, raw.size, asc)
        System.arraycopy(raw, 0, frame, 7, raw.size)
        writePes(0x0101, 0xC0, frame, ptsUs, keyframe = false, paceIt = !hasVideo)
    }

    private fun toAnnexB(src: ByteArray, key: Boolean): ByteArray {
        // Many encoders (including AOSP's software AVC encoder) emit Annex-B
        // start codes directly; others emit AVCC length-prefixed NAL units.
        val isAnnexB = src.size >= 4 && src[0].toInt() == 0 && src[1].toInt() == 0 &&
            (src[2].toInt() == 1 || (src[2].toInt() == 0 && src[3].toInt() == 1))
        if (isAnnexB) {
            if (!key || spsPps == null) return src
            val sp = spsPps!!
            // Keyframe already carries SPS/PPS (or not); muxer prepends cached config.
            val firstNalIsSps = src.size >= 5 && (src[4].toInt() and 0x1F) == 7
            if (firstNalIsSps) return src
            val bos = ByteArrayOutputStream(src.size + sp.size)
            bos.write(sp); bos.write(src)
            return bos.toByteArray()
        }
        val bos = ByteArrayOutputStream(src.size + 64)
        if (key) spsPps?.let { bos.write(it) }
        var i = 0
        while (i + 4 <= src.size) {
            val len = CompanionWire.getInt(src, i)
            i += 4
            if (len <= 0 || i + len > src.size) break
            bos.write(0); bos.write(0); bos.write(0); bos.write(1)
            bos.write(src, i, len)
            i += len
        }
        return bos.toByteArray()
    }

    private fun writePes(pid: Int, streamId: Int, payload: ByteArray, ptsUs: Long, keyframe: Boolean, paceIt: Boolean) {
        val delta: Long
        if (firstPtsUs == Long.MIN_VALUE) {
            firstPtsUs = ptsUs
            delta = 0L
        } else {
            delta = maxOf(0L, ptsUs - firstPtsUs)
        }
        if (paceIt) pace(delta)
        val pts90 = delta * 9L / 100L

        // PES header: start code + stream_id + length + '10' flags + PTS only
        val headerLen = 5
        val pesLen = 3 + headerLen + payload.size
        val pes = ByteArray(6 + headerLen + payload.size)
        pes[0] = 0; pes[1] = 0; pes[2] = 1
        pes[3] = streamId.toByte()
        val lenField = if (pesLen > 0xFFFF) 0 else pesLen
        pes[4] = ((lenField ushr 8) and 0xFF).toByte()
        pes[5] = (lenField and 0xFF).toByte()
        pes[6] = 0x80.toByte()
        pes[7] = 0x80.toByte() // PTS only
        pes[8] = headerLen.toByte()
        writePts(pes, 9, pts90, 2)
        System.arraycopy(payload, 0, pes, 14, payload.size)

        val nowMs = delta / 1000L
        if (lastPatPmtMs == Long.MIN_VALUE || nowMs - lastPatPmtMs >= 400L) {
            writePatPmtLocked()
            lastPatPmtMs = nowMs
        }
        var pcr: Long? = null
        if (pid == 0x0100 || !hasVideo) {
            if (lastPcr90 == Long.MIN_VALUE || pts90 - lastPcr90 >= 3600L) {
                pcr = pts90
                lastPcr90 = pts90
            }
        }
        emitUnit(pid, pusi = true, data = pes, rai = keyframe, pcr90 = pcr)
        try { out.flush() } catch (_: Exception) {}
    }

    private fun pace(deltaUs: Long) {
        val now = System.nanoTime()
        if (startWallNs == 0L) {
            startWallNs = now
            return
        }
        val targetMs = deltaUs / 1000L
        val elapsedMs = (now - startWallNs) / 1_000_000L
        val leadMs = 2200L
        val sleepMs = targetMs - elapsedMs - leadMs
        if (sleepMs > 0) {
            try { Thread.sleep(minOf(sleepMs, 1500L)) } catch (_: InterruptedException) {}
        }
    }

    private fun writePts(b: ByteArray, off: Int, pts: Long, prefix: Int) {
        b[off] = (((prefix shl 4) or ((((pts ushr 30) and 0x07).toInt()) shl 1)) or 1).toByte()
        b[off + 1] = ((pts ushr 22) and 0xFF).toByte()
        b[off + 2] = ((((pts ushr 14) and 0xFE).toInt()) or 1).toByte()
        b[off + 3] = ((pts ushr 7) and 0xFF).toByte()
        b[off + 4] = ((((pts shl 1) and 0xFE).toInt()) or 1).toByte()
    }

    private fun buildAdtsHeader(dst: ByteArray, rawLen: Int, asc: ByteArray) {
        val profile = ((asc[0].toInt() ushr 6) and 0x03) // objectType - 1
        val freqIdx = ((asc[0].toInt() ushr 2) and 0x0F)
        val chanCfg = (((asc[0].toInt() and 0x01) shl 2) or ((asc[1].toInt() ushr 6) and 0x03))
        val frameLen = 7 + rawLen
        dst[0] = 0xFF.toByte()
        dst[1] = 0xF1.toByte() // MPEG-4, layer 0, no CRC
        dst[2] = ((profile shl 6) or (freqIdx shl 2) or (chanCfg ushr 2)).toByte()
        dst[3] = (((chanCfg and 0x03) shl 6) or ((frameLen ushr 11) and 0x03)).toByte()
        dst[4] = ((frameLen ushr 3) and 0xFF).toByte()
        dst[5] = (((frameLen and 0x07) shl 5) or 0x1F).toByte()
        dst[6] = 0xFC.toByte()
    }

    private fun writePatPmtLocked() {
        // PAT
        val pat = ByteArray(17)
        var p = 0
        pat[p++] = 0x00 // pointer field
        pat[p++] = 0x00 // table id
        pat[p++] = 0xB0.toByte(); pat[p++] = 0x0D
        pat[p++] = 0x00; pat[p++] = 0x01 // transport stream id
        pat[p++] = 0xC1.toByte()
        pat[p++] = 0x00; pat[p++] = 0x00
        pat[p++] = 0x00; pat[p++] = 0x01 // program 1
        pat[p++] = ((0xE000 or 0x1000) ushr 8).toByte(); pat[p++] = 0x00
        putCrc(pat, p, 1, p - 1)
        emitUnit(0x0000, pusi = true, data = pat.copyOf(p + 4), rai = false, pcr90 = null)

        // PMT
        val streams = ArrayList<ByteArray>()
        if (hasVideo) streams.add(byteArrayOf(0x1B, 0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00))
        if (hasAudio) streams.add(byteArrayOf(0x0F, 0xE1.toByte(), 0x01, 0xF0.toByte(), 0x00))
        if (streams.isEmpty()) streams.add(byteArrayOf(0x1B, 0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00))
        val secLen = 9 + 5 * streams.size + 4
        val pmt = ByteArray(1 + 3 + secLen)
        p = 0
        pmt[p++] = 0x00 // pointer field
        pmt[p++] = 0x02 // table id
        pmt[p++] = (0xB0 or ((secLen ushr 8) and 0x0F)).toByte()
        pmt[p++] = (secLen and 0xFF).toByte()
        pmt[p++] = 0x00; pmt[p++] = 0x01
        pmt[p++] = 0xC1.toByte()
        pmt[p++] = 0x00; pmt[p++] = 0x00
        pmt[p++] = 0xE1.toByte(); pmt[p++] = 0x00 // PCR PID 0x100
        pmt[p++] = 0xF0.toByte(); pmt[p++] = 0x00 // program info length 0
        for (s in streams) { System.arraycopy(s, 0, pmt, p, 5); p += 5 }
        putCrc(pmt, p, 1, p - 1)
        emitUnit(0x1000, pusi = true, data = pmt.copyOf(p + 4), rai = false, pcr90 = null)
    }

    private fun putCrc(buf: ByteArray, at: Int, from: Int, len: Int) {
        val crc = crc32Mpeg(buf, from, len)
        buf[at] = (crc ushr 24).toByte()
        buf[at + 1] = (crc ushr 16).toByte()
        buf[at + 2] = (crc ushr 8).toByte()
        buf[at + 3] = crc.toByte()
    }

    /** Packetize one PES/PSI unit into 188-byte TS packets. */
    private fun emitUnit(pid: Int, pusi: Boolean, data: ByteArray, rai: Boolean, pcr90: Long?) {
        var off = 0
        var first = true
        val total = data.size
        while (off < total) {
            val pkt = ByteArray(188)
            pkt[0] = 0x47
            val pusiBit = if (pusi && first) 0x40 else 0
            pkt[1] = (pusiBit or ((pid ushr 8) and 0x1F)).toByte()
            pkt[2] = (pid and 0xFF).toByte()
            val raiFlag = rai && first
            val pcrHere = if (first) pcr90 else null
            var flags = 0
            if (raiFlag) flags = flags or 0x40
            if (pcrHere != null) flags = flags or 0x10
            val remaining = total - off
            val needAfContent = if (pcrHere != null) 7 else if (raiFlag) 1 else 0
            if (needAfContent == 0 && remaining >= 184) {
                pkt[3] = (0x10 or nextCc(pid)).toByte()
                System.arraycopy(data, off, pkt, 4, 184)
                off += 184
            } else {
                val take = minOf(remaining, 183 - needAfContent)
                val afLen = 183 - take
                pkt[3] = (0x30 or nextCc(pid)).toByte()
                pkt[4] = afLen.toByte()
                if (afLen > 0) {
                    pkt[5] = flags.toByte()
                    var p = 6
                    if (pcrHere != null) {
                        writePcr(pkt, p, pcrHere)
                        p += 6
                    }
                    val afEnd = 5 + afLen
                    while (p < afEnd) { pkt[p] = 0xFF.toByte(); p++ }
                }
                System.arraycopy(data, off, pkt, 5 + afLen, take)
                off += take
            }
            first = false
            try { out.write(pkt) } catch (e: Exception) { throw e }
        }
        if (total == 0) {
            // should not happen; keep TS flowing with an empty payload packet
        }
    }

    private fun writePcr(pkt: ByteArray, at: Int, pcr90: Long) {
        val base = pcr90 and 0x1FFFFFFFFL
        pkt[at] = ((base ushr 25) and 0xFF).toByte()
        pkt[at + 1] = ((base ushr 17) and 0xFF).toByte()
        pkt[at + 2] = ((base ushr 9) and 0xFF).toByte()
        pkt[at + 3] = ((base ushr 1) and 0xFF).toByte()
        pkt[at + 4] = (((base and 0x01).toInt() shl 7) or 0x7E or 0).toByte()
        pkt[at + 5] = 0
    }

    private fun nextCc(pid: Int): Int {
        val i = pid and 0x1FFF
        val v = cc[i]
        cc[i] = (v + 1) and 0x0F
        return v
    }

    private fun crc32Mpeg(data: ByteArray, off: Int, len: Int): Int {
        var crc = -1 // 0xFFFFFFFF
        for (i in off until off + len) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 24)
            for (j in 0 until 8) {
                crc = if ((crc and Int.MIN_VALUE) != 0) (crc shl 1) xor 0x04C11DB7 else (crc shl 1)
            }
        }
        return crc
    }
}
```

---

### File: `app/src/main/java/com/tricklenet/tv/service/CompanionService.kt`

```kotlin
package com.tricklenet.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.tricklenet.tv.companion.CompanionTiers
import com.tricklenet.tv.companion.CompanionTranscoder
import com.tricklenet.tv.companion.CompanionWire
import com.tricklenet.tv.data.TvLog
import com.tricklenet.tv.ui.HomeActivity
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Companion server: runs on the high-bandwidth friend's phone.
 * Listens on TCP 8765; each client connection asks for a video + tier and gets a tiny
 * re-encoded MPEG-TS stream (H.264 + AAC). The slow phone never fetches normal video.
 *
 * Foreground service (mediaPlayback) so it keeps running with the screen off.
 */
class CompanionService : Service() {
    private val running = AtomicBoolean(false)
    private val clients = AtomicInteger(0)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var lock: WifiManager.WifiLock? = null

    companion object {
        const val ACTION_START = "com.tricklenet.tv.companion.START"
        const val ACTION_STOP = "com.tricklenet.tv.companion.STOP"
        const val EXTRA_SECRET = "secret"
        const val NOTIF_CHANNEL = "companion_server"
        const val NOTIF_ID = 2301
        /** Reject excess connections instead of spawning unbounded client threads. */
        private const val MAX_CLIENTS = 6
        val runningState = AtomicBoolean(false)
        val clientCount = AtomicInteger(0)
        val lastEvent = AtomicReference("Companion server stopped")

        fun lanAddressesStatic(): List<String> {
            val out = mutableListOf<String>()
            try {
                val ifs = NetworkInterface.getNetworkInterfaces() ?: return out
                for (ni in ifs) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (addr: InetAddress in ni.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr.address.size == 4) {
                            out.add(addr.hostAddress ?: continue)
                        }
                    }
                }
            } catch (_: Exception) {}
            return out.distinct()
        }

        fun lastEventText(): String = lastEvent.get()
        fun isRunning(): Boolean = runningState.get()
        fun clients(): Int = clientCount.get()

        fun start(context: Context, secret: String) {
            context.getSharedPreferences(CompanionWire.PREFS, Context.MODE_PRIVATE)
                .edit().putString(CompanionWire.SERVER_SECRET_KEY, secret).apply()
            val i = Intent(context, CompanionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECRET, secret)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i)
            else context.startService(i)
        }

        fun stop(context: Context) {
            val i = Intent(context, CompanionService::class.java).apply { action = ACTION_STOP }
            context.stopService(i)
        }

        fun storedSecret(context: Context): String =
            context.getSharedPreferences(CompanionWire.PREFS, Context.MODE_PRIVATE)
                .getString(CompanionWire.SERVER_SECRET_KEY, "").orEmpty()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopServer()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val secret = intent?.getStringExtra(EXTRA_SECRET).orEmpty().ifBlank {
                    getSharedPreferences(CompanionWire.PREFS, MODE_PRIVATE)
                        .getString(CompanionWire.SERVER_SECRET_KEY, "").orEmpty()
                }
                if (secret.isBlank()) {
                    lastEvent.set("No companion secret set")
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (secret.length < 4) {
                    lastEvent.set("Companion secret too short")
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!running.compareAndSet(false, true)) {
                    return START_STICKY
                }
                runningState.set(true)
                startInForeground(secret)
                startServer(secret)
            }
        }
        return START_STICKY
    }

    private fun startInForeground(secret: String) {
        val open = openIntent()
        val notif: Notification = NotificationCompat.Builder(this, NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("📡 Tricklenet Companion server")
            .setContentText("Listening on port ${CompanionWire.PORT} • code hidden (open Companion tab)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 30,
        Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun updateNotification(extra: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(this, NOTIF_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("📡 Tricklenet Companion server")
            .setContentText(extra.take(110))
            .setStyle(NotificationCompat.BigTextStyle().bigText(extra.take(240)))
            .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(openIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try { nm.notify(NOTIF_ID, notif) } catch (_: Exception) {}
    }

    private fun startServer(secret: String) {
        try {
            val wifi = getSystemService(WIFI_SERVICE) as? WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL
            }
            lock = wifi?.createWifiLock(mode, "TricklenetCompanion")?.also { runCatching { it.acquire() } }
        } catch (_: Exception) {}

        val ss = try {
            // Explicit IPv4 wildcard: reachable over LAN / hotspot / Tailscale, bounded backlog.
            ServerSocket(CompanionWire.PORT, 8, InetAddress.getByName("0.0.0.0")).apply { reuseAddress = true }
        } catch (e: Exception) {
            running.set(false)
            runningState.set(false)
            lastEvent.set("Could not open port ${CompanionWire.PORT}: ${e.message?.take(80)}")
            TvLog.add("COMPANION", "bind failed: ${e.message?.take(120)}")
            updateNotification(lastEvent.get())
            stopSelf()
            return
        }
        serverSocket = ss
        val where = lanAddressesStatic().firstOrNull() ?: "this phone"
        lastEvent.set("Listening on $where:${CompanionWire.PORT}")
        updateNotification(lastEvent.get())
        TvLog.add("COMPANION", "server listening on ${CompanionWire.PORT} ($where)")

        acceptThread = Thread({
            while (running.get()) {
                try {
                    val s = ss.accept()
                    Thread({ handleClient(s, secret) }, "companion-client").apply {
                        isDaemon = true
                        start()
                    }
                } catch (e: Exception) {
                    if (!running.get()) break
                    TvLog.add("COMPANION", "accept error: ${e.message?.take(80)}")
                }
            }
        }, "companion-accept").apply { isDaemon = true; start() }
    }

    private fun handleClient(socket: Socket, secret: String) {
        val active = clients.incrementAndGet()
        if (active > MAX_CLIENTS) {
            val left = clients.decrementAndGet()
            clientCount.set(left)
            runCatching {
                socket.soTimeout = 2000
                socket.getOutputStream().write("ERR|server busy (max $MAX_CLIENTS clients)\n".toByteArray())
                socket.getOutputStream().flush()
            }
            runCatching { socket.close() }
            return
        }
        clientCount.set(active)
        var streaming = false
        try {
            socket.soTimeout = 20000
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream(), 4096)
            val out = socket.getOutputStream()
            val line = CompanionWire.readLine(input)
            if (line == null) { socket.close(); return }
            val from = socket.inetAddress?.hostAddress ?: "?"
            TvLog.add("COMPANION", "request from $from")
            val parts = line.split('|')
            if (parts.size < 4 || parts[0] != CompanionWire.MAGIC) {
                out.write("ERR|bad request\n".toByteArray()); out.flush(); socket.close(); return
            }
            val gotSecret = parts[1].trim()
            val tier = CompanionTiers.byId(parts[2])
            val videoId = parts[3].trim()
            // Constant-time comparison so response timing does not leak the secret prefix.
            val secretOk = java.security.MessageDigest.isEqual(
                gotSecret.toByteArray(Charsets.UTF_8), secret.toByteArray(Charsets.UTF_8)
            )
            if (!secretOk) {
                TvLog.add("COMPANION", "rejected: wrong secret from $from")
                out.write("ERR|wrong companion secret\n".toByteArray()); out.flush(); socket.close(); return
            }
            if (!videoId.matches(Regex("^[A-Za-z0-9_-]{6,20}$"))) {
                out.write("ERR|bad video id\n".toByteArray()); out.flush(); socket.close(); return
            }
            lastEvent.set("Streaming $videoId at ${tier.label} ($active client${if (active == 1) "" else "s"})")
            updateNotification(lastEvent.get())
            TvLog.add("COMPANION", "stream $videoId tier=${tier.id} to $from")
            val stop = { !running.get() || socket.isClosed || socket.isOutputShutdown }
            CompanionTranscoder.stream(out, tier, videoId, stop) { streaming = true }
            TvLog.add("COMPANION", "stream $videoId finished")
        } catch (e: Exception) {
            TvLog.add("COMPANION", "client error ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            // Only frame an ERR line before the OK handshake; afterwards bytes are raw MPEG-TS.
            if (!streaming) try {
                val os = socket.getOutputStream()
                os.write("ERR|${CompanionWire.sanitize(e.message ?: "stream failed")}\n".toByteArray())
                os.flush()
            } catch (_: Exception) {}
        } finally {
            try { socket.close() } catch (_: Exception) {}
            val left = clients.decrementAndGet()
            clientCount.set(left)
            if (running.get() && left <= 0) {
                val where = lanAddressesStatic().firstOrNull() ?: "this phone"
                lastEvent.set("Listening on $where:${CompanionWire.PORT} • idle")
                updateNotification(lastEvent.get())
            }
        }
    }

    private fun stopServer() {
        running.set(false)
        runningState.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        try { acceptThread?.interrupt() } catch (_: Exception) {}
        acceptThread = null
        try { lock?.release() } catch (_: Exception) {}
        lock = null
        lastEvent.set("Companion server stopped")
        TvLog.add("COMPANION", "server stopped")
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(
                NotificationChannel(NOTIF_CHANNEL, "Companion server", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tricklenet Companion server status"
                    setShowBadge(false)
                }
            )
        }
    }
}
```

---

## README

### File: `README.md`

```markdown
# Tricklenet World TV 🌍💦📺

`com.tricklenet.tv` — a separate Tricklenet-series Android app (not Planetary Radio) for low-bandwidth YouTube/video access.

## Current v1.0.35 signed release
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
- Release: `build/remote-outputs/app-release.apk` → copied to `/sdcard/Download/TricklenetWorldTV-release-1.0.35.apk` (3,455,019 bytes, SHA-256 `82f95efd605b026f6dfc4bf6ac8947cc2e94ff290970199c4242b03aa05312c2`).
- Debug check build (not published): `build/remote-outputs/app-debug.apk`.

## Build
Builds run remotely on Google Cloud Shell through the `gshell-android-offload` skill; the on-device shell has no Android SDK. Invoke the script with `bash` (no `/usr/bin/env` on-device):
```bash
cd /data/user/0/ai.antigem/files/home/projects/tricklenet-internet-tv
OFFLOAD=/data/user/0/ai.antigem/files/home/.agents/skills/gshell-android-offload/scripts/offload.sh
bash "$OFFLOAD" probe          # check Cloud Shell VM + SDK presence
bash "$OFFLOAD" setup          # once per fresh Cloud Shell VM (installs SDK 37 into /tmp/android-sdk)
bash "$OFFLOAD" build-debug    # compile check -> build/remote-outputs/app-debug.apk
ALLOW_REMOTE_KEYSTORE=1 bash "$OFFLOAD" build-release   # signed release -> build/remote-outputs/app-release.apk
```
The release keystore is uploaded only with `ALLOW_REMOTE_KEYSTORE=1` and scrubbed from `/tmp` immediately after the build.

## Notes
- Release artifacts are signed with the release keystore (`keystore.properties`, gitignored). Some YouTube links still depend on YouTube edge behavior and on-device egress IP; the app re-resolves and retries once automatically on 403.
- Companion relay is the low-bandwidth path: it fetches the **lowest** source quality and re-compresses to 16–36 kbps MPEG-TS (Dial-up/Low/Medium). It still needs a second device for real LAN testing.
- No background auto-updater. Update check opens the releases page only.
```

---

