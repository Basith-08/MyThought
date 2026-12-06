package com.asfine.mythought.viewmodel

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.repository.ThoughtDataSource
import com.asfine.mythought.data.repository.ThoughtRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val repository: ThoughtDataSource = ThoughtRepository()
) : ViewModel() {
    var summary by mutableStateOf<DashboardSummary?>(null)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private var request: Job? = null
    private var generation = 0

    init {
        viewModelScope.launch {
            repository.changes.collect { loadDashboard() }
        }
    }

    fun loadDashboard() {
        val current = ++generation
        request?.cancel()
        request = viewModelScope.launch {
            isRefreshing = true
            try {
                errorMessage = null
                val result = repository.getDashboardSummary()
                if (current == generation) summary = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Retain the last successful summary; an error is not an empty account.
                if (current == generation) errorMessage = "Dashboard gagal diperbarui. Tarik layar untuk mencoba lagi."
            } finally {
                if (current == generation) isRefreshing = false
            }
        }
    }
}
