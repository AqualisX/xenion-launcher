package com.xenoorigin.xenion.shots

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import com.xenoorigin.xenion.ui.GlassBackdrop
import com.xenoorigin.xenion.ui.Setting
import com.xenoorigin.xenion.ui.SnapshotsHeard
import com.xenoorigin.xenion.ui.Tab
import com.xenoorigin.xenion.ui.TestApps
import com.xenoorigin.xenion.ui.XenionApp
import com.xenoorigin.xenion.ui.skin.GLTextureView
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.SkinSpin
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldRenderer
import com.xenoorigin.xenion.ui.world.WorldShop
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Where the app's time goes, for looking into lag. Skipped unless AQUALIS_LAG is set:
 *   AQUALIS_LAG=1 ./gradlew :app:testDebugUnitTest --tests '*LagCheck*'
 * Prints how many pieces of the page are worked out again in each screen frame, standing still and changing pages.
 */
@OptIn(InternalComposeTracingApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi", shadows = [com.xenoorigin.xenion.gl.PcGles20::class, com.xenoorigin.xenion.gl.PcGlUtils::class])
class LagCheck {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule(order = 0) val heard = SnapshotsHeard()
    @get:Rule(order = 1) val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val counts = LinkedHashMap<String, Int>()
    private var on = false

    /** What the main thread was doing, looked at every half millisecond. */
    private val seen = java.util.Collections.synchronizedList(mutableListOf<List<String>>())
    private fun watch() = Thread.currentThread().let { main -> kotlin.concurrent.thread(isDaemon = true) {
        while (true) { if (on) seen.add(main.stackTrace.map { it.className.substringAfterLast('.') + "." + it.methodName + if ("xenoorigin" in it.className) " xenoorigin:" + it.lineNumber else "" }); Thread.sleep(0, 500_000) }
    } }

    private class Took(val pieces: Int, val ms: Double)

    /** Runs [n] screen frames; returns what each one took. */
    private fun frames(n: Int, everyFrame: () -> Unit = {}): List<Took> = List(n) {
        val before = counts.values.sum(); val t = System.nanoTime()
        seen.clear()
        everyFrame()
        rule.mainClock.advanceTimeByFrame()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val ms = (System.nanoTime() - t) / 1e6
        if (ms > 7 && on) { val all = synchronized(seen) { seen.toList() }; println("LAG   slow frame $it: %.1f ms, looked %d times".format(ms, all.size))
            all.flatMap { st -> st.filter { "xenoorigin" in it || "painterResource" in it || "decode" in it.lowercase() || "Typeface" in it }.distinct() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(26).forEach { println("LAG        %3d %s".format(it.value, it.key)) } }
        Took(counts.values.sum() - before, ms)
    }

    private fun report(name: String, f: List<Took>) {
        val ms = f.map { it.ms }.sorted()
        println("LAG %-22s pieces/frame avg %6.1f max %4d | ms avg %5.2f p90 %5.2f max %6.2f".format(name, f.map { it.pieces }.average(), f.maxOf { it.pieces }, ms.average(), ms[(ms.size * 0.9).toInt()], ms.last()))
        counts.entries.sortedByDescending { it.value }.take(9).forEach { println("LAG      %5d  %s".format(it.value, it.key)) }
        counts.clear()
    }

    @Test fun pages() {
        assumeTrue(System.getenv("AQUALIS_LAG") != null)
        com.xenoorigin.xenion.ui.glassBends = false
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(9_000)
        Composer.setTracer(object : CompositionTracer {
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { if (on && "com.xenoorigin" in info) counts.merge(info.substringAfter("com.xenoorigin.xenion.").substringBefore("("), 1, Int::plus) }
            override fun traceEventEnd() {}
            override fun isTraceInProgress() = on
        })
        watch()
        val order = listOf(Tab.HOME, Tab.GAMES, Tab.MODS, Tab.COSMETICS, Tab.FRIENDS, Tab.NEWS, Tab.SETTINGS, Tab.HOME)
        // once round first, so the second time shows the app warmed up
        for (t in order) { rule.runOnUiThread { vm.tab = t }; frames(70) }
        on = true; counts.clear()
        for (t in order) {
            rule.runOnUiThread { vm.tab = t }
            report("to $t", frames(60))
            frames(90); counts.clear()
            report("on $t", frames(60))
        }
        on = false
    }

    /** What one picture of the 3D world costs: at the size of a phone's screen and smaller, and how much rubbish it leaves. */
    @Test fun world() {
        assumeTrue(System.getenv("AQUALIS_LAG") != null)
        val threads = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val me = Thread.currentThread().id
        val raw = android.graphics.BitmapFactory.Options().apply { inScaled = false }
        fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", raw)
        for ((w, h) in listOf(2400 to 1080, 1680 to 756, 1200 to 540)) {
            assumeTrue(com.xenoorigin.xenion.gl.PcGl.start(w, h))
            val world = WorldRenderer(); val player = SkinRenderer().also { it.backdrop = world; it.yaw = SkinSpin.REST_YAW }
            player.setSkin(res("skin_fenix"))
            val pieces = com.xenoorigin.xenion.ui.skin.WingModel.parse(java.io.File("src/main/res/raw/vampire_wings.txt").readText())
            player.setWings(res("wings_vampire"), pieces, res("gloves_vampire")); player.setGloves(res("gloves_vampire")); player.outline = 0xFFE0303A.toInt()
            world.scene = WorldShop.scene(Island.of("Cherry grove"), Sky.of("Sunset"), false, null, null)
            world.planets = PlanetKind.entries.map { WorldShop.planet(it) }
            world.worlds = PlanetKind.PICKS.take(6).map { WorldShop.smallWorld(it) }
            player.onSurfaceCreated(null, null); player.onSurfaceChanged(null, w, h)
            fun step(ms: Long) { player.onDrawFrame(null); org.lwjgl.opengles.GLES20.glFinish(); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + ms) }
            val places = linkedMapOf("home" to LobbyCamera.HOME, "mods" to LobbyCamera.MODS, "settings" to LobbyCamera.SETTINGS, "planets" to LobbyCamera.fleet(3), "worlds" to com.xenoorigin.xenion.ui.world.Orrery.shot(false))
            for ((name, shot) in places) {
                world.startAt(shot); repeat(24) { step(500) }
                val b0 = threads.getThreadAllocatedBytes(me); val t0 = System.nanoTime(); val n = 12
                repeat(n) { step(33) }
                val ms = (System.nanoTime() - t0) / 1e6 / n; val kb = (threads.getThreadAllocatedBytes(me) - b0) / 1024.0 / n
                println("LAG gl %dx%d %-9s %6.1f ms  %6.1f KB rubbish".format(w, h, name, ms, kb))
            }
        }
    }

    /** What the glass costs each time the world behind it moves: on the main thread (drawing again) and after it (blurring). */
    @Test fun glass() {
        assumeTrue(System.getenv("AQUALIS_LAG") != null)
        com.xenoorigin.xenion.ui.glassBends = false
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(9_000)
        for ((tab, kind) in listOf(Tab.HOME to "Liquid", Tab.SETTINGS to "Liquid", Tab.SETTINGS to "Solid")) {
            rule.runOnUiThread { vm.tab = tab; vm.settings.set(Setting.GlassStyle, kind) }
            repeat(200) { rule.mainClock.advanceTimeByFrame(); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
            rule.runOnUiThread {
                val v = rule.activity.window.decorView
                fun gl(x: android.view.View): GLTextureView? { if (x is GLTextureView) return x; if (x is android.view.ViewGroup) for (i in 0 until x.childCount) gl(x.getChildAt(i))?.let { return it }; return null }
                val world = gl(v)!!
                // a picture stands in for the 3D world, which Robolectric can't show
                val seen = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/hero_demo.jpg")
                world.visibility = android.view.View.INVISIBLE
                val holder = world.parent as android.view.View
                holder.foreground = android.graphics.drawable.BitmapDrawable(rule.activity.resources, seen)
                val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 3)
                val node = android.graphics.RenderNode("lag").apply { setPosition(0, 0, v.width, v.height) }
                val r = android.graphics.HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node) }
                var draw = 0L; var blur = 0L; val n = 12
                for (i in 0 until n + 4) {
                    val t0 = System.nanoTime()
                    holder.invalidate(); world.onFrame?.invoke(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
                    v.draw(node.beginRecording()); node.endRecording()
                    val t1 = System.nanoTime()
                    r.createRenderRequest().setWaitForPresent(true).syncAndDraw(); reader.acquireNextImage()?.close()
                    val t2 = System.nanoTime()
                    if (i >= 4) { draw += t1 - t0; blur += t2 - t1 }
                }
                println("LAG glass %-9s %-7s main thread %5.2f ms, blurring %6.1f ms".format(tab, kind, draw / 1e6 / n, blur / 1e6 / n))
                r.destroy(); reader.close()
            }
        }
    }
}
