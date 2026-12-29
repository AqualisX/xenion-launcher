package com.xenoorigin.xenion.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.xenoorigin.xenion.MainActivity
import com.xenoorigin.xenion.R

/**
 * "Run in the background" (Settings > Game): a quiet notification that tells Android to keep Fenix
 * Client going while you're in another app, so a download doesn't stop half way. Close on the
 * notification ends it until the app is opened again. It does no work of its own.
 */
class KeepAlive : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, KeepAlive::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Running in the background", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) },
        )
        val n = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_stat_fenix).setContentTitle("Fenix Client is running")
            .setContentIntent(open).setOngoing(true).setShowWhen(false)
            .addAction(Notification.Action.Builder(null, "Close", stop).build()).build()
        // Android can refuse (for example when it was asked for from the background): then we simply don't stay
        runCatching { startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST) }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    companion object {
        private const val STOP = "stop"
        private const val CHANNEL = "keep_alive"
        private const val ID = 4210

        /** Call while the app is on screen: Android only lets it start from there. */
        fun set(ctx: Context, on: Boolean) {
            val i = Intent(ctx, KeepAlive::class.java)
            runCatching { if (on) ctx.startForegroundService(i) else ctx.stopService(i) }
        }
    }
}
