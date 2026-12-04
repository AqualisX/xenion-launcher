package com.xenoorigin.xenion.core

/** ประตูเข้า Rust core (JNI) */
object XenionCore {
    init { System.loadLibrary("xenion_core") }

    external fun coreVersion(): String

    /** คืน "OK:<path>" หรือ "ERR:<ข้อความไทย>" ความคืบหน้าเขียนลง statusFile */
    external fun ensureJre(major: Int, dest: String, freeMb: Long, statusFile: String): String

    /** versionId = "latest" หรือ id เช่น "1.21.1"; คืน "OK:<id>:<javaMajor>" หรือ "ERR:<ข้อความไทย>" */
    external fun downloadGame(versionId: String, gameDir: String, freeMb: Long, statusFile: String): String

    /** ติดตั้ง Fabric ให้เวอร์ชัน vanilla ที่มีอยู่แล้ว; คืน "OK:<fabric id>" หรือ "ERR:<ข้อความ>" */
    external fun installFabric(gameVersion: String, gameDir: String, freeMb: Long, statusFile: String): String

    /** ข้อความไทยอธิบายสาเหตุที่เกมจบ; exitCode = Int.MIN_VALUE เมื่อไม่มีรหัส (process หายไป) */
    external fun exitMessage(logTail: String, exitCode: Int): String

    /** รายชื่อเวอร์ชัน: บรรทัดละ "id\ttype" หรือ "ERR:<ข้อความ>" */
    external fun listVersions(): String

    // ---- บัญชี Microsoft (คำตอบเป็นข้อความ ดูรูปแบบใน jni_bridge.rs) ----
    external fun msStart(clientId: String): String
    external fun msPoll(clientId: String, deviceCode: String): String
    external fun msLogin(accessToken: String): String
    external fun msRefresh(clientId: String, refreshToken: String): String
}
