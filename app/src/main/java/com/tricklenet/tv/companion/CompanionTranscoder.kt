package com.tricklenet.tv.companion

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.view.Surface
import com.tricklenet.tv.data.STREAM_USER_AGENT
import com.tricklenet.tv.data.TricklenetNet
import com.tricklenet.tv.data.TvLog
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Server-side "Companion" pipeline. Fetches the LOWEST quality source streams for a
 * YouTube video on this (high-bandwidth) phone, then re-encodes them down to the
 * requested tiny tier (e.g. 32x24 @ 3 fps, 8 kbps H.264 + 8 kbps AAC) and writes a
 * live MPEG-TS byte stream to [out].
 */
object CompanionTranscoder {
    private const val INNER_TUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
    // Same logged-out IOS_PRODUCER client used for direct playback (H.264/mp4a, no PO token).
    private const val CLIENT_VERSION = "0.147.945"
    private const val UA = STREAM_USER_AGENT

    class Resolved(val title: String, val videoUrl: String?, val audioUrl: String?)

    private val ipv4FirstDns = object : okhttp3.Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = okhttp3.Dns.SYSTEM.lookup(hostname)
            return all.filter { it.address.size == 4 }.ifEmpty { all }
        }
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(50, TimeUnit.SECONDS)
        .build()

    private val clientTls12: OkHttpClient by lazy { TricklenetNet.tls12Sibling(client) }

    /** Resolve lowest-quality video + audio source URLs using YouTube's own player API. */
    fun resolve(videoId: String): Resolved {
        val payload = JSONObject().apply {
            put("context", JSONObject().put("client", JSONObject().apply {
                put("clientName", "IOS_PRODUCER"); put("clientVersion", CLIENT_VERSION)
                put("deviceMake", "Apple"); put("deviceModel", "iPhone16,2")
                put("osName", "iPhone"); put("osVersion", "18.3.2.22D82")
                put("hl", "en"); put("gl", "US")
            }))
            put("videoId", videoId); put("contentCheckOk", true); put("racyCheckOk", true)
        }.toString()
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?key=$INNER_TUBE_KEY")
            .header("Content-Type", "application/json; charset=utf-8")
            .header("User-Agent", UA)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return TricklenetNet.execute(client, clientTls12, req, "COMPANION") { resp ->
            if (!resp.isSuccessful) throw IOException("YouTube player HTTP ${resp.code}")
            val body = resp.body?.string() ?: throw IOException("empty player response")
            val o = JSONObject(body)
            val status = o.optJSONObject("playabilityStatus")?.optString("status", "") ?: ""
            if (status != "OK") {
                val reason = o.optJSONObject("playabilityStatus")?.optString("reason", "").orEmpty()
                throw IOException("YouTube says $status ${reason.take(80)}")
            }
            val title = o.optJSONObject("videoDetails")?.optString("title", "Video") ?: "Video"
            val sd = o.optJSONObject("streamingData") ?: JSONObject()
            val adaptive = sd.optJSONArray("adaptiveFormats") ?: JSONArray()
            var videoUrl: String? = null
            var audioUrl: String? = null
            run {
                var best = Int.MAX_VALUE
                for (i in 0 until adaptive.length()) {
                    val f = adaptive.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    if (!mime.startsWith("video/mp4")) continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < best) { best = br; videoUrl = u }
                }
                if (videoUrl == null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        if (!f.optString("mimeType", "").startsWith("video/")) continue
                        val u = f.optString("url").ifBlank { null } ?: continue
                        val br = f.optInt("bitrate", Int.MAX_VALUE)
                        if (br < best) { best = br; videoUrl = u }
                    }
                }
            }
            run {
                var best = Int.MAX_VALUE
                var bestMp4 = Int.MAX_VALUE
                for (i in 0 until adaptive.length()) {
                    val f = adaptive.optJSONObject(i) ?: continue
                    val mime = f.optString("mimeType", "")
                    if (!mime.startsWith("audio/mp4")) continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < bestMp4) { bestMp4 = br; audioUrl = u }
                }
                if (audioUrl == null) {
                    for (i in 0 until adaptive.length()) {
                        val f = adaptive.optJSONObject(i) ?: continue
                        if (!f.optString("mimeType", "").startsWith("audio/")) continue
                        val u = f.optString("url").ifBlank { null } ?: continue
                        val br = f.optInt("bitrate", Int.MAX_VALUE)
                        if (br < best) { best = br; audioUrl = u }
                    }
                }
            }
            // Progressive fallback
            if (videoUrl == null) {
                val formats = sd.optJSONArray("formats") ?: JSONArray()
                var best = Int.MAX_VALUE
                for (i in 0 until formats.length()) {
                    val f = formats.optJSONObject(i) ?: continue
                    val u = f.optString("url").ifBlank { null } ?: continue
                    val br = f.optInt("bitrate", Int.MAX_VALUE)
                    if (br < best) { best = br; videoUrl = u }
                }
            }
            if (videoUrl == null) throw IOException("No source stream available for this video")
            Resolved(title, videoUrl, audioUrl)
        }
    }

    // ------------------------------------------------------------------ codecs

    private fun tryCreateVideoEncoder(w: Int, h: Int, tier: CompanionTier): MediaCodec? {
        val names = listOf("c2.android.avc.encoder", "OMX.google.h264.encoder", "c2.mtk.avc.encoder", "OMX.qcom.video.encoder.avc", "OMX.Exynos.avc.enc")
        val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, tier.videoKbps * 1000)
            setInteger(MediaFormat.KEY_FRAME_RATE, tier.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        }
        for (name in names + listOf<String?>(null)) {
            try {
                val c = if (name != null) MediaCodec.createByCodecName(name) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                // Let the Surface consume the configured frames.
                return c
            } catch (_: Exception) { }
        }
        return null
    }

    private fun tryCreateAudioEncoder(sampleRate: Int, channels: Int, tier: CompanionTier): MediaCodec? {
        val names = listOf("c2.android.aac.encoder", "OMX.google.aac.encoder", "c2.mtk.aac.encoder", null)
        val bitrates = listOf(tier.audioKbps * 1000, 16_000, 24_000, 32_000, 48_000).distinct()
        for (br in bitrates) {
            for (name in names) {
                try {
                    val fmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, br)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32_768)
                    }
                    val c = if (name != null) MediaCodec.createByCodecName(name) else MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    c.configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    return c
                } catch (_: Exception) { }
            }
        }
        return null
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(prefix)) return i
        }
        return null
    }

    // ------------------------------------------------------------------ main

    /**
     * Core streaming entry. Opens [out]; if [headerLine] is non-null writes the OK line after setup.
     */
    fun stream(out: OutputStream, tier: CompanionTier, videoId: String, stop: () -> Boolean, onStarted: () -> Unit = {}) {
        val resolved = resolve(videoId)
        val videoUrl = resolved.videoUrl ?: throw IOException("No video source")

        var videoSrc: HttpMediaDataSource? = null
        var vExtractor: MediaExtractor? = null
        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var decoder: MediaCodec? = null
        var audioSrc: HttpMediaDataSource? = null
        var audioExtractor: MediaExtractor? = null
        var audioDecoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var audioThread: Thread? = null
        var muxer: TsMuxer? = null
        var encoderDoneLatch: java.util.concurrent.CountDownLatch? = null

        try {
            // --- video source ---
            val vs = HttpMediaDataSource(videoUrl, client, UA)
            videoSrc = vs
            val ve = MediaExtractor()
            vExtractor = ve
            ve.setDataSource(vs)
            val vTrack = findTrack(ve, "video/") ?: throw IOException("No video track in source")
            val vFmtIn = ve.getTrackFormat(vTrack)
            ve.selectTrack(vTrack)
            val srcW = runCatching { vFmtIn.getInteger(MediaFormat.KEY_WIDTH) }.getOrDefault(320)
            val srcH = runCatching { vFmtIn.getInteger(MediaFormat.KEY_HEIGHT) }.getOrDefault(240)
            val srcMime = vFmtIn.getString(MediaFormat.KEY_MIME) ?: MediaFormat.MIMETYPE_VIDEO_AVC

            var encW = tier.width
            var encH = tier.height
            var vEncoder = tryCreateVideoEncoder(encW, encH, tier)
            if (vEncoder == null) {
                val candidates = listOf(48 to 32, 64 to 48, 128 to 96, 160 to 120)
                for ((w, h) in candidates) {
                    vEncoder = tryCreateVideoEncoder(w, h, tier)
                    if (vEncoder != null) { encW = w; encH = h; break }
                }
            }
            if (vEncoder == null) throw IOException("This phone has no usable H.264 encoder")
            val enc = vEncoder
            encoder = enc
            val surface = enc.createInputSurface()
            inputSurface = surface

            // Prepare audio source lazily: don't abort streaming if it fails.
            run {
                val au = resolved.audioUrl ?: return@run
                var aSrc: HttpMediaDataSource? = null
                var ex: MediaExtractor? = null
                var dec: MediaCodec? = null
                var aEnc: MediaCodec? = null
                try {
                    aSrc = HttpMediaDataSource(au, client, UA)
                    ex = MediaExtractor()
                    ex.setDataSource(aSrc)
                    val tr = findTrack(ex, "audio/") ?: throw IOException("no audio track")
                    val fmt = ex.getTrackFormat(tr)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: throw IOException("no audio mime")
                    val sr = runCatching { fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44100)
                    val ch = runCatching { fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(1)
                    aEnc = tryCreateAudioEncoder(sr, ch, tier) ?: throw IOException("no audio encoder")
                    dec = MediaCodec.createDecoderByType(mime).also { it.configure(fmt, null, null, 0) }
                    ex.selectTrack(tr)
                    audioSrc = aSrc
                    audioExtractor = ex
                    audioDecoder = dec
                    audioEncoder = aEnc
                    // Ownership transferred to the stream-level cleanup fields.
                    aSrc = null; ex = null; dec = null; aEnc = null
                } catch (_: Exception) {
                    runCatching { aEnc?.release() }
                    runCatching { dec?.release() }
                    runCatching { ex?.release() }
                    runCatching { aSrc?.close() }
                    audioSrc = null; audioExtractor = null; audioDecoder = null; audioEncoder = null
                }
            }
            val hasAudio = audioEncoder != null

            val mux = TsMuxer(out)
            muxer = mux
            mux.declareTracks(true, hasAudio)

            // Send handshake OK now that we know sizes/audio (encoders are configured but not started).
            out.write("OK|${CompanionWire.sanitize(resolved.title)}|$encW|$encH|${tier.fps}|${if (hasAudio) 1 else 0}\n".toByteArray(Charsets.UTF_8))
            out.flush()
            onStarted()

            val encoderError = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
            val encoderDone = java.util.concurrent.CountDownLatch(1)
            encoderDoneLatch = encoderDone
            var csd0: ByteArray? = null
            var csd1: ByteArray? = null

            enc.setCallback(object : MediaCodec.Callback() {
                override fun onInputBufferAvailable(codec: MediaCodec, index: Int) {}
                override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
                    try {
                        val buf = codec.getOutputBuffer(index)
                        if (buf != null && info.size > 0) {
                            val data = ByteArray(info.size)
                            buf.position(info.offset)
                            buf.get(data, 0, info.size)
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                if (csd0 == null) { csd0 = data; mux.setVideoConfig(csd0, csd1) }
                            } else {
                                val key = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                                mux.writeVideo(data, info.presentationTimeUs, key)
                            }
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone.countDown()
                    } catch (t: Throwable) {
                        encoderError.set(t)
                        encoderDone.countDown()
                        try { codec.releaseOutputBuffer(index, false) } catch (_: Exception) {}
                    }
                }
                override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
                    encoderError.set(e)
                    encoderDone.countDown()
                }
                override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
                    val c0 = format.getByteBuffer("csd-0")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                    val c1 = format.getByteBuffer("csd-1")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                    if (c0 != null) { csd0 = c0; csd1 = c1; mux.setVideoConfig(c0, c1) }
                }
            })

            val dec = try {
                MediaCodec.createDecoderByType(srcMime).also { it.configure(vFmtIn, surface, null, 0) }
            } catch (e: Exception) {
                throw IOException("No decoder for $srcMime (${srcW}x${srcH}): ${e.message}")
            }
            decoder = dec

            enc.start()
            dec.start()

            // Start audio thread after video is ready.
            if (hasAudio) {
                val auEnc = audioEncoder!!
                val auDec = audioDecoder!!
                val auEx = audioExtractor!!
                val auDone = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
                auEnc.setCallback(object : MediaCodec.Callback() {
                    override fun onInputBufferAvailable(codec: MediaCodec, index: Int) {}
                    override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
                        try {
                            val buf = codec.getOutputBuffer(index)
                            if (buf != null && info.size > 0) {
                                val data = ByteArray(info.size)
                                buf.position(info.offset); buf.get(data, 0, info.size)
                                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                                    mux.setAudioConfig(data)
                                } else if (data.size != 2 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    mux.writeAudio(data, info.presentationTimeUs)
                                }
                            }
                            codec.releaseOutputBuffer(index, false)
                        } catch (t: Throwable) {
                            auDone.set(t)
                        }
                    }
                    override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) { auDone.set(e) }
                    override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
                        val asc = format.getByteBuffer("csd-0")?.let { b -> ByteArray(b.remaining()).also { b.get(it) } }
                        if (asc != null && asc.isNotEmpty()) mux.setAudioConfig(asc)
                    }
                })
                auEnc.start()
                audioThread = Thread({
                    runAudioLoop(auEx, auDec, auEnc, auDone, stop)
                }, "companion-audio").apply { isDaemon = true; start() }
            }

            runVideoLoop(ve, dec, enc, encoderError, encoderDone, tier.fps, stop)
            val err = encoderError.get()
            if (err != null) throw IOException("Encoder: ${err.message ?: err.javaClass.simpleName}")
        } finally {
            try { encoder?.signalEndOfInputStream() } catch (_: Exception) {}
            try { encoderDoneLatch?.await(4, TimeUnit.SECONDS) } catch (_: Exception) {}
            audioThread?.let { runCatching { it.join(2500) } }
            runCatching { decoder?.stop() }; runCatching { decoder?.release() }
            runCatching { encoder?.stop() }; runCatching { encoder?.release() }
            audioDecoder?.let { runCatching { it.stop() }; runCatching { it.release() } }
            audioEncoder?.let { runCatching { it.stop() }; runCatching { it.release() } }
            audioExtractor?.let { runCatching { it.release() } }
            audioSrc?.let { runCatching { it.close() } }
            vExtractor?.let { runCatching { it.release() } }
            videoSrc?.let { runCatching { it.close() } }
            inputSurface?.let { runCatching { it.release() } }
            muxer?.let { runCatching { it.close() } }
            runCatching { out.close() }
        }
    }

    private fun runVideoLoop(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        encoder: MediaCodec,
        encoderError: java.util.concurrent.atomic.AtomicReference<Throwable?>,
        encoderDone: java.util.concurrent.CountDownLatch,
        targetFps: Int,
        stop: () -> Boolean,
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var lastPts = 0L
        // PTS-based frame dropping: the source is typically 24-60 fps while a tier
        // asks for 3/5/7 fps. Only render frames that fall on the tier's time grid
        // onto the encoder surface; the rest are dropped (released without render).
        val intervalUs = 1_000_000L / targetFps.coerceAtLeast(1)
        var nextKeepPtsUs = Long.MIN_VALUE
        var droppedFrames = 0
        var keptFrames = 0
        while (!outputDone && !stop() && encoderError.get() == null) {
            if (!inputDone) {
                val inIdx = decoder.dequeueInputBuffer(15_000)
                if (inIdx >= 0) {
                    val ib = decoder.getInputBuffer(inIdx)!!
                    val size = extractor.readSampleData(ib, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        val pts = extractor.sampleTime.coerceAtLeast(0)
                        lastPts = pts
                        decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                        extractor.advance()
                    }
                }
            }
            // Drain decoder, render only on-grid frames onto the encoder's input surface.
            var drained = 0
            while (drained < 4) {
                val outIdx = decoder.dequeueOutputBuffer(info, 0)
                if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) continue
                if (outIdx == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) continue
                if (outIdx >= 0) {
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    var render = false
                    if (!eos && info.size > 0) {
                        val pts = info.presentationTimeUs
                        if (nextKeepPtsUs == Long.MIN_VALUE) {
                            nextKeepPtsUs = pts
                        }
                        if (pts + 2_000L >= nextKeepPtsUs) {
                            render = true
                            keptFrames++
                            // Advance grid past this PTS; if frames were dropped for a long
                            // pause, resync instead of emitting a burst to catch up.
                            while (nextKeepPtsUs <= pts) nextKeepPtsUs += intervalUs
                            if (pts - nextKeepPtsUs > intervalUs * 4) nextKeepPtsUs = pts + intervalUs
                        } else {
                            droppedFrames++
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, render)
                    drained++
                    if (eos) { outputDone = true; break }
                } else break
            }
            if (inputDone && encoderDone.count <= 1 && stop()) break
        }
        if (keptFrames + droppedFrames > 0) {
            TvLog.add("COMPANION", "fps throttle target=$targetFps kept=$keptFrames dropped=$droppedFrames")
        }
        if (outputDone) {
            try { encoder.signalEndOfInputStream() } catch (_: Exception) {}
            try { encoderDone.await(6, TimeUnit.SECONDS) } catch (_: Exception) {}
        } else if (stop()) {
            // unwound by caller
        }
        // silence unused warning
        if (lastPts < -1) encoderError.set(null)
    }

    private fun runAudioLoop(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        encoder: MediaCodec,
        done: java.util.concurrent.atomic.AtomicReference<Throwable?>,
        stop: () -> Boolean,
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        try {
            while (!outputDone && !stop() && done.get() == null) {
                // Encoder input: feed decoded PCM
                if (!inputDone) {
                    val decIn = decoder.dequeueInputBuffer(15_000)
                    if (decIn >= 0) {
                        val ib = decoder.getInputBuffer(decIn)!!
                        val size = extractor.readSampleData(ib, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(decIn, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(decIn, 0, size, extractor.sampleTime.coerceAtLeast(0), 0)
                            extractor.advance()
                        }
                    }
                }
                var outIdx = decoder.dequeueOutputBuffer(info, 0)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    outIdx = decoder.dequeueOutputBuffer(info, 0)
                }
                if (outIdx >= 0) {
                    val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (info.size > 0) {
                        // getOutputBuffer -> copy PCM into encoder input
                        val pcm = decoder.getOutputBuffer(outIdx)
                        if (pcm != null) {
                            pcm.position(info.offset)
                            pcm.limit(info.offset + info.size)
                            val bytes = ByteArray(info.size)
                            pcm.get(bytes)
                            try {
                                val encIn = encoder.dequeueInputBuffer(20_000)
                                if (encIn >= 0) {
                                    val eb = encoder.getInputBuffer(encIn)!!
                                    eb.clear()
                                    eb.put(bytes)
                                    encoder.queueInputBuffer(encIn, 0, bytes.size, info.presentationTimeUs, 0)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (eos) {
                        runCatching { encoder.signalEndOfInputStream() }
                        outputDone = true
                    }
                } else if (inputDone) {
                    // wait briefly for decoder EOS output
                    Thread.sleep(3)
                }
            }
        } catch (_: InterruptedException) {
        } catch (_: Exception) {
        }
    }
}
