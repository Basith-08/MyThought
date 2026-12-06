package com.asfine.mythought

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.asfine.mythought.data.DraftStore
import com.asfine.mythought.data.model.Thought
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
                ThoughtDetailScreen(thought, false, false, null, { _, _ -> }, {})
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Unsaved draft")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNode(hasSetTextAction()).assertTextContains("Unsaved draft")
    }

    @Test fun failedSaveKeepsEditorAndDisplaysError() {
        val error = mutableStateOf<String?>(null)
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(
                    thought, false, false, error.value,
                    onUpdate = { _, _ -> error.value = "Belum tersimpan" },
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Changed")
        compose.onNodeWithText("Simpan").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("Changed")
        compose.onNodeWithText("Belum tersimpan").assertIsDisplayed()
    }

    @Test fun deletionRequiresExplicitConfirmation() {
        var deletes = 0
        compose.setContent {
            MaterialTheme {
                ThoughtDetailScreen(thought, false, false, null, { _, _ -> }, { deletes++ })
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
                    ThoughtDetailScreen(thought, false, false, null, { _, _ -> }, { backgroundClicks++ })
                }
            }
        }
        compose.onNodeWithText("Edit").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Private draft")
        compose.runOnIdle { unlocked.value = false }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Hapus").assertDoesNotExist()
        compose.onNodeWithText("Unlock").performClick()
        compose.onNode(hasSetTextAction()).assertTextContains("Private draft")
        compose.runOnIdle { assertEquals(0, backgroundClicks) }
    }

    @Test fun diskDraftsAreIsolatedByAccountAndRestoredByNewStore() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val aliceId = "test-${UUID.randomUUID()}"
        val bobId = "test-${UUID.randomUUID()}"
        val alice = DraftStore(context, aliceId)
        val bob = DraftStore(context, bobId)
        try {
            alice.save("Alice private draft")
            bob.save("Bob private draft")
            assertEquals("Alice private draft", DraftStore(context, aliceId).load())
            assertEquals("Bob private draft", DraftStore(context, bobId).load())
            alice.save("")
            assertEquals("", alice.load())
            assertEquals("Bob private draft", bob.load())
        } finally {
            alice.save("")
            bob.save("")
        }
    }
}
