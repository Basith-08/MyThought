package com.asfine.mythought.data.sync

import com.asfine.mythought.data.SupabaseProvider
import com.asfine.mythought.data.local.LocalRecord
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.*

class SupabaseSyncRemote : SyncRemote {
    override suspend fun push(owner: String, record: LocalRecord): SyncReply =
        SupabaseProvider.client.postgrest.rpc("sync_thought", buildJsonObject {
            put("p_owner",owner); put("p_operation",record.operation); put("p_id",record.note.id)
            put("p_base",record.base); put("p_deleted",record.deleted)
            put("p_content",record.note.content); put("p_created",record.note.createdAt)
            put("p_tags",JsonArray(record.note.tags.map(::JsonPrimitive)))
            put("p_mood",record.note.mood?.code)
        }).decodeAs<SyncReply>()
    override suspend fun pull(owner: String, after: String?): List<RemoteThought> =
        SupabaseProvider.client.postgrest.rpc("pull_thoughts",buildJsonObject {
            put("p_owner",owner); put("p_after",after)
        }).decodeList()
}
