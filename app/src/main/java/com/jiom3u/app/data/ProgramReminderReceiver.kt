package com.jiom3u.app.data

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jiom3u.app.JioM3UApp
import com.jiom3u.app.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProgramReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val manager = (context.applicationContext as? JioM3UApp)?.programReminderManager
            ?: ProgramReminderManager(context.applicationContext)

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                manager.rescheduleAllAfterBoot()
            }
            ProgramReminderManager.ACTION_SHOW_REMINDER -> {
                val reminderId = intent.getStringExtra(ProgramReminderManager.EXTRA_REMINDER_ID) ?: return
                // Always read reminder details from private app storage rather than trusting Intent extras
                val reminder = manager.getById(reminderId) ?: return
                showNotification(context, reminder.id, reminder.channelId, reminder.channelName, reminder.programTitle, reminder.startMs)
                manager.consumeFiredReminder(reminderId)
            }
        }
    }

    private fun showNotification(
        context: Context,
        reminderId: String,
        channelId: String,
        channelName: String,
        programTitle: String,
        startMs: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        ProgramReminderManager.ensureNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ProgramReminderManager.EXTRA_REMINDER_CHANNEL_ID, channelId)
        }
        val reqCode = ProgramReminderManager.requestCodeFor(reminderId)
        val pendingOpen = PendingIntent.getActivity(
            context,
            reqCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(startMs))
        val minsLeft = ((startMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
        val subtitle = if (minsLeft > 0L) {
            "Starts in $minsLeft min ($timeText) • $channelName"
        } else {
            "Starting now ($timeText) • $channelName"
        }

        val notification = NotificationCompat.Builder(context, ProgramReminderManager.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(programTitle)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .addAction(android.R.drawable.ic_media_play, "Watch Now", pendingOpen)
            .build()

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_BASE_ID + (reqCode % 10_000), notification)
    }

    companion object {
        private const val NOTIFICATION_BASE_ID = 7000
    }
}
