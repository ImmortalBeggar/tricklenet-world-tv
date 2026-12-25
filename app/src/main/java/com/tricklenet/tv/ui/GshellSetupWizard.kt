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
