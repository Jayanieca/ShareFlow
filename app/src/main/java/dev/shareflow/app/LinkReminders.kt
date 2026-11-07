package dev.shareflow.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal object LinkReminders {
    const val CHANNEL_ID = "link_reminders"
    const val OPEN_LINK = "dev.shareflow.app.OPEN_REMINDER"
    const val FIRE_ALARM = "dev.shareflow.app.FIRE_REMINDER"
    private const val NOTIFICATION_ID = 1
    private val lock = Mutex()

    fun hasExactAccess(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun notificationsEnabled(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false

        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    suspend fun sync(context: Context, id: Long): Unit = lock.withLock {
        val database = LinkDatabase.get(context)
        database.withTransaction {
            val link = database.links().findById(id)
            if (link?.reminderAt == null) {
                cancelAlarm(context, id)
                if (link == null) {
                    context.getSystemService(NotificationManager::class.java)
                        .cancel(id.toString(), NOTIFICATION_ID)
                }
            } else {
                scheduleOrNotify(context, database.links(), link, link.reminderAt)
            }
        }
    }

    suspend fun syncAll(context: Context) {
        // Read each row again under the same lock used for individual edits.
        LinkDatabase.get(context).links().withReminders().forEach { sync(context, it.id) }
    }

    private suspend fun scheduleOrNotify(
        context: Context,
        dao: LinkDao,
        link: SavedLink,
        scheduledAt: Long,
    ) {
        if (scheduledAt <= System.currentTimeMillis()) {
            cancelAlarm(context, link.id)
            if (postNotification(context, link)) dao.clearReminder(link.id, scheduledAt)
            return
        }

        val manager = context.getSystemService(AlarmManager::class.java)
        val operation = PendingIntent.getBroadcast(
            context, 0, alarmIntent(context, link.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (hasExactAccess(context)) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAt, operation)
                return
            } catch (_: SecurityException) {
                // Access may have changed between checking and scheduling.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAt, operation)
    }

    private fun cancelAlarm(context: Context, id: Long) {
        val operation = PendingIntent.getBroadcast(
            context, 0, alarmIntent(context, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(operation)
        operation.cancel()
    }

    private fun alarmIntent(context: Context, id: Long) =
        Intent(context, LinkReminderReceiver::class.java)
            .setAction(FIRE_ALARM)
            .setData("shareflow://alarm/$id".toUri())

    fun linkId(intent: Intent): Long? =
        intent.data?.lastPathSegment?.toLongOrNull()?.takeIf { it > 0 }

    @SuppressLint("MissingPermission") // Checked immediately before posting.
    private fun postNotification(context: Context, link: SavedLink): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Link reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
        if (!notificationsEnabled(context)) return false

        val open = Intent(context, MainActivity::class.java)
            .setAction(OPEN_LINK)
            .setData("shareflow://link/${link.id}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle("Revisit ${link.title}")
            .setContentText(link.note.ifBlank { "Tap to open this saved link in ShareFlow." })
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify(link.id.toString(), NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class LinkReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = if (intent.action == LinkReminders.FIRE_ALARM) {
            LinkReminders.linkId(intent) ?: return
        } else {
            null
        }
        val pending = goAsync()
        val application = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (id == null) LinkReminders.syncAll(application) else LinkReminders.sync(application, id)
            } catch (error: SQLiteException) {
                Log.w("ShareFlow", "Could not reconcile link reminders", error)
            } finally {
                pending.finish()
            }
        }
    }
}
