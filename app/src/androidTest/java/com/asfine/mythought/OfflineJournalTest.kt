package com.asfine.mythought

import androidx.test.platform.app.InstrumentationRegistry
import com.asfine.mythought.data.local.*
import com.asfine.mythought.data.repository.ThoughtRepository
import com.asfine.mythought.data.sync.*
import com.asfine.mythought.data.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class OfflineJournalTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun id() = UUID.randomUUID().toString()
    private fun repository(owner: String, store: JournalStore) = ThoughtRepository(owner,store,{})
    private fun local(id: String = id(), content: String = "writing") =
        LocalRecord(Thought(id,content,"2026-12-09T10:00:00Z",listOf("ide"),Mood.GOOD))

    private class Server : SyncRemote {
        val notes=mutableMapOf<String,RemoteThought>()
        val receipts=mutableMapOf<String,SyncReply>()
        var loseReply=false
        var pushes=0
        override suspend fun push(owner: String, record: LocalRecord): SyncReply {
            pushes++
            val reply=receipts.getOrPut(owner+record.operation) {
                val old=notes[record.note.id]
                if(old != null && old.version != record.base) SyncReply(true,old)
                else {
                    val next=RemoteThought(record.note.id,owner,record.note.content,record.note.createdAt,
                        record.note.tags,record.note.mood,(old?.version ?: 0)+1,
                        if(record.deleted) "2026-12-09T11:00:00Z" else old?.deletedAt)
                    notes[next.id]=next
                    SyncReply(false,next)
                }
            }
            if(loseReply) { loseReply=false; error("simulated interrupted response") }
            return reply
        }
        override suspend fun pull(owner: String, after: String?) =
            notes.values.filter { it.owner == owner && (after == null || it.id > after) }.sortedBy { it.id }.take(200)
    }

    @Test fun offlineCrudAndOutboxSurviveDatabaseReopenAndStayAccountScoped() = runBlocking {
        val name="offline-${id()}.db"
        val owner=id(); val other=id(); val noteId=id()
        var db=JournalStore(context,name)
        try {
            repository(owner,db).saveStable(noteId,"first",listOf("ide"),Mood.GOOD,"2026-12-09T10:00:00Z")
            assertEquals("PENDING",repository(owner,db).getThoughtById(noteId).syncState)
            db.close(); db=JournalStore(context,name)
            assertEquals("first",repository(owner,db).getThoughtById(noteId).content)
            assertTrue(repository(other,db).allNotes().isEmpty())
            repository(owner,db).updateThought(noteId,"edited",emptyList(),Mood.LOW)
            db.close(); db=JournalStore(context,name)
            assertEquals("edited",repository(owner,db).getThoughtById(noteId).content)
            repository(owner,db).deleteThought(noteId)
            db.close(); db=JournalStore(context,name)
            assertTrue(repository(owner,db).allNotes().isEmpty())
            assertTrue(db.all(owner).single().let { it.deleted && it.dirty })
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun interruptedResponseRetriesSameOperationWithoutDuplicate() = runBlocking {
        val name="retry-${id()}.db"; val db=JournalStore(context,name); val owner=id()
        try {
            val row=local()
            db.transact(owner) { it += row }
            val server=Server().apply { loseReply=true }
            var hydrated=0
            val engine=SyncEngine(db,server) { hydrated++ }
            assertTrue(runCatching { engine.sync(owner) { true } }.isFailure)
            assertEquals("ERROR",db.all(owner).single().state)
            assertEquals(0,hydrated)
            assertEquals(row.operation,db.all(owner).single().operation)
            engine.sync(owner) { true }
            assertEquals(1,server.notes.size)
            assertEquals(1L,server.notes.values.single().version)
            assertFalse(db.all(owner).single().dirty)
            assertEquals("SYNCED",db.all(owner).single().state)
            assertEquals(1,hydrated)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun acknowledgementDoesNotMarkNewerEditOrDeletionSynced() = runBlocking {
        val name="revision-${id()}.db"; val db=JournalStore(context,name); val owner=id()
        try {
            val sent=local()
            db.transact(owner) { it += sent }
            val server=Server(); val engine=SyncEngine(db,server)
            val reply=server.push(owner,sent)
            repository(owner,db).updateThought(sent.note.id,"newer text",emptyList(),null)
            engine.applyReply(owner,sent,reply)
            val newer=db.all(owner).single()
            assertTrue(newer.dirty)
            assertEquals("newer text",newer.note.content)
            assertEquals(1L,newer.base)
            assertNotEquals(sent.operation,newer.operation)
            val nextReply=server.push(owner,newer)
            repository(owner,db).deleteThought(sent.note.id)
            engine.applyReply(owner,newer,nextReply)
            assertTrue(db.all(owner).single().let { it.dirty && it.deleted })
            engine.sync(owner) { true }
            assertNotNull(server.notes[sent.note.id]!!.deletedAt)
            assertTrue(repository(owner,db).allNotes().isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun conflictPreservesBothVersionsAndDoesNotForkAgainOnRetry() = runBlocking {
        val name="conflict-${id()}.db"; val db=JournalStore(context,name); val owner=id()
        try {
            val row=local(content="offline version").copy(base=1)
            db.transact(owner) { it += row }
            val server=Server()
            server.notes[row.note.id]=RemoteThought(row.note.id,owner,"other device",row.note.createdAt,version=2)
            val engine=SyncEngine(db,server)
            engine.sync(owner) { true }
            assertEquals(setOf("offline version","other device"),repository(owner,db).allNotes().map { it.content }.toSet())
            assertEquals(1,repository(owner,db).allNotes().count { it.conflictCopy })
            engine.sync(owner) { true }
            assertEquals(2,server.notes.size)
            assertEquals(2,repository(owner,db).allNotes().size)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun deletingConcurrentRemoteEditPreservesThatEditAsCopy() = runBlocking {
        val name="delete-conflict-${id()}.db"; val db=JournalStore(context,name); val owner=id()
        try {
            val row=local().copy(base=1,deleted=true)
            db.transact(owner) { it += row }
            val server=Server()
            server.notes[row.note.id]=RemoteThought(row.note.id,owner,"remote update",row.note.createdAt,version=2)
            SyncEngine(db,server).sync(owner) { true }
            assertNotNull(server.notes[row.note.id]!!.deletedAt)
            assertEquals("remote update",repository(owner,db).allNotes().single().content)
            assertTrue(repository(owner,db).allNotes().single().conflictCopy)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun sessionSwitchStopsWorkWithoutCrossAccountUpload() = runBlocking {
        val name="session-${id()}.db"; val db=JournalStore(context,name); val alice=id(); val bob=id()
        try {
            db.transact(alice) { it += local() }
            db.transact(bob) { it += local(content="bob") }
            var active=alice
            val server=Server()
            val switching=object : SyncRemote {
                override suspend fun push(owner: String, record: LocalRecord): SyncReply {
                    val reply=server.push(owner,record)
                    active=bob
                    return reply
                }
                override suspend fun pull(owner: String, after: String?) = error("Must not pull after session changes")
            }
            assertTrue(runCatching { SyncEngine(db,switching).sync(alice) { active == alice } }.isFailure)
            assertTrue(server.notes.values.all { it.owner == alice })
            assertTrue(db.all(bob).single().dirty)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun editorFlushPersistsLastKeystrokePromptStateAndMoodBeforeDebounce() = runBlocking {
        val name="editor-${id()}.db"; val db=JournalStore(context,name); val owner=id()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            val session=EditorSession(owner,"new",db,repository(owner,db),scope)
            withTimeout(5000) { session.state.first { it.loaded } }
            session.change { it.copy(content="last keystroke",tagsText="ide",moodCode="good",promptDismissed=true) }
            assertTrue(session.flush())
            assertEquals("last keystroke",repository(owner,db).allNotes().single().content)
            scope.cancel()
            val restored=db.buffer(owner,"new")!!
            assertTrue(restored.promptDismissed)
            assertEquals("good",restored.moodCode)
            assertEquals("last keystroke",restored.content)
            assertFalse(restored.content.contains("Apa yang"))
        } finally { scope.cancel(); db.close(); context.deleteDatabase(name) }
    }

    @Test fun timestampFormattingAfterAcknowledgementIsNotAWritingConflict() = runBlocking {
        val name="timestamp-${id()}.db"; val db=JournalStore(context,name); val owner=id(); val noteId=id()
        try {
            val repo=repository(owner,db)
            repo.saveStable(noteId,"original",emptyList(),null,"2026-12-09T10:00:00Z")
            val expected=db.all(owner).single().note
            db.transact(owner) { rows ->
                rows[0]=rows[0].copy(note=rows[0].note.copy(createdAt="2026-12-09T10:00:00.000+00:00"),
                    base=1,dirty=false,state="SYNCED")
            }
            val actual=repo.saveStable(noteId,"continue writing",emptyList(),null,expected.createdAt,
                expected=expected,protectExpected=true)
            assertEquals(noteId,actual)
            assertEquals(1,repo.allNotes().size)
            assertEquals("continue writing",repo.allNotes().single().content)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun openEditorPreservesRemoteReplacementAndRestoredForkDoesNotDuplicate() = runBlocking {
        val name="open-conflict-${id()}.db"; val owner=id(); val noteId=id()
        val db=JournalStore(context,name)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            val repo=repository(owner,db)
            repo.saveStable(noteId,"original",emptyList(),null,"2026-12-09T10:00:00Z")
            val session=EditorSession(owner,noteId,db,repo,scope)
            withTimeout(5000) { session.state.first { it.loaded } }
            session.change { it.copy(content="writing in open editor") }
            db.transact(owner) { rows ->
                rows[0]=rows[0].copy(note=rows[0].note.copy(content="remote replacement"),
                    base=2,dirty=false,state="SYNCED")
            }
            assertTrue(session.flush())
            assertEquals(setOf("remote replacement","writing in open editor"),repo.allNotes().map { it.content }.toSet())
            val fork=db.buffer(owner,noteId)!!
            assertNotEquals(noteId,fork.id)
            assertNotNull(fork.expectedNote)
            session.stop()
            val restored=EditorSession(owner,noteId,db,repo,scope)
            withTimeout(5000) { restored.state.first { it.loaded } }
            assertTrue(restored.flush())
            assertEquals(fork.id,restored.state.value.buffer.id)
            assertEquals(2,repo.allNotes().size)
        } finally { scope.cancel(); db.close(); context.deleteDatabase(name) }
    }

    @Test fun persistedBufferCanBeRecoveredAfterProcessDiesBeforeDebounce() = runBlocking {
        val name="buffer-recovery-${id()}.db"; val owner=id(); val db=JournalStore(context,name)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            val buffer=EditorBuffer(content="durable final text",tagsText="ide",moodCode="good",
                promptDismissed=true,promptIndex=2)
            db.putBuffer(owner,"new",buffer)
            assertTrue(repository(owner,db).allNotes().isEmpty())
            val restored=EditorSession(owner,"new",db,repository(owner,db),scope)
            withTimeout(5000) { restored.state.first { it.loaded } }
            assertTrue(restored.flush())
            assertEquals(buffer.id,repository(owner,db).allNotes().single().id)
            assertEquals("durable final text",repository(owner,db).allNotes().single().content)
            assertEquals(2,restored.state.value.buffer.promptIndex)
        } finally { scope.cancel(); db.close(); context.deleteDatabase(name) }
    }

    @Test fun failedLocalWriteKeepsEditorTextAndExplicitRetryRecovers() = runBlocking {
        val name="disk-failure-${id()}.db"; val owner=id()
        val db=object : JournalStore(context,name) {
            var fail=false
            override suspend fun putBuffer(owner: String, slot: String, buffer: EditorBuffer?) {
                if(fail) throw java.io.IOException("simulated disk failure")
                super.putBuffer(owner,slot,buffer)
            }
        }
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            val session=EditorSession(owner,"new",db,repository(owner,db),scope)
            withTimeout(5000) { session.state.first { it.loaded } }
            db.fail=true
            session.change { it.copy(content="keep this writing") }
            withTimeout(5000) { session.state.first { it.failed } }
            assertEquals("keep this writing",session.state.value.buffer.content)
            assertFalse(session.flush())
            db.fail=false
            assertTrue(session.flush())
            assertEquals("keep this writing",repository(owner,db).allNotes().single().content)
            assertFalse(session.state.value.failed)
        } finally { scope.cancel(); db.close(); context.deleteDatabase(name) }
    }
}
