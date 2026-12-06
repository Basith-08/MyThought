package com.asfine.mythought

import com.asfine.mythought.data.DraftStorage
import com.asfine.mythought.data.model.*
import com.asfine.mythought.viewmodel.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MoodBehaviorTest : ViewModelTest() {
    @Test fun wireCodesAndOlderNotesRemainCompatible() {
        Mood.entries.forEach { mood ->
            assertEquals(mood, Json.decodeFromString<Mood>(Json.encodeToString(mood)))
            assertEquals(mood, Mood.fromCode(mood.code))
        }
        assertEquals("\"good\"", Json.encodeToString(Mood.GOOD))
        assertNull(Mood.fromCode("unknown"))
        val old = Json.decodeFromString<Thought>(
            """{"id":"one","content":"lama","created_at":"2026-12-07T00:00:00Z"}"""
        )
        assertNull(old.mood)
    }

    @Test fun mostFrequentPreservesTiesAndIgnoresZeroCounts() {
        assertTrue(mostFrequentMoods(emptyList()).isEmpty())
        assertTrue(mostFrequentMoods(Mood.entries.map { MoodCount(it, 0) }).isEmpty())
        assertEquals(
            listOf(Mood.LOW, Mood.GOOD),
            mostFrequentMoods(listOf(MoodCount(Mood.GOOD, 2), MoodCount(Mood.LOW, 2), MoodCount(Mood.NEUTRAL, 1)))
        )
    }

    @Test fun saveEditAndClearMoodWithoutLosingTags() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository()
        val vm = track(ThoughtViewModel(repo))
        advanceUntilIdle()
        vm.saveThought("Catatan", listOf("ide"), Mood.GOOD)
        advanceUntilIdle()
        val saved = repo.notes.single()
        assertEquals(Mood.GOOD, saved.mood)
        val detail = track(DetailViewModel(repo))
        detail.load(saved.id)
        advanceUntilIdle()
        detail.updateThought(saved.id, "Diubah") {}
        advanceUntilIdle()
        assertEquals(Mood.GOOD, repo.notes.single().mood)
        detail.updateThought(saved.id, "Tanpa mood", mood = null) {}
        advanceUntilIdle()
        assertNull(repo.notes.single().mood)
        assertEquals(listOf("ide"), repo.notes.single().tags)
    }

    @Test fun failedMoodEditKeepsPreviouslySavedMood() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply { notes += note("one", mood = Mood.GOOD) }
        val vm = track(DetailViewModel(repo))
        vm.load("one")
        advanceUntilIdle()
        repo.failWrite = true
        var saved = false
        vm.updateThought("one", "Changed", mood = Mood.LOW) { saved = true }
        advanceUntilIdle()
        assertFalse(saved)
        assertEquals(Mood.GOOD, vm.thought!!.mood)
        assertNotNull(vm.errorMessage)
    }

    @Test fun draftMoodPersistsAndOnlyMatchingSavedSnapshotIsCleared() = runTest(main.dispatcher) {
        val storage = object : DraftStorage {
            var draft = ThoughtDraft("draft", "ide", Mood.LOW)
            override suspend fun load() = draft.content
            override suspend fun save(content: String) { draft = draft.copy(content = content) }
            override suspend fun loadDraft() = draft
            override suspend fun saveDraft(draft: ThoughtDraft) { this.draft = draft }
        }
        val vm = track(DraftViewModel(storage))
        advanceUntilIdle()
        assertEquals(Mood.LOW, vm.mood)
        vm.updateMood(Mood.GREAT)
        vm.update("changed")
        advanceUntilIdle()
        assertEquals(Mood.GREAT, storage.draft.mood)
        val reopened = track(DraftViewModel(storage))
        advanceUntilIdle()
        assertEquals(Mood.GREAT, reopened.mood)
        reopened.clearSavedContent("changed", listOf("ide"), Mood.LOW)
        advanceUntilIdle()
        assertEquals(Mood.GREAT, storage.draft.mood)
        reopened.clearSavedContent("changed", listOf("ide"), Mood.GREAT)
        advanceUntilIdle()
        assertEquals(ThoughtDraft(), storage.draft)
    }

    @Test fun dashboardRefreshesMoodAfterEditAndRetainsItOnFailure() = runTest(main.dispatcher) {
        val repo = FakeThoughtRepository().apply {
            notes += note("one", mood = Mood.GOOD)
            moodSummaryResult = MoodSummary(1, 0, listOf(MoodCount(Mood.GOOD, 1)))
        }
        val vm = track(DashboardViewModel(repo))
        advanceUntilIdle()
        assertEquals(Mood.GOOD, vm.summary!!.moodSummary.counts.single().mood)
        repo.moodSummaryResult = MoodSummary(1, 0, listOf(MoodCount(Mood.LOW, 1)))
        repo.updateThought("one", "Changed", mood = Mood.LOW)
        advanceUntilIdle()
        assertEquals(Mood.LOW, vm.summary!!.moodSummary.counts.single().mood)
        repo.failSummary = true
        vm.loadDashboard()
        advanceUntilIdle()
        assertEquals(Mood.LOW, vm.summary!!.moodSummary.counts.single().mood)
        assertNotNull(vm.errorMessage)
    }

    @Test fun dashboardDecodesWeeklyMoodContractAndOlderPayloads() {
        val base = """"totalThoughts":1,"todayThoughts":1,"activeDays":1,"totalWords":2,"weeklyActivity":[],"recentThoughts":[]"""
        assertEquals(MoodSummary(), Json.decodeFromString<DashboardSummary>("{$base}").moodSummary)
        val current = Json.decodeFromString<DashboardSummary>(
            """{$base,"moodSummary":{"total":1,"unrated":2,"counts":[{"mood":"good","total":1}],"days":[{"date":"2026-12-07","total":1,"counts":[{"mood":"good","total":1}]}]}}"""
        )
        assertEquals(1, current.moodSummary.total)
        assertEquals(2, current.moodSummary.unrated)
        assertEquals(Mood.GOOD, current.moodSummary.days.single().counts.single().mood)
    }
}
