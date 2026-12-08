package com.asfine.mythought

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.asfine.mythought.core.AppSettingsStore
import com.asfine.mythought.data.local.*
import com.asfine.mythought.data.repository.ThoughtRepository
import com.asfine.mythought.ui.write.JournalEditorRoute
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class CalmEditorTest {
    @get:Rule val compose=createComposeRule()
    @Test fun promptDismissalSurvivesRestorationAndNeverBecomesJournalContent() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val settings=AppSettingsStore(context)
        val original=runBlocking { settings.promptsEnabled.first() }
        val owner=UUID.randomUUID().toString()
        val name="calm-editor-$owner.db"
        val db=JournalStore(context,name)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            runBlocking { settings.setPromptsEnabled(true) }
            val session=EditorSession(owner,"new",db,ThoughtRepository(owner,db,{}),scope)
            runBlocking { withTimeout(5000) { session.state.first { it.loaded } } }
            val question=context.resources.getStringArray(R.array.opening_questions)[session.state.value.buffer.promptIndex]
            val restoration=StateRestorationTester(compose)
            restoration.setContent {
                MaterialTheme { JournalEditorRoute(owner,"new",session,db) {} }
            }
            compose.onNodeWithText(question).assertExists()
            compose.onNodeWithContentDescription("Isi catatan").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText,AnnotatedString("")))
            compose.onNodeWithText("Tutup pertanyaan").performScrollTo().performClick()
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithText(question).assertDoesNotExist()
            compose.onNodeWithContentDescription("Isi catatan").performScrollTo().performTextReplacement("Tulisan milikku")
            runBlocking { assertTrue(session.flush()) }
            assertEquals("Tulisan milikku",runBlocking { ThoughtRepository(owner,db,{}).allNotes().single().content })
            assertTrue(runBlocking { db.buffer(owner,"new")!!.promptDismissed })
        } finally {
            scope.cancel()
            db.close()
            context.deleteDatabase(name)
            runBlocking { settings.setPromptsEnabled(original) }
        }
    }
    @Test fun openingPromptPreferenceIsPersistedAcrossStoreInstances() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val store=AppSettingsStore(context)
        val original=store.promptsEnabled.first()
        try {
            store.setPromptsEnabled(false)
            assertFalse(AppSettingsStore(context).promptsEnabled.first())
            store.setPromptsEnabled(true)
            assertTrue(AppSettingsStore(context).promptsEnabled.first())
        } finally { store.setPromptsEnabled(original) }
    }
}
