package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.model.CommentDto
import com.uconnect.app.data.model.MeDto
import com.uconnect.app.data.model.PostDto
import com.uconnect.app.data.model.PostLikeRowDto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.TogglePostLikeAckDto
import com.uconnect.app.data.model.UnreadCountDto
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class DiscussionPostWithAuthor(
    val post: PostDto,
    val author: ProfileDto?,
    val commentCount: Int = 0,
    val latestComment: CommentDto? = null,
    val latestCommentAuthor: ProfileDto? = null,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false
)

class HomeRepository {

    private val client = SupabaseClientProvider.client
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getMe(): MeDto {
        val response = client.postgrest.rpc("get_me")
        return json.decodeFromString<MeDto>(response.data)
    }

    suspend fun fetchUpcomingActivities(limit: Long = 5): List<ActivityDto> {
        val params = buildJsonObject {
            put("p_upcoming", true)
            put("p_limit", limit)
            put("p_offset", 0)
            put("p_search", JsonNull)
            put("p_category", JsonNull)
            put("p_type", JsonNull)
        }
        val response = client.postgrest.rpc("list_activities", params)
        return json.decodeFromString<List<ActivityDto>>(response.data)
    }

    suspend fun fetchLatestDiscussions(limit: Long = 5): List<DiscussionPostWithAuthor> {
        val response = client.postgrest.from("discussion_posts")
            .select {
                order("created_at", Order.DESCENDING)
                order("id", Order.DESCENDING)
                limit(limit)
            }
        val posts = json.decodeFromString<List<PostDto>>(response.data)
        if (posts.isEmpty()) return emptyList()

        val postIds = posts.map { it.id }
        val commentsByPost = fetchCommentsForPosts(postIds)
        val likesByPost = fetchLikesForPosts(postIds)
        val currentUserId = client.auth.currentUserOrNull()?.id
        val userIds = buildSet {
            posts.forEach { add(it.authorId) }
            commentsByPost.values.forEach { list ->
                list.firstOrNull()?.let { add(it.authorId) }
            }
        }.toList()
        val profilesById = fetchPublicProfiles(userIds)

        return posts.map { post ->
            val postComments = commentsByPost[post.id].orEmpty()
            val postLikes = likesByPost[post.id].orEmpty()
            val latest = postComments.firstOrNull()
            DiscussionPostWithAuthor(
                post = post,
                author = profilesById[post.authorId],
                commentCount = postComments.size,
                latestComment = latest,
                latestCommentAuthor = latest?.let { profilesById[it.authorId] },
                likeCount = postLikes.size,
                isLikedByMe = currentUserId != null && postLikes.any { it.userId == currentUserId }
            )
        }
    }

    suspend fun togglePostLike(postId: String): TogglePostLikeAckDto {
        val params = buildJsonObject {
            put("p_post_id", postId)
        }
        val response = client.postgrest.rpc("toggle_post_like", params)
        return json.decodeFromString<TogglePostLikeAckDto>(response.data)
    }

    private suspend fun fetchLikesForPosts(postIds: List<String>): Map<String, List<PostLikeRowDto>> {
        if (postIds.isEmpty()) return emptyMap()
        return try {
            val response = client.postgrest.from("discussion_post_likes")
                .select(Columns.list("post_id", "user_id")) {
                    filter {
                        isIn("post_id", postIds)
                    }
                }
            json.decodeFromString<List<PostLikeRowDto>>(response.data).groupBy { it.postId }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun fetchCommentsForPosts(postIds: List<String>): Map<String, List<CommentDto>> {
        if (postIds.isEmpty()) return emptyMap()
        return try {
            val response = client.postgrest.from("discussion_comments")
                .select {
                    filter {
                        isIn("post_id", postIds)
                    }
                    order("created_at", Order.DESCENDING)
                    order("id", Order.DESCENDING)
                }
            json.decodeFromString<List<CommentDto>>(response.data).groupBy { it.postId }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private suspend fun fetchPublicProfiles(userIds: List<String>): Map<String, ProfileDto> {
        if (userIds.isEmpty()) return emptyMap()
        return try {
            val response = client.postgrest.from("profiles")
                .select(Columns.list("id", "name", "faculty", "program", "cohort", "photo_path")) {
                    filter {
                        isIn("id", userIds)
                    }
                }
            json.decodeFromString<List<ProfileDto>>(response.data).associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun fetchUnreadNotificationCount(): Int {
        val response = client.postgrest.rpc("get_unread_count")
        return json.decodeFromString<UnreadCountDto>(response.data).count
    }
}