package com.asfine.mythought.data.repository

import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.data.SupabaseProvider
import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.model.Thought
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.postgrest

class ThoughtRepository : ThoughtDataSource {
    private val client = SupabaseProvider.client
    override val changes = ThoughtChanges.changes

    override suspend fun saveThought(content: String) {
        ThoughtContent.requireValid(content)
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: error("Sesi login tidak ditemukan. Silakan login ulang.")

        client
            .from("thoughts")
            .insert(
                mapOf(
                    "content" to content,
                    "user_id" to userId
                )
            )
        ThoughtChanges.notifyChanged()
    }
    override suspend fun getThoughts(offset: Int, pageSize: Int): List<Thought> {
        require(offset >= 0 && pageSize in 1..100)
        return client
            .from("thoughts")
            .select {
                order(
                    column = "created_at",
                    order = Order.DESCENDING
                )
                order("id", Order.DESCENDING)
                range(offset.toLong()..(offset.toLong() + pageSize - 1))
            }
            .decodeList()
    }
    override suspend fun getThoughtById(id: String): Thought {
        return client
            .from("thoughts")
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingle()
    }

    override suspend fun updateThought(
        id: String,
        content: String
    ) {
        ThoughtContent.requireValid(content)
        client
            .from("thoughts")
            .update(
                {
                    set("content", content)
                }
            ) {
                filter {
                    eq("id", id)
                }
            }
        ThoughtChanges.notifyChanged()
    }
    override suspend fun deleteThought(
        id: String
    ) {
        client
            .from("thoughts")
            .delete {
                filter {
                    eq("id", id)
                }
            }
        ThoughtChanges.notifyChanged()
    }
    override suspend fun getDashboardSummary(): DashboardSummary =
        client.postgrest.rpc("get_dashboard_summary").decodeAs<DashboardSummary>()
}
