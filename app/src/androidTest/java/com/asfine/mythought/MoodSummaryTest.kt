package com.asfine.mythought

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.asfine.mythought.data.model.*
import com.asfine.mythought.ui.dashboard.components.WeeklyMoodCard
import org.junit.Rule
import org.junit.Test

class MoodSummaryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptySummaryInvitesRecordingWithoutInventingDominantMood() {
        compose.setContent {
            MaterialTheme { WeeklyMoodCard(MoodSummary(unrated = 3)) }
        }
        compose.onNodeWithText("0 catatan dengan mood • 3 tanpa mood").assertExists()
        compose.onNodeWithText("Belum ada mood dalam 7 hari ini. Pilih mood saat menulis catatan.").assertExists()
        compose.onNodeWithText("Paling sering:", substring = true).assertDoesNotExist()
    }

    @Test fun summaryShowsTiesCountsAndDaysWithoutMood() {
        val counts = Mood.entries.map { MoodCount(it, if (it == Mood.GOOD || it == Mood.LOW) 2 else 0) }
        val summary = MoodSummary(4, 1, counts, listOf(
            MoodDay("2026-12-06"),
            MoodDay("2026-12-07", 4, counts)
        ))
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) { WeeklyMoodCard(summary) }
            }
        }
        compose.onNodeWithText("4 catatan dengan mood • 1 tanpa mood").assertExists()
        compose.onNodeWithText("Paling sering: Sedih, Senang").assertExists()
        compose.onAllNodesWithText("2 catatan").assertCountEquals(2)
        compose.onNodeWithText("Belum ada mood").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("4 catatan • Sedih, Senang").performScrollTo().assertIsDisplayed()
    }
}
