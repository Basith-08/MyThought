package com.asfine.mythought.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.repository.ThoughtDataSource
import com.asfine.mythought.data.repository.ThoughtRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ThoughtViewModel(
    private val repository: ThoughtDataSource = ThoughtRepository()
) : ViewModel() {
    var thoughts by mutableStateOf<List<Thought>>(emptyList())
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
    private var generation = 0
    private var nextOffset = 0

    init {
        viewModelScope.launch { repository.changes.collect { loadThoughts() } }
    }

    fun loadThoughts() {
        ++generation
        request?.cancel()
        isLoadingMore = false
        isRefreshing = true
        fetchPage(offset = 0, replace = true)
    }

    fun loadMore() {
        if (isRefreshing || isLoadingMore || !hasMore) return
        isLoadingMore = true
        fetchPage(offset = nextOffset, replace = false)
    }

    private fun fetchPage(offset: Int, replace: Boolean) {
        val current = generation
        request = viewModelScope.launch {
            try {
                errorMessage = null
                val page = repository.getThoughts(offset, PAGE_SIZE)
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

    fun saveThought(content: String, tags: List<String> = emptyList(), onSuccess: (() -> Unit)? = null) {
        if (isSaving) return
        ThoughtContent.error(content)?.let { errorMessage = it; return }
        ThoughtTags.error(tags)?.let { errorMessage = it; return }
        isSaving = true
        viewModelScope.launch {
            try {
                errorMessage = null
                repository.saveThought(content, ThoughtTags.normalize(tags))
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
