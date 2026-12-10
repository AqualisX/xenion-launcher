package com.xenoorigin.xenion.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Aqualis's own links. Only these are ever opened on request from the game. */
object Links {
    const val DISCORD = "https://discord.gg/stuVdXYj6"

    /** Opens [url] in the phone's browser or app; says so if nothing can open it. */
    fun open(context: Context, url: String) {
        val ok = runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!ok) Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
    }
}
