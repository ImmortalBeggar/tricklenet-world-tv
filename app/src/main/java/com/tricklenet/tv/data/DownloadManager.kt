package com.tricklenet.tv.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.downloadJobsDataStore by preferencesDataStore(name = "tricklenet_download_jobs")

enum class DlStatus(val label: String) {
    QUEUED("Queued"), RUNNING("Downloading"), PAUSED("Paused"),
    DONE("Done"), ERROR("Failed"), CANCELLED("Cancelled"),
}

data class DownloadJob(
    val key: String,
    val videoId: String,
    val title: String,
    val tierLabel: String,
    val playable: PlayableSource,
    val status: DlStatus = DlStatus.QUEUED,
    val bytes: Long = 0L,
    val totalBytes: Long = 0L,
    val cachedBytes: Long = 0L,
    val error: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val videoPath: String = "",
    val audioPath: String = "",
    val libraryId: String = "",
    val transcript: String = "",
) {
    val progress: Float get() = if (totalBytes > 0L) (bytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val partFiles: List<File>
        get() = listOfNotNull(
            videoPath.takeIf { it.isNotBlank() }?.let { MediaDownloader.partFileFor(it) },
            audioPath.takeIf { it.isNotBlank() }?.let { MediaDownloader.partFileFor(it) },
        )
    val playableParts: List<File> get() = partFiles.filter { it.exists() && it.length() > 0L }
}

/**
 * Persistent, data-efficient download manager.
 *
 * - One active transfer at a time; all other jobs stay queued/paused so a slow link is never
 *   saturated by parallel downloads.
 * - Every chunk goes through [MediaChunkCache]: bytes already fetched during playback are reused
 *   with zero network traffic, and downloaded chunks are available instantly for playback.
 * - Jobs and `.part` files survive process death; on launch, interrupted jobs become PAUSED so the
 *   user explicitly decides when to spend more data.
 * - A finished job leaves the active queue immediately (the saved file lives in the Library's
 *   Saved section) so the queue never keeps showing completed items.
 * - A mid-stream 403 refreshes the signed URL and resumes without discarding partial progress.
 */
class DownloadManager(
    private val context: Context,
    private val repo: VideoRepository,
    private val lib: LibraryRepository,
    val cache: MediaChunkCache,
) {
    private val jobsKey = stringPreferencesKey("download_jobs_v1")
    val jobs = MutableStateFlow<List<DownloadJob>>(emptyList())
    private var scope: CoroutineScope? = null
    private var activeJob: Job? = null
    @Volatile private var activeKey: String? = null
    @Volatile private var pauseNow = false
    @Volatile private var cancelNow = false
    @Volatile private var stopPumping = false
    private val lock = Any()
    private val persistMutex = Mutex()
    @Volatile private var lastPersistAt = 0L

    fun attach(scope: CoroutineScope) { this.scope = scope }

    suspend fun load() = withContext(Dispatchers.IO) {
        val raw = context.downloadJobsDataStore.data.first()[jobsKey] ?: "[]"
        val parsed = parseJobs(raw)
        val loaded = parsed
            // Completed / cancelled jobs never belong in the active queue.
            .filterNot { it.status == DlStatus.DONE || it.status == DlStatus.CANCELLED }
            .map { j ->
                // Never auto-spend mobile data after a restart: interrupted jobs wait for a tap.
                if (j.status == DlStatus.RUNNING || j.status == DlStatus.QUEUED) j.copy(status = DlStatus.PAUSED) else j
            }
        synchronized(lock) { jobs.value = loaded }
        if (loaded != parsed) runCatching { persist() }
    }

    private suspend fun persist() = persistMutex.withLock {
        val snapshot = jobs.value
        val arr = JSONArray()
        snapshot.forEach { j ->
            arr.put(JSONObject().apply {
                put("key", j.key); put("videoId", j.videoId); put("title", j.title)
                put("tierLabel", j.tierLabel); put("status", j.status.name)
                put("bytes", j.bytes); put("totalBytes", j.totalBytes)
                put("cachedBytes", j.cachedBytes); put("error", j.error)
                put("createdAt", j.createdAt); put("updatedAt", j.updatedAt)
                put("videoPath", j.videoPath); put("audioPath", j.audioPath)
                put("libraryId", j.libraryId); put("transcript", j.transcript)
                put("playable", JSONObject().apply {
                    put("videoUrl", j.playable.videoUrl ?: "")
                    put("audioUrl", j.playable.audioUrl ?: "")
                    put("audioOnly", j.playable.audioOnly)
                    put("merged", j.playable.merged)
                    put("label", j.playable.label)
                })
            })
        }
        context.downloadJobsDataStore.edit { it[jobsKey] = arr.toString() }
    }

    private fun parseJobs(raw: String): List<DownloadJob> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val p = o.optJSONObject("playable")
            DownloadJob(
                key = o.optString("key"),
                videoId = o.optString("videoId"),
                title = o.optString("title"),
                tierLabel = o.optString("tierLabel"),
                playable = PlayableSource(
                    videoUrl = p?.optString("videoUrl")?.ifBlank { null },
                    audioUrl = p?.optString("audioUrl")?.ifBlank { null },
                    audioOnly = p?.optBoolean("audioOnly") ?: false,
                    merged = p?.optBoolean("merged") ?: false,
                    label = p?.optString("label") ?: "",
                ),
                status = runCatching { DlStatus.valueOf(o.optString("status")) }.getOrDefault(DlStatus.PAUSED),
                bytes = o.optLong("bytes"),
                totalBytes = o.optLong("totalBytes"),
                cachedBytes = o.optLong("cachedBytes"),
                error = o.optString("error"),
                createdAt = o.optLong("createdAt"),
                updatedAt = o.optLong("updatedAt"),
                videoPath = o.optString("videoPath"),
                audioPath = o.optString("audioPath"),
                libraryId = o.optString("libraryId"),
                transcript = o.optString("transcript"),
            )
        }
    } catch (_: Exception) { emptyList() }

    private fun update(key: String, force: Boolean = true, transform: (DownloadJob) -> DownloadJob) {
        val changed = synchronized(lock) {
            var didChange = false
            jobs.value = jobs.value.map {
                if (it.key == key) {
                    val next = transform(it)
                    if (next != it) didChange = true
                    next
                } else it
            }
            didChange
        }
        if (changed) schedulePersist(force)
    }

    private fun schedulePersist(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPersistAt < 1_500L) return
        lastPersistAt = now
        scope?.launch { runCatching { persist() } }
    }

    private fun removeJob(key: String, force: Boolean = true) {
        val changed = synchronized(lock) {
            val before = jobs.value.size
            jobs.value = jobs.value.filterNot { it.key == key }
            before != jobs.value.size
        }
        if (changed) schedulePersist(force)
    }

    /** Enqueue a new download for the exact stream the player resolved, then run it. */
    fun enqueue(videoId: String, title: String, playable: PlayableSource, tierLabel: String, transcript: String = ""): DownloadJob? {
        if (playable.primaryUrl == null) return null
        val key = "$videoId|$tierLabel|${MediaDownloader.contentLengthFor(playable.primaryUrl!!)}"
        val resumed = synchronized(lock) {
            val cur = jobs.value.firstOrNull { it.key == key && it.status != DlStatus.CANCELLED }
            when (cur?.status) {
                DlStatus.RUNNING, DlStatus.QUEUED -> return cur
                DlStatus.PAUSED -> cur.copy(status = DlStatus.QUEUED, error = "")
                else -> null
            }
        }
        if (resumed != null) {
            synchronized(lock) {
                jobs.value = listOf(resumed) + jobs.value.filterNot { it.key == key }
            }
            schedulePersist(true)
            pump(resumed.key)
            return resumed
        }
        val plan = MediaDownloader.planFor(videoId, playable, cache, lib, tierLabel)
        val job = DownloadJob(
            key = key, videoId = videoId, title = title, tierLabel = tierLabel,
            playable = playable, status = DlStatus.QUEUED, totalBytes = plan.totalBytes,
            videoPath = plan.videoPath, audioPath = plan.audioPath, transcript = transcript,
        )
        synchronized(lock) {
            jobs.value = listOf(job) + jobs.value.filterNot { it.key == key }
        }
        schedulePersist(true)
        pump(job.key)
        return job
    }

    fun pause(key: String) {
        if (activeKey == key) { pauseNow = true; return }
        update(key) { it.copy(status = DlStatus.PAUSED, error = "") }
    }

    fun cancel(key: String) {
        if (activeKey == key) { cancelNow = true; return }
        // No active transfer: delete any stale .part immediately.
        jobs.value.firstOrNull { it.key == key }?.partFiles?.forEach { runCatching { it.delete() } }
        removeJob(key)
    }

    fun resume(key: String) {
        update(key) { it.copy(status = DlStatus.QUEUED, error = "") }
        pump(key)
    }

    fun retry(key: String) {
        update(key) { it.copy(status = DlStatus.QUEUED, error = "") }
        pump(key)
    }

    fun dismiss(key: String) {
        jobs.value.firstOrNull { it.key == key }?.partFiles?.forEach { runCatching { it.delete() } }
        removeJob(key)
    }

    /** Start the requested job (or the first queued job if none specified), unless one is active. */
    private fun pump(preferredKey: String? = null) {
        val next = synchronized(lock) {
            if (activeJob?.isActive == true) return
            val cur = jobs.value
            val candidate = cur.firstOrNull { it.key == preferredKey && (it.status == DlStatus.QUEUED || it.status == DlStatus.PAUSED) }
                ?: cur.firstOrNull { it.status == DlStatus.QUEUED }
                ?: return
            activeKey = candidate.key
            pauseNow = false
            cancelNow = false
            stopPumping = false
            candidate
        }
        activeJob = scope?.launch { run(next.key) }
    }

    private suspend fun run(key: String) {
        try {
            var job = jobs.value.firstOrNull { it.key == key } ?: return
            update(key) { it.copy(status = DlStatus.RUNNING, error = "") }
            var refreshed = false
            while (true) {
                val result = MediaDownloader.download(
                    baseClient = repo.mediaClient,
                    repo = lib,
                    cache = cache,
                    videoId = job.videoId,
                    title = job.title,
                    uploader = "",
                    playable = job.playable,
                    tierLabel = job.tierLabel,
                    transcript = job.transcript,
                    onProgress = { bytes, cachedBytes ->
                        // Persisted at most every ~1.5s while bytes stream in; never per chunk.
                        update(key, force = false) { prev ->
                            prev.copy(
                                bytes = bytes,
                                totalBytes = if (prev.totalBytes > 0L) maxOf(prev.totalBytes, bytes) else 0L,
                                cachedBytes = cachedBytes,
                            )
                        }
                    },
                    pause = { pauseNow },
                    cancel = { cancelNow },
                )
                if (result.ok) {
                    // Leave the active queue right away; the offline file lives in Library → Saved.
                    removeJob(key, force = true)
                    activeKey = null
                    break
                }
                if (result.paused) {
                    update(key) { it.copy(status = DlStatus.PAUSED, bytes = result.bytes, cachedBytes = result.cachedBytes, updatedAt = System.currentTimeMillis()) }
                    // Pausing is an explicit "stop spending data" action: don't auto-start the next job.
                    stopPumping = true
                    activeKey = null
                    break
                }
                if (result.cancelled) {
                    removeJob(key)
                    stopPumping = true
                    activeKey = null
                    break
                }
                // Signed URL expired: refresh once, keeping the same source format so .part stays valid.
                if (!refreshed && (result.error.contains("403") || result.error.contains("410"))) {
                    refreshed = true
                    val fresh = withContext(Dispatchers.IO) {
                        (if (repo.isCurrentVideo(job.videoId)) repo.retryFreshForCurrent() else null)
                            ?: repo.reResolveForVideo(job.videoId, job.playable)
                    }
                    if (fresh != null) {
                        val sameFormat = sameKeys(job.videoId, job.playable, fresh)
                        if (!sameFormat) {
                            // Different itag -> old .part belongs to a different byte stream; start clean.
                            job.partFiles.forEach { runCatching { it.delete() } }
                        }
                        val newPlan = MediaDownloader.planFor(job.videoId, fresh, cache, lib, job.tierLabel)
                        job = job.copy(playable = fresh, bytes = 0L, cachedBytes = 0L,
                            videoPath = newPlan.videoPath, audioPath = newPlan.audioPath)
                        update(key) { job.copy(status = DlStatus.RUNNING, totalBytes = newPlan.totalBytes, error = "") }
                        continue
                    }
                }
                update(key) { it.copy(status = DlStatus.ERROR, error = result.error.take(160), bytes = result.bytes, cachedBytes = result.cachedBytes, updatedAt = System.currentTimeMillis()) }
                stopPumping = true
                activeKey = null
                break
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            update(key) { it.copy(status = DlStatus.ERROR, error = (e.message ?: "download failed").take(160), updatedAt = System.currentTimeMillis()) }
            stopPumping = true
        } finally {
            activeKey = null
            activeJob = null
            schedulePersist(true)
            if (!stopPumping) pump()
        }
    }

    private fun sameKeys(videoId: String, a: PlayableSource, b: PlayableSource): Boolean {
        val ka = listOfNotNull(a.videoUrl, a.audioUrl).mapNotNull { cache.keyFor(it, videoId) }
        val kb = listOfNotNull(b.videoUrl, b.audioUrl).mapNotNull { cache.keyFor(it, videoId) }
        return ka.isNotEmpty() && ka == kb
    }
}
