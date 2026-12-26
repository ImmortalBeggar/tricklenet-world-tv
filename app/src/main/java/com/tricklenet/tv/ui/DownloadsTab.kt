package com.tricklenet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
                    Text("No active downloads. Tap ⬇️ on any Search result card or on Home.",
                        fontSize = 12.sp, color = Color(0xFF9FB0C9), modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        itemsIndexed(active, key = { idx, job -> "dlact:$idx:${job.key}" }) { _, job ->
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
        itemsIndexed(saved, key = { idx, item -> "dlsav:$idx:${item.id}" }) { _, item ->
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
