package com.tricklenet.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Saves the stream the player already resolved straight to the app's downloads folder.
 *
 * Data-efficiency contract: every 256 KB chunk is read through [MediaChunkCache] first, so bytes
 * already fetched during playback are reused with ZERO network traffic; newly fetched chunks are
 * written into the cache for future playback. Downloads are resumable via persistent `.part` files
 * and can be paused/cancelled at any byte boundary.
 *
 * For a merged adaptive source two files are written (video + audio); the Library entry references
 * both and the player re-merges them on playback.
 */
object MediaDownloader {
    data class Result(
        val ok: Boolean,
        val item: LibraryItem? = null,
        val bytes: Long = 0,
        val cachedBytes: Long = 0,
        val error: String = "",
        val cancelled: Boolean = false,
        val paused: Boolean = false,
        val videoFile: String = "",
        val audioFile: String = "",
    )

    private class HttpFailure(val code: Int, val host: String) :
        java.io.IOException("HTTP $code (host=$host)")

    class PausedException : java.io.IOException("Paused")
    class CancelledException : java.io.IOException("Cancelled")

    private fun clientFor(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    /** Opens one bounded Range chunk, following googlevideo 302s manually (same as playback). */
    private fun openChunk(client: OkHttpClient, tls12Client: OkHttpClient, initialUrl: String, rangeHdr: String): okhttp3.Response {
        var cur = initialUrl
        val seen = mutableSetOf<String>()
        for (hop in 0..5) {
            if (!seen.add(cur)) throw HttpFailure(-1, "?")
            val reqHost = runCatching { Uri.parse(cur).host }.getOrNull()
            val isYt = TricklenetNet.isYouTubeHost(reqHost)
            val req = Request.Builder().url(cur)
                .header("User-Agent", if (isYt) STREAM_USER_AGENT else "TricklenetWorldTV/1.0 (Android)")
                .header("Accept-Encoding", "identity")
                .apply { if (isYt) header("Referer", "https://www.youtube.com/") }
                .header("Range", rangeHdr)
                .get().build()
            val active = if (TricklenetNet.preferTls12) tls12Client else client
            val resp = try {
                active.newCall(req).execute()
            } catch (e: Exception) {
                if (active !== tls12Client && TricklenetNet.isTlsOrHandshakeTimeout(e)) {
                    TricklenetNet.preferTls12 = true
                    TvLog.add("DOWNLOAD", "TLS fallback -> TLS 1.2 (${e.javaClass.simpleName})")
                    tls12Client.newCall(req).execute()
                } else throw e
            }
            val code = resp.code
            val host = resp.request.url.host
            if (code in 300..399) {
                val next = resp.header("Location")?.let { resolveLocationUrl(cur, it) }
                resp.close()
                if (next != null && hop < 5) { cur = next; continue }
                throw HttpFailure(code, host)
            }
            if (code == 403 || code == 410 || !resp.isSuccessful) {
                resp.close()
                throw HttpFailure(code, host)
            }
            return resp
        }
        throw HttpFailure(-1, "?")
    }

    fun extFor(url: String, mimeHint: String = ""): String {
        val u = url.lowercase()
        val m = mimeHint.lowercase()
        return when {
            m.contains("webm") || u.contains("mime=video%2fwebm") || u.contains("mime=video/webm") || u.contains("mime=audio%2fwebm") || u.contains("mime=audio/webm") -> "webm"
            m.contains("audio/mp4") || m.contains("audio/m4a") || u.contains("mime=audio%2fmp4") || u.contains("mime=audio/mp4") -> "m4a"
            m.contains("video/mp4") || u.contains("mime=video%2fmp4") || u.contains("mime=video/mp4") -> "mp4"
            else -> "mp4"
        }
    }

    private fun alternateEdge(url: String, skip: Set<String>): String? {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return null
        val m = Regex("^rr(\\d+)(---.+)$").find(host) ?: return null
        val cur = m.groupValues[1]
        val rest = m.groupValues[2]
        return listOf("1", "2", "3", "4").filter { it != cur }
            .map { n -> url.replaceFirst("://$host", "://rr$n$rest") }
            .firstOrNull { it !in skip }
    }

    private fun partFor(dest: File): File = File(dest.parentFile, dest.name + ".part")

    /** Estimated total bytes for one URL from its clen query parameter, if present. */
    fun contentLengthFor(url: String): Long =
        Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: -1L

    /**
     * Streams one URL to [dest] in cache-aligned 256 KB chunks.
     *  - Cached chunks are copied with zero network use.
     *  - Missing chunks are fetched once and saved into [cache].
     *  - `.part` persists across pause/resume; on resume, at most one partial chunk is re-requested.
     */
    private suspend fun fetchToFile(
        baseClient: OkHttpClient,
        cache: MediaChunkCache,
        cacheKey: String,
        url: String,
        dest: File,
        onProgress: (bytes: Long, fromCache: Long) -> Unit,
        pause: () -> Boolean,
        cancel: () -> Boolean,
    ): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val client = clientFor(baseClient)
        val tls12Client = TricklenetNet.tls12Sibling(client)
        val tmp = partFor(dest)
        var clen = contentLengthFor(url)
        if (clen <= 0L) clen = cache.totalFor(cacheKey)
        var written = if (tmp.exists()) tmp.length() else 0L
        // Align to cache chunk boundary (on resume, partially written tail chunk is re-fetched).
        val aligned = (written / MediaChunkCache.CHUNK) * MediaChunkCache.CHUNK
        if (written != aligned) {
            runCatching { RandomAccessFileCompat.truncate(tmp, aligned) }
            written = aligned
        }
        var cacheHits = 0L
        var currentUrl = url
        val triedEdges = mutableSetOf<String>()
        var attempt = 0

        try {
            while (true) {
                if (cancel()) throw CancelledException()
                if (pause()) throw PausedException()
                if (clen > 0L && written >= clen) break

                val idx = written / MediaChunkCache.CHUNK
                val chunkStart = idx * MediaChunkCache.CHUNK
                val chunkEnd = minOf(chunkStart + MediaChunkCache.CHUNK - 1L, if (clen > 0L) clen - 1L else Long.MAX_VALUE)
                val cached = cache.readChunk(cacheKey, idx, clen)

                BufferedOutputStream(FileOutputStream(tmp, written > 0), 64 * 1024).use { fos ->
                    if (cached != null) {
                        val from = (written - chunkStart).toInt().coerceIn(0, cached.size)
                        if (from < cached.size) {
                            fos.write(cached, from, cached.size - from)
                            written += (cached.size - from).toLong()
                            cacheHits += (cached.size - from).toLong()
                            onProgress(written, cacheHits)
                        }
                        attempt = 0
                        return@use
                    }

                    val rangeHdr = "bytes=$chunkStart-$chunkEnd"
                    attempt++
                    try {
                        openChunk(client, tls12Client, currentUrl, rangeHdr).use { resp ->
                            if (clen <= 0L) {
                                val cr = resp.header("Content-Range", "")
                                Regex("""/(\d+)$""").find(cr ?: "")?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
                                    if (it > 0L) clen = it
                                }
                            }
                            val body = resp.body ?: throw java.io.IOException("Empty body")
                            val src = body.byteStream()
                            val buf = ByteArray(32 * 1024)
                            val acc = ByteArrayOutputStream()
                            // If server ignored Range (200), drop the prefix before chunkStart.
                            if (resp.code == 200 && chunkStart > 0L) {
                                var drop = chunkStart
                                while (drop > 0L) {
                                    if (pause()) throw PausedException()
                                    if (cancel()) throw CancelledException()
                                    val n = src.read(buf, 0, minOf(drop, buf.size.toLong()).toInt())
                                    if (n < 0) break
                                    drop -= n
                                }
                            }
                            var seen = 0L
                            var eof = false
                            while (true) {
                                if (pause()) throw PausedException()
                                if (cancel()) throw CancelledException()
                                val n = src.read(buf)
                                if (n < 0) { eof = true; break }
                                if (n == 0) continue
                                acc.write(buf, 0, n)
                                seen += n
                                val streamOffset = chunkStart + seen
                                if (streamOffset > written) {
                                    val from = maxOf(0, (written - (streamOffset - n)).toInt())
                                    val len = minOf(n, (streamOffset - written).toInt()) - from
                                    if (len > 0) {
                                        fos.write(buf, from, len)
                                        written += len
                                        onProgress(written, cacheHits)
                                    }
                                }
                                if (clen > 0L && written >= clen) break
                            }
                            val full = eof || resp.code == 200 || seen < (chunkEnd - chunkStart + 1L)
                            if (acc.size() > 0) {
                                cache.writeChunk(cacheKey, idx, acc.toByteArray(), clen, full && (clen <= 0L || chunkEnd >= clen - 1L))
                            }
                        }
                        attempt = 0
                    } catch (e: PausedException) {
                        throw e
                    } catch (e: CancelledException) {
                        throw e
                    } catch (e: java.io.IOException) {
                        val code = (e as? HttpFailure)?.code ?: -1
                        val host = (e as? HttpFailure)?.host ?: "?"
                        // Exact 256 KB multiple on an un-sized stream hits 416 at real EOF.
                        if (code == 416 && clen <= 0L && written > 0L) {
                            clen = written
                            break
                        }
                        TvLog.add("DOWNLOAD", "attempt $attempt http=$code host=$host range=$rangeHdr: ${e.message?.take(80)}")
                        if (code == 403 || code == 410 || code in 300..399 || code == -1) {
                            triedEdges += currentUrl
                            val alt = alternateEdge(currentUrl, triedEdges)
                            if (alt != null) {
                                TvLog.add("DOWNLOAD", "403 -> alt edge ${Uri.parse(alt).host}")
                                currentUrl = alt
                                continue
                            }
                        }
                        if (attempt >= 5) {
                            throw java.io.IOException("HTTP $code (stream link rejected - play the video first, then download)")
                        }
                        kotlinx.coroutines.delay(400L * attempt)
                    }
                }
                val expected = minOf(chunkEnd - chunkStart + 1L, if (clen > 0L) clen - chunkStart else Long.MAX_VALUE)
                if (written - chunkStart < expected && clen <= 0L) {
                    // Could be EOF on an un-sized stream; avoid an infinite loop.
                    val cachedNow = cache.readChunk(cacheKey, idx, -1L)
                    if (cachedNow != null && written - chunkStart >= cachedNow.size) break
                }
            }
            if (tmp.length() > 0L) {
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
            }
            TvLog.add("DOWNLOAD", "ok bytes=$written cachedReuse=$cacheHits file=${dest.name}")
            written to cacheHits
        } catch (e: PausedException) {
            TvLog.add("DOWNLOAD", "paused bytes=${tmp.length()} file=${dest.name}")
            throw e
        } catch (e: CancelledException) {
            tmp.delete()
            throw e }
        catch (e: Exception) {
            // Keep .part so the user can resume later (only delete on explicit cancel).
            TvLog.add("DOWNLOAD", "failed ${e.javaClass.simpleName}: ${e.message?.take(120)} (part kept: ${tmp.length()}B)")
            throw e
        }
    }

    /** Non-empty cache key shared by planFor and download so a blank key can never hit the cache root. */
    private fun downloadKey(cache: MediaChunkCache, url: String, videoId: String, kind: String): String =
        cache.keyFor(url, videoId)?.takeIf { it.isNotBlank() } ?: "dl-${videoId.take(24)}-$kind"

    /** Stable destination path for one track of a download. */
    fun fileFor(repo: LibraryRepository, videoId: String, tierLabel: String, kind: String, url: String): File =
        repo.fileForDownload(videoId, tierLabel, kind, extFor(url))

    /** Total estimated bytes, cache keys, and resumable destinations for a playable source. */
    fun planFor(
        videoId: String,
        playable: PlayableSource,
        cache: MediaChunkCache,
        repo: LibraryRepository,
        tierLabel: String,
    ): Plan {
        val v = playable.videoUrl
        val a = playable.audioUrl
        val single = playable.audioOnly || v == null
        val singleUrl = if (single) (a ?: v) else null
        return Plan(
            videoKey = if (!single && v != null) downloadKey(cache, v, videoId, "video") else "",
            audioKey = (if (single) singleUrl else a)?.let { downloadKey(cache, it, videoId, "audio") }.orEmpty(),
            // Audio-only jobs must never count (or fetch) video bytes.
            totalBytes = (if (single) listOfNotNull(singleUrl) else listOfNotNull(v, a))
                .sumOf { contentLengthFor(it).coerceAtLeast(0L) },
            videoPath = if (!single && v != null) fileFor(repo, videoId, tierLabel, "video", v).absolutePath else "",
            audioPath = fileFor(repo, videoId, tierLabel, "audio", (if (single) singleUrl else a) ?: "").takeIf {
                (if (single) singleUrl else a) != null
            }?.absolutePath.orEmpty(),
        )
    }

    data class Plan(
        val videoKey: String,
        val audioKey: String,
        val totalBytes: Long,
        val videoPath: String,
        val audioPath: String,
    )

    /**
     * Downloads the given playable source. Audio-only sources produce a single audio file; merged
     * sources produce a video file + audio file; a progressive source produces one file with both.
     */
    suspend fun download(
        baseClient: OkHttpClient,
        repo: LibraryRepository,
        cache: MediaChunkCache,
        videoId: String,
        title: String,
        uploader: String,
        playable: PlayableSource,
        tierLabel: String,
        transcript: String = "",
        onProgress: (bytes: Long, cachedBytes: Long) -> Unit = { _, _ -> },
        pause: () -> Boolean = { false },
        cancel: () -> Boolean = { false },
    ): Result = withContext(Dispatchers.IO) {
        val vUrl = playable.videoUrl
        val aUrl = playable.audioUrl
        if (vUrl == null && aUrl == null) return@withContext Result(false, error = "Nothing to download")
        val single = playable.audioOnly || (vUrl == null && aUrl != null)
        val singleUrl = (aUrl ?: vUrl).orEmpty()
        // Single-track sources always key under "audio" (matches planFor), whether the track is audio or video-only.
        val singleKey = if (single) downloadKey(cache, singleUrl, videoId, "audio") else ""
        val vKey = if (!single && vUrl != null) downloadKey(cache, vUrl, videoId, "video") else ""
        val aKey = if (!single && aUrl != null) downloadKey(cache, aUrl, videoId, "audio") else ""
        var total = 0L
        var reused = 0L
        var videoFile: File? = null
        var audioFile: File? = null
        try {
            if (single) {
                val url = singleUrl
                val f = fileFor(repo, videoId, tierLabel, "audio", url)
                val (b, c) = fetchToFile(baseClient, cache, singleKey, url, f,
                    { n, ch -> onProgress(n, ch) }, pause, cancel)
                total += b; reused += c
                audioFile = f
            } else {
                if (vUrl != null) {
                    val f = fileFor(repo, videoId, tierLabel, "video", vUrl)
                    val (b, c) = fetchToFile(baseClient, cache, vKey, vUrl, f,
                        { n, ch -> onProgress(n, ch) }, pause, cancel)
                    total += b; reused += c
                    videoFile = f
                }
                if (aUrl != null) {
                    val f = fileFor(repo, videoId, tierLabel, "audio", aUrl)
                    val (b, c) = fetchToFile(baseClient, cache, aKey, aUrl, f,
                        { n, ch -> onProgress(total + n, reused + ch) }, pause, cancel)
                    total += b; reused += c
                    audioFile = f
                }
            }
            val primary = videoFile ?: audioFile ?: return@withContext Result(false, error = "Nothing saved")
            val transcriptFile = if (transcript.isNotBlank() && !transcript.startsWith("(")) {
                val tf = repo.transcriptFileFor(videoId, tierLabel)
                runCatching { tf.writeText(transcript) }
                tf.absolutePath
            } else ""
            val item = LibraryItem(
                id = UUID.randomUUID().toString(),
                title = title.ifBlank { "Saved video" },
                file = primary.absolutePath,
                sizeBytes = total + if (transcriptFile.isNotBlank()) File(transcriptFile).length() else 0L,
                createdAt = System.currentTimeMillis(),
                sourceUrl = if (videoId.startsWith("http://") || videoId.startsWith("https://")) videoId
                    else "https://www.youtube.com/watch?v=$videoId",
                tier = tierLabel +
                    (if (audioFile != null && videoFile != null) " • +audio" else "") +
                    (if (transcriptFile.isNotBlank()) " • +text" else ""),
                isAudio = playable.audioOnly || videoFile == null,
                audioFile = if (videoFile != null) (audioFile?.absolutePath ?: "") else "",
                transcriptFile = transcriptFile,
            )
            repo.addDownload(item)
            TvLog.add("DOWNLOAD", "saved '${title.take(30)}' bytes=$total cacheReused=$reused")
            Result(true, item = item, bytes = total, cachedBytes = reused,
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        } catch (e: PausedException) {
            Result(false, paused = true,
                bytes = listOfNotNull(videoFile, audioFile).sumOf { partFor(it).length() },
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        } catch (e: CancelledException) {
            listOfNotNull(videoFile, audioFile).forEach { partFor(it).delete() }
            Result(false, error = "Cancelled", cancelled = true)
        } catch (e: Exception) {
            TvLog.add("DOWNLOAD", "failed ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            Result(false, error = e.message ?: e.javaClass.simpleName,
                bytes = listOfNotNull(videoFile, audioFile).sumOf { partFor(it).length() },
                videoFile = videoFile?.absolutePath.orEmpty(), audioFile = audioFile?.absolutePath.orEmpty())
        }
    }

    fun partFileFor(destPath: String): File = partFor(File(destPath))
    fun isAudioFile(item: LibraryItem): Boolean = item.isAudio
}

private object RandomAccessFileCompat {
    fun truncate(f: File, length: Long) {
        if (length <= 0L) { f.writeBytes(ByteArray(0)); return }
        java.io.RandomAccessFile(f, "rw").use { it.setLength(length) }
    }
}
