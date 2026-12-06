package com.asfine.mythought

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.asfine.mythought.data.DraftStore
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.model.ThoughtDraft
import com.asfine.mythought.ui.detail.ThoughtDetailScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class JournalBehaviorTest {
    @get:Rule val compose = createComposeRule()
    private val thought = Thought("one", "Original", "2026-12-07T01:00:00Z")

    @Test fun editDraftSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme {
                ThoughtDetailScreen(thought, false, false, null, { _, _, _, _ -> }, {})
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithContentDescription("Isi catatan").performTextReplacement("Unsaved draft")
        compose.onNodeWithText("Tag (opsional)").performScrollTo().performTextReplacement("pekerjaan, ide")
        compose.onNodeWithContentDescription("Mood Senang").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription("Isi catatan").assertTextContains("Unsaved draft")
        compose.onNodeWithText("Tag (opsional)").assertTextContains("pekerjaan, ide")
        compose.onNodeWithContentDescription("Mood Senang").assertIsSelected()
    }

    @Test fun failedSaveKeepsEditorAndDisplaysError() {
        val error = mutableStateOf<String?>(null)
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(
                    thought, false, false, error.value,
                    onUpdate = { _, _, _, _ -> error.value = "Belum tersimpan" },
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithContentDescription("Isi catatan").performTextReplacement("Changed")
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Isi catatan").assertTextContains("Changed")
        compose.onNodeWithText("Belum tersimpan").performScrollTo().assertIsDisplayed()
    }

    @Test fun editingCanChangeAndRemoveTags() {
        val displayed = mutableStateOf(thought.copy(tags = listOf("work")))
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(
                    displayed.value, false, false, null,
                    onUpdate = { content, tags, mood, done ->
                        displayed.value = displayed.value.copy(content = content, tags = tags, mood = mood)
                        done()
                    },
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithText("#work").assertIsDisplayed()
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithText("Tag (opsional)").performScrollTo().performTextReplacement("Family, IDE")
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        compose.onNodeWithText("#family").assertExists()
        compose.onNodeWithText("#ide").assertExists()
        compose.onNodeWithText("Edit").performScrollTo().performClick()
        compose.onNodeWithText("Tag (opsional)").performScrollTo().performTextClearance()
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        compose.onNodeWithText("#family").assertDoesNotExist()
    }

    @Test fun editingCanChangeAndClearMood() {
        val displayed = mutableStateOf(thought.copy(mood = Mood.GOOD))
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(
                    displayed.value, false, false, null,
                    onUpdate = { content, tags, mood, done ->
                        displayed.value = displayed.value.copy(content = content, tags = tags, mood = mood)
                        done()
                    },
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Mood Senang").assertExists()
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithContentDescription("Mood Sedih").performScrollTo().performClick()
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Mood Sedih").assertExists()
        compose.onNodeWithText("Edit").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Mood Tanpa mood").performScrollTo().performClick()
        compose.onNodeWithText("Simpan").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Mood Sedih").assertDoesNotExist()
        compose.runOnIdle { assertNull(displayed.value.mood) }
    }

    @Test fun deletionRequiresExplicitConfirmation() {
        var deletes = 0
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(thought, false, false, null, { _, _, _, _ -> }, { deletes++ })
            }
        }
        compose.onNodeWithText("Hapus").performClick()
        compose.onNodeWithText("Hapus catatan?").assertIsDisplayed()
        assertEquals(0, deletes)
        compose.onNodeWithText("Batal").performClick()
        assertEquals(0, deletes)
        compose.onNodeWithText("Hapus").performClick()
        compose.onNode(hasText("Hapus") and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { assertEquals(1, deletes) }
    }

    @Test fun lockingHidesPrivateContentWithoutDiscardingEditor() {
        val unlocked = mutableStateOf(true)
        var backgroundClicks = 0
        compose.setContent {
            MaterialTheme {
                com.asfine.mythought.ui.components.ProtectedContent(
                    isUnlocked = unlocked.value,
                    lockedContent = {
                        androidx.compose.material3.Button(onClick = { unlocked.value = true }) {
                            androidx.compose.material3.Text("Unlock")
                        }
                    }
                ) {
                    ThoughtDetailScreen(thought, false, false, null, { _, _, _, _ -> }, { backgroundClicks++ })
                }
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNodeWithContentDescription("Isi catatan").performTextReplacement("Private draft")
        compose.runOnIdle { unlocked.value = false }
        compose.onNodeWithContentDescription("Isi catatan").assertDoesNotExist()
        compose.onNodeWithText("Hapus").assertDoesNotExist()
        compose.onNodeWithText("Unlock").performClick()
        compose.onNodeWithContentDescription("Isi catatan").assertTextContains("Private draft")
        compose.runOnIdle { assertEquals(0, backgroundClicks) }
    }

    @Test fun diskDraftsAreIsolatedByAccountAndRestoredByNewStore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val aliceId = "test-${UUID.randomUUID()}"
        val bobId = "test-${UUID.randomUUID()}"
        val alice = DraftStore(context, aliceId)
        val bob = DraftStore(context, bobId)
        try {
            alice.saveDraft(ThoughtDraft("Alice private draft", "ide", Mood.GOOD))
            bob.saveDraft(ThoughtDraft("Bob private draft", "", Mood.LOW))
            assertEquals(Mood.GOOD, DraftStore(context, aliceId).loadDraft().mood)
            assertEquals(Mood.LOW, DraftStore(context, bobId).loadDraft().mood)
            assertEquals("Alice private draft", DraftStore(context, aliceId).load())
            assertEquals("Bob private draft", DraftStore(context, bobId).load())
            alice.save("")
            assertEquals("", alice.load())
            assertNull(alice.loadDraft().mood)
            assertEquals(Mood.LOW, bob.loadDraft().mood)
            assertEquals("Bob private draft", bob.load())
        } finally {
            alice.save("")
            bob.save("")
        }
    }
}
