package com.xenoorigin.xenion.engine

/**
 * Where the game is in its start-up, read from its own log lines, for the boot screen shown over
 * the black wait after Play. [DONE] is when Minecraft starts loading its resources: the Mojang
 * loading screen is on from there, so the boot screen fades away.
 */
object BootStages {
    val LABELS = listOf("Starting Java", "Loading mods", "Starting Minecraft", "Opening the game")
    const val DONE = 4

    /** The stage this log line starts, or null when it says nothing about start-up. */
    fun stageOf(line: String): Int? = when {
        "Reloading ResourceManager" in line -> DONE
        "Backend library:" in line -> 3
        "Setting user:" in line -> 2
        "Loading Minecraft" in line && "Fabric Loader" in line -> 1
        else -> null
    }
}
