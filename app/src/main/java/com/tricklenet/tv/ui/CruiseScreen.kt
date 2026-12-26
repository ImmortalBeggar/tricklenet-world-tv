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
                        onRelease = { it.player = null },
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
