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
