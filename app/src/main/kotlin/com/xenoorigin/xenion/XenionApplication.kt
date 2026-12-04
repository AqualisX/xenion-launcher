package com.xenoorigin.xenion

import android.app.Activity
import android.os.Bundle
import com.xenoorigin.xenion.engine.GamePanel
import net.kdt.pojavlaunch.PojavApplication
import net.kdt.pojavlaunch.MainActivity as EngineActivity

/**
 * The engine's application (folders, crash reports) plus Xenion's in-game panel: when the engine's
 * game screen comes up (in the :game process), Xenion lays its own menu over it.
 */
class XenionApplication : PojavApplication() {
    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                if (activity is EngineActivity) runCatching { GamePanel.attach(activity) }
                    .onFailure { android.util.Log.e("Xenion", "in-game panel", it) } // engine's own menu stays usable
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
