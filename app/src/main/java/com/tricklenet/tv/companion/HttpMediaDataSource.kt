package com.tricklenet.tv.companion

import android.media.MediaDataSource
import com.tricklenet.tv.data.TricklenetNet
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Random-access (range) MediaDataSource over HTTP. Keeps a 512 KB sliding window so
 * MediaExtractor's many small reads don't each trigger a request.
 * Used by the Companion server to read the lowest-quality source streams.
 */
class HttpMediaDataSource(
    private val url: String,
    private val client: OkHttpClient,
    private val userAgent: String,
    private val referer: String = "https://www.youtube.com/",
) : MediaDataSource() {
    private val tls12Client: OkHttpClient by lazy { TricklenetNet.tls12Sibling(client) }
    private val windowSize = 512 * 1024
    private var windowStart = -1L
    private var window = ByteArray(0)
    private var totalSize = -1L
    private var closed = false

    private fun knownSize(): Long {
        if (totalSize >= 0) return totalSize
        Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            if (it > 0) { totalSize = it; return it }
        }
        return -1
    }

    private fun fetch(start: Long, endInclusive: Long) {
        val req = Request.Builder().url(url)
            .header("User-Agent", userAgent)
            .header("Referer", referer)
            .header("Accept-Encoding", "identity")
            .header("Range", "bytes=$start-$endInclusive")
            .build()
        TricklenetNet.execute(client, tls12Client, req, "COMPANION") { resp ->
            if (!resp.isSuccessful) throw IOException("source HTTP ${resp.code}")
            val cr = resp.header("Content-Range", "")
            Regex("/(\\d+)$").find(cr ?: "")?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { if (it > 0) totalSize = it }
            val body = resp.body ?: throw IOException("empty source body")
            val want = minOf((endInclusive - start + 1).coerceAtLeast(1L), windowSize.toLong()).toInt()
            val buf = ByteArray(want)
            var n = 0
            var skipped = 0L
            // A server that ignores Range responds 200 with the whole file from byte 0:
            // skip forward to the requested position instead of returning wrong bytes.
            val skip = if (resp.code == 200) start else 0L
            body.byteStream().use { ins ->
                while (skipped < skip) {
                    val r = ins.skip(skip - skipped)
                    if (r <= 0) break
                    skipped += r
                }
                while (n < want) {
                    val r = ins.read(buf, n, want - n)
                    if (r < 0) break
                    n += r
                }
            }
            if (n == 0 && skip == 0L) throw IOException("empty source body")
            window = if (n == buf.size) buf else buf.copyOf(n)
            if (skip > 0 && skipped < skip) {
                // 200 response ended before the requested offset: file is shorter than the window start.
                window = ByteArray(0)
                windowStart = start
                totalSize = skipped
                return@execute
            }
            windowStart = start
            if (totalSize < 0) {
                val cl = body.contentLength()
                totalSize = when {
                    resp.code == 200 && cl > 0 -> cl
                    n < want -> start + n
                    else -> -1L
                }
            }
        }
    }

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (closed) throw IOException("closed")
        if (size <= 0) return 0
        val total = knownSize()
        if (total in 0..position) return -1
        if (position < windowStart || position >= windowStart + window.size) {
            val end = if (total > 0) minOf(position + windowSize - 1, total - 1) else position + windowSize - 1
            fetch(position, end)
        }
        val rel = (position - windowStart).toInt()
        if (rel < 0 || rel >= window.size) return -1
        val n = minOf(size, window.size - rel)
        System.arraycopy(window, rel, buffer, offset, n)
        return n
    }

    override fun getSize(): Long = knownSize()

    override fun close() {
        closed = true
        window = ByteArray(0)
    }
}
