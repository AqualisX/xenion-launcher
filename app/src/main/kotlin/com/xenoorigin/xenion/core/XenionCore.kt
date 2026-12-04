package com.xenoorigin.xenion.core

/** ประตูเข้า Rust core (JNI) */
object XenionCore {
    init { System.loadLibrary("xenion_core") }

    external fun coreVersion(): String

    /** คืน "OK:<path>" หรือ "ERR:<ข้อความไทย>" ความคืบหน้าเขียนลง statusFile */
    external fun ensureJre(major: Int, dest: String, freeMb: Long, statusFile: String): String

    /** versionId = "latest" หรือ id เช่น "1.21.1"; คืน "OK:<id>:<javaMajor>" หรือ "ERR:<ข้อความไทย>" */
    external fun downloadGame(versionId: String, gameDir: String, freeMb: Long, statusFile: String): String

    /** ข้อความไทยอธิบายสาเหตุที่เกมจบ; exitCode = Int.MIN_VALUE เมื่อไม่มีรหัส (process หายไป) */
    external fun exitMessage(logTail: String, exitCode: Int): String

    /** รายชื่อเวอร์ชัน: บรรทัดละ "id\ttype" หรือ "ERR:<ข้อความ>" */
    external fun listVersions(): String
}
