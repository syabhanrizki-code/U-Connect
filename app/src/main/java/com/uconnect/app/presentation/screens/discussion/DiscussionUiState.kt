package com.uconnect.app.presentation.screens.discussion

import com.uconnect.app.core.components.DiscussionReplyPreviewUi

data class ForumCategoryOption(
    val value: String,
    val label: String
)

object ForumCategories {
    val all = listOf(
        ForumCategoryOption("general", "Umum"),
        ForumCategoryOption("academic", "Akademik"),
        ForumCategoryOption("campus_information", "Info Kampus"),
        ForumCategoryOption("qa", "Tanya Jawab"),
        ForumCategoryOption("lost_found", "Barang Hilang")
    )

    fun labelOf(raw: String): String =
        all.firstOrNull { it.value == raw }?.label ?: raw
}

data class DiscussionFeedItemUi(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorSubtitle: String?,
    val timestampLabel: String,
    val categoryRaw: String,
    val categoryLabel: String,
    val title: String,
    val body: String,
    val authorPhotoPath: String? = null,
    val commentCount: Int? = null,
    val latestReply: DiscussionReplyPreviewUi? = null,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false
)

data class DiscussionCommentItemUi(
    val id: String,
    val authorId: String,
    val authorName: String?,
    val timestampLabel: String,
    val body: String,
    val isOwnComment: Boolean,
    val authorPhotoPath: String? = null
)

sealed interface ReportTarget {
    data class Post(val postId: String) : ReportTarget
    data class Comment(val commentId: String) : ReportTarget
}

data class DiscussionFeedUiState(
    val selectedCategory: String? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val posts: List<DiscussionFeedItemUi> = emptyList(),
    val errorMessage: String? = null
)

sealed interface DiscussionDetailUiState {
    data object Loading : DiscussionDetailUiState
    data object Unavailable : DiscussionDetailUiState
    data class Error(val message: String) : DiscussionDetailUiState
    data class Loaded(
        val post: DiscussionFeedItemUi,
        val isOwnPost: Boolean,
        val comments: List<DiscussionCommentItemUi>,
        val isLoadingMoreComments: Boolean = false,
        val hasMoreComments: Boolean = false,
        val commentsErrorMessage: String? = null,
        val isDeletingPost: Boolean = false,
        val deletePostError: String? = null,
        val isPostDeleted: Boolean = false,
        val commentDraft: String = "",
        val commentError: String? = null,
        val isSubmittingComment: Boolean = false,
        val deletingCommentId: String? = null,
        val commentActionMessage: String? = null,
        val reportTarget: ReportTarget? = null,
        val reportReason: String = "",
        val reportReasonError: String? = null,
        val isSubmittingReport: Boolean = false,
        val reportSubmitError: String? = null
    ) : DiscussionDetailUiState
}