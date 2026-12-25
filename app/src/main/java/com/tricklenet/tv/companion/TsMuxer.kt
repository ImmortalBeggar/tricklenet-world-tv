package com.tricklenet.tv.companion

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Very small MPEG-TS muxer: one H.264 video stream + one AAC (ADTS) audio stream.
 * Output is a live, byte-unseekable TS stream that ExoPlayer / VLC can play progressively.
 * Writes are paced (roughly real time with a small lead) so a fast LAN can't make the
 * server encode a whole long video ahead of playback.
 */
class TsMuxer(private val out: OutputStream) {
    private val lock = Any()
    private val cc = IntArray(0x2000)

    @Volatile private var spsPps: ByteArray? = null
    @Volatile private var audioAsc: ByteArray? = null
    @Volatile private var hasVideo = false
    @Volatile private var hasAudio = false
    private var firstPtsUs = Long.MIN_VALUE
    private var startWallNs = 0L
    private var lastPatPmtMs = Long.MIN_VALUE
    private var lastPcr90 = Long.MIN_VALUE
    private var closed = false

    private val pendingVideo = ArrayList<Pair<Long, Pair<ByteArray, Boolean>>>()
    private val pendingAudio = ArrayList<Pair<Long, ByteArray>>()

    fun declareTracks(video: Boolean, audio: Boolean) {
        hasVideo = video
        hasAudio = audio
    }

    fun setVideoConfig(csd0: ByteArray?, csd1: ByteArray?) {
        if (csd0 == null || csd0.isEmpty()) return
        val a = if (csd1 != null && csd1.isNotEmpty()) csd0 + csd1 else csd0
        synchronized(lock) {
            spsPps = a
            for (p in pendingVideo) writeVideoLocked(p.second.first, p.first, p.second.second)
            pendingVideo.clear()
        }
    }

    fun setAudioConfig(asc: ByteArray) {
        if (asc.isEmpty()) return
        synchronized(lock) {
            audioAsc = asc
            for (p in pendingAudio) writeAudioLocked(p.second, p.first)
            pendingAudio.clear()
        }
    }

    fun writeVideo(avcc: ByteArray, ptsUs: Long, keyframe: Boolean) {
        synchronized(lock) {
            if (closed) return
            if (spsPps == null) {
                if (pendingVideo.size < 60) pendingVideo.add(ptsUs to (avcc to keyframe))
                return
            }
            writeVideoLocked(avcc, ptsUs, keyframe)
        }
    }

    fun writeAudio(raw: ByteArray, ptsUs: Long) {
        synchronized(lock) {
            if (closed) return
            if (audioAsc == null) {
                if (pendingAudio.size < 120) pendingAudio.add(ptsUs to raw)
                return
            }
            writeAudioLocked(raw, ptsUs)
        }
    }

    fun close() {
        synchronized(lock) {
            closed = true
            try { out.flush() } catch (_: Exception) {}
        }
    }

    // ---- internals (call with lock held) ----

    private fun writeVideoLocked(avcc: ByteArray, ptsUs: Long, keyframe: Boolean) {
        val annex = toAnnexB(avcc, keyframe)
        writePes(0x0100, 0xE0, annex, ptsUs, keyframe, paceIt = true)
    }

    private fun writeAudioLocked(raw: ByteArray, ptsUs: Long) {
        val asc = audioAsc ?: return
        val frame = ByteArray(7 + raw.size)
        buildAdtsHeader(frame, raw.size, asc)
        System.arraycopy(raw, 0, frame, 7, raw.size)
        writePes(0x0101, 0xC0, frame, ptsUs, keyframe = false, paceIt = !hasVideo)
    }

    private fun toAnnexB(src: ByteArray, key: Boolean): ByteArray {
        // Many encoders (including AOSP's software AVC encoder) emit Annex-B
        // start codes directly; others emit AVCC length-prefixed NAL units.
        val isAnnexB = src.size >= 4 && src[0].toInt() == 0 && src[1].toInt() == 0 &&
            (src[2].toInt() == 1 || (src[2].toInt() == 0 && src[3].toInt() == 1))
        if (isAnnexB) {
            if (!key || spsPps == null) return src
            val sp = spsPps!!
            // Keyframe already carries SPS/PPS (or not); muxer prepends cached config.
            val firstNalIsSps = src.size >= 5 && (src[4].toInt() and 0x1F) == 7
            if (firstNalIsSps) return src
            val bos = ByteArrayOutputStream(src.size + sp.size)
            bos.write(sp); bos.write(src)
            return bos.toByteArray()
        }
        val bos = ByteArrayOutputStream(src.size + 64)
        if (key) spsPps?.let { bos.write(it) }
        var i = 0
        while (i + 4 <= src.size) {
            val len = CompanionWire.getInt(src, i)
            i += 4
            if (len <= 0 || i + len > src.size) break
            bos.write(0); bos.write(0); bos.write(0); bos.write(1)
            bos.write(src, i, len)
            i += len
        }
        return bos.toByteArray()
    }

    private fun writePes(pid: Int, streamId: Int, payload: ByteArray, ptsUs: Long, keyframe: Boolean, paceIt: Boolean) {
        val delta: Long
        if (firstPtsUs == Long.MIN_VALUE) {
            firstPtsUs = ptsUs
            delta = 0L
        } else {
            delta = maxOf(0L, ptsUs - firstPtsUs)
        }
        if (paceIt) pace(delta)
        val pts90 = delta * 9L / 100L

        // PES header: start code + stream_id + length + '10' flags + PTS only
        val headerLen = 5
        val pesLen = 3 + headerLen + payload.size
        val pes = ByteArray(6 + headerLen + payload.size)
        pes[0] = 0; pes[1] = 0; pes[2] = 1
        pes[3] = streamId.toByte()
        val lenField = if (pesLen > 0xFFFF) 0 else pesLen
        pes[4] = ((lenField ushr 8) and 0xFF).toByte()
        pes[5] = (lenField and 0xFF).toByte()
        pes[6] = 0x80.toByte()
        pes[7] = 0x80.toByte() // PTS only
        pes[8] = headerLen.toByte()
        writePts(pes, 9, pts90, 2)
        System.arraycopy(payload, 0, pes, 14, payload.size)

        val nowMs = delta / 1000L
        if (lastPatPmtMs == Long.MIN_VALUE || nowMs - lastPatPmtMs >= 400L) {
            writePatPmtLocked()
            lastPatPmtMs = nowMs
        }
        var pcr: Long? = null
        if (pid == 0x0100 || !hasVideo) {
            if (lastPcr90 == Long.MIN_VALUE || pts90 - lastPcr90 >= 3600L) {
                pcr = pts90
                lastPcr90 = pts90
            }
        }
        emitUnit(pid, pusi = true, data = pes, rai = keyframe, pcr90 = pcr)
        try { out.flush() } catch (_: Exception) {}
    }

    private fun pace(deltaUs: Long) {
        val now = System.nanoTime()
        if (startWallNs == 0L) {
            startWallNs = now
            return
        }
        val targetMs = deltaUs / 1000L
        val elapsedMs = (now - startWallNs) / 1_000_000L
        val leadMs = 2200L
        val sleepMs = targetMs - elapsedMs - leadMs
        if (sleepMs > 0) {
            try { Thread.sleep(minOf(sleepMs, 1500L)) } catch (_: InterruptedException) {}
        }
    }

    private fun writePts(b: ByteArray, off: Int, pts: Long, prefix: Int) {
        b[off] = (((prefix shl 4) or ((((pts ushr 30) and 0x07).toInt()) shl 1)) or 1).toByte()
        b[off + 1] = ((pts ushr 22) and 0xFF).toByte()
        b[off + 2] = ((((pts ushr 14) and 0xFE).toInt()) or 1).toByte()
        b[off + 3] = ((pts ushr 7) and 0xFF).toByte()
        b[off + 4] = ((((pts shl 1) and 0xFE).toInt()) or 1).toByte()
    }

    private fun buildAdtsHeader(dst: ByteArray, rawLen: Int, asc: ByteArray) {
        val profile = ((asc[0].toInt() ushr 6) and 0x03) // objectType - 1
        val freqIdx = ((asc[0].toInt() ushr 2) and 0x0F)
        val chanCfg = (((asc[0].toInt() and 0x01) shl 2) or ((asc[1].toInt() ushr 6) and 0x03))
        val frameLen = 7 + rawLen
        dst[0] = 0xFF.toByte()
        dst[1] = 0xF1.toByte() // MPEG-4, layer 0, no CRC
        dst[2] = ((profile shl 6) or (freqIdx shl 2) or (chanCfg ushr 2)).toByte()
        dst[3] = (((chanCfg and 0x03) shl 6) or ((frameLen ushr 11) and 0x03)).toByte()
        dst[4] = ((frameLen ushr 3) and 0xFF).toByte()
        dst[5] = (((frameLen and 0x07) shl 5) or 0x1F).toByte()
        dst[6] = 0xFC.toByte()
    }

    private fun writePatPmtLocked() {
        // PAT
        val pat = ByteArray(17)
        var p = 0
        pat[p++] = 0x00 // pointer field
        pat[p++] = 0x00 // table id
        pat[p++] = 0xB0.toByte(); pat[p++] = 0x0D
        pat[p++] = 0x00; pat[p++] = 0x01 // transport stream id
        pat[p++] = 0xC1.toByte()
        pat[p++] = 0x00; pat[p++] = 0x00
        pat[p++] = 0x00; pat[p++] = 0x01 // program 1
        pat[p++] = ((0xE000 or 0x1000) ushr 8).toByte(); pat[p++] = 0x00
        putCrc(pat, p, 1, p - 1)
        emitUnit(0x0000, pusi = true, data = pat.copyOf(p + 4), rai = false, pcr90 = null)

        // PMT
        val streams = ArrayList<ByteArray>()
        if (hasVideo) streams.add(byteArrayOf(0x1B, 0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00))
        if (hasAudio) streams.add(byteArrayOf(0x0F, 0xE1.toByte(), 0x01, 0xF0.toByte(), 0x00))
        if (streams.isEmpty()) streams.add(byteArrayOf(0x1B, 0xE1.toByte(), 0x00, 0xF0.toByte(), 0x00))
        val secLen = 9 + 5 * streams.size + 4
        val pmt = ByteArray(1 + 3 + secLen)
        p = 0
        pmt[p++] = 0x00 // pointer field
        pmt[p++] = 0x02 // table id
        pmt[p++] = (0xB0 or ((secLen ushr 8) and 0x0F)).toByte()
        pmt[p++] = (secLen and 0xFF).toByte()
        pmt[p++] = 0x00; pmt[p++] = 0x01
        pmt[p++] = 0xC1.toByte()
        pmt[p++] = 0x00; pmt[p++] = 0x00
        pmt[p++] = 0xE1.toByte(); pmt[p++] = 0x00 // PCR PID 0x100
        pmt[p++] = 0xF0.toByte(); pmt[p++] = 0x00 // program info length 0
        for (s in streams) { System.arraycopy(s, 0, pmt, p, 5); p += 5 }
        putCrc(pmt, p, 1, p - 1)
        emitUnit(0x1000, pusi = true, data = pmt.copyOf(p + 4), rai = false, pcr90 = null)
    }

    private fun putCrc(buf: ByteArray, at: Int, from: Int, len: Int) {
        val crc = crc32Mpeg(buf, from, len)
        buf[at] = (crc ushr 24).toByte()
        buf[at + 1] = (crc ushr 16).toByte()
        buf[at + 2] = (crc ushr 8).toByte()
        buf[at + 3] = crc.toByte()
    }

    /** Packetize one PES/PSI unit into 188-byte TS packets. */
    private fun emitUnit(pid: Int, pusi: Boolean, data: ByteArray, rai: Boolean, pcr90: Long?) {
        var off = 0
        var first = true
        val total = data.size
        while (off < total) {
            val pkt = ByteArray(188)
            pkt[0] = 0x47
            val pusiBit = if (pusi && first) 0x40 else 0
            pkt[1] = (pusiBit or ((pid ushr 8) and 0x1F)).toByte()
            pkt[2] = (pid and 0xFF).toByte()
            val raiFlag = rai && first
            val pcrHere = if (first) pcr90 else null
            var flags = 0
            if (raiFlag) flags = flags or 0x40
            if (pcrHere != null) flags = flags or 0x10
            val remaining = total - off
            val needAfContent = if (pcrHere != null) 7 else if (raiFlag) 1 else 0
            if (needAfContent == 0 && remaining >= 184) {
                pkt[3] = (0x10 or nextCc(pid)).toByte()
                System.arraycopy(data, off, pkt, 4, 184)
                off += 184
            } else {
                val take = minOf(remaining, 183 - needAfContent)
                val afLen = 183 - take
                pkt[3] = (0x30 or nextCc(pid)).toByte()
                pkt[4] = afLen.toByte()
                if (afLen > 0) {
                    pkt[5] = flags.toByte()
                    var p = 6
                    if (pcrHere != null) {
                        writePcr(pkt, p, pcrHere)
                        p += 6
                    }
                    val afEnd = 5 + afLen
                    while (p < afEnd) { pkt[p] = 0xFF.toByte(); p++ }
                }
                System.arraycopy(data, off, pkt, 5 + afLen, take)
                off += take
            }
            first = false
            try { out.write(pkt) } catch (e: Exception) { throw e }
        }
        if (total == 0) {
            // should not happen; keep TS flowing with an empty payload packet
        }
    }

    private fun writePcr(pkt: ByteArray, at: Int, pcr90: Long) {
        val base = pcr90 and 0x1FFFFFFFFL
        pkt[at] = ((base ushr 25) and 0xFF).toByte()
        pkt[at + 1] = ((base ushr 17) and 0xFF).toByte()
        pkt[at + 2] = ((base ushr 9) and 0xFF).toByte()
        pkt[at + 3] = ((base ushr 1) and 0xFF).toByte()
        pkt[at + 4] = (((base and 0x01).toInt() shl 7) or 0x7E or 0).toByte()
        pkt[at + 5] = 0
    }

    private fun nextCc(pid: Int): Int {
        val i = pid and 0x1FFF
        val v = cc[i]
        cc[i] = (v + 1) and 0x0F
        return v
    }

    private fun crc32Mpeg(data: ByteArray, off: Int, len: Int): Int {
        var crc = -1 // 0xFFFFFFFF
        for (i in off until off + len) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 24)
            for (j in 0 until 8) {
                crc = if ((crc and Int.MIN_VALUE) != 0) (crc shl 1) xor 0x04C11DB7 else (crc shl 1)
            }
        }
        return crc
    }
}
