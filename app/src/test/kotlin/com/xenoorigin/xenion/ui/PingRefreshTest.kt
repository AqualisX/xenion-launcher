package com.xenoorigin.xenion.ui

import android.app.Application
import com.xenoorigin.xenion.quick.PingState
import com.xenoorigin.xenion.quick.ServerList
import com.xenoorigin.xenion.quick.ServerStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch

/** The sheet's server pings: a cancelled round must not leave servers stuck on "Checking…", nor outlive the sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PingRefreshTest {
    @get:Rule(order = -1) val apps = TestApps()
    private fun vmWithServers(): LauncherViewModel {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = apps.start()
        vm.dataDir.deleteRecursively()
        ServerList.add(vm.dataDir, "A", "a.example.net")
        ServerList.add(vm.dataDir, "B", "b.example.net")
        vm.refreshPlaces()
        return vm
    }

    private val ok = ServerStatus(emptyList(), 1, 2, null, null, 5)

    @Test fun a_cancelled_round_does_not_leave_servers_checking() = runBlocking {
        val vm = vmWithServers()
        val release = CountDownLatch(1)
        val started = CompletableDeferred<Unit>()
        vm.pinger = { started.complete(Unit); release.await(); ok }
        val first = launch(Dispatchers.Default) { vm.refreshPings() }
        started.await()
        first.cancel()          // the list changed (a server was added): the sheet starts a new round
        vm.pinger = { ok }
        withTimeout(5_000) { vm.refreshPings() }
        release.countDown()
        assertEquals(mapOf("a.example.net" to PingState.Done(ok), "b.example.net" to PingState.Done(ok)), vm.serverInfo)
    }

    @Test fun an_answer_after_the_sheet_closed_is_not_kept() = runBlocking {
        val vm = vmWithServers()
        val release = CountDownLatch(1)
        val started = CompletableDeferred<Unit>()
        vm.pinger = { started.complete(Unit); release.await(); ok }
        val round = launch(Dispatchers.Default) { vm.refreshPings() }
        started.await()
        vm.forgetPings()        // sheet closed while a ping was still out
        release.countDown()
        round.join()
        assertTrue(vm.serverInfo.isEmpty())
    }
}
