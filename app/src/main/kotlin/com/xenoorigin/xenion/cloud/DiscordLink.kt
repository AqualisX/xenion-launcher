package com.xenoorigin.xenion.cloud

import java.io.File

/**
 * Your Fenix ID and your Discord account: the app gets a code, you give it to the bot in our Discord, and the
 * bot's server links the two. The app only ever learns whether they are linked, not to which account.
 */
object DiscordLink {
    private val CODE = Regex("[A-HJ-NP-Z2-9]{8}")

    /** null: no network, or not signed in. */
    fun linked(filesDir: File): Boolean? = when (Cloud.rpc(filesDir, "me_discord", "{}")?.trim()) { "true" -> true; "false" -> false; else -> null }

    /** A new code, good for 10 minutes; null when there is none to be had now. */
    fun code(filesDir: File): String? = Cloud.rpc(filesDir, "me_discord_code", "{}")?.trim()?.trim('"')?.takeIf { CODE.matches(it) }

    /** True once nothing is linked any more. */
    fun unlink(filesDir: File): Boolean = Cloud.rpc(filesDir, "me_discord_unlink", "{}")?.trim() in setOf("true", "false")
}
