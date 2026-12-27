package com.jiom3u.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.ProgramReminder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ProgramReminderManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _reminders = MutableStateFlow(loadAndPrune())
    val reminders: StateFlow<List<ProgramReminder>> = _reminders.asStateFlow()

    init {
        ensureNotificationChannel(context)
    }

    fun getReminder(channelId: String, startMs: Long): ProgramReminder? {
        val id = buildReminderId(channelId, startMs)
        return _reminders.value.firstOrNull { it.id == id }
    }

    fun getById(id: String): ProgramReminder? {
        val all = readRaw()
        return all.firstOrNull { it.id == id }
    }

    fun scheduleReminder(
        channel: Channel,
        program: EpgProgram,
        leadMinutes: Int = 5,
        nowMs: Long = System.currentTimeMillis()
    ): Result<ProgramReminder> = runCatching {
        if (!hasNotificationPermission(context)) {
            error(NOTIFICATION_PERMISSION_ERROR)
        }
        if (program.endMs <= nowMs) {
            error("This show has already ended")
        }
        val triggerMs = computeTriggerMs(program.startMs, leadMinutes, nowMs)
            ?: error("Show has already started")
        val id = buildReminderId(channel.id, program.startMs)
        val reminder = ProgramReminder(
            id = id,
            channelId = channel.id,
            channelName = channel.name,
            programTitle = program.title,
            startMs = program.startMs,
            endMs = program.endMs,
            leadMinutes = leadMinutes
        )

        val updated = (_reminders.value.filterNot { it.id == id } + reminder)
            .sortedBy { it.startMs }
        persist(updated)
        _reminders.value = updated
        scheduleAlarm(reminder, triggerMs)
        AppLogger.info("Reminder", "Scheduled '${reminder.programTitle}' on '${reminder.channelName}' (lead=${leadMinutes}m)")
        reminder
    }

    fun cancelReminder(id: String) {
        cancelAlarm(id)
        val updated = _reminders.value.filterNot { it.id == id }
        persist(updated)
        _reminders.value = updated
        AppLogger.info("Reminder", "Cancelled reminder id=$id")
    }

    fun cancelForProgram(channelId: String, startMs: Long) {
        cancelReminder(buildReminderId(channelId, startMs))
    }

    fun clearAll() {
        _reminders.value.forEach { cancelAlarm(it.id) }
        persist(emptyList())
        _reminders.value = emptyList()
        AppLogger.info("Reminder", "Cleared all reminders")
    }

    fun consumeFiredReminder(id: String) {
        val current = readRaw()
        val updated = pruneExpired(current.filterNot { it.id == id }, System.currentTimeMillis())
        persist(updated)
        _reminders.value = updated
    }

    fun rescheduleAllAfterBoot(nowMs: Long = System.currentTimeMillis()) {
        val active = pruneExpired(readRaw(), nowMs)
        persist(active)
        _reminders.value = active
        active.forEach { r ->
            val triggerMs = computeTriggerMs(r.startMs, r.leadMinutes, nowMs)
            if (triggerMs != null) {
                scheduleAlarm(r, triggerMs)
            }
        }
        AppLogger.info("Reminder", "Rescheduled ${active.size} reminders after boot")
    }

    fun restoreReminders(
        incoming: List<ProgramReminder>,
        replaceExisting: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (replaceExisting) {
            _reminders.value.forEach { cancelAlarm(it.id) }
        }
        val base = if (replaceExisting) emptyList() else readRaw()
        val mergedById = LinkedHashMap<String, ProgramReminder>()
        base.forEach { mergedById[it.id] = it }
        incoming.forEach { mergedById[it.id] = it }
        val active = pruneExpired(mergedById.values.toList(), nowMs)
        persist(active)
        _reminders.value = active
        var scheduled = 0
        if (hasNotificationPermission(context)) {
            active.forEach { r ->
                val triggerMs = computeTriggerMs(r.startMs, r.leadMinutes, nowMs)
                if (triggerMs != null) {
                    scheduleAlarm(r, triggerMs)
                    scheduled++
                }
            }
        }
        AppLogger.info("Reminder", "Restored ${active.size} reminders (scheduled=$scheduled, replace=$replaceExisting)")
        return active.size
    }

    private fun scheduleAlarm(reminder: ProgramReminder, triggerMs: Long) {
        val intent = Intent(context, ProgramReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(reminder.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }

    private fun cancelAlarm(id: String) {
        val intent = Intent(context, ProgramReminderReceiver::class.java).apply {
            action = ACTION_SHOW_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(id),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun loadAndPrune(): List<ProgramReminder> {
        val pruned = pruneExpired(readRaw(), System.currentTimeMillis())
        persist(pruned)
        return pruned
    }

    private fun readRaw(): List<ProgramReminder> {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ProgramReminder>>(raw) }.getOrDefault(emptyList())
    }

    private fun persist(list: List<ProgramReminder>) {
        prefs.edit().putString(KEY_REMINDERS, json.encodeToString(list)).apply()
    }

    companion object {
        private const val PREFS_NAME = "jiom3u_reminders"
        private const val KEY_REMINDERS = "scheduled_reminders_json"

        const val CHANNEL_ID = "program_reminders"
        const val ACTION_SHOW_REMINDER = "com.jiom3u.app.action.SHOW_PROGRAM_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_CHANNEL_ID = "extra_reminder_channel_id"
        const val NOTIFICATION_PERMISSION_ERROR =
            "Notifications are disabled. Allow notifications in App Settings to receive program reminders."

        fun hasNotificationPermission(context: Context): Boolean {
            if (!androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
            return true
        }

        fun openAppNotificationSettings(context: Context) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                }
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }

        fun buildReminderId(channelId: String, startMs: Long): String = "${channelId}_${startMs}"

        fun requestCodeFor(id: String): Int = id.hashCode() and 0x7FFFFFFF

        /**
         * Computes when the reminder alarm should fire.
         * Returns `startMs - leadMinutes` when still in the future, falls back to `nowMs + 2s`
         * if the show starts within the lead window, or `null` if the show has already started.
         */
        fun computeTriggerMs(startMs: Long, leadMinutes: Int, nowMs: Long): Long? {
            if (startMs <= nowMs) return null
            val target = startMs - leadMinutes.coerceAtLeast(0) * 60_000L
            return if (target > nowMs) target else nowMs + 2_000L
        }

        fun pruneExpired(list: List<ProgramReminder>, nowMs: Long): List<ProgramReminder> =
            list.filter { it.endMs > nowMs }.sortedBy { it.startMs }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Program Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts before your reminded TV shows start"
                    enableVibration(true)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }
}
