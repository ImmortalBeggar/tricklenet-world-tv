package com.tricklenet.tv.data

/**
 * Passive link-speed calibration from real cache-miss reads (bytes, elapsed time).
 * Advisory only: the app NEVER auto-upgrades quality or spends more data without consent.
 * Samples expire after 2 minutes so stale Wi-Fi speeds never override a 2G link.
 */
object LinkMeter {
    private const val EXPIRE_MS = 120_000L
    @Volatile private var smoothedKbps: Float = -1f
    @Volatile private var lastSampleAt: Long = 0L

    @Synchronized
    fun sample(bytes: Long, elapsedMs: Long) {
        if (bytes <= 0L || elapsedMs <= 0L) return
        val kbps = (bytes * 8_000f) / (elapsedMs * 1_000f)
        if (kbps <= 0f || kbps > 100_000f) return
        smoothedKbps = if (smoothedKbps < 0f) kbps else smoothedKbps * 0.7f + kbps * 0.3f
        lastSampleAt = System.currentTimeMillis()
    }

    /** Returns measured kbps, or -1 when no fresh sample is available. */
    fun kbps(): Float =
        if (System.currentTimeMillis() - lastSampleAt > EXPIRE_MS) -1f else smoothedKbps

    /**
     * "Intelligent best balance": suggests a profile based on measured link speed,
     * but only the user can apply it (one-tap consent). Null = no suggestion.
     */
    fun suggest(currentPreset: String, audioOnly: Boolean): Pair<String, String>? {
        val k = kbps()
        if (k < 0f) return null
        return when {
            k >= 1_200f && (currentPreset != "Normal" || audioOnly) ->
                "⚡ Fast link (~${k.toInt()} kbps) — switch to Normal mode (144p direct)?" to "Normal"
            k in 1f..45f && currentPreset in listOf("Normal", "2G") ->
                "🐢 Slow link (~${k.toInt()} kbps) — switch to Tricklenet 💦 (max saver)?" to "Tricklenet 💦"
            else -> null
        }
    }
}
