package com.tricklenet.tv.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Saves the stream the player already resolved (video-only, audio-only or both tracks of a merged
 * adaptive source) straight to the app's downloads folder, so it can be re-watched offline from
 * Library without re-downloading. Works on any HTTP(S) signed URL, including direct YouTube URLs.
 *
 * For a merged adaptive source two files are written (e.g. `.mp4` video + `.m4a` audio); the
 * Library entry references both and the player re-merges them on playback.
 */
object MediaDownloader {
    data class Result(
        val ok: Boolean,
        val item: LibraryItem? = null,
        val bytes: Long = 0,
        val error: String = "",
        val cancelled: Boolean = false,
    )

    private class HttpFailure(val code: Int, val host: String) :
        java.io.IOException("HTTP $code (host=$host)")

    private fun clientFor(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Opens one bounded Range chunk, following googlevideo 302s manually (same as playback). */
    private fun openChunk(client: OkHttpClient, initialUrl: String, rangeHdr: String): okhttp3.Response {
        var cur = initialUrl
        val seen = mutableSetOf<String>()
        for (hop in 0..5) {
            if (!seen.add(cur)) throw HttpFailure(-1, "?")
            val req = Request.Builder().url(cur)
                .header("User-Agent", STREAM_USER_AGENT)
                .header("Accept-Encoding", "identity")
                .header("Referer", "https://www.youtube.com/")
                .header("Range", rangeHdr)
                .get().build()
            val resp = client.newCall(req).execute()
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

    private fun extFor(url: String, mimeHint: String = ""): String {
        val u = url.lowercase()
        val m = mimeHint.lowercase()
        return when {
            m.contains("webm") || u.contains("mime=video%2fwebm") || u.contains("mime=video/webm") || u.contains("mime=audio%2fwebm") || u.contains("mime=audio/webm") -> "webm"
            m.contains("audio/mp4") || m.contains("audio/m4a") || u.contains("mime=audio%2fmp4") || u.contains("mime=audio/mp4") -> "m4a"
            m.contains("video/mp4") || u.contains("mime=video%2fmp4") || u.contains("mime=video/mp4") -> "mp4"
            else -> "mp4"
        }
    }

    private fun isAudioUrl(url: String, mimeHint: String = ""): Boolean =
        url.contains("mime=audio") || mimeHint.startsWith("audio/")

    private fun alternateEdge(url: String, skip: Set<String>): String? {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return null
        val m = Regex("^rr(\\d+)(---.+)$").find(host) ?: return null
        val cur = m.groupValues[1]
        val rest = m.groupValues[2]
        return listOf("1", "2", "3", "4").filter { it != cur }
            .map { n -> url.replaceFirst("://$host", "://rr$n$rest") }
            .firstOrNull { it !in skip }
    }

    /**
     * Streams one URL to [dest] in bounded 256 KB Range chunks (the same window playback uses),
     * resuming on transient failures and hopping rrN edges on 403/410.
     */
    private suspend fun fetchToFile(
        baseClient: OkHttpClient,
        url: String,
        dest: File,
        onProgress: (Long) -> Unit,
        stop: () -> Boolean,
    ): Long = withContext(Dispatchers.IO) {
        val client = clientFor(baseClient)
        val tmp = File(dest.parentFile, dest.name + ".part")
        val clen = Regex("(?<=[?&])clen=(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        var written = 0L
        var attempt = 0
        var currentUrl = url
        val triedEdges = mutableSetOf<String>()
        tmp.delete()
        try {
            var done = false
            while (!done) {
                if (stop()) throw CancelledException()
                if (clen != null && written >= clen) break
                val start = written
                val end = if (clen != null) minOf(start + STREAM_CHUNK_BYTES - 1L, clen - 1L)
                          else start + STREAM_CHUNK_BYTES - 1L
                val rangeHdr = "bytes=$start-$end"
                attempt++
                try {
                    openChunk(client, currentUrl, rangeHdr).use { resp ->
                        val body = resp.body ?: throw java.io.IOException("Empty body")
                        BufferedOutputStream(FileOutputStream(tmp, true), 64 * 1024).use { fos ->
                            val buf = ByteArray(32 * 1024)
                            val src = body.byteStream()
                            while (true) {
                                if (stop()) { fos.close(); throw CancelledException() }
                                val n = src.read(buf)
                                if (n < 0) break
                                if (n == 0) continue
                                fos.write(buf, 0, n)
                                written += n
                                onProgress(written)
                            }
                        }
                        attempt = 0
                        // 200 = server ignored Range and sent the whole file; 206 short chunk = EOF.
                        done = resp.code == 200 || (written - start) < (end - start + 1L)
                    }
                } catch (e: CancelledException) {
                    throw e
                } catch (e: java.io.IOException) {
                    val code = (e as? HttpFailure)?.code ?: -1
                    val host = (e as? HttpFailure)?.host ?: "?"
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
                    if (attempt >= 6) {
                        tmp.delete()
                        throw java.io.IOException("HTTP $code (stream link rejected - play the video first, then download)")
                    }
                    kotlinx.coroutines.delay(400L * attempt)
                }
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            TvLog.add("DOWNLOAD", "ok bytes=$written file=${dest.name}")
            return@withContext written
        } catch (e: CancelledException) {
            tmp.delete()
            throw e
        }
    }

    class CancelledException : java.io.IOException("Cancelled")

    /**
     * Downloads the given playable source. Audio-only sources produce a single audio file; merged
     * sources produce a video file + audio file; a progressive source produces one file with both.
     */
    suspend fun download(
        baseClient: OkHttpClient,
        repo: LibraryRepository,
        videoId: String,
        title: String,
        uploader: String,
        playable: PlayableSource,
        tierLabel: String,
        onProgress: (bytes: Long) -> Unit = {},
        stop: () -> Boolean = { false },
    ): Result = withContext(Dispatchers.IO) {
        val vUrl = playable.videoUrl
        val aUrl = playable.audioUrl
        if (vUrl == null && aUrl == null) return@withContext Result(false, error = "Nothing to download")
        var total = 0L
        var videoFile: File? = null
        var audioFile: File? = null
        try {
            if (playable.audioOnly || (vUrl == null && aUrl != null)) {
                val url = (aUrl ?: vUrl)!!
                val f = repo.newFileFor(videoId, "audio", extFor(url))
                total += fetchToFile(baseClient, url, f, { onProgress(total + it) }, stop)
                audioFile = f
            } else {
                if (vUrl != null) {
                    val f = repo.newFileFor(videoId, "video", extFor(vUrl))
                    total += fetchToFile(baseClient, vUrl, f, { onProgress(total + it) }, stop)
                    videoFile = f
                }
                if (aUrl != null) {
                    val f = repo.newFileFor(videoId, "audio", extFor(aUrl))
                    total += fetchToFile(baseClient, aUrl, f, { onProgress(total + it) }, stop)
                    audioFile = f
                }
            }
            val primary = videoFile ?: audioFile ?: return@withContext Result(false, error = "Nothing saved")
            val item = LibraryItem(
                id = UUID.randomUUID().toString(),
                title = title.ifBlank { "Saved video" },
                file = primary.absolutePath,
                sizeBytes = total,
                createdAt = System.currentTimeMillis(),
                sourceUrl = "https://www.youtube.com/watch?v=$videoId",
                tier = tierLabel + if (audioFile != null && videoFile != null) " • +audio" else "",
                isAudio = playable.audioOnly || videoFile == null,
                audioFile = if (videoFile != null) (audioFile?.absolutePath ?: "") else "",
            )
            repo.addDownload(item)
            TvLog.add("DOWNLOAD", "saved '${title.take(30)}' bytes=$total files=${listOfNotNull(videoFile, audioFile).joinToString(",") { it.name }}")
            Result(true, item = item, bytes = total)
        } catch (e: CancelledException) {
            videoFile?.delete(); audioFile?.delete()
            Result(false, error = "Cancelled", cancelled = true)
        } catch (e: Exception) {
            videoFile?.delete(); audioFile?.delete()
            TvLog.add("DOWNLOAD", "failed ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            Result(false, error = e.message ?: e.javaClass.simpleName)
        }
    }

    fun isAudioFile(item: LibraryItem): Boolean = item.isAudio
}
