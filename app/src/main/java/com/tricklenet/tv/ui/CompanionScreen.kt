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
