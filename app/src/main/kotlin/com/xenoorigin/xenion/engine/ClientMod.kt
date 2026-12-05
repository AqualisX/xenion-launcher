package com.xenoorigin.xenion.engine

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * Xenion Client: Xenion's own Fabric mod (HUD and in-game options), shipped inside the app.
 * Before a Fabric version starts it is copied into mods/ (or updated there). When the player
 * turned it off in the Mods tab it stays off: only the disabled copy is updated.
 */
object ClientMod {
    const val FILE = "xenion-client.jar"

    fun sync(ctx: Context, gameDir: File): Boolean = runCatching {
        val bytes = ctx.assets.open(FILE).use { it.readBytes() }
        syncBytes(bytes, File(gameDir, "mods"))
    }.getOrDefault(false)

    /** Testable core: writes [bytes] as mods/xenion-client.jar (or .jar.disabled if the player turned it off). */
    fun syncBytes(bytes: ByteArray, modsDir: File): Boolean {
        modsDir.mkdirs()
        val off = File(modsDir, "$FILE.disabled")
        val target = if (off.isFile) off else File(modsDir, FILE)
        if (target.isFile && sha(target.readBytes()) == sha(bytes)) return true
        val tmp = File(modsDir, "$FILE.part")
        tmp.writeBytes(bytes)
        if (target.exists()) target.delete()
        return tmp.renameTo(target)
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
