package com.asfine.mythought.data.local

import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.DraftStore
import com.asfine.mythought.data.JournalGraph
import com.asfine.mythought.data.model.*
import com.asfine.mythought.data.repository.ThoughtRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

data class EditorUi(
    val buffer: EditorBuffer = EditorBuffer(), val loaded: Boolean = false,
    val saving: Boolean = false, val failed: Boolean = false
)

/** Application-owned FIFO: writes survive screen/VM disposal, never a lifecycle-only flush. */
class EditorSession(
    private val owner: String, val slot: String,
    private val store: JournalStore, private val repository: ThoughtRepository,
    private val scope: CoroutineScope
) {
    val state = MutableStateFlow(EditorUi())
    private sealed interface Event {
        data object Reload : Event
        data class Change(val buffer: EditorBuffer, val generation: Long) : Event
        data class Promote(val generation: Long) : Event
        data class Flush(val done: CompletableDeferred<Boolean>, val finish: Boolean) : Event
    }
    private val events = Channel<Event>(Channel.UNLIMITED)
    @Volatile private var generation = 0L
    private var timer: Job? = null
    private var actualId = ""
    private var expected: Thought? = null
    private var persisted = EditorBuffer()
    private val actor = scope.launch {
        loadInitial()
        for(event in events) {
            try {
                when(event) {
                    Event.Reload -> loadInitial()
                    is Event.Change -> {
                        persisted = event.buffer.copy(id=actualId,expectedNote=expected)
                        store.putBuffer(owner,slot,persisted)
                        if(event.generation == generation) state.update { it.copy(saving=false,failed=false) }
                        timer?.cancel()
                        timer = scope.launch { delay(650); events.send(Event.Promote(event.generation)) }
                    }
                    is Event.Promote -> if(event.generation == generation) promote(event.generation)
                    is Event.Flush -> {
                        timer?.cancel()
                        if(!state.value.loaded) { event.done.complete(false); continue }
                        store.putBuffer(owner,slot,persisted)
                        promote(generation)
                        if(event.finish) store.putBuffer(owner,slot,null)
                        state.update { it.copy(saving=false,failed=false) }
                        event.done.complete(true)
                    }
                }
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) {
                state.update { it.copy(saving=false,failed=true) }
                if(event is Event.Flush) event.done.complete(false)
            }
        }
    }
    private suspend fun loadInitial() {
        try {
            val old = store.buffer(owner,slot)
            val existing = store.all(owner).firstOrNull { it.note.id == (old?.id ?: slot) && !it.deleted }?.note
            check(slot == "new" || old != null || existing != null)
            val legacy = if(slot == "new" && old == null) DraftStore(JournalGraph.context,owner).loadDraft() else ThoughtDraft()
            persisted = old ?: existing?.let {
                EditorBuffer(it.id,it.content,it.tags.joinToString(", "),it.mood?.code,it.createdAt,promptDismissed=true,expectedNote=it)
            } ?: EditorBuffer(content=legacy.content,tagsText=legacy.tagsText,moodCode=legacy.mood?.code)
            if(old == null) persisted = persisted.copy(promptIndex=Math.floorMod(persisted.id.hashCode(),3))
            actualId = persisted.id
            expected = old?.expectedNote ?: existing
            persisted = persisted.copy(expectedNote=expected)
            store.putBuffer(owner,slot,persisted)
            if(slot == "new" && old == null) DraftStore(JournalGraph.context,owner).saveDraft(ThoughtDraft())
            state.value = EditorUi(persisted,loaded=true)
        } catch(e: CancellationException) { throw e }
        catch (_: Exception) { state.update { it.copy(failed=true) } }
    }
    private suspend fun promote(token: Long) {
        if(ThoughtContent.error(persisted.content) != null ||
            ThoughtTags.error(ThoughtTags.parse(persisted.tagsText)) != null) return
        actualId = repository.saveStable(actualId,persisted.content,ThoughtTags.parse(persisted.tagsText),
            Mood.fromCode(persisted.moodCode),persisted.createdAt,expected=expected,protectExpected=true)
        expected = store.all(owner).first { it.note.id == actualId }.note
        persisted = persisted.copy(id=actualId,expectedNote=expected)
        store.putBuffer(owner,slot,persisted)
        state.update { it.copy(buffer=it.buffer.copy(id=actualId,expectedNote=expected),
            saving=if(token == generation) false else it.saving,failed=false) }
    }
    fun change(transform: (EditorBuffer) -> EditorBuffer) {
        if(!state.value.loaded) return
        val next = transform(state.value.buffer)
        state.value = state.value.copy(buffer=next,saving=true,failed=false)
        events.trySend(Event.Change(next,++generation))
    }
    fun retryLoad() { events.trySend(Event.Reload) }
    fun stop() { timer?.cancel(); actor.cancel(); events.close() }
    suspend fun flush(finish: Boolean = false): Boolean {
        if(!actor.isActive) return false
        val done = CompletableDeferred<Boolean>()
        val completion=actor.invokeOnCompletion { done.complete(false) }
        return try {
            events.send(Event.Flush(done,finish))
            done.await()
        } finally { completion.dispose() }
    }
}

object EditorSessions {
    private val sessions = java.util.concurrent.ConcurrentHashMap<String,EditorSession>()
    fun get(owner: String,slot: String): EditorSession = sessions.computeIfAbsent("$owner:$slot") {
        EditorSession(owner,slot,JournalGraph.store,JournalGraph.repository(owner),JournalGraph.scope)
    }
    fun finished(owner: String,slot: String) { sessions.remove("$owner:$slot")?.stop() }
    suspend fun deleted(owner: String,id: String) {
        sessions.entries.filter { it.key.startsWith("$owner:") && it.value.state.value.buffer.id == id }
            .forEach { entry ->
                entry.value.stop()
                sessions.remove(entry.key)
                JournalGraph.store.putBuffer(owner,entry.value.slot,null)
            }
        // A process restart may have left an unopened buffer for this note.
        JournalGraph.store.buffers(owner).filterValues { it.id == id }.keys.forEach { slot ->
            JournalGraph.store.putBuffer(owner,slot,null)
        }
    }
}
