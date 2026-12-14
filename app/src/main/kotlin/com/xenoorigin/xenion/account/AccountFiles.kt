package com.xenoorigin.xenion.account

import java.io.File

/**
 * The engine needs the player's game token in a small file (accounts/<name>.json) while the game starts.
 * Aqualis writes it fresh before every launch, so once the game is closed the file has no use and is removed.
 */
object AccountFiles {
    fun dir(appDataDir: File) = File(appDataDir, "accounts")

    /** Deletes the account files; returns how many. */
    fun scrub(dir: File): Int = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.count { it.delete() } ?: 0
}
