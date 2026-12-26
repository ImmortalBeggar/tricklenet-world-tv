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

internal class HttpStatusException(val code: Int, val host: String) :
    java.io.IOException("HTTP $code while opening stream (host=$host)")

/**
 * Compact TLS 1.2 fallback + shared OkHttp execution helper.
 * On slow/restricted mobile links, modern TLS 1.3 ClientHellos (>1.5 KB with PQ keyshare)
 * frequently stall or drop with SSLEOFError, whereas a single-packet TLS 1.2 ClientHello
 * connects in <1s. Once a TLS/handshake error occurs, [preferTls12] stays on for the session.
 */
internal object TricklenetNet {
    val tls12Specs: List<okhttp3.ConnectionSpec> = listOf(
        okhttp3.ConnectionSpec.Builder(okhttp3.ConnectionSpec.MODERN_TLS)
            .tlsVersions(okhttp3.TlsVersion.TLS_1_2)
            .build(),
        okhttp3.ConnectionSpec.CLEARTEXT,
    )

    @Volatile var preferTls12: Boolean = false

    fun isYouTubeHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return listOf("youtube.com", "googlevideo.com", "ytimg.com", "youtu.be").any { d ->
            h == d || h.endsWith(".$d")
        }
    }

    fun isTlsOrHandshakeTimeout(e: Throwable): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            if (cur is javax.net.ssl.SSLException) return true
            val msg = cur.message.orEmpty().lowercase()
            if (cur is java.net.SocketTimeoutException &&
                (msg.contains("handshake") || msg.contains("ssl") || msg.contains("connect"))
            ) return true
            if (msg.contains("unexpected eof") || msg.contains("connection reset") || msg.contains("handshake")) return true
            cur = cur.cause
        }
        return false
    }

    fun isTransientNetworkError(e: Throwable): Boolean =
        isTlsOrHandshakeTimeout(e) ||
            e is java.net.SocketTimeoutException ||
            e is java.io.InterruptedIOException ||
            e is java.net.SocketException

    fun tls12Sibling(base: OkHttpClient): OkHttpClient =
        base.newBuilder().connectionSpecs(tls12Specs).build()

    inline fun <T> execute(
        primary: OkHttpClient,
        tls12: OkHttpClient,
        req: Request,
        tag: String = "NET",
        block: (Response) -> T,
    ): T {
        val first = if (preferTls12) tls12 else primary
        return try {
            first.newCall(req).execute().use(block)
        } catch (e: Exception) {
            if (first !== tls12 && isTlsOrHandshakeTimeout(e)) {
                preferTls12 = true
                TvLog.add(tag, "TLS fallback -> TLS 1.2 (${e.javaClass.simpleName})")
                tls12.newCall(req).execute().use(block)
            } else {
                throw e
            }
        }
    }
}

class TricklenetOkHttpDataSource(
    private val client: OkHttpClient,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val refreshUrl: ((String) -> String?)? = null,
    /** false = Normal preset: uncapped/open-ended direct fetch (large continuous ranges) instead of 256 KB windows. */
    private val useWindowCap: Boolean = true,
) : DataSource {
    private val tls12Client: OkHttpClient by lazy { TricklenetNet.tls12Sibling(client) }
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
        var transientRetries = 0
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
            val reqHost = runCatching { Uri.parse(currentUrl).host }.getOrNull()
            TvLog.add("PLAYER", "open pos=${dataSpec.position} len=${dataSpec.length} host=${reqHost ?: "?"} range=$rangeHdr")

            val rb = Request.Builder().url(currentUrl)
            val isYt = TricklenetNet.isYouTubeHost(reqHost)
            rb.header("User-Agent", if (isYt) STREAM_USER_AGENT else "TricklenetWorldTV/1.0 (Android)")
            rb.header("Accept-Encoding", "identity")
            extraHeaders.forEach { (k, v) ->
                if (isYt || (!k.equals("Referer", true) && !k.equals("User-Agent", true))) {
                    rb.header(k, v)
                }
            }
            dataSpec.httpRequestHeaders.forEach { (k, v) -> rb.header(k, v) }
            rb.header("Range", rangeHdr)

            val activeClient = if (TricklenetNet.preferTls12) tls12Client else client
            val newCall = activeClient.newCall(rb.build())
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
                if (activeClient !== tls12Client && TricklenetNet.isTlsOrHandshakeTimeout(e)) {
                    TricklenetNet.preferTls12 = true
                    TvLog.add("PLAYER", "TLS fallback -> TLS 1.2")
                    continue
                }
                if (TricklenetNet.isTransientNetworkError(e) && transientRetries < 2) {
                    transientRetries++
                    try { Thread.sleep(350L * transientRetries) } catch (_: InterruptedException) {}
                    continue
                }
                break
            }
        }
        throw HttpStatusException(lastCode, lastHost)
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
            val req = Request.Builder().url("https://www.youtube.com/")
                .header("User-Agent", WEB_USER_AGENT).get().build()
            TricklenetNet.execute(probeClient, probeTls12Client, req, "RESOLVE") { r ->
                val body = r.body?.string() ?: return@execute null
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

    /** Shared Piped JSON -> StreamInfo parser (preserves videoOnly vs muxed + adaptive tracks). */
    private fun parsePipedStreams(base: String, o: JSONObject): StreamInfo? {
        val vids = mutableListOf<MediaVariant>()
        val progs = mutableListOf<MediaVariant>()
        val auds = mutableListOf<MediaVariant>()
        val va = o.optJSONArray("videoStreams") ?: JSONArray()
        for (i in 0 until va.length()) {
            val v = va.optJSONObject(i) ?: continue
            val u = v.optString("url").ifBlank { null } ?: continue
            val mv = MediaVariant(u, v.optInt("height", 144), v.optInt("bitrate", 200000), v.optString("mimeType", ""))
            if (v.optBoolean("videoOnly", false)) vids += mv else progs += mv
        }
        val aa = o.optJSONArray("audioStreams") ?: JSONArray()
        for (i in 0 until aa.length()) {
            val a = aa.optJSONObject(i) ?: continue
            val u = a.optString("url").ifBlank { null } ?: continue
            auds += MediaVariant(u, 0, a.optInt("bitrate", 64000), a.optString("mimeType", ""))
        }
        val hls = o.optString("hls").ifBlank { null }
        val captions = mutableListOf<CaptionTrack>()
        val subs = o.optJSONArray("subtitles") ?: JSONArray()
        for (i in 0 until subs.length()) {
            val s = subs.optJSONObject(i) ?: continue
            val u = s.optString("url")
            if (u.isNotBlank()) captions.add(CaptionTrack(s.optString("code"), s.optString("name", s.optString("code")), u))
        }
        val bestProg = progs.minByOrNull { it.bitrate + it.height * 1000 }
        // Keep adaptiveVideo strictly video-only (matches parseInnertubePlayer) so progressive
        // muxed streams are never double-fetched via MergingMediaSource.
        val allVideo = vids.sortedBy { it.bitrate }
        val progUrl = bestProg?.url ?: hls
        val isMuxed = bestProg != null || (hls != null && vids.isEmpty())
        if (progUrl == null && allVideo.isEmpty() && auds.isEmpty()) return null
        val pubText = o.optString("uploadDate", "").ifBlank { o.optString("publishedText", "") }
        val pubTs = o.optLong("uploadDateTimestamp", 0L).let { if (it > 0L) it * 1000L else VideoAge.parseToMillis(pubText) }
        return StreamInfo(
            videoUrl = progUrl,
            audioUrl = auds.minByOrNull { it.bitrate }?.url,
            title = o.optString("title", "Video"),
            description = o.optString("description", ""),
            captions = captions,
            videoMuxed = isMuxed,
            adaptiveVideo = allVideo,
            adaptiveAudio = auds.sortedBy { it.bitrate },
            progressiveHeight = bestProg?.height ?: 0,
            progressiveBitrate = bestProg?.bitrate ?: 0,
            published = pubText,
            publishedAt = pubTs,
            uploader = o.optString("uploader", ""),
            views = formatViews(o.optLong("views", -1L)),
            duration = formatDur(o.optInt("duration", -1)),
        )
    }

    /** Shared Invidious JSON -> StreamInfo parser. */
    private fun parseInvidiousStreams(base: String, o: JSONObject): StreamInfo? {
        val progs = mutableListOf<MediaVariant>()
        val vids = mutableListOf<MediaVariant>()
        val auds = mutableListOf<MediaVariant>()
        val fs = o.optJSONArray("formatStreams") ?: JSONArray()
        for (i in 0 until fs.length()) {
            val v = fs.optJSONObject(i) ?: continue
            val u = v.optString("url").ifBlank { null } ?: continue
            val q = v.optString("qualityLabel", v.optString("quality", ""))
            val h = v.optInt("height", 0).takeIf { it > 0 } ?: Regex("\\d+").find(q)?.value?.toIntOrNull() ?: 144
            progs += MediaVariant(u, h, v.optString("bitrate").toIntOrNull() ?: 200000, v.optString("type", ""))
        }
        val aa = o.optJSONArray("adaptiveFormats") ?: JSONArray()
        for (i in 0 until aa.length()) {
            val a = aa.optJSONObject(i) ?: continue
            val type = a.optString("type", "")
            val u = a.optString("url").ifBlank { null } ?: continue
            val br = a.optString("bitrate").toIntOrNull() ?: 64000
            when {
                type.startsWith("audio/") -> auds += MediaVariant(u, 0, br, type)
                type.startsWith("video/") -> {
                    val q = a.optString("qualityLabel", a.optString("quality", ""))
                    val h = a.optInt("height", 0).takeIf { it > 0 } ?: Regex("\\d+").find(q)?.value?.toIntOrNull() ?: 144
                    vids += MediaVariant(u, h, br, type)
                }
            }
        }
        val hls = o.optString("hlsUrl").ifBlank { null }
        val captions = mutableListOf<CaptionTrack>()
        val caps = o.optJSONArray("captions") ?: JSONArray()
        for (i in 0 until caps.length()) {
            val c = caps.optJSONObject(i) ?: continue
            val code = c.optString("language_code", c.optString("languageCode", ""))
            val url = c.optString("url").let { if (it.startsWith("/")) "$base$it" else it }
            if (url.isNotBlank()) captions.add(CaptionTrack(code, c.optString("label", code), url))
        }
        val bestProg = progs.minByOrNull { it.height }
        val progUrl = bestProg?.url ?: hls
        val isMuxed = bestProg != null || hls != null
        val allVideo = vids.sortedBy { it.bitrate }
        if (progUrl == null && allVideo.isEmpty() && auds.isEmpty()) return null
        val pubSec = o.optLong("published", 0L)
        val pubText = o.optString("publishedText", "")
        return StreamInfo(
            videoUrl = progUrl,
            audioUrl = auds.minByOrNull { it.bitrate }?.url,
            title = o.optString("title", "Video"),
            description = o.optString("description", ""),
            captions = captions,
            videoMuxed = isMuxed,
            adaptiveVideo = allVideo,
            adaptiveAudio = auds.sortedBy { it.bitrate },
            progressiveHeight = bestProg?.height ?: 0,
            progressiveBitrate = bestProg?.bitrate ?: 0,
            published = pubText,
            publishedAt = if (pubSec > 0L) pubSec * 1000L else VideoAge.parseToMillis(pubText),
            uploader = o.optString("author", ""),
            views = formatViews(o.optLong("viewCount", -1L)),
            duration = formatDur(o.optInt("lengthSeconds", -1)),
        )
    }

    /** Bounded third-party mirror lookup for 403 recovery (does not affect normal resolution). */
    private fun fetchMirrorStreams(videoId: String): StreamInfo? {
        for (base in orderedMirrors(pipedInstances, lastWorkingPiped).take(3)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                val info = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "PLAYER") { resp ->
                    if (!resp.isSuccessful) return@execute null
                    val o = JSONObject(resp.body?.string() ?: return@execute null)
                    parsePipedStreams(base, o)
                }
                if (info != null) {
                    lastWorkingPiped = base
                    TvLog.add("PLAYER", "403 recovery mirror OK: $host")
                    return info
                }
            } catch (e: Exception) {
                TvLog.add("PLAYER", "mirror $host: ${e.javaClass.simpleName}")
            }
        }
        for (base in orderedMirrors(invidiousInstances, lastWorkingInvidious).take(3)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val req = Request.Builder().url("$base/api/v1/videos/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                val info = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "PLAYER") { resp ->
                    if (!resp.isSuccessful) return@execute null
                    val o = JSONObject(resp.body?.string() ?: return@execute null)
                    parseInvidiousStreams(base, o)
                }
                if (info != null) {
                    lastWorkingInvidious = base
                    TvLog.add("PLAYER", "403 recovery mirror OK: $host")
                    return info
                }
            } catch (e: Exception) {
                TvLog.add("PLAYER", "mirror $host: ${e.javaClass.simpleName}")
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

    private sealed class RangeOutcome {
        data class Ok(val finalUrl: String) : RangeOutcome()
        data class Blocked(val code: Int) : RangeOutcome()
        data class NetError(val msg: String) : RangeOutcome()
    }

    /** Manual-redirect 1 KB range probe; distinguishes HTTP 403/410 blocks from slow-link timeouts. */
    private fun probeRangeOutcome(url: String, rangeHdr: String, tag: String): RangeOutcome {
        var cur = url
        val seen = mutableSetOf<String>()
        for (hop in 0..4) {
            if (!seen.add(cur)) return RangeOutcome.NetError("redirect loop")
            val host = runCatching { Uri.parse(cur).host }.getOrNull()
            val req = Request.Builder().url(cur)
                .header("User-Agent", if (TricklenetNet.isYouTubeHost(host)) STREAM_USER_AGENT else "TricklenetWorldTV/1.0 (Android)")
                .apply { if (TricklenetNet.isYouTubeHost(host)) header("Referer", "https://www.youtube.com/") }
                .header("Accept-Encoding", "identity")
                .header("Range", rangeHdr)
                .get().build()
            try {
                val res = TricklenetNet.execute(probeClient, probeTls12Client, req, "PROBE") { resp ->
                    if (resp.isSuccessful) {
                        val final = resp.request.url.toString()
                        if (hop > 0) TvLog.add("PLAYER", "$tag ok http=${resp.code} after $hop redirect(s) host=${resp.request.url.host}")
                        return@execute RangeOutcome.Ok(final)
                    }
                    if (resp.code in 300..399) {
                        val loc = resp.header("Location") ?: run {
                            TvLog.add("PLAYER", "$tag redirect ${resp.code} with no usable Location")
                            return@execute RangeOutcome.Blocked(resp.code)
                        }
                        val next = resolveLocationUrl(cur, loc) ?: return@execute RangeOutcome.Blocked(resp.code)
                        TvLog.add("PLAYER", "$tag redirect ${resp.code} -> host=${runCatching { Uri.parse(next).host }.getOrNull()}")
                        cur = next
                        return@execute null
                    }
                    TvLog.add("PLAYER", "$tag http=${resp.code} host=${resp.request.url.host} range=$rangeHdr")
                    if (resp.code == 403 || resp.code == 410) {
                        badHostsForPlayback += resp.request.url.host
                        RangeOutcome.Blocked(resp.code)
                    } else {
                        RangeOutcome.NetError("HTTP ${resp.code}")
                    }
                }
                if (res != null) return res
            } catch (e: Exception) {
                val msg = "${e.javaClass.simpleName}: ${e.message?.take(60)}"
                TvLog.add("PLAYER", "$tag $msg")
                return RangeOutcome.NetError(msg)
            }
        }
        return RangeOutcome.NetError("too many redirects")
    }

    private fun probePlayableOutcome(url: String, checkMid: Boolean = true): RangeOutcome {
        val head = probeRangeOutcome(url, "bytes=0-1023", "PROBE")
        if (head !is RangeOutcome.Ok) return head
        if (!checkMid) return head
        val final = head.finalUrl
        val clen = Regex("(?<=[?&])clen=(\\d+)").find(final)
            ?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (clen != null && clen > 16_384L) {
            val mid = clen / 2L
            when (val midOut = probeRangeOutcome(final, "bytes=$mid-${mid + 1023}", "PROBE-mid")) {
                is RangeOutcome.Blocked -> {
                    TvLog.add("PLAYER", "PROBE: mid-file range rejected (${midOut.code}), URL cannot sustain playback")
                    return midOut
                }
                is RangeOutcome.NetError -> {
                    // Slow link timed out on mid probe; keep the verified head URL instead of discarding it.
                    TvLog.add("PLAYER", "PROBE-mid skipped on slow link: ${midOut.msg}")
                }
                is RangeOutcome.Ok -> Unit
            }
        }
        return head
    }

    private fun probePlayableUrl(url: String, checkMid: Boolean = true): String? =
        (probePlayableOutcome(url, checkMid) as? RangeOutcome.Ok)?.finalUrl

    /**
     * Verifies direct googlevideo URLs before playback starts. Only switches sources when
     * the edge explicitly rejects with HTTP 403/410; on slow-link timeouts, lets ExoPlayer's
     * uncapped-timeout mediaClient stream directly with inline 403 recovery.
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
        var nv = v
        if (v != null && isGoogle(v)) {
            when (val out = probePlayableOutcome(v, checkMid = false)) {
                is RangeOutcome.Ok -> nv = out.finalUrl
                is RangeOutcome.Blocked -> return retryFreshForCurrent()
                is RangeOutcome.NetError -> TvLog.add("PLAYER", "head probe slow/err (${out.msg}), streaming directly")
            }
        }
        var na = a
        if (a != null && isGoogle(a)) {
            when (val out = probePlayableOutcome(a, checkMid = false)) {
                is RangeOutcome.Ok -> na = out.finalUrl
                is RangeOutcome.Blocked -> return retryFreshForCurrent()
                is RangeOutcome.NetError -> TvLog.add("PLAYER", "audio probe slow/err (${out.msg}), streaming directly")
            }
        }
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
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val clientTls12: OkHttpClient by lazy { TricklenetNet.tls12Sibling(client) }

    // Fast bounded client for Piped/Invidious mirrors so dead/stalled instances don't hang Search.
    private val mirrorSearchClient: OkHttpClient = client.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()
    private val mirrorSearchTls12Client: OkHttpClient by lazy { TricklenetNet.tls12Sibling(mirrorSearchClient) }

    // Media playback client: pinned IPv4, NO automatic redirect following (we handle redirects
    // manually in the DataSource so a redirect to a bad/blocked edge doesn't become a silent 403).
    // callTimeout disabled: a throttled 2G media read must never be killed mid-body.
    val mediaClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // Short-lived client for verifying candidate URLs before playback (tolerant enough for 2G TLS).
    private val probeClient: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .build()
    private val probeTls12Client: OkHttpClient by lazy { TricklenetNet.tls12Sibling(probeClient) }

    // YouTube's own player/search API - avoids unreliable public Piped/Invidious mirrors.
    private val innerTubeKey = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    private val innerTubeClientVersion = "20.10.38"
    @Volatile private var resolveLogText = ""
    @Volatile private var searchLogText = ""
    fun resolveDiagnostics(): String = resolveLogText.take(400)
    fun searchDiagnostics(): String = searchLogText.take(400)
    private fun logResolve(msg: String) {
        resolveLogText = (resolveLogText + " • " + msg).take(600)
        TvLog.add("RESOLVE", msg)
    }
    private fun logSearch(msg: String) {
        searchLogText = if (searchLogText.isBlank()) msg else "$searchLogText • $msg".take(600)
        TvLog.add("SEARCH", msg)
    }

    // Public Piped/Invidious instances (fallback chain). Remember the last working mirror
    // so slow networks never waste time re-probing failing hosts on every query.
    private val pipedInstances = listOf(
        "https://api.piped.private.coffee",
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.reallyaweso.me",
    )
    private val invidiousInstances = listOf(
        "https://inv.nadeko.net",
        "https://invidious.nerdvpn.de",
        "https://yewtu.be",
        "https://invidious.io.lol",
    )
    @Volatile private var lastWorkingPiped: String? = null
    @Volatile private var lastWorkingInvidious: String? = null
    @Volatile private var preferFastSearchMirror: Boolean = false

    private fun orderedMirrors(all: List<String>, preferred: String?): List<String> =
        if (preferred != null && preferred in all) listOf(preferred) + all.filter { it != preferred } else all

    private val searchCache = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Pair<Long, List<VideoItem>>>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, List<VideoItem>>>): Boolean = size > 12
        }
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
            Regex("/live/([a-zA-Z0-9_-]{11})"),
        )
        for (p in patterns) p.find(t)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    /** Ultra-light (~850 byte) YouTube oEmbed lookup so URL search doesn't block on stream resolution. */
    private fun fetchOembedItem(id: String): VideoItem? = try {
        val req = Request.Builder()
            .url("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$id&format=json")
            .header("User-Agent", "TricklenetWorldTV/1.0")
            .build()
        TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "SEARCH") { resp ->
            if (!resp.isSuccessful) return@execute null
            val o = JSONObject(resp.body?.string() ?: return@execute null)
            VideoItem(
                id = id,
                title = o.optString("title", "Video $id").ifBlank { "Video $id" },
                uploader = o.optString("author_name", ""),
                duration = "",
                thumbnailUrl = o.optString("thumbnail_url", "https://i.ytimg.com/vi/$id/hqdefault.jpg"),
                url = "/watch?v=$id",
            )
        }
    } catch (_: Exception) { null }

    private fun searchPiped(searchQuery: String, age: AgeFilter): List<VideoItem> {
        for (base in orderedMirrors(pipedInstances, lastWorkingPiped)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val url = "$base/search?q=${URLEncoder.encode(searchQuery, "UTF-8")}&filter=videos"
                val req = Request.Builder().url(url).header("User-Agent", "TricklenetWorldTV/1.0").build()
                val out = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "SEARCH") { resp ->
                    if (!resp.isSuccessful) {
                        logSearch("Piped $host: HTTP ${resp.code}")
                        return@execute null
                    }
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) {
                        logSearch("Piped $host: non-JSON (${body.take(40)})")
                        return@execute null
                    }
                    val root = JSONObject(body)
                    val items = root.optJSONArray("items") ?: JSONArray()
                    val parsed = mutableListOf<VideoItem>()
                    for (i in 0 until items.length()) {
                        val o = items.optJSONObject(i) ?: continue
                        if (o.optString("type", "stream") != "stream") continue
                        val videoUrl = o.optString("url")
                        val id = extractVideoId("https://youtube.com$videoUrl") ?: videoUrl.substringAfter("v=").substringBefore("&")
                        if (id.isBlank()) continue
                        val thumb = o.optString("thumbnail").ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" }
                        val durSec = o.optInt("duration", -1)
                        val uploadedText = o.optString("uploaded", "").ifBlank { o.optString("uploadedDate", "") }
                        val pubMs = VideoAge.parseToMillis(uploadedText)
                        parsed.add(
                            VideoItem(
                                id = id,
                                title = o.optString("title", "Untitled"),
                                uploader = o.optString("uploaderName", ""),
                                duration = formatDur(durSec),
                                thumbnailUrl = thumb,
                                url = if (videoUrl.startsWith("/")) videoUrl else "/watch?v=$id",
                                views = formatViews(o.optLong("views", -1)),
                                published = uploadedText,
                                publishedAt = pubMs,
                            )
                        )
                        if (parsed.size >= 25) break
                    }
                    parsed
                }
                if (!out.isNullOrEmpty()) {
                    lastWorkingPiped = base
                    logSearch("Piped $host OK (${out.size})")
                    return filterByAgeIfKnown(out, age)
                }
            } catch (e: Exception) {
                logSearch("Piped $host: ${e.javaClass.simpleName} ${e.message?.take(40).orEmpty()}")
            }
        }
        return emptyList()
    }

    private fun searchInvidious(searchQuery: String, age: AgeFilter): List<VideoItem> {
        for (base in orderedMirrors(invidiousInstances, lastWorkingInvidious)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val url = "$base/api/v1/search?q=${URLEncoder.encode(searchQuery, "UTF-8")}&type=video"
                val req = Request.Builder().url(url).header("User-Agent", "TricklenetWorldTV/1.0").build()
                val out = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "SEARCH") { resp ->
                    if (!resp.isSuccessful) {
                        logSearch("Invidious $host: HTTP ${resp.code}")
                        return@execute null
                    }
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("[")) {
                        logSearch("Invidious $host: non-JSON")
                        return@execute null
                    }
                    val arr = JSONArray(body)
                    val parsed = mutableListOf<VideoItem>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("videoId")
                        if (id.isBlank()) continue
                        val pubSec = o.optLong("published", 0L)
                        val pubText = o.optString("publishedText", "")
                        parsed.add(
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
                        if (parsed.size >= 25) break
                    }
                    parsed
                }
                if (!out.isNullOrEmpty()) {
                    lastWorkingInvidious = base
                    logSearch("Invidious $host OK (${out.size})")
                    return filterByAgeIfKnown(out, age)
                }
            } catch (e: Exception) {
                logSearch("Invidious $host: ${e.javaClass.simpleName} ${e.message?.take(40).orEmpty()}")
            }
        }
        return emptyList()
    }

    private fun filterByAgeIfKnown(list: List<VideoItem>, age: AgeFilter): List<VideoItem> {
        if (age == AgeFilter.ANY) return list
        val maxAgeMs = when (age) {
            AgeFilter.HOUR -> 3_600_000L
            AgeFilter.TODAY -> 86_400_000L
            AgeFilter.WEEK -> 7 * 86_400_000L
            AgeFilter.MONTH -> 31 * 86_400_000L
            AgeFilter.YEAR -> 366 * 86_400_000L
            AgeFilter.ANY -> return list
        }
        val cutoff = System.currentTimeMillis() - maxAgeMs
        val filtered = list.filter { it.publishedAt <= 0L || it.publishedAt >= cutoff }
        return filtered.ifEmpty { list }
    }

    suspend fun search(query: String, mode: SearchMode, age: AgeFilter = AgeFilter.ANY): List<VideoItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        searchLogText = ""

        // Direct URL / YouTube URL detection. Only treat bare 11-char tokens as YouTube IDs in
        // URL mode so 11-letter words in Name/Channel mode (e.g. "documentary") still search.
        val maybeYtId = extractVideoId(q)
        val looksLikeYtUrl = maybeYtId != null && (q.contains("youtube", true) || q.contains("youtu.be", true))
        if (mode == SearchMode.URL || looksLikeYtUrl) {
            if (maybeYtId != null) {
                val item = fetchOembedItem(maybeYtId) ?: VideoItem(
                    maybeYtId, "Video $maybeYtId", "", "",
                    "https://i.ytimg.com/vi/$maybeYtId/hqdefault.jpg", "/watch?v=$maybeYtId"
                )
                return@withContext listOf(item)
            }
            if (q.startsWith("http://") || q.startsWith("https://")) {
                return@withContext listOf(VideoItem(q, q.substringAfterLast('/').ifBlank { "Direct video" }, "Direct URL", "", null, q))
            }
        }

        val cacheKey = "${mode.name}|${age.name}|${q.lowercase()}"
        searchCache[cacheKey]?.let { (at, cached) ->
            if (System.currentTimeMillis() - at < 300_000L && cached.isNotEmpty()) {
                logSearch("Cache hit (${cached.size})")
                return@withContext cached
            }
        }

        val searchQuery = when (mode) {
            SearchMode.CHANNEL -> "$q channel"
            else -> q
        }

        // On slow/2G links, YouTube's Innertube search response is >150-300 KB and often stalls,
        // whereas Piped returns ~18 KB. Use Piped first when no upload-age filter is active and
        // either a low-data preset is active or YouTube search previously stalled; otherwise try
        // YouTube direct first (it enforces the upload-date filter natively).
        val lowDataPreset = runCatching { currentProfile().preset != "Normal" }.getOrDefault(true)
        val tryMirrorFirst = age == AgeFilter.ANY && (lowDataPreset || preferFastSearchMirror || lastWorkingPiped != null)

        val found = (if (tryMirrorFirst) {
            searchPiped(searchQuery, age).ifEmpty {
                searchDirect(searchQuery, age).ifEmpty {
                    searchInvidious(searchQuery, age)
                }
            }
        } else {
            searchDirect(searchQuery, age).ifEmpty {
                searchPiped(searchQuery, age).ifEmpty {
                    searchInvidious(searchQuery, age)
                }
            }
        }).distinctBy { "${it.id}|${it.url}" }

        if (found.isNotEmpty()) {
            searchCache[cacheKey] = System.currentTimeMillis() to found
        }
        found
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
            TricklenetNet.execute(client, clientTls12, req, "SEARCH") { resp ->
                if (!resp.isSuccessful) {
                    logSearch("YouTube search HTTP ${resp.code}")
                    return@execute emptyList()
                }
                val o = JSONObject(resp.body?.string() ?: return@execute emptyList())
                val out = mutableListOf<VideoItem>()
                val sections = o.optJSONObject("contents")
                    ?.optJSONObject("sectionListRenderer")
                    ?.optJSONArray("contents") ?: JSONArray()
                for (s in 0 until sections.length()) {
                    val items = sections.optJSONObject(s)
                        ?.optJSONObject("itemSectionRenderer")
                        ?.optJSONArray("contents") ?: continue
                    for (i in 0 until items.length()) {
                        val entry = items.optJSONObject(i) ?: continue
                        val v = entry.optJSONObject("compactVideoRenderer")
                            ?: entry.optJSONObject("videoRenderer")
                        if (v != null) {
                            val id = v.optString("videoId", "")
                            if (id.isBlank()) continue
                            val title = runsOrSimple(v.optJSONObject("title")).ifBlank { "Video" }
                            val uploader = runsOrSimple(v.optJSONObject("longBylineText"))
                                .ifBlank { runsOrSimple(v.optJSONObject("ownerText")) }
                            val dur = runsOrSimple(v.optJSONObject("lengthText"))
                                .ifBlank { runsOrSimple(v.optJSONObject("lengthSeconds")) }
                            val views = runsOrSimple(v.optJSONObject("viewCountText"))
                            val published = runsOrSimple(v.optJSONObject("publishedTimeText"))
                            out.add(VideoItem(id, title, uploader, dur, "https://i.ytimg.com/vi/$id/hqdefault.jpg", "/watch?v=$id", views,
                                published = published, publishedAt = VideoAge.parseToMillis(published)))
                            if (out.size >= 25) return@execute out
                        } else {
                            // Newer Innertube lockupViewModel layout fallback.
                            val lockup = entry.optJSONObject("lockupViewModel") ?: continue
                            val id = lockup.optString("contentId", "")
                            if (id.isBlank()) continue
                            val md = lockup.optJSONObject("metadata")?.optJSONObject("lockupMetadataViewModel")
                            val title = md?.optJSONObject("title")?.optString("content", "Video")?.ifBlank { "Video" } ?: "Video"
                            out.add(VideoItem(id, title, "", "", "https://i.ytimg.com/vi/$id/hqdefault.jpg", "/watch?v=$id"))
                            if (out.size >= 25) return@execute out
                        }
                    }
                }
                if (out.isNotEmpty()) logSearch("YouTube search OK (${out.size})")
                out
            }
        } catch (e: Exception) {
            preferFastSearchMirror = true
            logSearch("YouTube search: ${e.javaClass.simpleName} ${e.message?.take(40).orEmpty()}")
            emptyList()
        }
    }

    /** Resolve directly against YouTube's Innertube API (no third-party instances). */
    suspend fun fetchStreamsDirect(videoId: String): StreamInfo? = withContext(Dispatchers.IO) {
        // IOS_PRODUCER is the primary signed-stream source: no GVS PO token required, H.264/mp4a,
        // and its URLs accept arbitrary bounded/mid-file Range requests (~9 KB response).
        // Skip blocking WEB upload-date lookup here so Play starts in one round-trip on 2G.
        var info = fetchInnertubeStreams(videoId, iosProducerProfile, log = true)
            ?: fetchInnertubeStreams(videoId, visionOsProfile, log = true)
            ?: return@withContext null
        // IOS_PRODUCER returns no caption tracks; grab them from ANDROID only when captions are on.
        if (info.captions.isEmpty() && runCatching { currentProfile() }.getOrNull()?.captions?.enabled == true) {
            val capInfo = fetchInnertubeStreams(videoId, androidProfile, log = false)
            if (capInfo != null && capInfo.captions.isNotEmpty()) info = info.copy(captions = capInfo.captions)
        }
        info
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
        TricklenetNet.execute(client, clientTls12, req, "RESOLVE") { resp ->
            if (!resp.isSuccessful) {
                if (log) logResolve("YouTube direct HTTP ${resp.code}")
                return@execute null
            }
            val o = JSONObject(resp.body?.string() ?: return@execute null)
            o.optJSONObject("responseContext")?.optString("visitorData", "")?.let { vd ->
                if (vd.isNotBlank()) cachedVisitorData = vd
            }
            val play = o.optJSONObject("playabilityStatus")
            val status = play?.optString("status", "") ?: ""
            if (status != "OK") {
                if (log) logResolve("YouTube direct: $status ${play?.optString("reason", "")?.take(60).orEmpty()}")
                return@execute null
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
            TricklenetNet.execute(client, clientTls12, req, "RESOLVE") { resp ->
                if (!resp.isSuccessful) return@execute Pair("", 0L)
                val o = JSONObject(resp.body?.string() ?: return@execute Pair("", 0L))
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

        // Fallback 1: public Piped instances (uses shared adaptive/muxed parser)
        for (base in orderedMirrors(pipedInstances, lastWorkingPiped)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                val parsed = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "RESOLVE") { resp ->
                    if (!resp.isSuccessful) {
                        logResolve("Piped $host: HTTP ${resp.code}")
                        return@execute null
                    }
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) {
                        logResolve("Piped $host: non-JSON")
                        return@execute null
                    }
                    parsePipedStreams(base, JSONObject(body))
                }
                if (parsed != null) {
                    lastWorkingPiped = base
                    logResolve("Piped OK: $host")
                    return@withContext parsed
                }
                logResolve("Piped $host: no streams")
            } catch (e: Exception) {
                logResolve("Piped $host: ${e.javaClass.simpleName} ${e.message?.take(50).orEmpty()}")
            }
        }

        // Fallback 2: public Invidious instances
        for (base in orderedMirrors(invidiousInstances, lastWorkingInvidious)) {
            val host = base.removePrefix("https://").removePrefix("http://")
            try {
                val urls = listOf("$base/api/v1/videos/$videoId?local=true", "$base/api/v1/videos/$videoId")
                for (u in urls) {
                    try {
                        val req = Request.Builder().url(u).header("User-Agent", "TricklenetWorldTV/1.0").build()
                        val parsed = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "RESOLVE") { resp ->
                            if (!resp.isSuccessful) { logResolve("Invidious $host: HTTP ${resp.code}"); return@execute null }
                            val body = resp.body?.string().orEmpty()
                            if (!body.trimStart().startsWith("{")) return@execute null
                            parseInvidiousStreams(base, JSONObject(body))
                        }
                        if (parsed != null) {
                            lastWorkingInvidious = base
                            logResolve("Invidious OK: $host")
                            return@withContext parsed
                        }
                    } catch (e: Exception) {
                        logResolve("Invidious $host: ${e.javaClass.simpleName} ${e.message?.take(50).orEmpty()}")
                    }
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
            val host = runCatching { java.net.URI(url).host }.getOrNull()
            TvLog.add("PROBE", "probing host=$host")
            val isYt = TricklenetNet.isYouTubeHost(host)
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", if (isYt) STREAM_USER_AGENT else "TricklenetWorldTV/1.0 (Android)")
                .apply { if (isYt) header("Referer", "https://www.youtube.com/") }
                .header("Accept-Encoding", "identity")
                .header("Range", "bytes=0-1023")
                .get()
                .build()
            TricklenetNet.execute(probeClient, probeTls12Client, req, "PROBE") { resp ->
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
        appendLine("Tricklenet Planetary TV debug report ${appVersion}")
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
            val directInfo = TricklenetNet.execute(client, clientTls12, req, "INFO") { resp ->
                if (!resp.isSuccessful) return@execute null
                val body = resp.body?.string() ?: return@execute null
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
                VideoInfoText(
                    title, desc, captions, hasVideo = hasVideo, hasAudio = hasAudio,
                    uploader = details.optString("author", ""),
                    views = formatViews(details.optString("viewCount", "").toLongOrNull() ?: -1L),
                    lengthSeconds = details.optString("lengthSeconds", "0").toIntOrNull() ?: 0,
                    published = dateInfo.first,
                    publishedAt = dateInfo.second,
                )
            }
            if (directInfo != null) return@withContext directInfo
        } catch (e: Exception) {
            TvLog.add("INFO", "fetchVideoInfoOnly failed: ${e.javaClass.simpleName} ${e.message?.take(120)}")
        }
        for (base in orderedMirrors(pipedInstances, lastWorkingPiped).take(3)) {
            try {
                val req = Request.Builder().url("$base/streams/$videoId").header("User-Agent", "TricklenetWorldTV/1.0").build()
                val info = TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "INFO") { resp ->
                    if (!resp.isSuccessful) return@execute null
                    val body = resp.body?.string().orEmpty()
                    if (!body.trimStart().startsWith("{")) return@execute null
                    val parsed = parsePipedStreams(base, JSONObject(body)) ?: return@execute null
                    VideoInfoText(
                        parsed.title, parsed.description, parsed.captions,
                        hasVideo = parsed.videoUrl != null || parsed.adaptiveVideo.isNotEmpty(),
                        hasAudio = parsed.audioUrl != null || parsed.adaptiveAudio.isNotEmpty() || parsed.videoMuxed,
                        uploader = parsed.uploader,
                        views = parsed.views,
                        published = parsed.published,
                        publishedAt = parsed.publishedAt,
                    )
                }
                if (info != null) {
                    lastWorkingPiped = base
                    return@withContext info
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
                .build()
            return TricklenetNet.execute(client, clientTls12, req, "CAPTION") { resp ->
                val body = resp.body?.string().orEmpty()
                TvLog.add("CAPTION", "http=${resp.code} len=${body.length} fmt=${if(url.contains("fmt=json3")) "json3" else if(url.contains("fmt=srv3")) "srv3" else "raw"} host=${runCatching{Uri.parse(url).host}.getOrNull()}")
                if (!resp.isSuccessful) "" else if (body.trimStart().startsWith("{")) parseJson3(body) else parseXmlOrVtt(body)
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
            return@withContext TricklenetNet.execute(mirrorSearchClient, mirrorSearchTls12Client, req, "WEB") { resp ->
                val body = resp.body?.string().orEmpty()
                TvLog.add("WEB", "ddg http=${resp.code} len=${body.length}")
                if (!resp.isSuccessful) {
                    return@execute WebSearchResult(message = "Web search returned HTTP ${resp.code}. Try again later or use normal search.")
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
                val dedupPlayable = playable.distinctBy { "${it.id}|${it.url}" }
                val dedupPages = pages.distinctBy { "${it.id}|${it.url}" }
                TvLog.add("WEB", "classified playable=${dedupPlayable.size} pages=${dedupPages.size}")
                WebSearchResult(dedupPlayable.take(15), dedupPages.take(8), msg)
            }
        } catch (e: Exception) {
            TvLog.add("WEB", "search failed: ${e.javaClass.simpleName} ${e.message?.take(120)}")
            return@withContext WebSearchResult(message = "Web search failed: ${e.message?.take(100) ?: e.javaClass.simpleName}")
        }
    }

    /** True only when the URL path looks like an actual audio/video/HLS file (not an HTML page). */
    private fun isDirectMediaUrl(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path ?: "" }.getOrDefault("").lowercase()
        return listOf(".mp4", ".webm", ".m4v", ".mkv", ".mov", ".ts", ".m3u8", ".m3u", ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".flac", ".wav")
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
        val knownExt = listOf(".mp4", ".webm", ".m4v", ".mkv", ".mov", ".ts", ".m3u8", ".m3u", ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".flac", ".wav", ".amr").asSequence().map { it.lowercase() }.toSet()
        val pathLower = runCatching { Uri.parse(url).path ?: "" }.getOrDefault("").lowercase()
        fun knownExtenisonMatch(): Boolean = knownExt.any { pathLower.endsWith(it) }
        fun classify(resp: Response): String? {
            val ct = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty().lowercase()
            if (!resp.isSuccessful && resp.code != 206) return "HTTP ${resp.code}"
            if (ct.startsWith("text/html") || ct.startsWith("application/xhtml") || ct.startsWith("text/plain")) {
                return "this is a webpage ($ct), not a video file"
            }
            // Accept if Content-Type is video/audio/HLS, OR if URL has a known extension
            // (covers application/octet-stream with .mp4/.webm etc., and some servers miss CT).
            val ctOk = ct.startsWith("video/") || ct.startsWith("audio/") ||
                ct == "application/vnd.apple.mpegurl" || ct == "application/x-mpegurl" ||
                ct == "application/octet-stream"
            val extOk = knownExtenisonMatch()
            if ((ctOk || extOk) && !((ct == "application/octet-stream") && !extOk)) return null
            return "unsupported content type ($ct)"
        }
        val req = Request.Builder().url(url)
            .header("Range", "bytes=0-0")
            .header("User-Agent", ua)
            .build()
        try {
            TricklenetNet.execute(probeClient, probeTls12Client, req, "PROBE") { resp ->
                if (resp.code == 416) {
                    val getReq = Request.Builder().url(url).header("User-Agent", ua).build()
                    return@execute TricklenetNet.execute(probeClient, probeTls12Client, getReq, "PROBE") { classify(it) }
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
