package com.xenoorigin.xenion.ui.pixel

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/**
 * เสียงสังเคราะห์ ไม่มีไฟล์เสียง (§5.3): สร้างคลื่นเป็น PCM ครั้งเดียวแล้วเล่นด้วย AudioTrack
 * ทุกอย่างอยู่ใน runCatching เครื่องที่เล่นเสียงไม่ได้จะเงียบเฉยๆ ไม่พัง
 */
object PixelSfx {
    private const val RATE = 44_100

    /** expRamp จาก a ไป b ในเวลา d วินาที (เหมือน exponentialRampToValueAtTime) */
    private fun ramp(a: Double, b: Double, t: Double, d: Double) = if (t >= d) b else a * exp(ln(b / a) * (t / d))

    /** คลิก: คลื่นสี่เหลี่ยม 520 → 190 Hz ใน 38 ms, ความดัง 0.065 → 0.001 ใน 42 ms, ยาว 45 ms */
    internal fun clickPcm(): ShortArray {
        val n = (RATE * 0.045).toInt()
        var phase = 0.0
        return ShortArray(n) { i ->
            val t = i.toDouble() / RATE
            phase += ramp(520.0, 190.0, t, 0.038) / RATE
            val sq = if ((phase % 1.0) < 0.5) 1.0 else -1.0
            (sq * ramp(0.065, 0.001, t, 0.042) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    /** เสียงพร้อมเล่น: โน้ต E5 → A5 → D6 คลื่นสามเหลี่ยม ห่างกัน 65 ms แต่ละตัวจางใน 160 ms */
    internal fun launchPcm(): ShortArray {
        val notes = doubleArrayOf(659.25, 880.0, 1174.66)
        val n = (RATE * (2 * 0.065 + 0.18)).toInt()
        val out = DoubleArray(n)
        notes.forEachIndexed { k, f ->
            val start = (RATE * k * 0.065).toInt()
            val len = (RATE * 0.18).toInt()
            for (j in 0 until len) {
                if (start + j >= n) break
                val t = j.toDouble() / RATE
                val x = (t * f) % 1.0
                val tri = 4 * abs(x - 0.5) - 1
                out[start + j] += tri * ramp(0.08, 0.001, t, 0.16)
            }
        }
        return ShortArray(n) { (out[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
    }

    private val click by lazy { track(clickPcm()) }
    private val launch by lazy { track(launchPcm()) }

    private fun track(pcm: ShortArray): AudioTrack? = runCatching {
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build().also { it.write(pcm, 0, pcm.size) }
    }.getOrNull()

    private fun play(t: AudioTrack?) = runCatching {
        t ?: return@runCatching
        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
        t.reloadStaticData()
        t.play()
    }

    fun click() { if (PixelFx.sfx) play(click) }
    fun launchReady() { if (PixelFx.sfx) play(launch) }

}
