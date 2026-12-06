package com.asfine.mythought

import com.asfine.mythought.viewmodel.ThoughtViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThoughtSearchTest : ViewModelTest() {
    @Test fun rapidTypingOnlyFetchesLatestQuery() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one", "Ide baru") }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.updateSearchQuery("p")
        vm.updateSearchQuery("ide")
        runCurrent()
        advanceTimeBy(299)
        runCurrent()
        assertEquals(1, repo.filters.size)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("" to null, "ide" to null), repo.filters)
        assertEquals("one", vm.thoughts.single().id)
    }

    @Test fun queryAndTagApplyToEveryPageAndFilterChangesResetOffset() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply {
            repeat(75) { notes += note("work-$it", "Ide pekerjaan", listOf("kerja")) }
            repeat(20) { notes += note("home-$it", "Keluarga", listOf("rumah")) }
        }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        assertEquals(listOf("kerja", "rumah"), vm.availableTags)
        vm.selectTag("kerja")
        vm.updateSearchQuery("ide")
        advanceUntilIdle()
        assertEquals(50, vm.thoughts.size)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(75, vm.thoughts.size)
        assertEquals("ide" to "kerja", repo.filters.last())
        assertEquals(50, repo.offsets.last())
        vm.selectTag("rumah")
        assertTrue(vm.thoughts.isEmpty())
        advanceUntilIdle()
        assertEquals(0, repo.offsets.last())
        assertTrue(vm.thoughts.isEmpty())
        vm.resetFilters()
        advanceUntilIdle()
        assertNull(vm.selectedTag)
        assertEquals("", vm.searchQuery)
        assertEquals(50, vm.thoughts.size)
        assertEquals(0, repo.offsets.last())
    }

    @Test fun olderSearchCannotOverwriteNewerFilter() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository()
        repo.customRead = { _, _ ->
            val query = repo.filters.last().first
            if (query == "first") delay(1000)
            listOf(note(query.ifEmpty { "initial" }))
        }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.updateSearchQuery("first")
        advanceTimeBy(300)
        runCurrent()
        vm.updateSearchQuery("second")
        assertTrue(vm.thoughts.isEmpty())
        advanceUntilIdle()
        assertEquals("second", vm.thoughts.single().id)
        assertFalse(vm.isRefreshing)
    }

    @Test fun mutationsRefreshAvailableTagsWithoutResettingSearch() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one", "Ide awal", listOf("ide")) }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.updateSearchQuery("ide")
        vm.selectTag("ide")
        advanceUntilIdle()
        repo.saveThought("Ide baru", listOf("ide", "baru"))
        advanceUntilIdle()
        assertEquals("ide", vm.searchQuery)
        assertEquals("ide", vm.selectedTag)
        assertEquals(listOf("baru", "ide"), vm.availableTags)
        assertEquals(2, vm.thoughts.size)
    }

    @Test fun tagLoadingFailureCanRetryWithoutClearingSearch() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { failRead = true }
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        assertNotNull(vm.tagsError)
        repo.failRead = false
        repo.notes += note("one", "Ide", listOf("ide"))
        vm.updateSearchQuery("ide")
        vm.loadTags()
        advanceUntilIdle()
        assertNull(vm.tagsError)
        assertEquals(listOf("ide"), vm.availableTags)
        assertEquals("ide", vm.searchQuery)
    }
}
