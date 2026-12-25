package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.NotificationDto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.UnreadCountDto
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class NotificationWithActor(
    val notification: NotificationDto,
    val actor: ProfileDto?
)

@Serializable
private data class IdOnlyDto(val id: String)

class NotificationRepository {

    private val client = SupabaseClientProvider.client
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchNotifications(limit: Int = 20, offset: Int = 0): List<NotificationWithActor> {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val safeOffset = offset.coerceAtLeast(0).toLong()

        val response = client.postgrest.from("notifications")
            .select {
                order("created_at", Order.DESCENDING)
                order("id", Order.DESCENDING)
                range(safeOffset, safeOffset + safeLimit - 1)
            }
        val items = json.decodeFromString<List<NotificationDto>>(response.data)
        if (items.isEmpty()) return emptyList()

        val actorIds = items.map { it.sourceActorId }.distinct()
        val actors = fetchPublicProfiles(actorIds)
        return items.map { NotificationWithActor(notification = it, actor = actors[it.sourceActorId]) }
    }

    suspend fun markNotificationRead(notificationId: String): NotificationDto {
        val params = buildJsonObject {
            put("p_notification_id", notificationId)
        }
        val response = client.postgrest.rpc("mark_notification_read", params)
        return json.decodeFromString<NotificationDto>(response.data)
    }

    suspend fun getUnreadCount(): Int {
        val response = client.postgrest.rpc("get_unread_count")
        return json.decodeFromString<UnreadCountDto>(response.data).count
    }

    suspend fun isPostAvailable(postId: String): Boolean {
        val response = client.postgrest.from("discussion_posts")
            .select(Columns.list("id")) {
                filter { eq("id", postId) }
            }
        return json.decodeFromString<List<IdOnlyDto>>(response.data).isNotEmpty()
    }

    suspend fun isActivityAvailable(activityId: String): Boolean {
        val response = client.postgrest.from("activities")
            .select(Columns.list("id")) {
                filter { eq("id", activityId) }
            }
        return json.decodeFromString<List<IdOnlyDto>>(response.data).isNotEmpty()
    }

    private suspend fun fetchPublicProfiles(userIds: List<String>): Map<String, ProfileDto> {
        if (userIds.isEmpty()) return emptyMap()
        return try {
            val response = client.postgrest.from("profiles")
                .select(Columns.list("id", "name", "faculty", "program", "cohort", "photo_path")) {
                    filter { isIn("id", userIds) }
                }
            json.decodeFromString<List<ProfileDto>>(response.data).associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }
}