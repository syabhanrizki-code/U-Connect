package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.DiscussionReplyPreviewUi
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.data.repository.ForumPostItem
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedItemUi
import com.uconnect.app.presentation.screens.discussion.ForumCategories
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ProfileDiscussionsUiState(
    val posts: List<DiscussionFeedItemUi> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class ProfileDiscussionsViewModel(
    private val repository: DiscussionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileDiscussionsUiState())
    val uiState: StateFlow<ProfileDiscussionsUiState> = _uiState.asStateFlow()

    private val wibZone = ZoneId.of("Asia/Jakarta")
    private val shortDateFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm 'WIB'", Locale("id", "ID"))

    init {
        refresh()
    }

    fun refresh() {
        val uid = repository.getCurrentUserId()
        if (uid.isNullOrBlank()) {
            _uiState.update {
                it.copy(isLoading = false, posts = emptyList(), errorMessage = null)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.posts.isEmpty(), errorMessage = null) }
            try {
                val items = repository.fetchPostsByAuthor(authorId = uid, limit = 30, offset = 0)
                _uiState.update {
                    it.copy(
                        posts = items.map { item -> item.toUi() },
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = if (e is RestException && e.statusCode == 401) {
                    "Sesi berakhir. Silakan masuk ulang."
                } else {
                    "Gagal memuat riwayat diskusi."
                }
                _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
            }
        }
    }

    fun toggleLike(postId: String) {
        val target = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
        val optimisticLiked = !target.isLikedByMe
        val optimisticCount = (target.likeCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)

        updatePostLike(postId, optimisticLiked, optimisticCount)

        viewModelScope.launch {
            try {
                val ack = repository.togglePostLike(postId)
                updatePostLike(postId, ack.liked, ack.likeCount)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                updatePostLike(postId, target.isLikedByMe, target.likeCount)
            }
        }
    }

    private fun updatePostLike(postId: String, liked: Boolean, count: Int) {
        _uiState.update { state ->
            state.copy(
                posts = state.posts.map { post ->
                    if (post.id == postId) {
                        post.copy(isLikedByMe = liked, likeCount = count)
                    } else {
                        post
                    }
                }
            )
        }
    }

    private fun ForumPostItem.toUi(): DiscussionFeedItemUi {
        val authorName = author?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
        val subtitle = author?.program?.takeIf { it.isNotBlank() }
        val replyPreview = latestComment?.let { comment ->
            DiscussionReplyPreviewUi(
                authorName = latestCommentAuthor?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa",
                authorPhotoPath = latestCommentAuthor?.photoPath,
                timestampLabel = formatTime(comment.createdAt),
                body = comment.body
            )
        }
        return DiscussionFeedItemUi(
            id = post.id,
            authorId = post.authorId,
            authorName = authorName,
            authorSubtitle = subtitle,
            timestampLabel = formatTime(post.createdAt),
            categoryRaw = post.category,
            categoryLabel = ForumCategories.labelOf(post.category),
            title = post.title,
            body = post.body,
            authorPhotoPath = author?.photoPath,
            commentCount = commentCount.takeIf { it > 0 },
            latestReply = replyPreview,
            likeCount = likeCount,
            isLikedByMe = isLikedByMe
        )
    }

    private fun formatTime(iso: String): String = try {
        val created = OffsetDateTime.parse(iso).toInstant()
        val diff = Duration.between(created, Instant.now())
        when {
            diff.toMinutes() < 1 -> "Baru saja"
            diff.toMinutes() < 60 -> "${diff.toMinutes()} menit lalu"
            diff.toHours() < 24 -> "${diff.toHours()} jam lalu"
            else -> OffsetDateTime.parse(iso).atZoneSameInstant(wibZone).format(shortDateFormatter)
        }
    } catch (_: Exception) {
        iso
    }
}

class ProfileDiscussionsViewModelFactory(
    private val repository: DiscussionRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileDiscussionsViewModel::class.java)) {
            return ProfileDiscussionsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
