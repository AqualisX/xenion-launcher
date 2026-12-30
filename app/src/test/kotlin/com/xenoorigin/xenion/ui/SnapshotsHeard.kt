package com.xenoorigin.xenion.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import org.junit.rules.ExternalResource
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Compose tells pages about changed state through one message on the main thread, posted by an object that lives as
 * long as the process. Robolectric empties that queue between tests, and when the message was in it, no page in the
 * tests after it ever hears of a change again: they wait "to get idle" for a minute and fail. This does the telling
 * for one test, so it doesn't depend on which tests ran before.
 */
class SnapshotsHeard : ExternalResource() {
    private val sent = AtomicBoolean()
    private var watching: ObserverHandle? = null

    public override fun before() {
        val main = Handler(Looper.getMainLooper())
        watching = Snapshot.registerGlobalWriteObserver {
            if (sent.compareAndSet(false, true)) main.post { sent.set(false); Snapshot.sendApplyNotifications() }
        }
    }

    public override fun after() { watching?.dispose() }
}
