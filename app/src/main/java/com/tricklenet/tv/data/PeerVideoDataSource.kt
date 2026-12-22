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
            if (line.startsWith("ERR|")) throw IOException("Companion: ${line.removePrefix("ERR|").take(160)}")
            if (!line.startsWith("OK|")) throw IOException("Companion: unexpected handshake: ${line.take(80)}")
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
            if (n == -1) C.RESULT_END_OF_INPUT else { bytesRead += n; bytesTransferred(n); n }
        } catch (e: SocketTimeoutException) {
            // No data for 30s: tell ExoPlayer to retry the open (reconnect / server may be restarting).
            throw IOException("Companion stream timed out", e)
        } catch (e: IOException) {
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
