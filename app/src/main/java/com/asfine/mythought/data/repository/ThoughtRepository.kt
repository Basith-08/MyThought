package com.asfine.mythought.data.repository

import com.asfine.mythought.core.ThoughtContent
import com.asfine.mythought.core.ThoughtTags
import com.asfine.mythought.data.SupabaseProvider
import com.asfine.mythought.data.model.DashboardSummary
import com.asfine.mythought.data.model.Thought
import com.asfine.mythought.data.model.Mood
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class NewThought(
    val content: String,
    @SerialName("user_id") val userId: String,
    val tags: List<String>,
    val mood: Mood?
)

class ThoughtRepository : ThoughtDataSource {
    private val client = SupabaseProvider.client
    override val changes = ThoughtChanges.changes

    override suspend fun saveThought(content: String, tags: List<String>, mood: Mood?) {
        ThoughtContent.requireValid(content)
        val normalized = ThoughtTags.requireValid(tags)
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: error("Sesi login tidak ditemukan. Silakan login ulang.")
        client.from("thoughts").insert(NewThought(content, userId, normalized, mood))
        ThoughtChanges.notifyChanged()
    }

    override suspend fun getThoughts(
        offset: Int, pageSize: Int, query: String, tag: String?
    ): List<Thought> {
        require(offset >= 0 && pageSize in 1..100)
        return client.postgrest.rpc(
            "search_thoughts",
            buildJsonObject {
                put("p_query", query.trim().take(ThoughtTags.MAX_QUERY_LENGTH))
                put("p_tag", tag?.let { ThoughtTags.normalize(listOf(it)).singleOrNull() })
                put("p_offset", offset)
                put("p_limit", pageSize)
            }
        ).decodeList()
    }

    override suspend fun getTags(): List<String> =
        client.postgrest.rpc("get_thought_tags").decodeAs<List<String>>()

    override suspend fun getThoughtById(id: String): Thought =
        client.from("thoughts").select { filter { eq("id", id) } }.decodeSingle()

    override suspend fun updateThought(id: String, content: String, tags: List<String>, mood: Mood?) {
        ThoughtContent.requireValid(content)
        val normalized = ThoughtTags.requireValid(tags)
        client.from("thoughts").update({
            set("content", content)
            set("tags", normalized)
            set("mood", mood?.code)
        }) { filter { eq("id", id) } }
        ThoughtChanges.notifyChanged()
    }

    override suspend fun deleteThought(id: String) {
        client.from("thoughts").delete { filter { eq("id", id) } }
        ThoughtChanges.notifyChanged()
    }

    override suspend fun getDashboardSummary(): DashboardSummary =
        client.postgrest.rpc("get_dashboard_summary").decodeAs<DashboardSummary>()
}
