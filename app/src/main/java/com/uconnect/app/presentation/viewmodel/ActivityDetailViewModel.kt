package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.model.PublicProfileDto
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import com.uconnect.app.data.repository.ProfileRepository
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface ActivityDetailUiState {
    data object Loading : ActivityDetailUiState
    data object Unavailable : ActivityDetailUiState
    data class Error(val message: String) : ActivityDetailUiState
    data class Loaded(
        val activity: ActivityDto,
        val creator: PublicProfileDto?,
        val typeUi: ActivityTypeUi,
        val statusUi: ActivityStatusUi,
        val categoryLabel: String,
        val timeRangeWib: String,
        val isOwner: Boolean,
        val canManageOwnerActions: Boolean,
        val isJoined: Boolean = false,
        val canParticipate: Boolean = false,
        val isParticipationUpdating: Boolean = false,
        val participationError: String? = null,
        val isCancelling: Boolean = false,
        val cancelError: String? = null,
        val cancelSuccess: Boolean = false
    ) : ActivityDetailUiState
}

/**
 * Aturan murni penentuan status detail kegiatan (WP-07):
 * - Hasil `[]` (null) atau `is_hidden == true` -> tidak tersedia.
 * - Status `ended` dihitung dari perbandingan `end_at` terhadap `server_now` (bukan jam perangkat).
 * - Menu pemilik (Ubah, Batalkan) hanya tampil untuk pemilik saat `published` dan belum `ended`.
 */
object ActivityDetailLogic {

    private val WIB_ZONE = ZoneId.of("Asia/Jakarta")
    private val LOCALE_ID = Locale("id", "ID")
    private val DATE_TIME_FMT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy • HH:mm", LOCALE_ID)
    private val TIME_ONLY_FMT = DateTimeFormatter.ofPattern("HH:mm", LOCALE_ID)

    fun isUnavailable(activity: ActivityDto?): Boolean {
        return activity == null ||
            activity.isHidden ||
            activity.effectiveStatus.equals("hidden", ignoreCase = true)
    }

    fun resolveStatus(activity: ActivityDto, serverNowIso: String?): ActivityStatusUi {
        if (
            activity.status.equals("cancelled", ignoreCase = true) ||
            activity.effectiveStatus.equals("cancelled", ignoreCase = true)
        ) {
            return ActivityStatusUi.CANCELLED
        }

        if (activity.effectiveStatus.equals("ended", ignoreCase = true)) {
            return ActivityStatusUi.ENDED
        }

        val endInstant = runCatching { OffsetDateTime.parse(activity.endAt).toInstant() }.getOrNull()
        val nowInstant = serverNowIso
            ?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
            ?: Instant.now()

        if (endInstant != null && !endInstant.isAfter(nowInstant)) {
            return ActivityStatusUi.ENDED
        }

        return ActivityStatusUi.ACTIVE
    }

    fun canShowOwnerMenu(
        activity: ActivityDto,
        currentUserId: String?,
        statusUi: ActivityStatusUi
    ): Boolean {
        if (currentUserId.isNullOrBlank()) return false
        return activity.createdBy == currentUserId &&
            activity.status.equals("published", ignoreCase = true) &&
            statusUi == ActivityStatusUi.ACTIVE
    }

    fun canParticipate(
        activity: ActivityDto,
        statusUi: ActivityStatusUi
    ): Boolean {
        return !isUnavailable(activity) &&
            activity.status.equals("published", ignoreCase = true) &&
            statusUi == ActivityStatusUi.ACTIVE
    }

    fun isParticipationConflict(statusCode: Int?, message: String?): Boolean {
        val msg = message.orEmpty()
        return statusCode == 409 ||
            msg.contains("ALREADY_JOINED", ignoreCase = true) ||
            msg.contains("NOT_JOINED", ignoreCase = true) ||
            msg.contains("ACTIVITY_CLOSED", ignoreCase = true)
    }

    fun formatWibRange(startIso: String, endIso: String): String {
        return runCatching {
            val start = OffsetDateTime.parse(startIso).atZoneSameInstant(WIB_ZONE)
            val end = OffsetDateTime.parse(endIso).atZoneSameInstant(WIB_ZONE)
            if (start.toLocalDate() == end.toLocalDate()) {
                "${start.format(DATE_TIME_FMT)} – ${end.format(TIME_ONLY_FMT)} WIB"
            } else {
                "${start.format(DATE_TIME_FMT)} WIB – ${end.format(DATE_TIME_FMT)} WIB"
            }
        }.getOrElse { "$startIso – $endIso" }
    }
}

class ActivityDetailViewModel(
    private val activityId: String,
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ActivityDetailUiState>(ActivityDetailUiState.Loading)
    val uiState: StateFlow<ActivityDetailUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var hasMutated = false

    init {
        loadDetail()
    }

    fun hasActivityMutated(): Boolean = hasMutated

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.value = ActivityDetailUiState.Loading
            try {
                val me = authRepository.getMe()
                if (!me.emailConfirmed || !me.status.equals("active", ignoreCase = true)) {
                    _requireStatusGate.value = true
                    return@launch
                }

                val activity = activityRepository.fetchActivity(activityId)
                if (ActivityDetailLogic.isUnavailable(activity)) {
                    _uiState.value = ActivityDetailUiState.Unavailable
                    return@launch
                }

                val validActivity = activity!!
                val creator = runCatching {
                    profileRepository.getPublicProfile(validActivity.createdBy)
                }.getOrNull()
                val joined = runCatching {
                    activityRepository.isUserJoined(activityId, me.id)
                }.getOrDefault(false)

                val statusUi = ActivityDetailLogic.resolveStatus(validActivity, me.serverNow)
                val isOwner = validActivity.createdBy == me.id
                val canManage = ActivityDetailLogic.canShowOwnerMenu(validActivity, me.id, statusUi)
                val canParticipate = ActivityDetailLogic.canParticipate(validActivity, statusUi)

                _uiState.value = ActivityDetailUiState.Loaded(
                    activity = validActivity,
                    creator = creator,
                    typeUi = if (validActivity.type.equals("campus_event", ignoreCase = true)) {
                        ActivityTypeUi.CAMPUS_EVENT
                    } else {
                        ActivityTypeUi.OPEN_ACTIVITY
                    },
                    statusUi = statusUi,
                    categoryLabel = ActivityCategoryOption.fromApi(validActivity.category).label,
                    timeRangeWib = ActivityDetailLogic.formatWibRange(
                        validActivity.startAt,
                        validActivity.endAt
                    ),
                    isOwner = isOwner,
                    canManageOwnerActions = canManage,
                    isJoined = joined,
                    canParticipate = canParticipate
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.value = ActivityDetailUiState.Error(
                    mapLoadError(e)
                )
            }
        }
    }

    fun cancelActivity() {
        val current = _uiState.value as? ActivityDetailUiState.Loaded ?: return
        if (current.isCancelling || !current.canManageOwnerActions) return

        viewModelScope.launch {
            _uiState.update { state ->
                (state as? ActivityDetailUiState.Loaded)?.copy(
                    isCancelling = true,
                    cancelError = null,
                    cancelSuccess = false
                ) ?: state
            }
            try {
                activityRepository.cancelActivity(activityId)
                hasMutated = true
                loadDetail()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val msg = mapCancelError(e)
                if (e is RestException && e.statusCode == 404 && e.message.orEmpty().contains("NOT_AVAILABLE")) {
                    _uiState.value = ActivityDetailUiState.Unavailable
                    return@launch
                }
                _uiState.update { state ->
                    (state as? ActivityDetailUiState.Loaded)?.copy(
                        isCancelling = false,
                        cancelError = msg
                    ) ?: state
                }
            }
        }
    }

    fun clearCancelError() {
        _uiState.update { state ->
            (state as? ActivityDetailUiState.Loaded)?.copy(cancelError = null) ?: state
        }
    }

    fun joinActivity() {
        val current = _uiState.value as? ActivityDetailUiState.Loaded ?: return
        if (current.isParticipationUpdating || current.isCancelling || !current.canParticipate || current.isJoined) {
            return
        }
        executeParticipationChange(isJoin = true)
    }

    fun leaveActivity() {
        val current = _uiState.value as? ActivityDetailUiState.Loaded ?: return
        if (current.isParticipationUpdating || current.isCancelling || !current.canParticipate || !current.isJoined) {
            return
        }
        executeParticipationChange(isJoin = false)
    }

    fun clearParticipationError() {
        _uiState.update { state ->
            (state as? ActivityDetailUiState.Loaded)?.copy(participationError = null) ?: state
        }
    }

    private fun executeParticipationChange(isJoin: Boolean) {
        viewModelScope.launch {
            _uiState.update { state ->
                (state as? ActivityDetailUiState.Loaded)?.copy(
                    isParticipationUpdating = true,
                    participationError = null
                ) ?: state
            }
            try {
                if (isJoin) {
                    activityRepository.joinActivity(activityId)
                } else {
                    activityRepository.leaveActivity(activityId)
                }
                hasMutated = true
                loadDetail()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val rest = e as? RestException
                if (rest != null && rest.statusCode == 404 && rest.message.orEmpty().contains("NOT_AVAILABLE")) {
                    _uiState.value = ActivityDetailUiState.Unavailable
                    return@launch
                }
                // Error 409 (ALREADY_JOINED, NOT_JOINED, ACTIVITY_CLOSED): refresh state, jangan retry otomatis.
                if (ActivityDetailLogic.isParticipationConflict(rest?.statusCode, e.message)) {
                    hasMutated = true
                    loadDetail()
                    return@launch
                }
                val message = mapParticipationError(e, isJoin)
                _uiState.update { state ->
                    (state as? ActivityDetailUiState.Loaded)?.copy(
                        isParticipationUpdating = false,
                        participationError = message
                    ) ?: state
                }
            }
        }
    }

    private fun mapParticipationError(e: Exception, isJoin: Boolean): String {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            return when {
                e.statusCode == 401 -> "Sesi berakhir. Silakan masuk ulang."
                e.statusCode == 403 && msg.contains("ACCOUNT_NOT_ACTIVE") -> "Akun belum aktif."
                e.statusCode == 404 && (msg.contains("PGRST202") || msg.contains("Could not find the function")) ->
                    "Layanan keikutsertaan belum aktif di server (RPC belum diterapkan)."
                e.statusCode == 404 -> "Kegiatan sudah tidak tersedia."
                else -> if (isJoin) "Gagal bergabung ke kegiatan." else "Gagal membatalkan keikutsertaan."
            }
        }
        return "Koneksi bermasalah. Silakan coba lagi."
    }

    private fun handleGateError(e: Exception) {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            if (e.statusCode == 401 || msg.contains("ACCOUNT_NOT_ACTIVE") || msg.contains("SESSION_REQUIRED")) {
                _requireStatusGate.value = true
            }
        }
    }

    private fun mapLoadError(e: Exception): String {
        if (e is RestException && e.statusCode == 401) {
            return "Sesi berakhir. Silakan masuk ulang."
        }
        return "Gagal memuat detail kegiatan. Periksa koneksi dan coba lagi."
    }

    private fun mapCancelError(e: Exception): String {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            return when {
                e.statusCode == 401 -> "Sesi berakhir. Silakan masuk ulang."
                e.statusCode == 403 && msg.contains("ACCOUNT_NOT_ACTIVE") ->
                    "Akun belum aktif."
                e.statusCode == 403 || msg.contains("FORBIDDEN") ->
                    "Hanya pembuat kegiatan yang dapat membatalkan kegiatan ini."
                e.statusCode == 404 && (msg.contains("PGRST202") || msg.contains("Could not find the function")) ->
                    "Layanan pembatalan belum aktif di server (RPC cancel_activity belum diterapkan)."
                e.statusCode == 404 -> "Kegiatan sudah tidak tersedia."
                e.statusCode == 409 || msg.contains("ACTIVITY_CLOSED") ->
                    "Kegiatan sudah berakhir atau dibatalkan."
                else -> "Gagal membatalkan kegiatan. Silakan coba lagi."
            }
        }
        return "Gagal membatalkan kegiatan. Periksa koneksi dan coba lagi."
    }
}
