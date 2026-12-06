package com.asfine.mythought.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.data.repository.ThoughtDataSource
import com.asfine.mythought.data.repository.ThoughtRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ThoughtViewModel(
    private val repository: ThoughtDataSource = ThoughtRepository()
) : ViewModel() {
    var thoughts by mutableStateOf<List<Thought>>(emptyList())
        private set
    var searchQuery by mutableStateOf("")
        private set
    var selectedTag by mutableStateOf<String?>(null)
        private set
    var availableTags by mutableStateOf<List<String>>(emptyList())
        private set
    var tagsError by mutableStateOf<String?>(null)
        private set
    var isLoadingTags by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(true)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private var request: Job? = null
    private var tagsRequest: Job? = null
    private var generation = 0
    private var tagsGeneration = 0
    private var nextOffset = 0

    init {
        viewModelScope.launch {
            repository.changes.collect {
                loadThoughts()
                loadTags()
            }
        }
    }

    fun updateSearchQuery(value: String) {
        val query = value.take(ThoughtTags.MAX_QUERY_LENGTH)
        if (query == searchQuery) return
        searchQuery = query
        refresh(clearResults = true, waitMillis = 300)
    }

    fun selectTag(value: String?) {
        val tag = value?.let { ThoughtTags.normalize(listOf(it)).singleOrNull() }
        if (tag == selectedTag) return
        selectedTag = tag
        refresh(clearResults = true)
    }

    fun resetFilters() {
        if (searchQuery.isEmpty() && selectedTag == null) return
        searchQuery = ""
        selectedTag = null
        refresh(clearResults = true)
    }

    fun loadTags() {
        val current = ++tagsGeneration
        tagsRequest?.cancel()
        tagsRequest = viewModelScope.launch {
            isLoadingTags = true
            try {
                tagsError = null
                val result = repository.getTags()
                if (current == tagsGeneration) availableTags = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current == tagsGeneration) tagsError = "Tag belum dapat dimuat."
            } finally {
                if (current == tagsGeneration) isLoadingTags = false
            }
        }
    }

    fun loadThoughts() = refresh(clearResults = false)

    private fun refresh(clearResults: Boolean, waitMillis: Long = 0) {
        ++generation
        request?.cancel()
        isLoadingMore = false
        isRefreshing = true
        if (clearResults) {
            thoughts = emptyList()
            nextOffset = 0
            hasMore = true
        }
        fetchPage(offset = 0, replace = true, waitMillis = waitMillis)
    }

    fun loadMore() {
        if (isRefreshing || isLoadingMore || !hasMore) return
        isLoadingMore = true
        fetchPage(offset = nextOffset, replace = false)
    }

    private fun fetchPage(offset: Int, replace: Boolean, waitMillis: Long = 0) {
        val current = generation
        val query = searchQuery.trim()
        val tag = selectedTag
        request = viewModelScope.launch {
            try {
                errorMessage = null
                if (waitMillis > 0) delay(waitMillis)
                val page = repository.getThoughts(offset, PAGE_SIZE, query, tag)
                if (current != generation) return@launch
                thoughts = (if (replace) page else thoughts + page).distinctBy { it.id }
                nextOffset = offset + page.size
                hasMore = page.size == PAGE_SIZE
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current == generation) errorMessage = "Riwayat gagal dimuat. Silakan coba lagi."
            } finally {
                if (current == generation) {
                    isRefreshing = false
                    isLoadingMore = false
                }
            }
        }
    }

    fun saveThought(content: String, tags: List<String> = emptyList(), mood: Mood? = null, onSuccess: (() -> Unit)? = null) {
        if (isSaving) return
        ThoughtContent.error(content)?.let { errorMessage = it; return }
        ThoughtTags.error(tags)?.let { errorMessage = it; return }
        isSaving = true
        viewModelScope.launch {
            try {
                errorMessage = null
                repository.saveThought(content, ThoughtTags.normalize(tags), mood)
                onSuccess?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage = "Catatan belum tersimpan. Periksa koneksi lalu coba lagi."
            } finally {
                isSaving = false
            }
        }
    }

    fun clearError() { errorMessage = null }
    companion object { const val PAGE_SIZE = 50 }
}
