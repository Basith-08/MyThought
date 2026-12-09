package com.asfine.mythought.reminders

import android.app.*
import android.content.*
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.*
import com.asfine.mythought.MainActivity
import com.asfine.mythought.R
import com.asfine.mythought.data.JournalGraph
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.*
import java.util.UUID
import java.util.concurrent.TimeUnit

private val Context.reminderDataStore by preferencesDataStore(name="gentle_reminders")
object ReminderScheduler {
    private val mutex = Mutex()
    private val key = stringPreferencesKey("config")
    private const val WORK = "gentle-journal-reminder"
    const val CHANNEL = "gentle_reminders"
    fun config(context: Context): Flow<ReminderConfig> = context.reminderDataStore.data.map {
        it[key]?.let { raw -> Json.decodeFromString<ReminderConfig>(raw) } ?: ReminderConfig()
    }
    private suspend fun persist(context: Context, value: ReminderConfig) {
        context.reminderDataStore.edit { it[key] = Json.encodeToString(value) }
    }
    fun channel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL,context.getString(R.string.reminder_title),NotificationManager.IMPORTANCE_DEFAULT))
    }
    fun canNotify(context: Context): Boolean {
        channel(context)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }
    suspend fun update(context: Context, transform: (ReminderConfig) -> ReminderConfig) = mutex.withLock {
        val next = transform(config(context).first()).copy(generation=UUID.randomUUID().toString())
        require(next.valid())
        val target = nextReminder(next,Instant.now(),ZoneId.systemDefault())?.toEpochMilli() ?: 0
        val value = next.copy(next=target)
        persist(context,value)
        enqueue(context,value,false)
        if(!value.enabled) NotificationManagerCompat.from(context).cancel(7401)
    }
    /** Starting the process (including a worker cold start) must not replace a due occurrence. */
    suspend fun restore(context: Context) = mutex.withLock {
        val stored = config(context).first()
        if(!stored.enabled) return@withLock
        val value = if(stored.next > 0) stored else stored.copy(
            next=nextReminder(stored,Instant.now(),ZoneId.systemDefault())?.toEpochMilli() ?: 0)
        if(value != stored) persist(context,value)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay((value.next-System.currentTimeMillis()).coerceAtLeast(0),TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("generation" to value.generation,"target" to value.next)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK,ExistingWorkPolicy.KEEP,request)
    }
    suspend fun reconcile(context: Context) = update(context) { it }
    private fun enqueue(context: Context, config: ReminderConfig, append: Boolean) {
        val wm = WorkManager.getInstance(context)
        if(!config.enabled || config.next == 0L) { wm.cancelUniqueWork(WORK); return }
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay((config.next - System.currentTimeMillis()).coerceAtLeast(0),TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("generation" to config.generation,"target" to config.next)).build()
        wm.enqueueUniqueWork(WORK,if(append) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE,request)
    }
    suspend fun deliver(context: Context, generation: String?, target: Long, now: Instant = Instant.now()) = mutex.withLock {
        val c = config(context).first()
        if(!c.enabled || generation != c.generation || target != c.next) return@withLock
        val lateness = Duration.between(Instant.ofEpochMilli(target),now)
        // Missed days do not produce catch-up notifications.
        if(c.delivered != target && !lateness.isNegative && lateness <= Duration.ofHours(2) && canNotify(context)) {
            persist(context,c.copy(delivered=target))
            val intent = Intent(context,MainActivity::class.java).apply {
                action = "com.asfine.mythought.OPEN_EDITOR"
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(context,7401,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = NotificationCompat.Builder(context,CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(context.getString(R.string.reminder_body))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(pending).setAutoCancel(true).setOnlyAlertOnce(true).build()
            try { NotificationManagerCompat.from(context).notify(7401,notification) }
            catch (_: SecurityException) { /* Revocation never prevents writing. */ }
        }
        val next = c.copy(next=nextReminder(c,now,ZoneId.systemDefault())?.toEpochMilli() ?: 0,
            delivered=if(lateness.isNegative) c.delivered else target)
        persist(context,next)
        enqueue(context,next,true)
    }
}
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result = try {
        ReminderScheduler.deliver(applicationContext,inputData.getString("generation"),inputData.getLong("target",0))
        Result.success()
    } catch(e: CancellationException) { throw e }
    catch (_: Exception) { Result.retry() }
}
class ReminderTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if(intent.action !in setOf(Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED)) return
        val pending = goAsync()
        JournalGraph.scope.launch {
            try { ReminderScheduler.reconcile(context.applicationContext) }
            catch(e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep preferences for reconciliation on the next launch. */ }
            finally { pending.finish() }
        }
    }
}
