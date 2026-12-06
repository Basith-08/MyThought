package com.asfine.mythought

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.ui.history.HistoryScreen
import org.junit.Rule
import org.junit.Test

class HistorySearchTest {
    @get:Rule val compose = createComposeRule()

    @Test fun combinesSearchAndTagAndResetsEmptyResults() {
        val query = mutableStateOf("")
        val selected = mutableStateOf<String?>(null)
        val notes = listOf(
            Thought("one", "Ide untuk pekerjaan", "2026-12-07T00:00:00Z", listOf("kerja")),
            Thought("two", "Catatan keluarga", "2026-12-07T00:00:00Z", listOf("rumah"))
        )
        compose.setContent {
            MaterialTheme {
                HistoryScreen(
                    thoughts = notes.filter {
                        it.content.contains(query.value, ignoreCase = true) &&
                            (selected.value == null || selected.value in it.tags)
                    },
                    searchQuery = query.value,
                    selectedTag = selected.value,
                    availableTags = listOf("kerja", "rumah"),
                    isLoadingTags = false,
                    tagsError = null,
                    onSearchChange = { query.value = it },
                    onTagSelected = { selected.value = it },
                    onResetFilters = { query.value = ""; selected.value = null },
                    onRetryTags = {},
                    isRefreshing = false,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = null,
                    onLoadMore = {},
                    onRefresh = {},
                    onThoughtClick = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Filter tag kerja").performClick()
        compose.onNodeWithContentDescription("Filter tag kerja").assertIsSelected()
        compose.onNodeWithText("Ide untuk pekerjaan").assertExists()
        compose.onNodeWithText("Catatan keluarga").assertDoesNotExist()
        compose.onNodeWithText("Cari isi catatan").performTextReplacement("tidak ditemukan")
        compose.onNodeWithText("Tidak ada hasil.").assertIsDisplayed()
        compose.onNodeWithText("Reset filter").performScrollTo().performClick()
        compose.onNodeWithText("Semua tag").assertIsSelected()
        compose.onNodeWithText("Cari isi catatan").assertTextContains("")
        compose.onNodeWithText("Tidak ada hasil.").assertDoesNotExist()
    }

    @Test fun emptyHistoryKeepsSearchAndEmptyMessageVisible() {
        compose.setContent {
            MaterialTheme {
                HistoryScreen(
                    thoughts = emptyList(), searchQuery = "", selectedTag = null,
                    availableTags = emptyList(), isLoadingTags = false, tagsError = null,
                    onSearchChange = {}, onTagSelected = {}, onResetFilters = {}, onRetryTags = {},
                    isRefreshing = false, isLoadingMore = false, hasMore = false,
                    errorMessage = null, onLoadMore = {}, onRefresh = {}, onThoughtClick = {}
                )
            }
        }
        compose.onNodeWithText("Cari isi catatan").assertIsDisplayed()
        compose.onNodeWithText("Belum ada catatan.").assertIsDisplayed()
        compose.onNodeWithText("Reset filter").assertDoesNotExist()
    }
}
