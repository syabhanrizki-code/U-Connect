package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.data.repository.NotificationRepository
import com.uconnect.app.data.repository.NotificationWithActor
import com.uconnect.app.presentation.screens.notification.NotificationItemUi
import com.uconnect.app.presentation.screens.notification.NotificationNavigationTarget
import com.uconnect.app.presentation.screens.notification.NotificationUiState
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

class NotificationViewModel(
    private val repository: NotificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private val pageSize = 20
    private var currentOffset = 0

    private val wibZone = ZoneId.of("Asia/Jakarta")
    private val shortDateFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm 'WIB'", Locale("id", "ID"))

    init {
        loadNotifications()
    }

    fun loadNotifications() {
        currentOffset = 0
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val listDeferred = async { repository.fetchNotifications(limit = pageSize, offset = 0) }
                val countDeferred = async { runCatching { repository.getUnreadCount() }.getOrDefault(0) }

                val items = listDeferred.await()
                val unreadCount = countDeferred.await()
                currentOffset = items.size

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = items.map { row -> row.toUi() },
                        unreadCount = unreadCount,
                        hasMore = items.size >= pageSize,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        items = emptyList(),
                        hasMore = false,
                        errorMessage = friendlyError(e)
                    )
                }
            }
        }
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                val next = repository.fetchNotifications(limit = pageSize, offset = currentOffset)
                currentOffset += next.size
                _uiState.update { state ->
                    val merged = (state.items + next.map { it.toUi() }).distinctBy { it.id }
                    state.copy(
                        isLoadingMore = false,
                        items = merged,
                        hasMore = next.size >= pageSize
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        snackbarMessage = friendlyError(e)
                    )
                }
            }
        }
    }

    fun onNotificationClick(item: NotificationItemUi) {
        if (_uiState.value.processingNotificationId != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(processingNotificationId = item.id) }
            try {
                if (!item.isRead) {
                    val updated = repository.markNotificationRead(item.id)
                    val newCount = runCatching { repository.getUnreadCount() }
                        .getOrElse { (_uiState.value.unreadCount - 1).coerceAtLeast(0) }

                    _uiState.update { state ->
                        state.copy(
                            items = state.items.map { existing ->
                                if (existing.id == item.id) {
                                    existing.copy(isRead = updated.readAt != null)
                                } else {
                                    existing
                                }
                            },
                            unreadCount = newCount
                        )
                    }
                }

                val target = when (item.kind) {
                    "new_comment" -> {
                        if (repository.isPostAvailable(item.targetId)) {
                            NotificationNavigationTarget.PostDetail(item.targetId)
                        } else null
                    }
                    "new_participant" -> {
                        if (repository.isActivityAvailable(item.targetId)) {
                            NotificationNavigationTarget.ActivityDetail(item.targetId)
                        } else null
                    }
                    else -> null
                }

                _uiState.update { state ->
                    if (target != null) {
                        state.copy(
                            processingNotificationId = null,
                            navigationTarget = target
                        )
                    } else {
                        state.copy(
                            processingNotificationId = null,
                            snackbarMessage = "Konten terkait sudah tidak tersedia."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        processingNotificationId = null,
                        snackbarMessage = "Gagal memperbarui status notifikasi. Silakan coba lagi."
                    )
                }
            }
        }
    }

    fun consumeNavigationTarget() {
        _uiState.update { it.copy(navigationTarget = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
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
        is RestException -> when {
            e.statusCode == 401 -> "Sesi berakhir. Silakan masuk ulang."
            e.statusCode == 403 -> "Layanan notifikasi belum tersedia atau akun tidak aktif."
            e.statusCode == 404 -> "Layanan notifikasi belum tersedia di server."
            e.statusCode == 429 -> "Terlalu banyak permintaan. Coba sebentar lagi."
            else -> "Gagal memuat notifikasi dari server."
        }
        else -> "Terjadi gangguan jaringan saat memuat notifikasi."
    }

    private fun NotificationWithActor.toUi(): NotificationItemUi {
        val actorName = actor?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
        val (title, message) = when (notification.kind) {
            "new_comment" -> "Komentar Baru di Diskusi Anda" to "$actorName mengomentari postingan diskusi Anda."
            "new_participant" -> "Peserta Baru Bergabung" to "$actorName bergabung pada aktivitas Anda."
            else -> "Notifikasi Baru" to "Ada pembaruan aktivitas terkait akun Anda."
        }
        return NotificationItemUi(
            id = notification.id,
            kind = notification.kind,
            targetId = notification.targetId,
            title = title,
            message = message,
            timestampLabel = formatTime(notification.createdAt),
            isRead = notification.readAt != null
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