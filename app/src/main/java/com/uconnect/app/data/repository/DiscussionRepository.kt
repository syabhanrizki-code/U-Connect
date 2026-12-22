package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.CommentDto
import com.uconnect.app.data.model.PostDto
import com.uconnect.app.data.model.ProfileDto
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

data class ForumPostItem(
    val post: PostDto,
    val author: ProfileDto?
)


data class ForumCommentItem(
    val comment: CommentDto,
    val author: ProfileDto?
)

class DiscussionRepository {

    private val client = SupabaseClientProvider.client
    private val json = Json { ignoreUnknownKeys = true }
    fun getCurrentUserId(): String? = client.auth.currentUserOrNull()?.id

    suspend fun fetchPosts(
        category: String? = null,
        limit: Int = 20,
        offset: Int = 0
    ): List<ForumPostItem> {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val safeOffset = offset.coerceAtLeast(0).toLong()

        val response = client.postgrest.from("discussion_posts")
            .select {
                if (!category.isNullOrBlank()) {
                    filter {
                        eq("category", category)
                    }
                }
                order("created_at", Order.DESCENDING)
                order("id", Order.DESCENDING)
                range(safeOffset, safeOffset + safeLimit - 1)
            }

        val posts = json.decodeFromString<List<PostDto>>(response.data)
        if (posts.isEmpty()) return emptyList()

        val profiles = fetchPublicProfiles(posts.map { it.authorId }.distinct())
        return posts.map { post ->
            ForumPostItem(post = post, author = profiles[post.authorId])
        }
    }

    suspend fun fetchPostDetail(postId: String): ForumPostItem? {
        val response = client.postgrest.from("discussion_posts")
            .select {
                filter {
                    eq("id", postId)
                }
            }

        val post = json.decodeFromString<List<PostDto>>(response.data).firstOrNull()
            ?: return null

        val profiles = fetchPublicProfiles(listOf(post.authorId))
        return ForumPostItem(post = post, author = profiles[post.authorId])
    }

    suspend fun fetchComments(
        postId: String,
        limit: Int = 20,
        offset: Int = 0
    ): List<ForumCommentItem> {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val safeOffset = offset.coerceAtLeast(0).toLong()

        val response = client.postgrest.from("discussion_comments")
            .select {
                filter {
                    eq("post_id", postId)
                }
                order("created_at", Order.ASCENDING)
                order("id", Order.ASCENDING)
                range(safeOffset, safeOffset + safeLimit - 1)
            }

        val comments = json.decodeFromString<List<CommentDto>>(response.data)
        if (comments.isEmpty()) return emptyList()

        val profiles = fetchPublicProfiles(comments.map { it.authorId }.distinct())
        return comments.map { comment ->
            ForumCommentItem(comment = comment, author = profiles[comment.authorId])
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
}