package com.asfine.mythought.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import com.asfine.mythought.data.model.ThoughtDraft
import com.asfine.mythought.data.model.Mood

private val Context.draftDataStore by preferencesDataStore(name = "thought_drafts")

interface DraftStorage {
    suspend fun load(): String
    suspend fun save(content: String)
    suspend fun loadDraft(): ThoughtDraft = ThoughtDraft(load())
    suspend fun saveDraft(draft: ThoughtDraft) { save(draft.content) }
}

/** Drafts are kept in app-private storage and separated by authenticated user ID. */
class DraftStore(context: Context, userId: String) : DraftStorage {
    private val appContext = context.applicationContext
    private val key = stringPreferencesKey("draft_$userId")
    private val tagsKey = stringPreferencesKey("draft_tags_$userId")
    private val moodKey = stringPreferencesKey("draft_mood_$userId")
    override suspend fun load() = loadDraft().content
    override suspend fun save(content: String) = saveDraft(ThoughtDraft(content))

    override suspend fun loadDraft(): ThoughtDraft {
        val preferences = appContext.draftDataStore.data.first()
        // Existing drafts stored as plain content remain compatible.
        return ThoughtDraft(preferences[key].orEmpty(), preferences[tagsKey].orEmpty(), Mood.fromCode(preferences[moodKey]))
    }

    override suspend fun saveDraft(draft: ThoughtDraft) {
        appContext.draftDataStore.edit { preferences ->
            if (draft.content.isEmpty()) preferences.remove(key) else preferences[key] = draft.content
            if (draft.tagsText.isEmpty()) preferences.remove(tagsKey) else preferences[tagsKey] = draft.tagsText
            if (draft.mood == null) preferences.remove(moodKey) else preferences[moodKey] = draft.mood.code
        }
    }
}
