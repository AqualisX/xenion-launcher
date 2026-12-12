package com.xenoorigin.xenion.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.provider.MediaStore
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.Executors

/**
 * Fight Replay Clip, the launcher's half. The game writes the last seconds of a fight as small
 * RGB pictures to aqualis/replays/fight-*.aqr and says "replay <name>"; this turns each file into
 * an H.264 video in the Gallery (Movies/Aqualis) and deletes the pictures. All on the phone.
 */
object ReplayEncoder {
    private val NAME = Regex("""^fight-\d{8}-\d{6}\.aqr$""")
    private const val MAGIC = 0x41515231 // "AQR1"
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "aqualis-replay").apply { isDaemon = true } }

    /** A name the game sent, checked so nothing outside the replays folder can be asked for. */
    fun validName(name: String) = NAME.matches(name)

    /** Encodes every waiting clip in the game's replays folder, one after another. */
    fun encodeWaiting(context: Context, gameDir: File) {
        val app = context.applicationContext
        worker.execute {
            val dir = File(gameDir, "aqualis/replays")
            val files = dir.listFiles { f -> validName(f.name) }?.sortedBy { it.name } ?: return@execute
            for (f in files) runCatching { encode(app, f) }.onFailure { EngineLog.line("Replay ${f.name} failed: $it") }
        }
    }

    class Clip(val width: Int, val height: Int, val fps: Int, val frames: List<ByteArray>)

    /** Reads a .aqr file: "AQR1", width, height, fps, count, then count RGB pictures. */
    fun read(file: File): Clip? = DataInputStream(FileInputStream(file).buffered(1 shl 16)).use { input ->
        if (input.readInt() != MAGIC) return null
        val w = input.readInt(); val h = input.readInt(); val fps = input.readInt(); val n = input.readInt()
        if (w !in 16..1024 || h !in 16..1024 || fps !in 1..60 || n !in 1..1000) return null
        val frames = List(n) { ByteArray(w * h * 3).also { input.readFully(it) } }
        Clip(w, h, fps, frames)
    }

    /** The video size: twice the picture, rounded down to what every encoder takes (multiples of 16). */
    fun outSize(w: Int, h: Int): Pair<Int, Int> = ((w * 2) / 16 * 16) to ((h * 2) / 16 * 16)

    /**
     * One RGB picture scaled (bilinear) to [ow] × [oh] as I420: the Y plane, then U and V at half size.
     * BT.601 limited range, which is what phones and players expect from H.264.
     */
    fun toI420(rgb: ByteArray, w: Int, h: Int, ow: Int, oh: Int): ByteArray {
        val out = ByteArray(ow * oh * 3 / 2)
        val r = IntArray(ow * oh); val g = IntArray(ow * oh); val b = IntArray(ow * oh)
        val sx = (w - 1).toFloat() / (ow - 1).coerceAtLeast(1); val sy = (h - 1).toFloat() / (oh - 1).coerceAtLeast(1)
        for (y in 0 until oh) {
            val fy = y * sy; val y0 = fy.toInt().coerceAtMost(h - 1); val y1 = (y0 + 1).coerceAtMost(h - 1); val ty = fy - y0
            for (x in 0 until ow) {
                val fx = x * sx; val x0 = fx.toInt().coerceAtMost(w - 1); val x1 = (x0 + 1).coerceAtMost(w - 1); val tx = fx - x0
                val i = y * ow + x
                for (c in 0..2) {
                    val p00 = rgb[(y0 * w + x0) * 3 + c].toInt() and 0xFF; val p01 = rgb[(y0 * w + x1) * 3 + c].toInt() and 0xFF
                    val p10 = rgb[(y1 * w + x0) * 3 + c].toInt() and 0xFF; val p11 = rgb[(y1 * w + x1) * 3 + c].toInt() and 0xFF
                    val v = ((p00 * (1 - tx) + p01 * tx) * (1 - ty) + (p10 * (1 - tx) + p11 * tx) * ty + 0.5f).toInt()
                    when (c) { 0 -> r[i] = v; 1 -> g[i] = v; else -> b[i] = v }
                }
                out[i] = (((66 * r[i] + 129 * g[i] + 25 * b[i] + 128) shr 8) + 16).toByte()
            }
        }
        val uOff = ow * oh; val vOff = uOff + ow * oh / 4
        for (y in 0 until oh / 2) for (x in 0 until ow / 2) {
            var rs = 0; var gs = 0; var bs = 0
            for (dy in 0..1) for (dx in 0..1) { val i = (y * 2 + dy) * ow + x * 2 + dx; rs += r[i]; gs += g[i]; bs += b[i] }
            rs /= 4; gs /= 4; bs /= 4
            out[uOff + y * (ow / 2) + x] = (((-38 * rs - 74 * gs + 112 * bs + 128) shr 8) + 128).toByte()
            out[vOff + y * (ow / 2) + x] = (((112 * rs - 94 * gs - 18 * bs + 128) shr 8) + 128).toByte()
        }
        return out
    }

    private fun encode(context: Context, file: File) {
        val clip = read(file) ?: run { file.delete(); return }
        val (ow, oh) = outSize(clip.width, clip.height)
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.nameWithoutExtension + ".mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Aqualis")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
        var ok = false
        try {
            resolver.openFileDescriptor(uri, "rw")?.use { pfd -> writeMp4(clip, ow, oh, MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)) }
            ok = true
        } finally {
            if (ok) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                file.delete()
                EngineLog.line("Replay saved: ${file.nameWithoutExtension}.mp4")
            } else resolver.delete(uri, null, null)
        }
    }

    private fun writeMp4(clip: Clip, ow: Int, oh: Int, muxer: MediaMuxer) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, ow, oh).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 3_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, clip.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var track = -1
        var started = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var next = 0
            var inputDone = false
            while (true) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val pts = next * 1_000_000L / clip.fps
                        if (next >= clip.frames.size) {
                            codec.queueInputBuffer(inIndex, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val i420 = toI420(clip.frames[next], clip.width, clip.height, ow, oh)
                            val image = codec.getInputImage(inIndex)!!
                            val planes = image.planes
                            copyPlane(i420, 0, ow, oh, planes[0])
                            copyPlane(i420, ow * oh, ow / 2, oh / 2, planes[1])
                            copyPlane(i420, ow * oh + ow * oh / 4, ow / 2, oh / 2, planes[2])
                            codec.queueInputBuffer(inIndex, 0, ow * oh * 3 / 2, pts, 0)
                            next++
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start(); started = true }
                    outIndex >= 0 -> {
                        val buf = codec.getOutputBuffer(outIndex)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                        if (info.size > 0 && started) { buf.position(info.offset); buf.limit(info.offset + info.size); muxer.writeSampleData(track, buf, info) }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }; codec.release()
            runCatching { if (started) muxer.stop() }; muxer.release()
        }
    }

    private fun copyPlane(src: ByteArray, offset: Int, w: Int, h: Int, plane: android.media.Image.Plane) {
        val buf = plane.buffer
        val row = plane.rowStride; val px = plane.pixelStride
        for (y in 0 until h) {
            val base = y * row
            if (px == 1) { buf.position(base); buf.put(src, offset + y * w, w) }
            else for (x in 0 until w) buf.put(base + x * px, src[offset + y * w + x])
        }
    }
}
