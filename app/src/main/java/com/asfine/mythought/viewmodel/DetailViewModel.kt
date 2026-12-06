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
import kotlinx.coroutines.launch

class DetailViewModel(
    private val repository: ThoughtDataSource = ThoughtRepository()
) : ViewModel() {
    var thought by mutableStateOf<Thought?>(null)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var isDeleting by mutableStateOf(false)
        private set
    private var loadJob: Job? = null
    private var generation = 0

    fun load(id: String) {
        if (isSaving || isDeleting) return
        val current = ++generation
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            isLoading = true
            try {
                errorMessage = null
                val result = repository.getThoughtById(id)
                if (current == generation) thought = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current == generation) errorMessage = "Catatan gagal dimuat. Periksa koneksi lalu coba lagi."
            } finally {
                if (current == generation) isLoading = false
            }
        }
    }

    fun deleteThought(id: String, onSuccess: () -> Unit) {
        if (isLoading || isSaving || isDeleting) return
        isDeleting = true
        viewModelScope.launch {
            try {
                errorMessage = null
                repository.deleteThought(id)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage = "Catatan belum terhapus. Silakan coba lagi."
            } finally {
                isDeleting = false
            }
        }
    }

    fun updateThought(id: String, content: String, tags: List<String> = thought?.tags.orEmpty(), mood: Mood? = thought?.mood, onSuccess: () -> Unit) {
        if (isLoading || isSaving || isDeleting) return
        ThoughtContent.error(content)?.let { errorMessage = it; return }
        ThoughtTags.error(tags)?.let { errorMessage = it; return }
        val normalizedTags = ThoughtTags.normalize(tags)
        isSaving = true
        viewModelScope.launch {
            try {
                errorMessage = null
                repository.updateThought(id, content, normalizedTags, mood)
                thought = thought?.copy(content = content, tags = normalizedTags, mood = mood)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage = "Perubahan belum tersimpan. Tulisanmu tetap ada; coba lagi."
            } finally {
                isSaving = false
            }
        }
    }
}
