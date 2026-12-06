package com.asfine.mythought

import androidx.lifecycle.ViewModel
import com.asfine.mythought.auth.AuthState
import com.asfine.mythought.data.DraftStorage
import com.asfine.mythought.viewmodel.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelBehaviorTest : ViewModelTest() {
    @Test fun historyLoadsOnceAndPagesWithoutDuplicates() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { repeat(75) { notes += note("$it") } }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        assertEquals(listOf(0), repo.offsets)
        assertEquals(50, vm.thoughts.size)
        assertTrue(vm.hasMore)
        vm.loadMore()
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(0, 50), repo.offsets)
        assertEquals(75, vm.thoughts.size)
        assertFalse(vm.hasMore)
    }

    @Test fun failedRefreshKeepsNotesAndCanRetry() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one") }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        repo.failRead = true
        vm.loadThoughts()
        advanceUntilIdle()
        assertEquals("one", vm.thoughts.single().id)
        assertNotNull(vm.errorMessage)
        repo.failRead = false
        vm.loadThoughts()
        advanceUntilIdle()
        assertNull(vm.errorMessage)
    }

    @Test fun newestRefreshWinsAndCancelsOlderRead() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository()
        var call = 0
        repo.customRead = { _, _ ->
            val number = ++call
            if (number == 1) delay(1000)
            listOf(note(number.toString()))
        }
        val vm = track(ThoughtViewModel(repo))
        runCurrent()
        vm.loadThoughts()
        advanceUntilIdle()
        assertEquals("2", vm.thoughts.single().id)
        assertFalse(vm.isRefreshing)
    }

    @Test fun failedSaveDoesNotReportSuccessAndBlocksDuplicateSubmit() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply {
            failWrite = true
            gate = CompletableDeferred()
        }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        var success = 0
        vm.saveThought("catatan") { success++ }
        vm.saveThought("catatan") { success++ }
        runCurrent()
        assertEquals(1, repo.saveCalls)
        assertTrue(vm.isSaving)
        repo.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(0, success)
        assertFalse(vm.isSaving)
        assertNotNull(vm.errorMessage)
    }

    @Test fun invalidContentNeverReachesRepository() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository()
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.saveThought(" \n\t")
        vm.saveThought("a".repeat(5001))
        advanceUntilIdle()
        assertEquals(0, repo.saveCalls)
        assertNotNull(vm.errorMessage)
    }

    @Test fun dashboardRefreshesAfterWritesAndKeepsLastGoodSummaryOnError() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one") }
        val vm = track(DashboardViewModel(repo))
        advanceUntilIdle()
        assertEquals(1, vm.summary!!.totalThoughts)
        repo.saveThought("new")
        advanceUntilIdle()
        assertEquals(2, vm.summary!!.totalThoughts)
        repo.failSummary = true
        vm.loadDashboard()
        advanceUntilIdle()
        assertEquals(2, vm.summary!!.totalThoughts)
        assertNotNull(vm.errorMessage)
    }

    @Test fun dashboardInitialFailureDoesNotPretendAccountIsEmpty() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { failSummary = true }
        val vm = track(DashboardViewModel(repo))
        advanceUntilIdle()
        assertNull(vm.summary)
        assertNotNull(vm.errorMessage)
    }

    @Test fun failedEditRetainsOriginalAndDoesNotCloseEditor() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one", "original") }
        val vm = track(DetailViewModel(repo))
        vm.load("one")
        advanceUntilIdle()
        repo.failWrite = true
        var success = false
        vm.updateThought("one", "changed") { success = true }
        advanceUntilIdle()
        assertFalse(success)
        assertEquals("original", vm.thought!!.content)
        assertNotNull(vm.errorMessage)
        assertFalse(vm.isSaving)
    }

    @Test fun successfulEditUpdatesStateOnlyAfterServerConfirms() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one", "original") }
        val vm = track(DetailViewModel(repo))
        vm.load("one")
        advanceUntilIdle()
        repo.gate = CompletableDeferred()
        var success = false
        vm.updateThought("one", "changed") { success = true }
        vm.updateThought("one", "duplicate") { success = true }
        runCurrent()
        assertTrue(vm.isSaving)
        assertFalse(success)
        assertEquals("original", vm.thought!!.content)
        repo.gate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(success)
        assertEquals("changed", vm.thought!!.content)
        assertEquals(1, repo.updateCalls)
    }

    @Test fun failedDeleteKeepsScreenOpen() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one"); failWrite = true }
        val vm = track(DetailViewModel(repo))
        vm.load("one")
        advanceUntilIdle()
        var deleted = false
        vm.deleteThought("one") { deleted = true }
        advanceUntilIdle()
        assertFalse(deleted)
        assertNotNull(vm.errorMessage)
        assertEquals(1, repo.notes.size)
    }

    @Test fun logoutClearsOldSessionViewModelsAndNextLoginUsesNewOwner() = runTest(main.dispatcher) {
        val repo = FakeAuthRepository().apply { id = "alice" }
        val vm = track(AuthViewModel(repo))
        advanceUntilIdle()
        val oldOwner = vm.sessionOwner
        var cleared = false
        oldOwner.viewModelStore.put("private", object : ViewModel() {
            override fun onCleared() { cleared = true }
        })
        vm.logout {}
        advanceUntilIdle()
        assertTrue(cleared)
        assertEquals(AuthState.LoggedOut, vm.authState)
        assertNull(vm.profile)
        vm.signIn("bob")
        advanceUntilIdle()
        assertEquals("bob", vm.userId)
        assertNotSame(oldOwner, vm.sessionOwner)
    }

    @Test fun failedLogoutShowsErrorAndKeepsSession() = runTest(main.dispatcher) {
        val repo = FakeAuthRepository().apply { id = "alice"; failLogout = true }
        val vm = track(AuthViewModel(repo))
        advanceUntilIdle()
        vm.logout {}
        advanceUntilIdle()
        assertEquals(AuthState.LoggedIn, vm.authState)
        assertNotNull(vm.authError)
        assertFalse(vm.isLoggingOut)
    }

    @Test fun sessionInitializationFailureDoesNotLeaveInfiniteSplash() = runTest(main.dispatcher) {
        val vm = track(AuthViewModel(FakeAuthRepository().apply { failCheck = true }))
        advanceUntilIdle()
        assertEquals(AuthState.LoggedOut, vm.authState)
        assertNotNull(vm.authError)
    }

    @Test fun draftsRestorePersistAndClearOnlyAfterSuccessfulSave() = runTest(main.dispatcher) {
        val storage = object : DraftStorage {
            var value = "restored"
            override suspend fun load() = value
            override suspend fun save(content: String) { value = content }
        }
        val vm = track(DraftViewModel(storage))
        advanceUntilIdle()
        assertEquals("restored", vm.content)
        vm.update("new draft")
        advanceUntilIdle()
        assertEquals("new draft", storage.value)
        vm.clearSavedContent("older draft")
        advanceUntilIdle()
        assertEquals("new draft", storage.value)
        vm.clearSavedContent("new draft")
        advanceUntilIdle()
        assertEquals("", storage.value)
        val reopened = track(DraftViewModel(storage))
        advanceUntilIdle()
        assertEquals("", reopened.content)
    }

    @Test fun savesAndEditsNormalizeTagsAndRejectInvalidTags() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository()
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.saveThought("Tagged", listOf(" Work ", "work", "ide baru"))
        advanceUntilIdle()
        val saved = repo.notes.single()
        assertEquals(listOf("work", "ide baru"), saved.tags)
        val detail = track(DetailViewModel(repo))
        detail.load(saved.id)
        advanceUntilIdle()
        detail.updateThought(saved.id, "Changed") {}
        advanceUntilIdle()
        assertEquals(saved.tags, repo.notes.single().tags)
        detail.updateThought(saved.id, "Invalid", listOf("!invalid")) {}
        advanceUntilIdle()
        assertEquals(1, repo.updateCalls)
        assertNotNull(detail.errorMessage)
    }

    @Test fun taggedDraftRestoresAndClearsContentAndTagsTogether() = runTest(main.dispatcher) {
        val storage = object : DraftStorage {
            var draft = com.asfine.mythought.data.model.ThoughtDraft()
            override suspend fun load() = draft.content
            override suspend fun save(content: String) { draft = draft.copy(content = content) }
            override suspend fun loadDraft() = draft
            override suspend fun saveDraft(draft: com.asfine.mythought.data.model.ThoughtDraft) {
                this.draft = draft
            }
        }
        val vm = track(DraftViewModel(storage))
        advanceUntilIdle()
        vm.update("Draft")
        vm.updateTags("Pekerjaan, ide")
        advanceUntilIdle()
        val restored = track(DraftViewModel(storage))
        advanceUntilIdle()
        assertEquals("Draft", restored.content)
        assertEquals("Pekerjaan, ide", restored.tagsText)
        restored.clearSavedContent("Draft", listOf("other"))
        advanceUntilIdle()
        assertEquals("Draft", storage.draft.content)
        restored.clearSavedContent("Draft", listOf("pekerjaan", "ide"))
        advanceUntilIdle()
        assertEquals(com.asfine.mythought.data.model.ThoughtDraft(), storage.draft)
    }

    @Test fun failedDraftReadDoesNotOverwriteStoredTextAndCanRetry() = runTest(main.dispatcher) {
        val storage = object : DraftStorage {
            var broken = true
            var value = "precious draft"
            override suspend fun load(): String {
                if (broken) error("disk error")
                return value
            }
            override suspend fun save(content: String) { value = content }
        }
        val vm = track(DraftViewModel(storage))
        advanceUntilIdle()
        vm.update("")
        assertFalse(vm.isLoaded)
        assertEquals("precious draft", storage.value)
        storage.broken = false
        vm.load()
        advanceUntilIdle()
        assertEquals("precious draft", vm.content)
    }
}
