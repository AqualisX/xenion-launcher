package com.xenoorigin.xenion.ui

import java.io.File

/** Puts what an installed version leaves on the phone in place (no real game), for tests. */
object FakeGame {
    fun java(major: Int) {
        val d = File(net.kdt.pojavlaunch.Tools.MULTIRT_HOME, "External-$major").apply { mkdirs() }
        File(d, "release").writeText("JAVA_VERSION=\"$major.0.4\"\nOS_ARCH=\"aarch64\"\n")
    }

    /** [v] downloaded, with Fabric on top unless [fabric] is false. */
    fun install(gameDir: File, v: GameVersion, fabric: Boolean = true) {
        java(v.java)
        fun put(id: String, json: String) {
            File(gameDir, "versions/$id").mkdirs()
            File(gameDir, "versions/$id/$id.json").writeText(json); File(gameDir, "versions/$id/$id.jar").writeText("x")
            InstalledVersions.markInstalled(gameDir, id, v.java)
        }
        put(v.id, """{"id":"${v.id}"}""")
        if (fabric) "fabric-loader-0.20.1-${v.id}".let { put(it, """{"id":"$it","inheritsFrom":"${v.id}"}""") }
    }
}
