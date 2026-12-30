package com.xenoorigin.xenion.engine

/**
 * Where the game is in its start-up, read from its own log lines, for the loading scene shown from
 * Launch until you can play. The Fenix mod in the game says how far it is and when it is ready; a game
 * without it is left to its own loading screen as soon as that is up.
 */
object BootStages {
    val LABELS = listOf("Starting Java", "Loading mods", "Starting Minecraft", "Opening the game", "Loading the game", "Entering the world")
    /** The game loads its pictures and sounds; the Fenix mod says how much is done. */
    const val RESOURCES = 4
    const val WORLD = 5
    const val DONE = 6

    /** Where each stage starts on the line that fills up; the last is the end. */
    private val MARKS = floatArrayOf(0.06f, 0.15f, 0.34f, 0.42f, 0.48f, 0.84f, 1f)

    /** A stage, and how much of it is done (0..1) where that is known. */
    data class Step(val stage: Int, val part: Float = 0f) : Comparable<Step> {
        override fun compareTo(other: Step) = compareValuesBy(this, other, { it.stage }, { it.part })
    }

    /** How full the line is at [part] of [stage]. */
    fun mark(stage: Int, part: Float): Float {
        val s = stage.coerceIn(0, DONE)
        return if (s == DONE) 1f else MARKS[s] + (MARKS[s + 1] - MARKS[s]) * part.coerceIn(0f, 1f)
    }

    private const val FENIX = "[Fenix Client] "

    /**
     * Reads the game's log as it arrives. The engine hands it over in raw pieces that can cut a line in two,
     * so the unfinished end of each piece is kept and read again with the next one.
     */
    class Reader {
        private var tail = ""
        /** The Fenix mod in this game tells us when it is ready. */
        private var follows = false

        /** The furthest step started in this piece, or null. */
        @Synchronized fun feed(chunk: String): Step? {
            val text = tail + chunk
            val cut = text.lastIndexOf('\n')
            tail = (if (cut < 0) text else text.substring(cut + 1)).takeLast(200)
            return text.lineSequence().mapNotNull(::step).maxOrNull()
        }

        /** The step this log line starts, or null when it says nothing about start-up. */
        private fun step(line: String): Step? = when {
            "[CHAT]" in line -> null
            FENIX in line -> fenix(line.substringAfter(FENIX).trim())
            "Reloading ResourceManager" in line -> Step(if (follows) RESOURCES else DONE)
            "Backend library:" in line -> Step(3)
            "Setting user:" in line -> Step(2)
            "Loading Minecraft" in line && "Fabric Loader" in line -> Step(1)
            else -> null
        }

        private fun fenix(says: String): Step? = when {
            says == "follow" -> { follows = true; null }
            says == "joining" -> Step(WORLD)
            says == "ready" -> Step(DONE)
            says.startsWith("loading ") -> says.removePrefix("loading ").toIntOrNull()?.let { Step(RESOURCES, it / 100f) }
            else -> null
        }
    }
}
