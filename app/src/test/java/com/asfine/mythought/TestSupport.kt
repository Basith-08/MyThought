package com.asfine.mythought

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import com.asfine.mythought.data.model.*
import com.asfine.mythought.data.repository.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    val dispatcher = StandardTestDispatcher()
    override fun starting(description: Description) { Dispatchers.setMain(dispatcher) }
    override fun finished(description: Description) { Dispatchers.resetMain() }
}

abstract class ViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val store = ViewModelStore()
    private var nextKey = 0
    fun <T : ViewModel> track(vm: T): T {
        store.put((nextKey++).toString(), vm)
        return vm
    }
    @After fun clearViewModels() { store.clear() }
}

fun note(id: String, content: String = "Catatan $id", tags: List<String> = emptyList(), mood: Mood? = null) =
    Thought(id, content, "2026-12-07T01:00:00Z", tags, mood)

fun summary(total: Int) = DashboardSummary(total, total, 1, total * 2, emptyList(), emptyList())

class FakeThoughtRepository : ThoughtDataSource {
    override val changes = MutableStateFlow(0L)
    val notes = mutableListOf<Thought>()
    val offsets = mutableListOf<Int>()
    val filters = mutableListOf<Pair<String, String?>>()
    var saveCalls = 0
    var updateCalls = 0
    var deleteCalls = 0
    var failRead = false
    var failWrite = false
    var failSummary = false
    var moodSummaryResult = MoodSummary()
    var gate: CompletableDeferred<Unit>? = null
    var customRead: (suspend (Int, Int) -> List<Thought>)? = null

    override suspend fun getThoughts(offset: Int, pageSize: Int, query: String, tag: String?): List<Thought> {
        offsets += offset
        filters += query to tag
        if (failRead) error("offline")
        return customRead?.invoke(offset, pageSize) ?: notes.filter {
            it.content.contains(query.trim(), ignoreCase = true) && (tag == null || tag in it.tags)
        }.drop(offset).take(pageSize)
    }
    override suspend fun getTags(): List<String> {
        if (failRead) error("offline")
        return notes.flatMap { it.tags }.distinct().sorted()
    }
    override suspend fun getThoughtById(id: String): Thought {
        if (failRead) error("offline")
        return notes.first { it.id == id }
    }
    override suspend fun getDashboardSummary(): DashboardSummary {
        if (failSummary) error("offline")
        return summary(notes.size).copy(moodSummary = moodSummaryResult)
    }
    override suspend fun saveThought(content: String, tags: List<String>, mood: Mood?) {
        saveCalls++
        gate?.await()
        if (failWrite) error("offline")
        notes.add(0, note("new-$saveCalls", content, tags, mood))
        changes.value++
    }
    override suspend fun updateThought(id: String, content: String, tags: List<String>, mood: Mood?) {
        updateCalls++
        gate?.await()
        if (failWrite) error("offline")
        val index = notes.indexOfFirst { it.id == id }
        check(index >= 0)
        notes[index] = notes[index].copy(content = content, tags = tags, mood = mood)
        changes.value++
    }
    override suspend fun deleteThought(id: String) {
        deleteCalls++
        gate?.await()
        if (failWrite) error("offline")
        check(notes.removeAll { it.id == id })
        changes.value++
    }
}

class FakeAuthRepository : AuthDataSource {
    var id: String? = null
    var failCheck = false
    var failLogout = false
    override suspend fun isLoggedIn(): Boolean {
        if (failCheck) error("storage unavailable")
        return id != null
    }
    override suspend fun signInWithGoogle(idToken: String) { id = idToken }
    override suspend fun logout() {
        if (failLogout) error("offline")
        id = null
    }
    override fun currentUserId() = id
    override fun getCurrentUserProfile() = id?.let { UserProfile(it, "$it@example.com", null) }
}
