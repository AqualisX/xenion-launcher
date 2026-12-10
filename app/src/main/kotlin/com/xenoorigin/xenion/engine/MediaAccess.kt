package com.xenoorigin.xenion.engine

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Exists only so Android lets Aqualis read which song is playing (media sessions) for in-game
 * lyrics. It ignores the notifications themselves.
 */
class MediaAccess : NotificationListenerService() {
    companion object {
        fun component(ctx: Context) = ComponentName(ctx, MediaAccess::class.java)

        fun granted(ctx: Context): Boolean = runCatching {
            ctx.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component(ctx))
        }.getOrDefault(false)

        /** Opens Android's page to allow it. */
        fun ask(ctx: Context) {
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(ctx).flattenToString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(detail) }.onFailure {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }
}
