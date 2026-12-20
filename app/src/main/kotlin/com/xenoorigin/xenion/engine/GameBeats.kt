package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import java.io.File
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Chips
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.Divider
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import net.kdt.pojavlaunch.MainActivity as EngineActivity
import net.kdt.pojavlaunch.R as EngineR
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.prefs.LauncherPreferences

/** นับเวลาเล่น (เมื่อผู้เล่นเปิด Play recap): ทุก 20 วิที่หน้าเกมอยู่บนจอ บวกเข้า playstats.txt (Launcher อ่านไปโชว์ที่หน้า Home) */
internal object PlayTimer {
    private const val EVERY_MS = 20_000L

    fun start(activity: Activity, version: String?) {
        val file = com.xenoorigin.xenion.ui.PlayStats.file(activity.filesDir)
        // ผู้เล่นไม่ได้ยอมให้นับเวลาเล่น: จดแค่ว่าเล่นเวอร์ชันไหนล่าสุด (ใช้เรียง Last Played) ไม่นับเวลา
        val countTime = activity.getSharedPreferences("xenion", 0).getString("play_recap", null) == "true"
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        io.execute { runCatching { com.xenoorigin.xenion.ui.PlayStats.addTick(file, 0, System.currentTimeMillis(), version, newSession = countTime) } }
        var last = android.os.SystemClock.elapsedRealtime()
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) { io.shutdown(); return }
                val now = android.os.SystemClock.elapsedRealtime()
                val dt = (now - last) / 1000; last = now
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen && dt in 1..120 && countTime) io.execute {
                    runCatching { com.xenoorigin.xenion.ui.PlayStats.addTick(file, dt, System.currentTimeMillis(), version) }
                }
                main.postDelayed(this, EVERY_MS)
            }
        }, EVERY_MS)
    }
}

/**
 * Aqua Coins: while the game is on screen, tells the server about every 5 minutes (it pays by its own
 * clock, see AquaCoins). Only once the player has a wallet (opened the Shop); sends just the wallet secret.
 */
internal object CoinBeat {
    fun start(activity: Activity) {
        val dir = activity.filesDir
        if (!AquaCoins.configured || !AquaCoins.hasWallet(dir)) return
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        io.execute { AquaCoins.beat(dir)?.let { (b, e) -> EngineLog.line("Aqua Coins: $b (today +$e)") } }
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) { io.shutdown(); return }
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen) io.execute { AquaCoins.beat(dir)?.let { (b, e) -> EngineLog.line("Aqua Coins: $b (today +$e)") } }
                main.postDelayed(this, AquaCoins.BEAT_MS)
            }
        }, AquaCoins.BEAT_MS)
    }
}

/**
 * Friends (signed in to an Aqualis account only): while the game is on screen, tells the server every
 * minute that you're playing, which version, and where ("Singleplayer", a server's host name, or "A
 * private server": the address the game reports is turned into that on the phone, so no IP is sent),
 * unless you turned that off in your profile. Also checks your friends and has the game show a small
 * "Kim is online" note when one comes online (once per friend every 10 minutes).
 */
internal object FriendBeat {
    private const val EVERY_MS = 60_000L

    fun start(activity: Activity, version: String?, token: String) {
        if (!com.xenoorigin.xenion.cloud.Cloud.enabled) return
        val dir = activity.filesDir
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val gate = com.xenoorigin.xenion.cloud.Friends.ToastGate()
        var where: String? = null
        var known: Set<String>? = null
        FpsListener.onWhere = { packet -> com.xenoorigin.xenion.cloud.Friends.parseWhere(packet, token)?.let { where = it } }
        fun tick() = io.execute {
            runCatching {
                if (com.xenoorigin.xenion.cloud.Cloud.current(dir) == null) return@runCatching
                com.xenoorigin.xenion.cloud.Friends.beat(dir, version, com.xenoorigin.xenion.cloud.ActivityText.server(where))
                val list = com.xenoorigin.xenion.cloud.Friends.list(dir) ?: return@runCatching
                val before = known
                known = list.filter { it.state == "friend" && it.online }.map { it.id }.toSet()
                // the first look only learns who is on already; after that, newcomers get a note in the game
                if (before != null && token.isNotEmpty()) com.xenoorigin.xenion.cloud.Friends.newlyOnline(before, list)
                    .filter { com.xenoorigin.xenion.cloud.Profiles.validName(it) && gate.allow(it, System.currentTimeMillis()) }
                    .take(3).forEach { ClientTools.send("$token friend $it") }
            }
        }
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) {
                    io.execute { runCatching { com.xenoorigin.xenion.cloud.Friends.leave(dir) } }
                    io.shutdown(); FpsListener.onWhere = null
                    return
                }
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen) tick()
                main.postDelayed(this, EVERY_MS)
            }
        }, 8_000) // after the game has said where it is
    }
}
