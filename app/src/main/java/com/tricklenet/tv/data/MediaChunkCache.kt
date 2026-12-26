package com.tricklenet.tv.data

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent byte-range cache shared by playback and downloads.
 *
 * Every bounded 256 KB chunk fetched during playback is stored on disk; pressing "Download"
 * reuses those chunks with zero network traffic and only fetches the ranges not yet buffered.
 * Conversely, downloading populates the cache so playback of a partial download can start
 * immediately from cached bytes.
 *
 * Layout: <externalFilesDir>/TricklenetTV/chunks/<key>/
 *   meta   - "total=<bytes>\nlastUsed=<ms>\n"
 *   data   - sparse random-access byte store
 *   bits   - one bit per CHUNK-sized block (1 = block fully present)
 */
class MediaChunkCache(context: Context) {
    companion object {
        const val CHUNK: Long = STREAM_CHUNK_BYTES
        private const val MAX_BYTES = 180L * 1024 * 1024
    }

    private val root = File(context.getExternalFilesDir(null) ?: context.filesDir, "TricklenetTV/chunks")
    private val locks = ConcurrentHashMap<String, Any>()

    init { root.mkdirs() }

    private fun dirFor(key: String): File = File(root, key)

    /** Stable key for the same (video, format) across changing signed URLs. */
    fun keyFor(url: String, videoIdHint: String? = null): String? {
        if (url.isBlank()) return null
        val u = runCatching { Uri.parse(url) }.getOrNull()
        val pathLower = u?.path.orEmpty().lowercase()
        if (pathLower.endsWith(".m3u8") || pathLower.endsWith(".m3u") || url.contains(".m3u8", ignoreCase = true)) return null
        val ident = if (u != null && (u.scheme == "http" || u.scheme == "https")) {
            val itag = u.getQueryParameter("itag")
            if (itag != null) {
                val mime = u.getQueryParameter("mime") ?: ""
                val clen = u.getQueryParameter("clen") ?: ""
                "$itag|$mime|$clen"
            } else {
                // No itag (mirror / HLS segments / direct links): include query so distinct segments don't collide.
                "u|${u.host.orEmpty()}|${u.path.orEmpty()}|${u.query.orEmpty()}"
            }
        } else url
        val raw = listOf(videoIdHint.orEmpty(), ident).joinToString("|")
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    fun chunkIndex(offset: Long): Long = offset / CHUNK
    fun chunkStart(index: Long): Long = index * CHUNK

    private fun lockFor(key: String): Any = locks.computeIfAbsent(key) { Any() }

    private fun bitsFile(dir: File, total: Long): File = File(dir, "bits")
    private fun dataFile(dir: File): File = File(dir, "data")
    private fun metaFile(dir: File): File = File(dir, "meta")

    private data class Meta(var total: Long = -1L, var lastUsed: Long = 0L)

    private fun readMeta(dir: File): Meta {
        val f = metaFile(dir)
        if (!f.exists()) return Meta()
        val lines = runCatching { f.readLines() }.getOrDefault(emptyList())
        return Meta(
            total = lines.firstOrNull { it.startsWith("total=") }?.substringAfter("total=")?.toLongOrNull() ?: -1L,
            lastUsed = lines.firstOrNull { it.startsWith("lastUsed=") }?.substringAfter("lastUsed=")?.toLongOrNull() ?: 0L,
        )
    }

    private fun writeMeta(dir: File, meta: Meta) {
        metaFile(dir).writeText("total=${meta.total}\nlastUsed=${meta.lastUsed}\n")
    }

    @Synchronized
    fun totalFor(key: String): Long {
        val dir = dirFor(key)
        if (!dir.exists()) return -1L
        return synchronized(lockFor(key)) { readMeta(dir).total }
    }

    @Synchronized
    fun hasChunk(key: String, index: Long): Boolean {
        val dir = dirFor(key)
        if (!dir.exists()) return false
        return synchronized(lockFor(key)) {
            val bits = bitsFile(dir, -1L)
            if (!bits.exists()) false
            else {
                val byteIdx = (index / 8).toInt()
                val arr = bits.readBytes()
                byteIdx < arr.size && (arr[byteIdx].toInt() and (1 shl (index % 8).toInt())) != 0
            }
        }
    }

    /** Total bytes of fully cached chunks within [0, total). */
    fun cachedBytes(key: String, total: Long): Long {
        if (total <= 0L || !dirFor(key).exists()) return 0L
        val bits = bitsFile(dirFor(key), total)
        if (!bits.exists()) return 0L
        val arr = runCatching { bits.readBytes() }.getOrDefault(ByteArray(0))
        var bytes = 0L
        val lastIdx = chunkIndex(total - 1L)
        for (i in 0..lastIdx) {
            val b = (i / 8).toInt()
            if (b < arr.size && (arr[b].toInt() and (1 shl (i % 8).toInt())) != 0) {
                bytes += minOf(CHUNK, total - chunkStart(i))
            }
        }
        return bytes
    }

    /** Reads one complete cached chunk, or null if missing. */
    fun readChunk(key: String, index: Long, totalHint: Long = -1L): ByteArray? {
        if (key.isBlank()) return null
        val dir = dirFor(key)
        if (!dir.exists() || !hasChunk(key, index)) return null
        return synchronized(lockFor(key)) {
            val meta = readMeta(dir)
            val total = if (totalHint > 0) totalHint else meta.total
            val start = chunkStart(index)
            val len = if (total > start) minOf(CHUNK, total - start) else CHUNK
            if (len <= 0L || len > CHUNK) return@synchronized null
            val out = ByteArray(len.toInt())
            runCatching {
                RandomAccessFile(dataFile(dir), "r").use { raf ->
                    raf.seek(start)
                    raf.readFully(out)
                }
                writeMeta(dir, meta.copy(lastUsed = System.currentTimeMillis()))
                out
            }.getOrNull()
        }
    }

    /** Writes one chunk at [index]; marks it present only when complete. */
    fun writeChunk(key: String, index: Long, bytes: ByteArray, totalHint: Long = -1L, eof: Boolean = false) {
        if (key.isBlank() || bytes.isEmpty()) return
        val dir = dirFor(key).apply { mkdirs() }
        synchronized(lockFor(key)) {
            val meta = readMeta(dir)
            val start = chunkStart(index)
            var total = when {
                totalHint > 0L -> totalHint
                eof -> start + bytes.size
                meta.total > start + CHUNK -> meta.total
                else -> -1L
            }
            // Early EOF before the advertised length: shrink the logical total to what really exists
            // so the short final chunk is never padded with zero bytes.
            if (eof && total > start + bytes.size) total = start + bytes.size
            runCatching {
                RandomAccessFile(dataFile(dir), "rw").use { raf ->
                    if (total > 0L) {
                        if (raf.length() < total) raf.setLength(total)
                    } else if (raf.length() < start + bytes.size) {
                        raf.setLength(start + bytes.size)
                    }
                    raf.seek(start)
                    raf.write(bytes)
                }
                val expected = if (total > 0L) minOf(CHUNK, total - start).coerceAtLeast(0L) else bytes.size.toLong()
                val complete = when {
                    eof -> bytes.size.toLong() >= expected
                    total > 0L -> bytes.size.toLong() >= expected
                    else -> bytes.size >= CHUNK
                }
                if (complete) {
                    val bf = bitsFile(dir, total)
                    val arr = if (bf.exists()) bf.readBytes() else ByteArray(0)
                    val byteIdx = (index / 8).toInt()
                    val sized = if (arr.size <= byteIdx) arr.copyOf(byteIdx + 1) else arr
                    sized[byteIdx] = (sized[byteIdx].toInt() or (1 shl (index % 8).toInt())).toByte()
                    bf.writeBytes(sized)
                    if (total > 0L && meta.total != total) {
                        val lastIdx = chunkIndex(total - 1L)
                        for (i in 0 until sized.size) {
                            val bitPos = i * 8
                            var v = sized[i].toInt()
                            for (b in 0 until 8) {
                                if (bitPos + b > lastIdx) v = v and (1 shl b).inv()
                            }
                            sized[i] = v.toByte()
                        }
                        bf.writeBytes(sized)
                    }
                }
                val newTotal = when {
                    eof && total > 0L -> total
                    meta.total > 0L -> meta.total
                    else -> total
                }
                writeMeta(dir, meta.copy(total = newTotal, lastUsed = System.currentTimeMillis()))
            }.onFailure { TvLog.add("CACHE", "write failed key=$key idx=$index: ${it.message?.take(80)}") }
        }
        evictIfNeeded()
    }

    /** Total on-disk size of the cache, in bytes. */
    fun sizeBytes(): Long = runCatching {
        root.listFiles()?.sumOf { dir ->
            dir.listFiles()?.sumOf { it.length() } ?: 0L
        } ?: 0L
    }.getOrDefault(0L)

    fun clear() {
        runCatching { root.listFiles()?.forEach { it.deleteRecursively() } }
    }

    private var lastEvict = 0L
    @Synchronized
    private fun evictIfNeeded() {
        val now = System.currentTimeMillis()
        if (now - lastEvict < 10_000L) return
        lastEvict = now
        val dirs = root.listFiles()?.toList().orEmpty()
        var used = dirs.sumOf { d -> d.listFiles()?.sumOf { it.length() } ?: 0L }
        if (used <= MAX_BYTES) return
        val ordered = dirs.map { d -> d to (synchronized(lockFor(d.name)) { readMeta(d).lastUsed.takeIf { it > 0 } ?: d.lastModified() }) }
            .sortedBy { it.second }
        for ((d, _) in ordered) {
            if (used <= MAX_BYTES * 3 / 4) break
            synchronized(lockFor(d.name)) {
                used -= d.listFiles()?.sumOf { it.length() } ?: 0L
                d.deleteRecursively()
            }
            locks.remove(d.name)
        }
        TvLog.add("CACHE", "evicted; size=${sizeBytes()}")
    }
}

/**
 * DataSource decorator that serves cached 256 KB chunks without touching the network, and
 * transparently stores every freshly fetched chunk for later playback / downloads.
 */
class CachedStreamDataSource(
    private val network: DataSource,
    private val cache: MediaChunkCache,
    private val keyHint: () -> String? = { null },
) : DataSource {
    private var baseSpec: DataSpec? = null
    private var uri: Uri? = null
    private var cacheKey: String? = null
    private var totalHint: Long = -1L
    private var currentPos: Long = 0L
    private var streamRemaining: Long = C.LENGTH_UNSET.toLong()
    private var cacheBytes: ByteArrayInputStream? = null
    private var cacheRemaining = 0L
    private var tee: ChunkTee? = null
    private var chunkStart: Long = 0L
    private var chunkEnd: Long = 0L
    private var chunkBytesRead: Long = 0L

    override fun addTransferListener(transferListener: androidx.media3.datasource.TransferListener) {
        network.addTransferListener(transferListener)
    }

    private fun parseTotalFromHeaders(headers: Map<String, List<String>>): Long? {
        val cr = headers.entries.firstOrNull { it.key.equals("Content-Range", ignoreCase = true) }
            ?.value?.firstOrNull() ?: return null
        return Regex("""/(\d+)$""").find(cr.trim())?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    private fun openChunkAt(pos: Long, isContinuation: Boolean): Boolean {
        val key = cacheKey ?: return false
        val spec0 = baseSpec ?: return false
        val idx = cache.chunkIndex(pos)
        val start = cache.chunkStart(idx)
        val skip = (pos - start).toInt().coerceAtLeast(0)
        val cached = cache.readChunk(key, idx, totalHint)

        // Fast path: requested chunk already on disk -> zero data used.
        if (cached != null) {
            if (skip >= cached.size) return false
            val available = cached.size - skip
            cacheBytes = ByteArrayInputStream(cached, skip, available)
            cacheRemaining = available.toLong()
            chunkStart = start
            chunkEnd = start + cached.size - 1L
            chunkBytesRead = 0L
            TvLog.add("CACHE", "HIT key=$key idx=$idx bytes=$available (saved mobile data)")
            return true
        }

        // Fetch the full aligned 256 KB chunk so subsequent reads/seeks inside it are also cached.
        var end = start + MediaChunkCache.CHUNK - 1L
        if (totalHint > 0L) end = minOf(end, totalHint - 1L)
        if (end < start) return false
        val alignedLen = (end - start + 1L).coerceAtLeast(1L)
        val spec = spec0.buildUpon().setPosition(start).setLength(alignedLen).build()
        val netLen = try {
            network.open(spec)
        } catch (e: HttpStatusException) {
            if (e.code == 416 && (isContinuation || pos > 0L)) return false
            throw e
        }
        if (totalHint <= 0L) {
            parseTotalFromHeaders(network.responseHeaders)?.let { t ->
                if (t > 0L) totalHint = t
            }
            if (totalHint <= 0L && netLen > alignedLen) {
                totalHint = start + netLen
            }
        }
        if (totalHint > 0L) end = minOf(end, totalHint - 1L)
        tee = ChunkTee(cache, key, idx, totalHint, start, end)
        chunkStart = start
        chunkEnd = end
        chunkBytesRead = skip.toLong()

        // Consume skipped prefix into the cache too (so the chunk stays contiguous).
        var left = skip
        val buf = ByteArray(16 * 1024)
        while (left > 0) {
            val t0 = System.nanoTime()
            val n = network.read(buf, 0, minOf(left, buf.size))
            if (n == C.RESULT_END_OF_INPUT || n <= 0) {
                tee?.finish(eof = true)
                tee = null
                network.close()
                return false
            }
            tee!!.write(buf, 0, n)
            LinkMeter.sample(n.toLong(), (System.nanoTime() - t0) / 1_000_000L)
            left -= n
        }
        TvLog.add("CACHE", "MISS key=$key idx=$idx fetch=$alignedLen total=$totalHint")
        return true
    }

    override fun open(dataSpec: DataSpec): Long {
        close()
        val url = dataSpec.uri.toString()
        val key = cache.keyFor(url, keyHint())
        if (key == null) return network.open(dataSpec)
        baseSpec = dataSpec
        uri = dataSpec.uri
        cacheKey = key
        currentPos = dataSpec.position
        totalHint = Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: cache.totalFor(key).takeIf { it > 0 } ?: -1L

        val opened = openChunkAt(currentPos, isContinuation = false)
        if (!opened) {
            streamRemaining = 0L
            return 0L
        }
        // Always return the true remaining stream length (or LENGTH_UNSET), never the 256 KB
        // chunk cap, so ExoPlayer never treats the end of chunk 0 as EOF of the whole file.
        streamRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() && totalHint > 0L ->
                minOf(dataSpec.length, (totalHint - dataSpec.position).coerceAtLeast(0L))
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            totalHint > 0L -> (totalHint - dataSpec.position).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
        return streamRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (cacheKey == null) return network.read(buffer, offset, length)
        while (true) {
            if (streamRemaining == 0L) return C.RESULT_END_OF_INPUT
            val want = if (streamRemaining == C.LENGTH_UNSET.toLong()) length
            else minOf(length.toLong(), streamRemaining).toInt()
            if (want <= 0) return C.RESULT_END_OF_INPUT

            val cb = cacheBytes
            if (cb != null) {
                if (cacheRemaining > 0L) {
                    val n = cb.read(buffer, offset, minOf(want.toLong(), cacheRemaining).toInt())
                    if (n > 0) {
                        cacheRemaining -= n
                        currentPos += n
                        if (streamRemaining != C.LENGTH_UNSET.toLong()) streamRemaining -= n
                        return n
                    }
                }
                cacheBytes = null
                cacheRemaining = 0L
                if (totalHint > 0L && currentPos >= totalHint) return C.RESULT_END_OF_INPUT
                if (!openChunkAt(currentPos, isContinuation = true)) return C.RESULT_END_OF_INPUT
                continue
            }

            val t = tee ?: return C.RESULT_END_OF_INPUT
            val t0 = System.nanoTime()
            val n = network.read(buffer, offset, want)
            if (n > 0) {
                t.write(buffer, offset, n)
                LinkMeter.sample(n.toLong(), (System.nanoTime() - t0) / 1_000_000L)
                chunkBytesRead += n
                currentPos += n
                if (streamRemaining != C.LENGTH_UNSET.toLong()) streamRemaining -= n
                return n
            }
            val expectedInChunk = (chunkEnd - chunkStart + 1L).coerceAtLeast(0L)
            val isStreamEof = (totalHint > 0L && currentPos >= totalHint) ||
                (expectedInChunk > 0L && chunkBytesRead < expectedInChunk)
            t.finish(eof = isStreamEof)
            tee = null
            network.close()
            if (isStreamEof) return C.RESULT_END_OF_INPUT
            if (!openChunkAt(currentPos, isContinuation = true)) return C.RESULT_END_OF_INPUT
        }
    }

    override fun getUri(): Uri? = uri ?: network.uri
    override fun getResponseHeaders(): Map<String, List<String>> = network.responseHeaders

    override fun close() {
        tee?.finish(eof = false)
        tee = null
        cacheBytes = null
        cacheRemaining = 0L
        baseSpec = null
        cacheKey = null
        totalHint = -1L
        currentPos = 0L
        streamRemaining = C.LENGTH_UNSET.toLong()
        chunkStart = 0L
        chunkEnd = 0L
        chunkBytesRead = 0L
        uri = null
        network.close()
    }

    private class ChunkTee(
        private val cache: MediaChunkCache,
        private val key: String,
        private val index: Long,
        private val totalHint: Long,
        private val start: Long,
        private val end: Long,
    ) {
        private val acc = ByteArrayOutputStream()
        private var offset = start

        fun write(buffer: ByteArray, offset: Int, length: Int) {
            val space = (end + 1L - this.offset).coerceAtLeast(0L)
            val take = minOf(length.toLong(), space).toInt()
            if (take > 0) acc.write(buffer, offset, take)
            this.offset += length
        }

        fun finish(eof: Boolean) {
            if (acc.size() == 0) return
            val bytes = acc.toByteArray()
            acc.reset()
            cache.writeChunk(key, index, bytes, totalHint, eof || (totalHint > 0L && start + bytes.size >= totalHint))
        }
    }
}
