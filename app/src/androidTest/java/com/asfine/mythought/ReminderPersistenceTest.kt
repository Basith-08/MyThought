package com.asfine.mythought

import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import com.asfine.mythought.reminders.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class ReminderPersistenceTest {
    @Test fun processStartupPreservesWorkAndDeliveryPostsOnlyOneNotification() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val original=ReminderScheduler.config(context).first()
        val manager=WorkManager.getInstance(context)
        val notifications=context.getSystemService(android.app.NotificationManager::class.java)
        android.util.Log.i("MyThoughtReminderCheck",
            "enabled=${original.enabled}, time=${original.hour}:${original.minute}, next=${original.next}, now=${System.currentTimeMillis()}, allowed=${ReminderScheduler.canNotify(context)}")
        try {
            org.junit.Assume.assumeTrue("Notification permission/channel is disabled",ReminderScheduler.canNotify(context))
            val later=LocalTime.now().plusHours(2)
            ReminderScheduler.update(context) { it.copy(enabled=true,hour=later.hour,minute=later.minute,days=(1..7).toSet()) }
            val before=ReminderScheduler.config(context).first()
            val workBefore=withContext(Dispatchers.IO) {
                manager.getWorkInfosForUniqueWork("gentle-journal-reminder").get(5,TimeUnit.SECONDS)
                    .single { !it.state.isFinished }.id
            }
            ReminderScheduler.restore(context) // application startup, including a worker cold start
            assertEquals(before,ReminderScheduler.config(context).first())
            val workAfter=withContext(Dispatchers.IO) {
                manager.getWorkInfosForUniqueWork("gentle-journal-reminder").get(5,TimeUnit.SECONDS)
                    .single { !it.state.isFinished }.id
            }
            assertEquals(workBefore,workAfter)
            // Advance only the delivery clock; Android receives an actual generic notification.
            val due=java.time.Instant.ofEpochMilli(before.next).plusSeconds(1)
            ReminderScheduler.deliver(context,before.generation,before.next,due)
            withTimeout(5000) { while(notifications.activeNotifications.none { it.id == 7401 }) delay(50) }
            val shown=notifications.activeNotifications.single { it.id == 7401 }.notification
            assertEquals(context.getString(com.asfine.mythought.R.string.reminder_title),
                shown.extras.getString(android.app.Notification.EXTRA_TITLE))
            assertEquals(context.getString(com.asfine.mythought.R.string.reminder_body),
                shown.extras.getString(android.app.Notification.EXTRA_TEXT))
            assertNotNull(shown.contentIntent)
            val advanced=ReminderScheduler.config(context).first()
            assertEquals(before.next,advanced.delivered)
            assertTrue(advanced.next > before.next)
            ReminderScheduler.deliver(context,before.generation,before.next,due)
            assertEquals(advanced,ReminderScheduler.config(context).first())
            assertEquals(1,notifications.activeNotifications.count { it.id == 7401 })
            ReminderScheduler.update(context) { it.copy(enabled=false) }
            withTimeout(5000) { while(notifications.activeNotifications.any { it.id == 7401 }) delay(50) }
        } finally {
            notifications.cancel(7401)
            ReminderScheduler.update(context) { original }
        }
    }

    @Test fun scheduleReplacementAndDisableLeaveNoDuplicateActiveWork() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val original=ReminderScheduler.config(context).first()
        val manager=WorkManager.getInstance(context)
        suspend fun activeCount(): Int = withContext(Dispatchers.IO) {
            manager.getWorkInfosForUniqueWork("gentle-journal-reminder").get(5,TimeUnit.SECONDS).count { !it.state.isFinished }
        }
        suspend fun waitForCount(count: Int) {
            withTimeout(10_000) { while(activeCount() != count) delay(100) }
        }
        try {
            val later=LocalTime.now().plusHours(2)
            ReminderScheduler.update(context) {
                it.copy(enabled=true,hour=later.hour,minute=later.minute,days=(1..7).toSet())
            }
            waitForCount(1)
            val first=ReminderScheduler.config(context).first()
            ReminderScheduler.update(context) { it.copy(minute=(it.minute+1)%60) }
            waitForCount(1)
            val changed=ReminderScheduler.config(context).first()
            assertNotEquals(first.generation,changed.generation)
            assertNotEquals(first.next,changed.next)
            assertTrue(changed.enabled)
            ReminderScheduler.update(context) { it.copy(enabled=false) }
            waitForCount(0)
            assertFalse(ReminderScheduler.config(context).first().enabled)
        } finally { ReminderScheduler.update(context) { original } }
    }
}
