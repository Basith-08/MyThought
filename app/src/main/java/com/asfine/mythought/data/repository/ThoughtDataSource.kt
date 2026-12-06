package com.asfine.mythought.data.repository

import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.model.Mood

interface ThoughtDataSource {
    val changes: kotlinx.coroutines.flow.StateFlow<Long>
    suspend fun saveThought(content: String, tags: List<String> = emptyList(), mood: Mood? = null)
    suspend fun getThoughts(
        offset: Int = 0, pageSize: Int = 50,
        query: String = "", tag: String? = null
    ): List<Thought>
    suspend fun getTags(): List<String>
    suspend fun getThoughtById(id: String): Thought
    suspend fun updateThought(id: String, content: String, tags: List<String> = emptyList(), mood: Mood? = null)
    suspend fun deleteThought(id: String)
    suspend fun getDashboardSummary(): DashboardSummary
}
