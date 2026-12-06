package com.asfine.mythought.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asfine.mythought.data.DraftStorage
import com.asfine.mythought.data.model.ThoughtDraft
import com.asfine.mythought.data.model.Mood
import com.asfine.mythought.core.ThoughtTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

class DraftViewModel(private val storage: DraftStorage) : ViewModel() {
    var content by mutableStateOf("")
        private set
    var tagsText by mutableStateOf("")
        private set
    var mood by mutableStateOf<Mood?>(null)
        private set
    var isLoaded by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    private val writes = Channel<ThoughtDraft>(Channel.CONFLATED)

    init {
        load()
        viewModelScope.launch {
            for (value in writes) {
                try {
                    storage.saveDraft(value)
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
                val draft = storage.loadDraft()
                content = draft.content
                tagsText = draft.tagsText
                mood = draft.mood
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
        writes.trySend(ThoughtDraft(content, tagsText, mood))
    }

    fun updateTags(value: String) {
        if (!isLoaded || value.length > 500) return
        tagsText = value
        writes.trySend(ThoughtDraft(content, tagsText, mood))
    }

    fun updateMood(value: Mood?) {
        if (!isLoaded) return
        mood = value
        writes.trySend(ThoughtDraft(content, tagsText, mood))
    }

    fun clearSavedContent(saved: String, savedTags: List<String> = emptyList(), savedMood: Mood? = null) {
        if (content == saved && ThoughtTags.parse(tagsText) == ThoughtTags.normalize(savedTags) && mood == savedMood) {
            content = ""
            tagsText = ""
            mood = null
            writes.trySend(ThoughtDraft())
        }
    }
}
