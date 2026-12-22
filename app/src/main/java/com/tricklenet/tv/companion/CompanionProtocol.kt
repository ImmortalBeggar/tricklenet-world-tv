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

    fun inviteParseFromShort(ignored: String, secret: String, port: Int): Pair<String, String> = "" to secret

    /** Builds the URI ExoPlayer's PeerVideoDataSource expects for a given video. */
    fun streamUri(host: String, port: Int, secret: String, tier: String, videoId: String): String =
        "tricklenet://companion/${java.net.URLEncoder.encode(videoId.trim(), "UTF-8")}?host=${java.net.URLEncoder.encode(host.trim(), "UTF-8")}&port=$port&secret=${java.net.URLEncoder.encode(secret.trim(), "UTF-8")}&tier=${java.net.URLEncoder.encode(tier, "UTF-8")}"
}
