package com.xenoorigin.xenion.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.HandlerThread
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * Music Reactive HUD, the launcher's half: listens to the sound the phone plays (Android's
 * Visualizer on the output mix, so Spotify, YouTube Music and any other app work), turns it into a
 * beat and eight band levels (0..100) and sends them to the game about 20 times a second.
 * Only these numbers leave this class; the sound is never stored or sent anywhere.
 * Needs the microphone permission because Android groups output listening with it.
 */
class MusicBeat(private val context: Context, private val enabled: () -> Boolean, private val send: (String) -> Unit) {
    private val thread = HandlerThread("aqualis-beat").apply { start() }
    private val handler = Handler(thread.looper)
    private var vis: Visualizer? = null
    private val levels = Levels()

    fun start() { handler.post(check) }

    fun stop() { handler.post { release() }; thread.quitSafely() }

    private val check = object : Runnable {
        override fun run() {
            val want = enabled() && granted(context)
            if (want && vis == null) open() else if (!want && vis != null) release()
            handler.postDelayed(this, 1000)
        }
    }

    private fun open() {
        runCatching {
            val v = Visualizer(0)
            v.captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
            val rate = min(Visualizer.getMaxCaptureRate(), 20_000)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) send("beat " + levels.next(fft).joinToString(" "))
                }
            }, rate, false, true)
            v.enabled = true
            vis = v
            EngineLog.line("Music HUD listening")
        }.onFailure { EngineLog.line("Music HUD can't listen: $it") }
    }

    private fun release() {
        vis?.let { runCatching { it.enabled = false; it.release() } }
        vis = null
    }

    /** Beat and bands from one FFT, with a slowly adapting gain so quiet and loud songs both move the bars. */
    class Levels {
        private var gain = 30f
        private var bassAvg = 0f

        /** [fft] as Android gives it: r0, r(n/2), then (re, im) pairs. Returns beat then 8 bands, each 0..100. */
        fun next(fft: ByteArray): IntArray {
            val n = fft.size / 2
            val mags = FloatArray(n)
            mags[0] = kotlin.math.abs(fft[0].toFloat())
            for (k in 1 until n) mags[k] = hypot(fft[2 * k].toFloat(), fft[2 * k + 1].toFloat())
            val out = IntArray(9)
            var lo = 1
            var loudest = 0f
            val db = FloatArray(8)
            for (b in 0 until 8) {
                val hi = max(lo + 1, min(n, (n * Math.pow(2.0, (b - 7).toDouble())).toInt().coerceAtLeast(lo + 1)))
                var sum = 0f
                for (k in lo until hi) sum += mags[k]
                val avg = sum / (hi - lo)
                db[b] = 20f * log10(1f + avg)
                loudest = max(loudest, db[b])
                lo = hi
            }
            gain = if (loudest > gain) loudest else gain * 0.995f + loudest * 0.005f
            gain = gain.coerceAtLeast(12f)
            for (b in 0 until 8) out[b + 1] = (db[b] / gain * 100f).toInt().coerceIn(0, 100)
            val bass = (db[0] + db[1]) / 2f
            bassAvg = bassAvg * 0.92f + bass * 0.08f
            out[0] = (((bass - bassAvg) / (gain * 0.25f)) * 100f).toInt().coerceIn(0, 100)
            return out
        }
    }

    companion object {
        fun granted(context: Context) = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
}
