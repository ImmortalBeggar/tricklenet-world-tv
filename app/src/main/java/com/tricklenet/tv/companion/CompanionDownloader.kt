package com.tricklenet.tv.companion

import com.tricklenet.tv.data.LibraryItem
import com.tricklenet.tv.data.LibraryRepository
import com.tricklenet.tv.data.TvLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Downloads a Companion stream (already ultra-low-bitrate MPEG-TS) straight to a file
 * on this phone so it can be re-watched from the Library without any network.
 */
object CompanionDownloader {

    data class DownloadRequest(
        val host: String,
        val port: Int,
        val secret: String,
        val tier: CompanionTier,
        val videoId: String,
        val title: String,
    )

    data class Result(val ok: Boolean, val item: LibraryItem? = null, val error: String = "", val bytes: Long = 0)

    suspend fun download(
        repo: LibraryRepository,
        req: DownloadRequest,
        onProgress: (bytes: Long) -> Unit = {},
        stop: () -> Boolean = { false },
    ): Result = withContext(Dispatchers.IO) {
        val file = repo.newFileFor(req.videoId, req.tier.id)
        val tmp = File(file.parentFile, file.name + ".part")
        var total = 0L
        var socket: Socket? = null
        try {
            socket = Socket()
            socket.connect(InetSocketAddress(req.host, req.port), 8000)
            socket.soTimeout = 30000
            socket.tcpNoDelay = true
            val out = socket.getOutputStream()
            out.write("${CompanionWire.MAGIC}|${CompanionWire.sanitize(req.secret)}|${req.tier.id}|${req.videoId}\n".toByteArray())
            out.flush()
            val inp = BufferedInputStream(socket.getInputStream(), 32 * 1024)
            val line = CompanionWire.readLine(inp) ?: return@withContext Result(false, error = "Server closed connection")
            if (line.startsWith("ERR|")) return@withContext Result(false, error = line.removePrefix("ERR|"))
            if (!line.startsWith("OK|")) return@withContext Result(false, error = "Unexpected handshake: ${line.take(60)}")
            val parts = line.split('|')
            val realTitle = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: req.title

            BufferedOutputStream(FileOutputStream(tmp), 32 * 1024).use { fos ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    if (stop()) throw IOException("Cancelled")
                    // A stalled socket is a failure, not EOF: never save a truncated .ts as complete.
                    val n = try {
                        inp.read(buf)
                    } catch (e: java.net.SocketTimeoutException) {
                        throw IOException("Stream timed out after ${(socket?.soTimeout ?: 30_000) / 1000}s")
                    }
                    if (n < 0) break
                    if (n == 0) continue
                    fos.write(buf, 0, n)
                    total += n
                    onProgress(total)
                }
            }
            if (total <= 0) {
                tmp.delete()
                return@withContext Result(false, error = "Empty download")
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true); tmp.delete()
            }
            val item = LibraryItem(
                id = java.util.UUID.randomUUID().toString(),
                title = realTitle,
                file = file.absolutePath,
                sizeBytes = total,
                createdAt = System.currentTimeMillis(),
                sourceUrl = req.videoId,
                tier = req.tier.id,
                isAudio = false,
            )
            repo.addDownload(item)
            TvLog.add("COMPANION", "download ok bytes=$total tier=${req.tier.id} file=${file.name}")
            Result(true, item = item, bytes = total)
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            TvLog.add("COMPANION", "download error ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            Result(false, error = e.message ?: e.javaClass.simpleName)
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }
}
