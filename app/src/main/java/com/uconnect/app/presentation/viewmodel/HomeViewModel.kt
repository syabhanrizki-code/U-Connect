package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.core.components.DiscussionReplyPreviewUi
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.repository.DiscussionPostWithAuthor
import com.uconnect.app.data.repository.HomeRepository
import com.uconnect.app.presentation.screens.home.HomeActivityItem
import com.uconnect.app.presentation.screens.home.HomeDiscussionItem
import com.uconnect.app.presentation.screens.home.HomeUiState
import com.uconnect.app.presentation.screens.home.SectionState
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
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

class HomeViewModel(
    private val repository: HomeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private val wibZone = ZoneId.of("Asia/Jakarta")
    private val indoLocale = Locale("id", "ID")
    private val activityDateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy • HH:mm 'WIB'", indoLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm 'WIB'", indoLocale)

    init {
        loadHome()
    }

    fun loadHome() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activitiesState = SectionState.Loading,
                    discussionsState = SectionState.Loading
                )
            }

            val meDeferred = async { loadProfileAndGate() }
            val unreadDeferred = async { loadUnreadCount() }
            val activitiesDeferred = async { loadActivitiesInternal() }
            val discussionsDeferred = async { loadDiscussionsInternal() }

            meDeferred.await()
            unreadDeferred.await()
            activitiesDeferred.await()
            discussionsDeferred.await()
        }
    }

    fun retryActivities() {
        viewModelScope.launch {
            _uiState.update { it.copy(activitiesState = SectionState.Loading) }
            loadActivitiesInternal()
        }
    }

    fun retryDiscussions() {
        viewModelScope.launch {
            _uiState.update { it.copy(discussionsState = SectionState.Loading) }
            loadDiscussionsInternal()
        }
    }

    fun refreshUnreadCount() {
        viewModelScope.launch {
            loadUnreadCount()
        }
    }

    fun toggleDiscussionLike(postId: String) {
        val currentState = _uiState.value.discussionsState as? SectionState.Success ?: return
        val target = currentState.items.firstOrNull { it.id == postId } ?: return
        val optimisticLiked = !target.isLikedByMe
        val optimisticCount = (target.likeCount + if (optimisticLiked) 1 else -1).coerceAtLeast(0)

        updateDiscussionLikeState(postId, optimisticLiked, optimisticCount)

        viewModelScope.launch {
            try {
                val ack = repository.togglePostLike(postId)
                updateDiscussionLikeState(postId, ack.liked, ack.likeCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is RestException) handleGateError(e)
                updateDiscussionLikeState(postId, target.isLikedByMe, target.likeCount)
            }
        }
    }

    private fun updateDiscussionLikeState(postId: String, liked: Boolean, count: Int) {
        _uiState.update { state ->
            val current = state.discussionsState as? SectionState.Success ?: return@update state
            state.copy(
                discussionsState = SectionState.Success(
                    current.items.map { item ->
                        if (item.id == postId) {
                            item.copy(isLikedByMe = liked, likeCount = count)
                        } else {
                            item
                        }
                    }
                )
            )
        }
    }

    private suspend fun loadProfileAndGate() {
        try {
            val me = repository.getMe()
            if (!me.emailConfirmed || me.status != "active") {
                _requireStatusGate.value = true
                return
            }
            val firstName = me.profile?.name
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.substringBefore(" ")
                ?: "Mahasiswa"
            _uiState.update {
                it.copy(
                    userName = firstName,
                    userPhotoPath = me.profile?.photoPath
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RestException) {
            handleGateError(e)
        } catch (_: Exception) {
            // Fallback aman jika hanya get_me gagal non-auth
        }
    }

    private suspend fun loadUnreadCount() {
        try {
            val count = repository.fetchUnreadNotificationCount()
            _uiState.update { it.copy(unreadNotificationCount = count) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fallback aman jika RPC notifikasi belum tersedia
        }
    }

    private suspend fun loadActivitiesInternal() {
        try {
            val list = repository.fetchUpcomingActivities(limit = 5)
            val mapped = list.map { it.toHomeItem() }
            _uiState.update {
                it.copy(
                    activitiesState = if (mapped.isEmpty()) {
                        SectionState.Empty
                    } else {
                        SectionState.Success(mapped)
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is RestException) handleGateError(e)
            _uiState.update {
                it.copy(activitiesState = SectionState.Error(mapFriendlyError(e, "aktivitas")))
            }
        }
    }

    private suspend fun loadDiscussionsInternal() {
        try {
            val list = repository.fetchLatestDiscussions(limit = 5)
            val mapped = list.map { it.toHomeItem() }
            _uiState.update {
                it.copy(
                    discussionsState = if (mapped.isEmpty()) {
                        SectionState.Empty
                    } else {
                        SectionState.Success(mapped)
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is RestException) handleGateError(e)
            _uiState.update {
                it.copy(discussionsState = SectionState.Error(mapFriendlyError(e, "diskusi")))
            }
        }
    }

    private fun handleGateError(e: RestException) {
        val msg = e.message.orEmpty()
        if (e.statusCode == 401 || msg.contains("ACCOUNT_NOT_ACTIVE") || msg.contains("SESSION_REQUIRED")) {
            _requireStatusGate.value = true
        }
    }

    private fun mapFriendlyError(e: Exception, target: String): String {
        return when (e) {
            is RestException -> when (e.statusCode) {
                401 -> "Sesi berakhir. Silakan masuk ulang."
                403 -> "Akun belum aktif atau tidak memiliki akses."
                429 -> "Terlalu banyak permintaan. Coba sebentar lagi."
                else -> "Gagal memuat data $target dari server."
            }
            else -> "Terjadi gangguan jaringan saat mengambil data $target."
        }
    }

    private fun ActivityDto.toHomeItem(): HomeActivityItem {
        val uiType = when (type) {
            "campus_event" -> ActivityTypeUi.CAMPUS_EVENT
            else -> ActivityTypeUi.OPEN_ACTIVITY
        }
        val effective = effectiveStatus ?: status
        val uiStatus = when {
            effective == "cancelled" || status == "cancelled" -> ActivityStatusUi.CANCELLED
            effective == "ended" -> ActivityStatusUi.ENDED
            else -> ActivityStatusUi.ACTIVE
        }
        return HomeActivityItem(
            id = id,
            title = title,
            type = uiType,
            status = uiStatus,
            categoryLabel = mapActivityCategory(category),
            timeWibLabel = formatWibDateTime(startAt),
            location = location,
            posterPath = posterPath
        )
    }

    private fun DiscussionPostWithAuthor.toHomeItem(): HomeDiscussionItem {
        val authorName = author?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
        val subtitle = author?.program?.takeIf { it.isNotBlank() }
        val replyPreview = latestComment?.let { comment ->
            DiscussionReplyPreviewUi(
                authorName = latestCommentAuthor?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa",
                authorPhotoPath = latestCommentAuthor?.photoPath,
                timestampLabel = formatRelativeOrWib(comment.createdAt),
                body = comment.body
            )
        }
        return HomeDiscussionItem(
            id = post.id,
            authorName = authorName,
            authorSubtitle = subtitle,
            timestampLabel = formatRelativeOrWib(post.createdAt),
            categoryLabel = mapForumCategory(post.category),
            title = post.title,
            bodySnippet = post.body,
            commentCount = commentCount.takeIf { it > 0 },
            authorPhotoPath = author?.photoPath,
            latestReply = replyPreview,
            likeCount = likeCount,
            isLikedByMe = isLikedByMe
        )
    }

    private fun formatWibDateTime(iso: String): String {
        return try {
            OffsetDateTime.parse(iso)
                .atZoneSameInstant(wibZone)
                .format(activityDateFormatter)
        } catch (_: Exception) {
            iso
        }
    }

    private fun formatRelativeOrWib(iso: String): String {
        return try {
            val created = OffsetDateTime.parse(iso).toInstant()
            val now = Instant.now()
            val diff = Duration.between(created, now)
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

    private fun mapActivityCategory(raw: String): String = when (raw) {
        "academic" -> "Akademik"
        "organization" -> "Organisasi"
        "sports" -> "Olahraga"
        "social" -> "Sosial"
        "other" -> "Lainnya"
        else -> raw
    }

    private fun mapForumCategory(raw: String): String = when (raw) {
        "general" -> "Umum"
        "academic" -> "Akademik"
        "campus_information" -> "Info Kampus"
        "qa" -> "Tanya Jawab"
        "lost_found" -> "Hilang & Temuan"
        else -> raw
    }
}