package com.asfine.mythought.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.draftDataStore by preferencesDataStore(name = "thought_drafts")

interface DraftStorage {
    suspend fun load(): String
    suspend fun save(content: String)
}

/** Drafts are kept in app-private storage and separated by authenticated user ID. */
class DraftStore(context: Context, userId: String) : DraftStorage {
    private val appContext = context.applicationContext
    private val key = stringPreferencesKey("draft_$userId")
    override suspend fun load() = appContext.draftDataStore.data.first()[key].orEmpty()
    override suspend fun save(content: String) {
        appContext.draftDataStore.edit { preferences ->
            if (content.isEmpty()) preferences.remove(key) else preferences[key] = content
        }
    }
}
