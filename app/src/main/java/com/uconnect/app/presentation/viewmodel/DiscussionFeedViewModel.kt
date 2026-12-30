package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.DiscussionReplyPreviewUi
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.data.repository.ForumPostItem
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedItemUi
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedUiState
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

class DiscussionFeedViewModel(
    private val repository: DiscussionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscussionFeedUiState())
    val uiState: StateFlow<DiscussionFeedUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private val pageSize = 20
    private var currentOffset = 0

    private val wibZone = ZoneId.of("Asia/Jakarta")
    private val shortDateFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm 'WIB'", Locale("id", "ID"))

    init {
        loadInitial()
    }

    fun selectCategory(category: String?) {
        if (_uiState.value.selectedCategory == category && !_uiState.value.isLoading) return
        _uiState.update { it.copy(selectedCategory = category) }
        loadInitial()
    }

    fun refresh() {
        loadInitial()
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
            } catch (e: Exception) {
                handleError(e)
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

    fun loadMore() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            try {
                val items = repository.fetchPosts(
                    category = current.selectedCategory,
                    limit = pageSize,
                    offset = currentOffset
                )
                val mapped = items.map { it.toFeedUi() }
                currentOffset += items.size
                _uiState.update { state ->
                    val merged = (state.posts + mapped).distinctBy { it.id }
                    state.copy(
                        isLoadingMore = false,
                        posts = merged,
                        hasMore = items.size >= pageSize
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleError(e)
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        errorMessage = friendlyError(e)
                    )
                }
            }
        }
    }

    private fun loadInitial() {
        currentOffset = 0
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isLoadingMore = false,
                    errorMessage = null
                )
            }
            try {
                val category = _uiState.value.selectedCategory
                val items = repository.fetchPosts(
                    category = category,
                    limit = pageSize,
                    offset = 0
                )
                currentOffset = items.size
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        posts = items.map { item -> item.toFeedUi() },
                        hasMore = items.size >= pageSize,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleError(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        posts = emptyList(),
                        hasMore = false,
                        errorMessage = friendlyError(e)
                    )
                }
            }
        }
    }

    private fun handleError(e: Exception) {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            if (e.statusCode == 401 || msg.contains("ACCOUNT_NOT_ACTIVE") || msg.contains("SESSION_REQUIRED")) {
                _requireStatusGate.value = true
            }
        }
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is RestException -> when (e.statusCode) {
            401 -> "Sesi berakhir. Silakan masuk ulang."
            403 -> "Akun belum aktif atau tidak memiliki izin."
            429 -> "Terlalu banyak permintaan. Coba sebentar lagi."
            else -> "Gagal memuat daftar diskusi dari server."
        }
        else -> "Terjadi gangguan jaringan saat memuat diskusi."
    }

    private fun ForumPostItem.toFeedUi(): DiscussionFeedItemUi {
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