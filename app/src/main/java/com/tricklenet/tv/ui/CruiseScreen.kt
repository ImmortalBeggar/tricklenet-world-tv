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
