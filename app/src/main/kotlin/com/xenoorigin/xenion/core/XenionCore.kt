package com.xenoorigin.xenion.core

/** ประตูเข้า Rust core (JNI) */
object XenionCore {
    init { System.loadLibrary("xenion_core") }

    external fun coreVersion(): String

    /** คืน "OK:<path>" หรือ "ERR:<ข้อความไทย>" ความคืบหน้าเขียนลง statusFile */
    external fun ensureJre(major: Int, dest: String, freeMb: Long, statusFile: String): String
}
