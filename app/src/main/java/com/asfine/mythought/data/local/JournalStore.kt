package com.asfine.mythought.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.asfine.mythought.data.model.Thought
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class LocalRecord(
    val note: Thought,
    val base: Long = 0,
    val revision: Long = 1,
    val operation: String = UUID.randomUUID().toString(),
    val dirty: Boolean = true,
    val deleted: Boolean = false,
    val state: String = "PENDING",
    val conflictCopy: Boolean = false
) {
    fun visible() = note.copy(syncState = state, conflictCopy = conflictCopy)
}

@Serializable
data class EditorBuffer(
    val id: String = UUID.randomUUID().toString(),
    val content: String = "",
    val tagsText: String = "",
    val moodCode: String? = null,
    val createdAt: String = java.time.Instant.now().toString(),
    val promptDismissed: Boolean = false,
    val promptIndex: Int = 0,
    val expectedNote: Thought? = null
)

/** SQLite is the source of truth; dirty records ARE the durable, coalescing outbox. */
open class JournalStore(context: Context, name: String = "journal.db") : SQLiteOpenHelper(context, name, null, 1) {
    val changes = MutableStateFlow(0L)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE records(owner TEXT NOT NULL,id TEXT NOT NULL,body TEXT NOT NULL,PRIMARY KEY(owner,id))")
        db.execSQL("CREATE TABLE editors(owner TEXT NOT NULL,slot TEXT NOT NULL,body TEXT NOT NULL,PRIMARY KEY(owner,slot))")
    }
    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if(db.isReadOnly) return
        // SYNCING is transient: an interrupted worker must not leave that label forever.
        db.query("records",arrayOf("owner","id","body"),null,null,null,null,null).use { c ->
            while(c.moveToNext()) {
                val row=json.decodeFromString<LocalRecord>(c.getString(2))
                if(row.dirty && row.state == "SYNCING") {
                    val values=ContentValues().apply { put("body",json.encodeToString(row.copy(state="PENDING"))) }
                    db.update("records",values,"owner=? AND id=?",arrayOf(c.getString(0),c.getString(1)))
                }
            }
        }
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        // Add explicit, non-destructive migrations here when increasing schema version.
        error("Unsupported journal migration $old to $new")
    }
    private fun records(db: SQLiteDatabase, owner: String): MutableList<LocalRecord> =
        db.query("records", arrayOf("body"), "owner=?", arrayOf(owner), null, null, null).use { c ->
            buildList { while(c.moveToNext()) add(json.decodeFromString<LocalRecord>(c.getString(0))) }.toMutableList()
        }
    suspend fun all(owner: String): List<LocalRecord> = withContext(Dispatchers.IO) {
        mutex.withLock { records(readableDatabase, owner) }
    }
    suspend fun <T> transact(owner: String, action: (MutableList<LocalRecord>) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val db = writableDatabase
            db.beginTransaction()
            val result: T
            try {
                val rows = records(db, owner)
                val before = rows.associateBy { it.note.id }
                result = action(rows)
                rows.filter { before[it.note.id] != it }.forEach { row ->
                    val values = ContentValues().apply {
                        put("owner", owner); put("id", row.note.id); put("body", json.encodeToString(row))
                    }
                    check(db.insertWithOnConflict("records", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                }
                check(rows.map { it.note.id }.containsAll(before.keys)) { "Use tombstones instead of removing journal rows" }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
            changes.value++
            result
        }
    }
    suspend fun buffers(owner: String): Map<String,EditorBuffer> = withContext(Dispatchers.IO) {
        mutex.withLock {
            readableDatabase.query("editors",arrayOf("slot","body"),"owner=?",arrayOf(owner),null,null,null).use { c ->
                buildMap { while(c.moveToNext()) put(c.getString(0),json.decodeFromString<EditorBuffer>(c.getString(1))) }
            }
        }
    }
    suspend fun buffer(owner: String, slot: String): EditorBuffer? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readableDatabase.query("editors", arrayOf("body"), "owner=? AND slot=?", arrayOf(owner,slot),null,null,null).use {
                if(it.moveToFirst()) json.decodeFromString<EditorBuffer>(it.getString(0)) else null
            }
        }
    }
    open suspend fun putBuffer(owner: String, slot: String, buffer: EditorBuffer?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if(buffer == null) writableDatabase.delete("editors", "owner=? AND slot=?", arrayOf(owner,slot))
            else {
                val values = ContentValues().apply {
                    put("owner",owner); put("slot",slot); put("body",json.encodeToString(buffer))
                }
                check(writableDatabase.insertWithOnConflict("editors",null,values,SQLiteDatabase.CONFLICT_REPLACE) != -1L)
            }
        }
    }
}
