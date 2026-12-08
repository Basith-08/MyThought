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
