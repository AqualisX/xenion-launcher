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

    /** The app asset with Aqualis Client for this game version, or null while it isn't ready for that version. */
    fun assetFor(gameVersion: String): String? = when (gameVersion) {
        "1.21.11" -> FILE
        // 26.3 has its own build; 26.3 itself only shows in Versions with test versions on
        "26.3" -> "xenion-client-26.3.jar"
        else -> null
    }

    /** Puts the right Aqualis Client into [dataDir]/mods for [gameVersion]; false when there is none for that version. */
    fun sync(ctx: Context, dataDir: File, gameVersion: String): Boolean = runCatching {
        val bytes = assetFor(gameVersion)?.let { a -> ctx.assets.open(a).use { it.readBytes() } }
        syncBytes(bytes, File(dataDir, "mods"))
    }.getOrDefault(false)

    /**
     * Testable core: writes [bytes] as mods/xenion-client.jar (or .jar.disabled if the player turned it off).
     * Null bytes = no build for this version: any copy is removed, so the game starts without it.
     */
    fun syncBytes(bytes: ByteArray?, modsDir: File): Boolean {
        if (bytes == null) {
            File(modsDir, FILE).delete(); File(modsDir, "$FILE.disabled").delete()
            return false
        }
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
