package com.asfine.mythought.data.repository

import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.model.Thought

interface ThoughtDataSource {
    val changes: kotlinx.coroutines.flow.StateFlow<Long>
    suspend fun saveThought(content: String)
    suspend fun getThoughts(offset: Int = 0, pageSize: Int = 50): List<Thought>
    suspend fun getThoughtById(id: String): Thought
    suspend fun updateThought(id: String, content: String)
    suspend fun deleteThought(id: String)
    suspend fun getDashboardSummary(): DashboardSummary
}
