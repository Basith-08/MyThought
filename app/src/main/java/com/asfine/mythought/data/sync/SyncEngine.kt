package com.asfine.mythought.data.sync

import com.asfine.mythought.data.local.*
import com.asfine.mythought.data.model.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class RemoteThought(
    val id: String, @SerialName("user_id") val owner: String,
    val content: String, @SerialName("created_at") val createdAt: String,
    val tags: List<String> = emptyList(), val mood: Mood? = null,
    @SerialName("server_version") val version: Long,
    @SerialName("deleted_at") val deletedAt: String? = null
) {
    fun record() = LocalRecord(Thought(id,content,createdAt,tags,mood),
        base = version, dirty = false, deleted = deletedAt != null, state = "SYNCED")
}
@Serializable data class SyncReply(val conflict: Boolean, val remote: RemoteThought?)
interface SyncRemote {
    suspend fun push(owner: String, record: LocalRecord): SyncReply
    suspend fun pull(owner: String, after: String?): List<RemoteThought>
}

/** One engine per account, also serializes periodic and immediate workers. */
class SyncEngine(private val store: JournalStore, private val remote: SyncRemote,
    private val onPulled: suspend (String) -> Unit = {}) {
    private val mutex = Mutex()
    suspend fun sync(owner: String, sessionMatches: () -> Boolean) = mutex.withLock {
        check(sessionMatches())
        try {
            while(true) {
                check(sessionMatches())
                val pending = store.all(owner).firstOrNull { it.dirty } ?: break
                store.transact(owner) { rows ->
                    val index = rows.indexOfFirst { it.note.id == pending.note.id }
                    if(index >= 0 && rows[index].revision == pending.revision) rows[index] = rows[index].copy(state="SYNCING")
                }
                val reply = remote.push(owner,pending)
                require(reply.remote == null || reply.remote.owner == owner)
                applyReply(owner,pending,reply)
            }
            var after: String? = null
            do {
                check(sessionMatches())
                val page = remote.pull(owner,after)
                require(page.all { it.owner == owner })
                store.transact(owner) { rows ->
                    page.forEach { remote ->
                        val index = rows.indexOfFirst { it.note.id == remote.id }
                        if(index < 0) rows += remote.record()
                        else if(!rows[index].dirty && remote.version >= rows[index].base) {
                            rows[index] = remote.record().copy(conflictCopy=rows[index].conflictCopy)
                        }
                    }
                }
                after = page.lastOrNull()?.id
            } while(page.size == 200)
            check(sessionMatches())
            onPulled(owner)
        } catch(e: Exception) {
            store.transact(owner) { rows ->
                rows.indices.forEach { i -> if(rows[i].dirty) rows[i] = rows[i].copy(state="ERROR") }
            }
            throw e
        }
    }

    suspend fun applyReply(owner: String, sent: LocalRecord, reply: SyncReply) {
        store.transact(owner) { rows ->
            val index = rows.indexOfFirst { it.note.id == sent.note.id }
            if(index < 0) return@transact
            val current = rows[index]
            val remote = reply.remote
            if(reply.conflict) {
                // Fork latest local text, not the older in-flight snapshot.
                val keep = if(current.deleted) remote?.takeIf { it.deletedAt == null }?.record() else current
                if(keep != null) {
                    val id = UUID.nameUUIDFromBytes((current.operation + ":conflict").toByteArray()).toString()
                    if(rows.none { it.note.id == id }) rows += LocalRecord(
                        keep.note.copy(id=id), conflictCopy=true)
                }
                if(current.deleted && remote?.deletedAt == null && remote != null) {
                    rows[index] = current.copy(base=remote.version,operation=UUID.randomUUID().toString(),state="PENDING")
                } else {
                    rows[index] = remote?.record() ?: current.copy(dirty=false,deleted=true,state="SYNCED")
                }
            } else {
                requireNotNull(remote)
                if(remote.deletedAt != null && !current.deleted) {
                    // A concurrent remote delete must never discard newer local writing.
                    val id = UUID.nameUUIDFromBytes((current.operation + ":deleted-copy").toByteArray()).toString()
                    if(rows.none { it.note.id == id }) rows += LocalRecord(current.note.copy(id=id),conflictCopy=true)
                }
                rows[index] = if(current.revision == sent.revision) remote.record().copy(conflictCopy=current.conflictCopy)
                else current.copy(base=remote.version,state="PENDING")
            }
        }
    }
}
