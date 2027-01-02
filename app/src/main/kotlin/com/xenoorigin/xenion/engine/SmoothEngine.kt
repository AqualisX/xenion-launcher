package com.xenoorigin.xenion.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import java.io.File

/**
 * Which of the game's threads Android should run first. They all start equal, so on a phone with two fast cores the one that
 * draws the picture waits for the ones that build chunks, compile Java and read files.
 */
object ThreadPlan {
    /** By the start of the thread's name (Linux keeps 15 letters of it). Lower goes first; from 10 on Android uses the slow cores only. */
    private val PLAN = listOf(
        "Render thread" to -8, "GC Thread" to -8, "VM Thread" to -8,
        "Worker-Main" to 2, "Chunk Render" to 2, "C1 Compiler" to 2, "C2 Compiler" to 2,
        "IO-Worker" to 5, "Download-" to 5,
    )

    fun nice(name: String): Int? = PLAN.firstOrNull { name.startsWith(it.first) }?.second
}

/** FPS Boost's softer picture, in % of the screen's own sharpness. */
object Softer {
    private const val LEAST = 35
    fun percent(own: Int, steps: Int): Int = if (steps <= 0) own else maxOf(own * (100 - 12 * steps) / 100, minOf(own, LEAST))
}

/** Runs beside the game: keeps its threads in order, and tells FPS Boost when the phone is short of memory. */
internal class SmoothEngine(context: Context, private val token: () -> String) {
    private val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val done = HashMap<Int, Int>()
    private var told = false
    @Volatile private var over = false

    fun start() {
        Thread({
            while (!over) {
                runCatching { order() }; runCatching { memory() }
                Thread.sleep(5_000)
            }
        }, "fenix-smooth").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    fun stop() { over = true }

    private fun order() {
        val here = File("/proc/self/task").list()?.mapNotNull { it.toIntOrNull() } ?: return
        done.keys.retainAll(here.toSet())
        for (tid in here) {
            val to = runCatching { File("/proc/self/task/$tid/comm").readText().trim() }.getOrNull()?.let(ThreadPlan::nice) ?: continue
            if (done[tid] == to) continue
            if (runCatching { Process.setThreadPriority(tid, to) }.isSuccess) done[tid] = to
        }
        if (!told && done.containsValue(-8) && done.containsValue(2)) { told = true; EngineLog.line("drawing goes first: ${done.size} threads in order") }
    }

    /** Android starts closing apps at [ActivityManager.MemoryInfo.threshold]; the game would be next. */
    private fun memory() {
        val m = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        val t = token()
        if (t.isNotEmpty() && (m.lowMemory || m.availMem < m.threshold * 5 / 4)) ClientTools.send("$t tight 1")
    }
}
