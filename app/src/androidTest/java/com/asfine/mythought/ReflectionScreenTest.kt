package com.asfine.mythought

import androidx.compose.material3.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.asfine.mythought.data.local.JournalStore
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.repository.ThoughtRepository
import com.asfine.mythought.ui.dashboard.ReflectionScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.*
import java.util.UUID

class ReflectionScreenTest {
    @get:Rule val compose=createComposeRule()
    @Test fun offlineReflectionSupportsPartialDataEmptyWeekAndDetailNavigationWithLargeFont() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val owner=UUID.randomUUID().toString()
        val name="reflection-$owner.db"
        val db=JournalStore(context,name)
        val source=ThoughtRepository(owner,db,{})
        val today=LocalDate.now()
        val created=today.atTime(12,0).atZone(ZoneId.systemDefault()).toInstant().toString()
        val noteId=UUID.randomUUID().toString()
        val deleted=UUID.randomUUID().toString()
        var opened: String?=null
        try {
            runBlocking {
                source.saveStable(noteId,"Catatan untuk refleksi",emptyList(),Mood.GOOD,created)
                source.saveStable(deleted,"Sudah dihapus",emptyList(),null,created)
                source.deleteThought(deleted)
            }
            compose.setContent {
                val density=LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                    MaterialTheme(colorScheme=darkColorScheme()) {
                        ReflectionScreen(owner,source) { opened=it }
                    }
                }
            }
            compose.waitUntil(5000) { compose.onAllNodesWithText("1 catatan • 1 hari menulis").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Sudah dihapus").assertDoesNotExist()
            compose.onNodeWithText("Catatan untuk refleksi").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(noteId,opened) }
            compose.onNodeWithText("Minggu sebelumnya").performScrollTo().performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("Belum ada catatan minggu ini. Kamu bisa mulai kapan saja.").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Minggu ini").performScrollTo().performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("1 catatan • 1 hari menulis").fetchSemanticsNodes().isNotEmpty() }
        } finally { db.close(); context.deleteDatabase(name) }
    }
}
