package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.data.repository.ForumCommentItem
import com.uconnect.app.data.repository.ForumPostItem
import com.uconnect.app.presentation.screens.discussion.DiscussionCommentItemUi
import com.uconnect.app.presentation.screens.discussion.DiscussionDetailUiState
import com.uconnect.app.presentation.screens.discussion.DiscussionFeedItemUi
import com.uconnect.app.presentation.screens.discussion.ForumCategories
import com.uconnect.app.presentation.screens.discussion.ReportTarget
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class DiscussionDetailViewModel(
    private val postId: String,
    private val repository: DiscussionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DiscussionDetailUiState>(DiscussionDetailUiState.Loading)
    val uiState: StateFlow<DiscussionDetailUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private val pageSize = 20
    private var commentOffset = 0
    private var commentMutated = false

    fun hasCommentMutated(): Boolean = commentMutated

    private val wibZone = ZoneId.of("Asia/Jakarta")
    private val shortDateFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm 'WIB'", Locale("id", "ID"))

    init {
        loadDetail()
    }

    fun loadDetail() {
        commentOffset = 0
        viewModelScope.launch {
            _uiState.value = DiscussionDetailUiState.Loading
            try {
                val postDeferred = async { repository.fetchPostDetail(postId) }
                val commentsDeferred = async {
                    runCatching {
                        repository.fetchComments(postId = postId, limit = pageSize, offset = 0)
                    }
                }

                val postItem = postDeferred.await()
                if (postItem == null) {
                    _uiState.value = DiscussionDetailUiState.Unavailable
                    return@launch
                }

                val currentUserId = repository.getCurrentUserId()
                val commentsResult = commentsDeferred.await()
                val comments = commentsResult.getOrNull().orEmpty()
                commentOffset = comments.size

                _uiState.value = DiscussionDetailUiState.Loaded(
                    post = postItem.toDetailUi(),
                    isOwnPost = currentUserId != null && postItem.post.authorId == currentUserId,
                    comments = comments.map { it.toCommentUi(currentUserId) },
                    hasMoreComments = comments.size >= pageSize,
                    commentsErrorMessage = commentsResult.exceptionOrNull()?.let {
                        "Gagal memuat komentar."
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.value = DiscussionDetailUiState.Error(friendlyError(e))
            }
        }
    }

    fun loadMoreComments() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        if (current.isLoadingMoreComments || !current.hasMoreComments) return

        viewModelScope.launch {
            _uiState.value = current.copy(isLoadingMoreComments = true, commentsErrorMessage = null)
            try {
                val currentUserId = repository.getCurrentUserId()
                val next = repository.fetchComments(
                    postId = postId,
                    limit = pageSize,
                    offset = commentOffset
                )
                commentOffset += next.size
                val merged = (current.comments + next.map { it.toCommentUi(currentUserId) }).distinctBy { it.id }
                _uiState.value = current.copy(
                    comments = merged,
                    isLoadingMoreComments = false,
                    hasMoreComments = next.size >= pageSize
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.value = current.copy(
                    isLoadingMoreComments = false,
                    commentsErrorMessage = friendlyError(e)
                )
            }
        }
    }

    fun deletePost() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        if (current.isDeletingPost) return

        viewModelScope.launch {
            _uiState.value = current.copy(isDeletingPost = true, deletePostError = null)
            try {
                repository.deletePost(postId)
                _uiState.value = current.copy(isDeletingPost = false, isPostDeleted = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val msg = when {
                    e is RestException && e.statusCode == 403 -> "Anda tidak berhak menghapus postingan ini."
                    e is RestException && e.statusCode == 404 -> "Postingan sudah dihapus atau tidak tersedia."
                    else -> "Gagal menghapus postingan. Periksa daftar diskusi terlebih dahulu."
                }
                _uiState.value = current.copy(isDeletingPost = false, deletePostError = msg)
            }
        }
    }

    fun clearDeleteError() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(deletePostError = null)
    }

    fun updateCommentDraft(next: String) {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(
            commentDraft = next,
            commentError = null
        )
    }

    fun submitComment() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        if (current.isSubmittingComment) return

        val trimmed = current.commentDraft.trim()
        val validationError = when {
            trimmed.isEmpty() -> "Komentar tidak boleh kosong."
            trimmed.length > 1000 -> "Komentar maksimal 1000 karakter (saat ini ${trimmed.length})."
            else -> null
        }
        if (validationError != null) {
            _uiState.value = current.copy(commentError = validationError)
            return
        }

        viewModelScope.launch {
            _uiState.value = current.copy(
                isSubmittingComment = true,
                commentError = null,
                commentActionMessage = null
            )
            try {
                val created = repository.createComment(postId = postId, body = trimmed)
                commentMutated = true
                val currentUserId = repository.getCurrentUserId()
                val refreshed = runCatching {
                    repository.fetchComments(postId = postId, limit = pageSize, offset = 0)
                }.getOrNull()

                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                if (refreshed != null) {
                    commentOffset = refreshed.size
                    _uiState.value = latest.copy(
                        commentDraft = "",
                        commentError = null,
                        isSubmittingComment = false,
                        comments = refreshed.map { it.toCommentUi(currentUserId) },
                        hasMoreComments = refreshed.size >= pageSize,
                        commentActionMessage = "Komentar ditambahkan"
                    )
                } else {
                    val fallbackItem = DiscussionCommentItemUi(
                        id = created.id,
                        authorId = created.authorId,
                        authorName = "Anda",
                        timestampLabel = "Baru saja",
                        body = created.body,
                        isOwnComment = true
                    )
                    _uiState.value = latest.copy(
                        commentDraft = "",
                        commentError = null,
                        isSubmittingComment = false,
                        comments = (latest.comments + fallbackItem).distinctBy { it.id },
                        commentActionMessage = "Komentar ditambahkan"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val msg = when {
                    e is RestException && (e.statusCode == 400 || e.message.orEmpty().contains("INVALID_INPUT")) ->
                        "Komentar tidak valid (1–1000 karakter)."
                    e is RestException && (e.statusCode == 404 || e.message.orEmpty().contains("NOT_AVAILABLE")) ->
                        "Postingan sudah dihapus atau tidak tersedia."
                    e is RestException && e.statusCode == 403 ->
                        "Akun tidak memiliki izin berkomentar."
                    else -> "Koneksi terputus. Periksa daftar komentar sebelum mengirim ulang."
                }
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    isSubmittingComment = false,
                    commentError = msg
                )
            }
        }
    }

    fun deleteComment(commentId: String) {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        if (current.deletingCommentId != null) return

        viewModelScope.launch {
            _uiState.value = current.copy(deletingCommentId = commentId, commentActionMessage = null)
            try {
                repository.deleteComment(commentId)
                commentMutated = true
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    deletingCommentId = null,
                    comments = latest.comments.filterNot { it.id == commentId },
                    commentActionMessage = "Komentar dihapus"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val msg = when {
                    e is RestException && e.statusCode == 403 -> "Anda hanya dapat menghapus komentar sendiri."
                    e is RestException && e.statusCode == 404 -> "Komentar sudah tidak tersedia."
                    else -> "Gagal menghapus komentar."
                }
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    deletingCommentId = null,
                    commentActionMessage = msg
                )
            }
        }
    }

    fun clearCommentActionMessage() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(commentActionMessage = null)
    }

    fun toggleLike() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        val prevPost = current.post
        val optimisticLiked = !prevPost.isLikedByMe
        val optimisticCount = (prevPost.likeCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)

        _uiState.value = current.copy(
            post = prevPost.copy(isLikedByMe = optimisticLiked, likeCount = optimisticCount)
        )

        viewModelScope.launch {
            try {
                val ack = repository.togglePostLike(postId)
                commentMutated = true
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    post = latest.post.copy(isLikedByMe = ack.liked, likeCount = ack.likeCount)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    post = latest.post.copy(
                        isLikedByMe = prevPost.isLikedByMe,
                        likeCount = prevPost.likeCount
                    ),
                    commentActionMessage = "Gagal memperbarui suka. Coba lagi."
                )
            }
        }
    }

    fun openReportPost() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(
            reportTarget = ReportTarget.Post(postId),
            reportReason = "",
            reportReasonError = null,
            reportSubmitError = null
        )
    }

    fun openReportComment(commentId: String) {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(
            reportTarget = ReportTarget.Comment(commentId),
            reportReason = "",
            reportReasonError = null,
            reportSubmitError = null
        )
    }

    fun updateReportReason(next: String) {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        _uiState.value = current.copy(
            reportReason = next,
            reportReasonError = null,
            reportSubmitError = null
        )
    }

    fun dismissReportSheet() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        if (current.isSubmittingReport) return
        _uiState.value = current.copy(
            reportTarget = null,
            reportReason = "",
            reportReasonError = null,
            reportSubmitError = null
        )
    }

    fun submitReport() {
        val current = _uiState.value as? DiscussionDetailUiState.Loaded ?: return
        val target = current.reportTarget ?: return
        if (current.isSubmittingReport) return

        val trimmed = current.reportReason.trim()
        val validationError = when {
            trimmed.isEmpty() -> "Alasan laporan wajib diisi."
            trimmed.length > 500 -> "Alasan laporan maksimal 500 karakter (saat ini ${trimmed.length})."
            else -> null
        }
        if (validationError != null) {
            _uiState.value = current.copy(reportReasonError = validationError)
            return
        }

        viewModelScope.launch {
            _uiState.value = current.copy(
                isSubmittingReport = true,
                reportReasonError = null,
                reportSubmitError = null
            )
            try {
                val postTarget = (target as? ReportTarget.Post)?.postId
                val commentTarget = (target as? ReportTarget.Comment)?.commentId
                repository.createReport(
                    postId = postTarget,
                    commentId = commentTarget,
                    reason = trimmed
                )
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    reportTarget = null,
                    reportReason = "",
                    reportReasonError = null,
                    isSubmittingReport = false,
                    reportSubmitError = null,
                    commentActionMessage = "Laporan berhasil dikirim"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val msg = when {
                    e is RestException && (e.statusCode == 400 || e.message.orEmpty().contains("INVALID_INPUT")) ->
                        "Alasan atau target laporan tidak valid."
                    e is RestException && (e.statusCode == 404 || e.message.orEmpty().contains("NOT_AVAILABLE")) ->
                        "Konten target sudah dihapus atau tidak tersedia."
                    e is RestException && e.statusCode == 403 ->
                        "Akun tidak memiliki izin mengirim laporan."
                    else -> "Koneksi terputus saat mengirim laporan. Pastikan tidak mengirim laporan ganda sebelum memeriksa."
                }
                val latest = _uiState.value as? DiscussionDetailUiState.Loaded ?: return@launch
                _uiState.value = latest.copy(
                    isSubmittingReport = false,
                    reportSubmitError = msg
                )
            }
        }
    }

    private fun handleGateError(e: Exception) {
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
            403 -> "Akun belum aktif atau tidak memiliki akses."
            429 -> "Terlalu banyak permintaan. Coba sebentar lagi."
            else -> "Gagal memuat detail diskusi dari server."
        }
        else -> "Terjadi gangguan jaringan saat memuat detail diskusi."
    }

    private fun ForumPostItem.toDetailUi(): DiscussionFeedItemUi {
        val authorName = author?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
        val subtitle = author?.program?.takeIf { it.isNotBlank() }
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
            likeCount = likeCount,
            isLikedByMe = isLikedByMe
        )
    }

    private fun ForumCommentItem.toCommentUi(currentUserId: String?): DiscussionCommentItemUi {
        val isOwn = currentUserId != null && comment.authorId == currentUserId
        val baseName = author?.name?.takeIf { it.isNotBlank() }
        val displayName = if (isOwn && baseName != null) "$baseName (Anda)" else baseName
        return DiscussionCommentItemUi(
            id = comment.id,
            authorId = comment.authorId,
            authorName = displayName,
            timestampLabel = formatTime(comment.createdAt),
            body = comment.body,
            isOwnComment = isOwn,
            authorPhotoPath = author?.photoPath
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