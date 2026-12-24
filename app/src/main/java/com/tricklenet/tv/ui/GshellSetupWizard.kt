package com.tricklenet.tv.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    var nodeName by remember { mutableStateOf("gorky") }
    var account by remember { mutableStateOf("") }
    var allowTermuxHandoff by remember { mutableStateOf(false) }
    var wifiConsent by remember { mutableStateOf(false) }

    val steps = listOf(
        WizardStep(
            "1 · Choose the node role",
            "LOCAL_NODE is always available and is the only path that works for YouTube without a PO token. " +
                "Cloud Shell is an on-demand relay for HLS/plain streams (news, radio): it costs no billing " +
                "here but burns free-tier session time while attached, and it does NOT accelerate YouTube.",
            emptyList()
        ),
        WizardStep(
            "2 · Preflight + one-time Google auth",
            "In Termux install gshell v14.4 (~/bin/gshell) and tnet, run doctor, then authorize once in the " +
                "browser. --authorize-session is passed automatically by gshell. No OAuth or account linking " +
                "happens inside this app.",
            listOf(
                "tnet doctor",
                "~/bin/gshell $account --command=\"echo ok\"",
                "tnet add-node $nodeName --kind cloudshell --account $account --priority 10"
            )
        ),
        WizardStep(
            "3 · Provision the node (Wi-Fi + consent)",
            "tnet setup ships ~47 KB over stdin via base64 + tar (gcloud cloud-shell ssh cannot scp). " +
                "It installs a durable static ffmpeg in ~/.tricklenet/bin because Cloud Shell recycles /usr/bin " +
                "packages (exit 234 'Output file does not contain any stream'), then verifies by actually probing.",
            listOf("tnet setup $nodeName")
        ),
        WizardStep(
            "4 · Verify & stop the session",
            "Check routing: YouTube stays on the phone, HLS/plain can use the healthy remote " +
                "(nodes.source_kind). Stop attached sessions when done: Cloud Shell has no stop API, so " +
                "gshell <nick> ! kills the local session to prevent free-tier burn. Re-run tnet setup NAME " +
                "after a VM recycle. Framed-bytes bridge to TV playback is still experimental via Termux.",
            listOf("tnet nodes", "tnet doctor", "gshell $nodeName !", "gshell all !")
        )
    )

    WizardCard("gshell auto-setup wizard") {
        Text(
            "Runs in Termux via tnet / gshell · no account in APK · no always-on server · no billing",
            fontSize = 11.sp, color = Color(0xFF9FB0C9)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            steps.indices.forEach { i ->
                FilterChip(
                    selected = step == i,
                    onClick = { step = i },
                    label = { Text("${i + 1}", fontSize = 12.sp) }
                )
            }
        }
        val cur = steps[step]
        Text(cur.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF7DD3FC), fontSize = 14.sp)
        Text(cur.body, fontSize = 12.sp, color = Color(0xFFD7E2F2))

        if (step == 0) {
            NodeRole.entries.forEach { r ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = role == r, onClick = { role = r })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                        Text(r.desc, fontSize = 11.sp, color = Color(0xFF9FB0C9))
                    }
                }
            }
            if (role == NodeRole.CLOUDSHELL) {
                OutlinedTextField(
                    value = account, onValueChange = { account = it },
                    label = { Text("Google account email (for gshell only)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = nodeName, onValueChange = { nodeName = it },
                    label = { Text("Node nickname") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Text(
                    "Only HLS/plain URLs. YouTube from Cloud Shell measured 403 on 3 of 4 probes.",
                    fontSize = 11.sp, color = Color(0xFFFFD38A)
                )
            }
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
                SmallPill("Copy") { copyText(ctx, cmd) }
                if (allowTermuxHandoff) {
                    SmallPill("Run") { runInTermux(ctx, cmd) }
                }
            }
        }

        if (step == 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = wifiConsent, onCheckedChange = { wifiConsent = it })
                Text("I am on Wi-Fi and consent to transferring ~47 KB to this node now", fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
            Text("Estimated ~16s at 3 KB/s; no background or automatic download.", fontSize = 11.sp, color = Color(0xFF9FB0C9))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = allowTermuxHandoff, onCheckedChange = { allowTermuxHandoff = it })
            Text("Enable one-tap Termux:API handoff (requires allow-external-apps=true in .termux/termux.properties:21)", fontSize = 11.sp, modifier = Modifier.weight(1f))
        }
        if (allowTermuxHandoff) {
            Text("If Termux blocks external commands, use Copy and paste into Termux.", fontSize = 11.sp, color = Color(0xFFFFD38A))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) SmallPill("Back") { step-- }
            if (step < steps.lastIndex) SmallPill("Next") { step++ }
            else SmallPill("Done") { step = 0 }
        }

        OutlinedTextField(
            value = relayText, onValueChange = onRelayText,
            label = { Text("Relay base URL (e.g. http://100.x.x.x:8080/fetch)") },
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Button(onClick = { onRelayUrl(relayText) }) { Text("Save relay URL") }
        Text("Leave blank to fall back to direct. Cloud Shell playback through TV needs the Termux localhost HTTP bridge (tnet.server emits framed bytes).", fontSize = 11.sp, color = Color(0xFF9FB0C9))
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

private fun runInTermux(ctx: Context, command: String) {
    val intent = Intent("com.termux.RUN_COMMAND").apply {
        setPackage("com.termux")
        putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
        putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", command))
        putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        ctx.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(ctx, "Termux handoff blocked — copied command instead", Toast.LENGTH_LONG).show()
        copyText(ctx, command)
    }
}
