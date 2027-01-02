package com.xenoorigin.xenion.engine

/** Java arguments Fenix itself adds for some game versions. */
object JavaFlags {
    /**
     * Minecraft 26.4 checks its shaders with SPIRV-Tools through LWJGL, which wants every function of the library
     * to be there before it calls one. Our Android libshaderc has the ones the game calls but not the fuzzer,
     * reducer and version ones, so this turns that up-front check off.
     */
    private const val PARTIAL_LIBRARIES = "-Dorg.lwjgl.util.NoFunctionChecks=true"

    /** Java 25's smaller objects (JEP 519): the same game in less memory. A Java without it starts all the same. */
    private const val SMALL_OBJECTS = "UseCompactObjectHeaders"

    /** The profile's Java arguments for [gameVersion] ("26.4.1"), keeping the player's [own]; null to leave it to the engine. */
    fun forGame(gameVersion: String, own: String?): String? {
        val parts = gameVersion.split('.').map { it.toIntOrNull() ?: 0 }
        val major = parts.getOrElse(0) { 0 }
        if (major < 26) return null
        val mine = own.orEmpty().trim()
        return listOfNotNull(
            mine.ifEmpty { null },
            "-XX:+IgnoreUnrecognizedVMOptions -XX:+$SMALL_OBJECTS".takeIf { SMALL_OBJECTS !in mine },
            PARTIAL_LIBRARIES.takeIf { major > 26 || parts.getOrElse(1) { 0 } >= 4 },
        ).joinToString(" ")
    }
}
