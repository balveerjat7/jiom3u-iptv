package com.jiom3u.app.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.jiom3u.app.JioM3UApp
import com.jiom3u.app.MainActivity
import com.jiom3u.app.data.AppLogger

class JioTvServerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = (application as JioM3UApp).jioTvServerManager
        when (intent?.action) {
            ACTION_STOP -> {
                AppLogger.info("JioService", "Stopping JioTV Go service")
                manager.stopEmbeddedProcess()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                AppLogger.info("JioService", "Starting JioTV Go foreground service")
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                manager.startEmbeddedProcess()
            }
        }
        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15 (API 35) limits dataSync foreground services to ~6h per 24h in background.
        // Stop cleanly to avoid ForegroundServiceDidNotStopInTimeException.
        // Do not call super.onTimeout(...) so API 24-34 devices never hit NoSuchMethodError.
        AppLogger.warn("JioService", "Android 15 dataSync timeout reached (startId=$startId, type=$fgsType); stopping cleanly")
        (application as JioM3UApp).jioTvServerManager.stopEmbeddedProcess()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onDestroy() {
        super.onDestroy()
        (application as JioM3UApp).jioTvServerManager.stopEmbeddedProcess()
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, JioTvServerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val port = (application as JioM3UApp).settingsStore.current.jioPort
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("JioTV Go Server Running")
            .setContentText("Local stream proxy active on port $port")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JioTV Go Local Server",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the built-in JioTV Go streaming server running"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.jiom3u.app.action.START_JIO_SERVER"
        const val ACTION_STOP = "com.jiom3u.app.action.STOP_JIO_SERVER"
        private const val CHANNEL_ID = "jiotv_go_server"
        private const val NOTIFICATION_ID = 5001
    }
}
