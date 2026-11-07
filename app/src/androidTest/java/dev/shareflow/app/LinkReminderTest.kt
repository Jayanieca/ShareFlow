package dev.shareflow.app

import android.app.Notification
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LinkReminderTest {
    @Test
    fun scheduledAlarmPostsNotificationAndClearsTheOneTimeReminder() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("Enable notifications for the reminder test", LinkReminders.notificationsEnabled(context))
        assumeTrue("Enable exact alarms for the reminder test", LinkReminders.hasExactAccess(context))

        val database = LinkDatabase.get(context)
        val store = LinkStore(database)
        val result = store.save(
            id = null,
            url = "https://example.com/reminder-test-${UUID.randomUUID()}",
            title = "Example reminder",
            note = "",
            category = LinkCategory.INBOX,
            reminderAt = System.currentTimeMillis() + 7_000,
        ) as SaveResult.Saved
        try {
            LinkReminders.sync(context, result.id)
            val manager = context.getSystemService(NotificationManager::class.java)
            withTimeout(25_000) {
                while (true) {
                    val posted = manager.activeNotifications.firstOrNull { it.tag == result.id.toString() }
                    if (posted != null && database.links().findById(result.id)?.reminderAt == null) {
                        assertEquals("Revisit Example reminder", posted.notification.extras.getString(Notification.EXTRA_TITLE))
                        break
                    }
                    delay(250)
                }
            }
            assertNull(database.links().findById(result.id)?.reminderAt)
        } finally {
            store.delete(result.id)
            LinkReminders.sync(context, result.id)
        }
    }
}
