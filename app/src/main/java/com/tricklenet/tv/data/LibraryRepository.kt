package com.tricklenet.tv.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.libraryDataStore by preferencesDataStore(name = "tricklenet_library")

data class LibraryItem(
    val id: String,
    val title: String,
    val file: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val sourceUrl: String = "",
    val tier: String = "",
    val isAudio: Boolean = false,
    /** Second track (audio-only file) for a merged video+audio download; blank for single-file items. */
    val audioFile: String = "",
    /** Saved transcript/caption text (.txt) for offline reading / TTS; blank if not chosen. */
    val transcriptFile: String = "",
)

/**
 * Downloads manager + Library ("watching" list). Files live in
 * app-specific external files dir (no storage permission needed) under
 * Android/data/com.tricklenet.tv/files/TricklenetTV/.
 */
class LibraryRepository(private val context: Context) {
    private val itemsKey = stringPreferencesKey("library_items")       // JSON of saved streams
    private val watchedKey = stringPreferencesKey("watched_items")     // JSON of watched VideoItems

    val items: Flow<List<LibraryItem>> = context.libraryDataStore.data.map { prefs ->
        // parseItems checks File.exists() on disk, so keep it off the main thread.
        parseItems(prefs[itemsKey] ?: "[]")
    }.flowOn(Dispatchers.IO)

    val watched: Flow<List<VideoItem>> = context.libraryDataStore.data.map { prefs ->
        parseVideos(prefs[watchedKey] ?: "[]")
    }.flowOn(Dispatchers.IO)

    fun dir(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "TricklenetTV").apply { if (!exists()) mkdirs() }
    }

    fun downloadsDir(): File = File(dir(), "downloads").apply { if (!exists()) mkdirs() }

    private fun parseItems(json: String): List<LibraryItem> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            LibraryItem(
                id = o.optString("id"),
                title = o.optString("title"),
                file = o.optString("file"),
                sizeBytes = o.optLong("size"),
                createdAt = o.optLong("createdAt"),
                sourceUrl = o.optString("sourceUrl"),
                tier = o.optString("tier"),
                isAudio = o.optBoolean("audio", false),
                audioFile = o.optString("audioFile"),
                transcriptFile = o.optString("transcriptFile"),
            )
        }.filter { File(it.file).exists() && (it.audioFile.isBlank() || File(it.audioFile).exists()) }
    } catch (_: Exception) { emptyList() }

    private fun parseVideos(json: String): List<VideoItem> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            VideoItem(
                id = o.optString("id"), title = o.optString("title"), uploader = o.optString("uploader"),
                duration = o.optString("duration"), thumbnailUrl = o.optString("thumbnail").ifBlank { null },
                url = o.optString("url"), views = o.optString("views"),
                published = o.optString("published"), publishedAt = o.optLong("publishedAt"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private suspend fun saveItems(list: List<LibraryItem>) {
        val arr = JSONArray()
        list.forEach { it ->
            arr.put(JSONObject().apply {
                put("id", it.id); put("title", it.title); put("file", it.file)
                put("size", it.sizeBytes); put("createdAt", it.createdAt)
                put("sourceUrl", it.sourceUrl); put("tier", it.tier); put("audio", it.isAudio)
                put("audioFile", it.audioFile)
                put("transcriptFile", it.transcriptFile)
            })
        }
        context.libraryDataStore.edit { it[itemsKey] = arr.toString() }
    }

    private suspend fun saveWatched(list: List<VideoItem>) {
        val arr = JSONArray()
        list.take(100).forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id); put("title", v.title); put("uploader", v.uploader)
                put("duration", v.duration); put("thumbnail", v.thumbnailUrl ?: "")
                put("url", v.url); put("views", v.views)
                put("published", v.published); put("publishedAt", v.publishedAt)
            })
        }
        context.libraryDataStore.edit { it[watchedKey] = arr.toString() }
    }

    // ---- watched list (Library) ----

    suspend fun addWatched(item: VideoItem) {
        val cur = parseVideos(context.libraryDataStore.data.first()[watchedKey] ?: "[]")
            .filterNot { it.id == item.id }.toMutableList()
        cur.add(0, item)
        saveWatched(cur)
    }

    suspend fun removeWatched(id: String) {
        val cur = parseVideos(context.libraryDataStore.data.first()[watchedKey] ?: "[]")
            .filterNot { it.id == id }
        saveWatched(cur)
    }

    suspend fun clearWatched() = saveWatched(emptyList())

    // ---- downloads manager ----

    /** Register a finished download. Moves/copies nothing; [file] already written. */
    suspend fun addDownload(item: LibraryItem) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]").toMutableList()
        cur.removeAll { it.id == item.id || it.file == item.file }
        cur.add(0, item)
        saveItems(cur)
    }

    suspend fun removeDownload(id: String) = withContext(Dispatchers.IO) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]")
        cur.firstOrNull { it.id == id }?.let {
            runCatching { File(it.file).delete() }
            if (it.audioFile.isNotBlank()) runCatching { File(it.audioFile).delete() }
            if (it.transcriptFile.isNotBlank()) runCatching { File(it.transcriptFile).delete() }
        }
        saveItems(cur.filterNot { it.id == id })
    }

    suspend fun renameDownload(id: String, newTitle: String) {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]").map {
            if (it.id == id) it.copy(title = newTitle.trim().ifBlank { it.title }) else it
        }
        saveItems(cur)
    }

    /** Delete rows whose files vanished. */
    suspend fun pruneMissing() {
        val cur = parseItems(context.libraryDataStore.data.first()[itemsKey] ?: "[]")
        saveItems(cur.filter { File(it.file).exists() })
    }

    fun newFileFor(videoId: String, tier: String, ext: String = "ts"): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val name = "TricklenetTV_${safeId}_${tier}_${System.currentTimeMillis()}.$ext"
        return File(downloadsDir(), name)
    }

    /**
     * Stable destination for a resumable download: the same (video, tier, track kind) always maps
     * to the same file so its `.part` sibling can be found after pause or process restart.
     */
    fun fileForDownload(videoId: String, tier: String, kind: String, ext: String = "mp4"): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val safeTier = tier.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "video" }
        val safeKind = kind.replace(Regex("[^A-Za-z0-9_-]"), "_").take(12).ifBlank { "media" }
        return File(downloadsDir(), "TricklenetTV_${safeId}_${safeTier}_${safeKind}.$ext")
    }

    /** Stable path for an offline transcript/captions text file. */
    fun transcriptFileFor(videoId: String, tier: String): File {
        val safeId = videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "video" }
        val safeTier = tier.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "transcript" }
        return File(downloadsDir(), "TricklenetTV_${safeId}_${safeTier}_transcript.txt")
    }

    fun readTranscript(item: LibraryItem): String =
        item.transcriptFile.takeIf { it.isNotBlank() }?.let { runCatching { File(it).readText() }.getOrNull() }.orEmpty()

    fun totalDownloadsBytes(items: List<LibraryItem>): Long = items.sumOf { it.sizeBytes }

    fun exportWatchedJson(list: List<VideoItem>): String = JSONArray().apply {
        list.forEach { v -> put(JSONObject().apply { put("id", v.id); put("title", v.title); put("url", v.url) }) }
    }.toString()
}
