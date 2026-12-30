package com.xenoorigin.xenion.ui

import android.app.Application
import com.xenoorigin.xenion.quick.ServerList
import com.xenoorigin.xenion.quick.ServerStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/** No more than 8 servers are asked at once, even when a round is cut short and a new one starts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PingGateTest {
    @get:Rule(order = -1) val apps = TestApps()
    @Test fun a_new_round_waits_for_the_old_rounds_pings() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = apps.start()
        vm.dataDir.deleteRecursively()
        repeat(12) { ServerList.add(vm.dataDir, "S$it", "s$it.example.net") }
        vm.refreshPlaces()
        val now = AtomicInteger(); val most = AtomicInteger()
        val release = CountDownLatch(1)
        vm.pinger = {
            most.accumulateAndGet(now.incrementAndGet(), ::maxOf)
            release.await(); now.decrementAndGet()
            ServerStatus(emptyList(), null, null, null, null, 1)
        }
        val first = launch(Dispatchers.Default) { vm.refreshPings() }
        while (now.get() < LauncherViewModel.MAX_PINGS) Thread.sleep(10)
        first.cancel()
        val second = launch(Dispatchers.Default) { vm.refreshPings() }
        Thread.sleep(300)
        release.countDown()
        second.join()
        assertTrue("at most ${LauncherViewModel.MAX_PINGS} at once, saw ${most.get()}", most.get() <= LauncherViewModel.MAX_PINGS)
    }
}
