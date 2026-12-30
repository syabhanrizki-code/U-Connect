package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.CommentDto
import com.uconnect.app.data.model.OkAckDto
import com.uconnect.app.data.model.PostDto
import com.uconnect.app.data.model.PostLikeRowDto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.ReportAckDto
import com.uconnect.app.data.model.TogglePostLikeAckDto
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ForumPostItem(
    val post: PostDto,
    val author: ProfileDto?,
    val commentCount: Int = 0,
    val latestComment: CommentDto? = null,
    val latestCommentAuthor: ProfileDto? = null,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false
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

        val postIds = posts.map { it.id }
        val commentsByPost = fetchCommentsForPosts(postIds)
        val likesByPost = fetchLikesForPosts(postIds)
        val currentUserId = getCurrentUserId()
        val userIds = buildSet {
            posts.forEach { add(it.authorId) }
            commentsByPost.values.forEach { list ->
                list.firstOrNull()?.let { add(it.authorId) }
            }
        }.toList()
        val profiles = fetchPublicProfiles(userIds)

        return posts.map { post ->
            val postComments = commentsByPost[post.id].orEmpty()
            val postLikes = likesByPost[post.id].orEmpty()
            val latest = postComments.firstOrNull()
            ForumPostItem(
                post = post,
                author = profiles[post.authorId],
                commentCount = postComments.size,
                latestComment = latest,
                latestCommentAuthor = latest?.let { profiles[it.authorId] },
                likeCount = postLikes.size,
                isLikedByMe = currentUserId != null && postLikes.any { it.userId == currentUserId }
            )
        }
    }

    suspend fun fetchPostsByAuthor(
        authorId: String,
        limit: Int = 20,
        offset: Int = 0
    ): List<ForumPostItem> {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val safeOffset = offset.coerceAtLeast(0).toLong()

        val response = client.postgrest.from("discussion_posts")
            .select {
                filter {
                    eq("author_id", authorId)
                }
                order("created_at", Order.DESCENDING)
                order("id", Order.DESCENDING)
                range(safeOffset, safeOffset + safeLimit - 1)
            }

        val posts = json.decodeFromString<List<PostDto>>(response.data)
        if (posts.isEmpty()) return emptyList()

        val postIds = posts.map { it.id }
        val commentsByPost = fetchCommentsForPosts(postIds)
        val likesByPost = fetchLikesForPosts(postIds)
        val currentUserId = getCurrentUserId()
        val userIds = buildSet {
            posts.forEach { add(it.authorId) }
            commentsByPost.values.forEach { list ->
                list.firstOrNull()?.let { add(it.authorId) }
            }
        }.toList()
        val profiles = fetchPublicProfiles(userIds)

        return posts.map { post ->
            val postComments = commentsByPost[post.id].orEmpty()
            val postLikes = likesByPost[post.id].orEmpty()
            val latest = postComments.firstOrNull()
            ForumPostItem(
                post = post,
                author = profiles[post.authorId],
                commentCount = postComments.size,
                latestComment = latest,
                latestCommentAuthor = latest?.let { profiles[it.authorId] },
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
        val likes = fetchLikesForPosts(listOf(post.id))[post.id].orEmpty()
        val currentUserId = getCurrentUserId()
        return ForumPostItem(
            post = post,
            author = profiles[post.authorId],
            likeCount = likes.size,
            isLikedByMe = currentUserId != null && likes.any { it.userId == currentUserId }
        )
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

    suspend fun createPost(
        title: String,
        body: String,
        category: String
    ): PostDto {
        val params = buildJsonObject {
            put("p_title", title)
            put("p_body", body)
            put("p_category", category)
        }
        val response = client.postgrest.rpc("create_post", params)
        return json.decodeFromString<PostDto>(response.data)
    }

    suspend fun editPost(
        postId: String,
        title: String,
        body: String,
        category: String
    ): PostDto {
        val params = buildJsonObject {
            put("p_post_id", postId)
            put("p_title", title)
            put("p_body", body)
            put("p_category", category)
        }
        val response = client.postgrest.rpc("edit_post", params)
        return json.decodeFromString<PostDto>(response.data)
    }

    suspend fun deletePost(postId: String): Boolean {
        val params = buildJsonObject {
            put("p_post_id", postId)
        }
        val response = client.postgrest.rpc("delete_post", params)
        return json.decodeFromString<OkAckDto>(response.data).ok
    }

    suspend fun createComment(
        postId: String,
        body: String
    ): CommentDto {
        val params = buildJsonObject {
            put("p_post_id", postId)
            put("p_body", body)
        }
        val response = client.postgrest.rpc("create_comment", params)
        return json.decodeFromString<CommentDto>(response.data)
    }

    suspend fun deleteComment(commentId: String): Boolean {
        val params = buildJsonObject {
            put("p_comment_id", commentId)
        }
        val response = client.postgrest.rpc("delete_comment", params)
        return json.decodeFromString<OkAckDto>(response.data).ok
    }

    suspend fun createReport(
        postId: String?,
        commentId: String?,
        reason: String
    ): ReportAckDto {
        require((postId != null) xor (commentId != null)) {
            "Tepat satu target laporan harus diisi."
        }
        val params = buildJsonObject {
            if (postId != null) put("p_post_id", postId) else put("p_post_id", JsonNull)
            if (commentId != null) put("p_comment_id", commentId) else put("p_comment_id", JsonNull)
            put("p_reason", reason)
        }
        val response = client.postgrest.rpc("create_report", params)
        return json.decodeFromString<ReportAckDto>(response.data)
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