package com.asfine.mythought.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    var isSaving by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private var request: Job? = null
    private var generation = 0

    init {
        viewModelScope.launch {
            repository.changes.collect { loadThoughts() }
        }
    }

    fun loadThoughts() {
        val current = ++generation
        request?.cancel()
        request = viewModelScope.launch {
            isRefreshing = true
            try {
                errorMessage = null
                val result = repository.getThoughts()
                if (current == generation) thoughts = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (current == generation) errorMessage = "Riwayat gagal dimuat. Silakan coba lagi."
            } finally {
                if (current == generation) isRefreshing = false
            }
        }
    }

    fun saveThought(content: String, onSuccess: (() -> Unit)? = null) {
        if (isSaving || content.isBlank()) return
        isSaving = true
        viewModelScope.launch {
            try {
                errorMessage = null
                repository.saveThought(content)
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
}
