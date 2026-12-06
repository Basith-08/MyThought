package com.asfine.mythought.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.data.DraftStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class DraftViewModel(private val storage: DraftStorage) : ViewModel() {
    var content by mutableStateOf("")
        private set
    var isLoaded by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private val writes = Channel<String>(Channel.CONFLATED)

    init {
        load()
        viewModelScope.launch {
            for (value in writes) {
                try {
                    storage.save(value)
                    errorMessage = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    errorMessage = "Draft belum tersimpan di perangkat. Coba ubah tulisan lagi."
                }
            }
        }
    }

    fun load() {
        if (isLoaded) return
        viewModelScope.launch {
            try {
                content = storage.load()
                isLoaded = true
                errorMessage = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage = "Draft gagal dimuat. Coba lagi sebelum menulis."
            }
        }
    }

    fun update(value: String) {
        if (!isLoaded || value.length > 5000) return
        content = value
        writes.trySend(value)
    }

    fun clearSavedContent(saved: String) {
        if (content == saved) update("")
    }
}
