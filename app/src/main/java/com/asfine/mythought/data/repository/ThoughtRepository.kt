package com.asfine.mythought.data.repository

import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.data.local.*
import com.asfine.mythought.data.model.*
import java.time.*
import java.util.UUID

class ThoughtRepository(
    val owner: String = JournalGraph.currentOwner(),
    private val store: JournalStore = JournalGraph.store,
    private val schedule: () -> Unit = { JournalGraph.schedule(owner) }
) : ThoughtDataSource {
    override val changes = store.changes
    suspend fun allNotes() = store.all(owner).filterNot { it.deleted }.map { it.visible() }
    override suspend fun getThoughts(offset: Int, pageSize: Int, query: String, tag: String?) =
        allNotes().filter { it.content.contains(query.trim(),ignoreCase=true) && (tag == null || tag in it.tags) }
            .sortedWith(compareByDescending<Thought> { it.createdAt }.thenBy { it.id }).drop(offset).take(pageSize)
    override suspend fun getTags() = allNotes().flatMap { it.tags }.distinct().sorted()
    override suspend fun getThoughtById(id: String) = allNotes().first { it.id == id }
    override suspend fun saveThought(content: String, tags: List<String>, mood: Mood?) {
        saveStable(UUID.randomUUID().toString(),content,tags,mood,Instant.now().toString())
    }
    suspend fun saveStable(id: String, content: String, tags: List<String>, mood: Mood?, createdAt: String,
        expected: Thought? = null, protectExpected: Boolean = false): String {
        ThoughtContent.requireValid(content)
        val normalized = ThoughtTags.requireValid(tags)
        val actualId = store.transact(owner) { rows ->
            val index = rows.indexOfFirst { it.note.id == id }
            val previous = rows.getOrNull(index)
            val note = Thought(id,content,previous?.note?.createdAt ?: createdAt,normalized,mood)
            if(protectExpected && previous != null && expected != null &&
                (previous.deleted || !sameWriting(previous.note,expected)) && !sameWriting(previous.note,note)) {
                val forkId=UUID.randomUUID().toString()
                rows += LocalRecord(note.copy(id=forkId),conflictCopy=true)
                return@transact forkId
            }
            if(previous?.note == note) return@transact id
            check(previous?.deleted != true) { "Deleted editor" }
            val next = if(previous == null) LocalRecord(note) else previous.copy(note=note,
                revision=previous.revision+1,operation=UUID.randomUUID().toString(),dirty=true,state="PENDING")
            if(index < 0) rows += next else rows[index] = next
            id
        }
        // A scheduler failure cannot undo a successful local commit; startup/periodic work drains the outbox.
        runCatching { schedule() }
        return actualId
    }
    override suspend fun updateThought(id: String, content: String, tags: List<String>, mood: Mood?) {
        saveStable(id,content,tags,mood,getThoughtById(id).createdAt)
    }
    override suspend fun deleteThought(id: String) {
        store.transact(owner) { rows ->
            val i = rows.indexOfFirst { it.note.id == id }
            check(i >= 0)
            rows[i] = rows[i].copy(deleted=true,dirty=true,revision=rows[i].revision+1,
                operation=UUID.randomUUID().toString(),state="PENDING")
        }
        runCatching { EditorSessions.deleted(owner,id) }
        // A scheduler failure cannot undo a successful local commit; startup/periodic work drains the outbox.
        runCatching { schedule() }
    }
    // Server timestamp formatting/precision and transient sync labels are not writing conflicts.
    private fun sameWriting(a: Thought, b: Thought) =
        a.id == b.id && a.content == b.content && a.tags == b.tags && a.mood == b.mood

    override suspend fun getDashboardSummary() =
        localDashboard(allNotes(),LocalDate.now(),ZoneId.systemDefault())
}
