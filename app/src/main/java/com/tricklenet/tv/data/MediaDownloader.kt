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

    private const val UA = "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip"

    private fun clientFor(base: OkHttpClient): OkHttpClient = base.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .callTimeout(0, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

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

    /** Streams one URL to [dest], resuming with Range on transient failures and hopping rrN edges on 403. */
    private suspend fun fetchToFile(
        baseClient: OkHttpClient,
        url: String,
        dest: File,
        onProgress: (Long) -> Unit,
        stop: () -> Boolean,
    ): Long = withContext(Dispatchers.IO) {
        val client = clientFor(baseClient)
        val tmp = File(dest.parentFile, dest.name + ".part")
        var written = 0L
        var attempt = 0
        var currentUrl = url
        val triedEdges = mutableSetOf<String>()
        tmp.delete()
        while (attempt < 6) {
            attempt++
            if (stop()) { tmp.delete(); throw CancelledException() }
            val rb = Request.Builder().url(currentUrl)
                .header("User-Agent", UA)
                .header("Accept-Encoding", "identity")
                .header("Referer", "https://www.youtube.com/")
            if (written > 0) rb.header("Range", "bytes=$written-")
            try {
                client.newCall(rb.build()).execute().use { resp ->
                    val code = resp.code
                    if (code == 403 || code == 410) {
                        triedEdges += currentUrl
                        val alt = alternateEdge(currentUrl, triedEdges)
                        TvLog.add("DOWNLOAD", "http=$code host=${resp.request.url.host} -> ${if (alt != null) "alt edge" else "giving up"}")
                        if (alt != null) { currentUrl = alt; return@use }
                        throw java.io.IOException("HTTP $code (stream link rejected - play the video first, then download)")
                    }
                    if (!resp.isSuccessful && code != 206) {
                        throw java.io.IOException("HTTP $code")
                    }
                    val body = resp.body ?: throw java.io.IOException("Empty body")
                    // Server ignored Range and restarted from 0: write from the start again.
                    val append = written > 0 && code == 206
                    if (written > 0 && !append) written = 0L
                    BufferedOutputStream(FileOutputStream(tmp, append), 64 * 1024).use { fos ->
                        val buf = ByteArray(32 * 1024)
                        val src = body.byteStream()
                        while (true) {
                            if (stop()) { fos.close(); tmp.delete(); throw CancelledException() }
                            val n = src.read(buf)
                            if (n < 0) break
                            if (n == 0) continue
                            fos.write(buf, 0, n)
                            written += n
                            onProgress(written)
                        }
                    }
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                    TvLog.add("DOWNLOAD", "ok bytes=$written file=${dest.name} attempts=$attempt")
                    return@withContext written
                }
            } catch (e: CancelledException) {
                throw e
            } catch (e: java.io.IOException) {
                TvLog.add("DOWNLOAD", "attempt $attempt failed: ${e.javaClass.simpleName} ${e.message?.take(80)}")
                if (attempt >= 6) { tmp.delete(); throw e }
                kotlinx.coroutines.delay(600L * attempt)
            }
        }
        tmp.delete()
        throw java.io.IOException("Download failed after retries")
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
