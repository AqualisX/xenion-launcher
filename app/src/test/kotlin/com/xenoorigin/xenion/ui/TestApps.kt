package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper

/**
 * The app's brain as tests start it. Every one is stopped when its test ends, and its work on files has come to an
 * end by then: otherwise it goes on in the next test, among files that are being deleted and made anew.
 * Use with `@get:Rule(order = -1) val apps = TestApps()`.
 */
class TestApps : ExternalResource() {
    private val open = mutableListOf<LauncherViewModel>()
    /** Pages hear of what the app changes, whichever tests ran before. */
    private val heard = SnapshotsHeard()

    fun start(): LauncherViewModel = LauncherViewModel(RuntimeEnvironment.getApplication() as Application).also { open += it }

    fun stop() {
        for (vm in open) {
            val job = vm.viewModelScope.coroutineContext.job
            vm.viewModelScope.cancel()
            for (i in 0 until 400) { ShadowLooper.idleMainLooper(); if (job.isCompleted) break; Thread.sleep(5) }
        }
        open.clear()
    }

    override fun before() = heard.before()
    override fun after() { stop(); heard.after() }
}
