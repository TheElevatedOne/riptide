package red.elevated.riptide.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import red.elevated.riptide.MainActivity
import red.elevated.riptide.R
import red.elevated.riptide.log.Journal

/**
 * A foreground service that does nothing. HyperOS freezes an app that has no visible window and no foreground
 * service, and a frozen accessibility service gets no touches. Its notification is silent and can be hidden.
 */
class KeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.keepalive_channel), NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
                description = getString(R.string.keepalive_channel_description)
            },
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.keepalive_title))
            .setContentText(getString(R.string.keepalive_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID, notification)
            }
            started = true
        } catch (e: RuntimeException) {
            Journal.add("keep-alive: the system refused the foreground service", e)
            started = false
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        started = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "keepalive"
        private const val ID = 1

        @Volatile
        var started = false
            private set

        fun start(context: Context) {
            if (started) return
            runCatching { context.startForegroundService(Intent(context, KeepAliveService::class.java)) }
                .onFailure { Journal.add("keep-alive: could not start", it) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, KeepAliveService::class.java)) }
            started = false
        }
    }
}
