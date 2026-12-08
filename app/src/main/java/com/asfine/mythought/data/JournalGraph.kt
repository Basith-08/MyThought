package com.asfine.mythought.data

import android.app.Application
import android.content.Context
import androidx.work.*
import com.asfine.mythought.data.local.JournalStore
import com.asfine.mythought.data.repository.ThoughtRepository
import com.asfine.mythought.data.sync.*
import com.asfine.mythought.reminders.ReminderScheduler
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

class JournalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        JournalGraph.initialize(this)
    }
}
object JournalGraph {
    lateinit var context: Context
        private set
    lateinit var store: JournalStore
        private set
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recovered = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val engines = java.util.concurrent.ConcurrentHashMap<String,SyncEngine>()
    fun initialize(context: Context) {
        this.context = context.applicationContext
        store = JournalStore(this.context)
        scope.launch {
            try {
                SupabaseProvider.client.auth.awaitInitialization()
                SupabaseProvider.client.auth.currentSessionOrNull()?.user?.id?.let(::start)
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { /* Local storage stays available; login/start retries scheduling. */ }
        }
        scope.launch {
            try { ReminderScheduler.reconcile(this@JournalGraph.context) }
            catch(e: CancellationException) { throw e }
            catch (_: Exception) { /* Preferences remain persisted for the next reconciliation. */ }
        }
    }
    fun currentOwner() = requireNotNull(SupabaseProvider.client.auth.currentSessionOrNull()?.user?.id)
    fun repository(owner: String) = ThoughtRepository(owner)
    fun engine(owner: String) = engines.getOrPut(owner) {
        SyncEngine(store,SupabaseSyncRemote()) { account ->
            com.asfine.mythought.core.AppSettingsStore(context).markJournalHydrated(account)
        }
    }
    fun schedule(owner: String) {
        WorkManager.getInstance(context).enqueueUniqueWork("journal-sync-$owner",ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<JournalSyncWorker>()
                .setInputData(workDataOf("owner" to owner))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build())
    }
    fun start(owner: String) {
        if(recovered.add(owner)) scope.launch {
            try {
                // Recover a process death between durable buffer write and debounced note commit.
                store.buffers(owner).keys.forEach { slot ->
                    com.asfine.mythought.data.local.EditorSessions.get(owner,slot).flush()
                }
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { recovered.remove(owner) }
            finally { runCatching { schedule(owner) } }
        }
        schedule(owner)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("journal-periodic-$owner",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<JournalSyncWorker>(15,TimeUnit.MINUTES)
                .setInputData(workDataOf("owner" to owner))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build())
    }
}
class JournalSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context,params) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        return try {
            SupabaseProvider.client.auth.awaitInitialization()
            val matches = { SupabaseProvider.client.auth.currentSessionOrNull()?.user?.id == owner }
            if(!matches()) return Result.success() // queue stays in this account, resumed on its next login
            JournalGraph.engine(owner).sync(owner,matches)
            Result.success()
        } catch(e: CancellationException) { throw e }
        catch (_: Exception) { Result.retry() } // Never log journal payloads or server error bodies.
    }
}
