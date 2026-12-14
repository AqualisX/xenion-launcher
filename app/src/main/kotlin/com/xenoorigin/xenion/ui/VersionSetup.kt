package com.xenoorigin.xenion.ui

import java.io.File

/** Gets a version's own game folder ready the first time it is played. */
object VersionSetup {
    /**
     * A new version folder starts from the player's settings in the shared .minecraft (key binds, GUI scale…),
     * with the phone's tuning applied on top (numbers only go lower). Returns false when the folder already
     * had its own options.txt, which is then left alone.
     */
    fun seed(dataDir: File, sharedDir: File, tuning: Map<String, String>): Boolean {
        val options = File(dataDir, "options.txt")
        if (options.isFile) return false
        dataDir.mkdirs()
        File(sharedDir, "options.txt").takeIf { it.isFile }?.copyTo(options)
        LowMemory.apply(dataDir, tuning)
        if (!options.isFile) options.writeText("")
        return true
    }
}
