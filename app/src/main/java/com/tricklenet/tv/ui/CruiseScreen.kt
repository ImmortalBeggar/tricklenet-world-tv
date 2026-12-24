package com.tricklenet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.tricklenet.tv.data.VideoItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 🎢 Cruise mode — reels-style vertical swipe flow adapted for 10–20 kbps links.
 * Data-safe rules baked in:
 *  - only the settled page mounts a PlayerView; neighbours never touch the shared player
 *  - uses the active mode/preset (144p / audio / normal / trickle) instead of forcing 144p
 *  - autoplay (advance on finish) and loop-current toggles, both user controlled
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
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    var cancelledAdvance by remember { mutableIntStateOf(-1) }
    var showAdvanceBanner by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Play when a page settles (and not while the user is mid-swipe).
    LaunchedEffect(pagerState.settledPage) {
        showAdvanceBanner = false
        showInfo = false
        if (items.isNotEmpty()) onPlayIndex(pagerState.settledPage)
    }
    // Short countdown before auto-advancing (no prefetch).
    LaunchedEffect(advanceTick, cancelledAdvance, autoAdvance) {
        if (advanceTick <= 0 || cancelledAdvance == advanceTick || !autoAdvance || loopCurrent) return@LaunchedEffect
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
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header + reel controls (always visible, no empty spacer).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎢 Cruise", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF7DD3FC))
                    Text(" ${page + 1}/${items.size}", fontSize = 12.sp, color = Color(0xFF9FB0C9))
                    Spacer(Modifier.width(8.dp))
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = autoAdvance,
                        onClick = onToggleAutoAdvance,
                        label = { Text(if (autoAdvance) "⏭ Autoplay ON" else "⏭ Autoplay OFF", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = loopCurrent,
                        onClick = onToggleLoop,
                        label = { Text(if (loopCurrent) "🔁 Loop ON" else "🔁 Loop", fontSize = 11.sp) }
                    )
                    Text(
                        activeModeLabel,
                        fontSize = 11.sp,
                        color = Color(0xFF9BE7A8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Player card fills all remaining vertical space — no giant blank gap.
                Card(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.Black),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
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
                            if (!wantsPlay) {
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
                            // Neighbour / off-screen page: no PlayerView, no data fetch.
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

                // Full video info (never hidden behind blank space).
                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(item.uploader, item.duration, item.views, item.published).filter { it.isNotBlank() }.joinToString("  •  ").ifBlank { "No metadata for this item" },
                    fontSize = 12.sp, color = Color(0xFF9FB0C9), maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val stateLabel = when {
                        wantsPlay && exo.playbackState == Player.STATE_BUFFERING -> "● Buffering..."
                        isPlaying -> "● Playing"
                        wantsPlay -> "● Starting..."
                        else -> "● Paused"
                    }
                    Text(stateLabel, fontSize = 12.sp, color = if (wantsPlay) Color(0xFF86EFAC) else Color(0xFFFFD38A))
                    Text(
                        if (playerStatus.isNotBlank()) playerStatus.take(100) else "tap video to play / pause",
                        fontSize = 11.sp, color = Color(0xFF9BE7A8), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "⏮ Prev", fontSize = 12.sp, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF1E293B))
                            .clickable { if (pagerState.currentPage > 0) { cancelledAdvance = -1; showAdvanceBanner = false; scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } } }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Text(
                        if (wantsPlay) "⏸ Pause" else "▶️ Play", fontSize = 12.sp, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF1D4ED8))
                            .clickable { onTogglePlayPause() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Text(
                        "⏭ Next", fontSize = 12.sp, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF1E293B))
                            .clickable { if (pagerState.currentPage + 1 < items.size) { cancelledAdvance = -1; showAdvanceBanner = false; scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } } }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    Text(
                        if (showInfo) "▴ Hide text" else "📄 Text", fontSize = 12.sp, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF166534))
                            .clickable { showInfo = !showInfo }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                if (showInfo) {
                    val text = transcriptText.ifBlank { "No transcript loaded for this item. Use 📄 Transcript on the Home tab." }
                    Text(
                        text, fontSize = 11.sp, color = Color(0xFFD7E2F2), maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A)).padding(8.dp)
                    )
                }
                Text(
                    "⬆️ Swipe up for next  •  ${if (loopCurrent) "repeats current video" else if (autoAdvance) "autoplays next when finished" else "autoplay off"}  •  only current item is loaded (no prefetch).",
                    fontSize = 10.sp, color = Color(0xFF64748B)
                )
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
