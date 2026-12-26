package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.utils.ProcessedActivityPoster
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.SocketTimeoutException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

enum class ActivityFormMode {
    CREATE,
    EDIT
}

enum class ActivityTypeOption(val apiValue: String, val label: String) {
    OPEN_ACTIVITY("open_activity", "Aktivitas Terbuka"),
    CAMPUS_EVENT("campus_event", "Event Kampus");

    companion object {
        fun fromApi(value: String?): ActivityTypeOption =
            entries.firstOrNull { it.apiValue == value } ?: OPEN_ACTIVITY
    }
}

enum class ActivityCategoryOption(val apiValue: String, val label: String) {
    ACADEMIC("academic", "Akademik"),
    ORGANIZATION("organization", "Organisasi"),
    SPORTS("sports", "Olahraga"),
    SOCIAL("social", "Sosial"),
    OTHER("other", "Lainnya");

    companion object {
        fun fromApi(value: String?): ActivityCategoryOption =
            entries.firstOrNull { it.apiValue == value } ?: ACADEMIC
    }
}

/**
 * Payload siap dikirim ke RPC create_activity / edit_activity (DOC-04).
 * Pada mode EDIT, [type] bernilai null agar p_type tidak dikirim.
 */
data class ActivityFormPayload(
    val title: String,
    val description: String,
    val location: String,
    val type: String?,
    val category: String,
    val startAtIso: String,
    val endAtIso: String,
    val posterPath: String? = null,
    val clearPoster: Boolean = false
)

data class ActivityFormUiState(
    val mode: ActivityFormMode = ActivityFormMode.CREATE,
    val activityId: String? = null,
    val isOrganizer: Boolean = false,
    val isLoadingInitial: Boolean = false,
    val initialLoadError: String? = null,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val type: ActivityTypeOption = ActivityTypeOption.OPEN_ACTIVITY,
    val category: ActivityCategoryOption = ActivityCategoryOption.ACADEMIC,
    val startDateWib: String = "",
    val startTimeWib: String = "",
    val endDateWib: String = "",
    val endTimeWib: String = "",
    val existingPosterPath: String? = null,
    val pendingPoster: ProcessedActivityPoster? = null,
    val removeExistingPoster: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val savedActivityId: String? = null,
    val isTimeoutWarning: Boolean = false
)

object ActivityFormValidator {

    val WIB_ZONE: ZoneId = ZoneId.of("Asia/Jakarta")
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    const val MIN_TITLE_LEN = 1
    const val MAX_TITLE_LEN = 120
    const val MIN_DESCRIPTION_LEN = 1
    const val MAX_DESCRIPTION_LEN = 2000
    const val MIN_LOCATION_LEN = 1
    const val MAX_LOCATION_LEN = 200

    fun toWibIso8601(dateStr: String, timeStr: String): String? {
        return try {
            val date = LocalDate.parse(dateStr.trim(), DATE_FORMATTER)
            val time = LocalTime.parse(timeStr.trim(), TIME_FORMATTER)
            ZonedDateTime.of(date, time, WIB_ZONE)
                .toOffsetDateTime()
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** Konversi ISO 8601 server menjadi pasangan (YYYY-MM-DD, HH:mm) dalam zona WIB. */
    fun fromIsoToWib(isoStr: String): Pair<String, String>? {
        return try {
            val wib = OffsetDateTime.parse(isoStr).atZoneSameInstant(WIB_ZONE)
            wib.toLocalDate().format(DATE_FORMATTER) to wib.toLocalTime().format(TIME_FORMATTER)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun validate(
        state: ActivityFormUiState,
        serverNow: Instant = Instant.now()
    ): Result<ActivityFormPayload> {
        val cleanTitle = state.title.trim()
        val cleanDescription = state.description.trim()
        val cleanLocation = state.location.trim()

        if (cleanTitle.length !in MIN_TITLE_LEN..MAX_TITLE_LEN) {
            return Result.failure(
                IllegalArgumentException("Judul harus terdiri dari $MIN_TITLE_LEN–$MAX_TITLE_LEN karakter.")
            )
        }

        if (cleanDescription.length !in MIN_DESCRIPTION_LEN..MAX_DESCRIPTION_LEN) {
            return Result.failure(
                IllegalArgumentException("Deskripsi harus terdiri dari $MIN_DESCRIPTION_LEN–$MAX_DESCRIPTION_LEN karakter.")
            )
        }

        if (cleanLocation.length !in MIN_LOCATION_LEN..MAX_LOCATION_LEN) {
            return Result.failure(
                IllegalArgumentException("Lokasi harus terdiri dari $MIN_LOCATION_LEN–$MAX_LOCATION_LEN karakter.")
            )
        }

        if (
            state.mode == ActivityFormMode.CREATE &&
            state.type == ActivityTypeOption.CAMPUS_EVENT &&
            !state.isOrganizer
        ) {
            return Result.failure(
                IllegalArgumentException("Hanya organizer yang dapat membuat Event Kampus.")
            )
        }

        val startIso = toWibIso8601(state.startDateWib, state.startTimeWib)
            ?: return Result.failure(
                IllegalArgumentException("Waktu mulai belum dipilih atau format tidak valid (WIB).")
            )

        val endIso = toWibIso8601(state.endDateWib, state.endTimeWib)
            ?: return Result.failure(
                IllegalArgumentException("Waktu selesai belum dipilih atau format tidak valid (WIB).")
            )

        val startInstant = ZonedDateTime.parse(startIso).toInstant()
        val endInstant = ZonedDateTime.parse(endIso).toInstant()

        if (!endInstant.isAfter(startInstant)) {
            return Result.failure(
                IllegalArgumentException("Waktu selesai harus lebih akhir dari waktu mulai.")
            )
        }

        if (!endInstant.isAfter(serverNow)) {
            return Result.failure(
                IllegalArgumentException("Waktu selesai harus berada di masa depan.")
            )
        }

        return Result.success(
            ActivityFormPayload(
                title = cleanTitle,
                description = cleanDescription,
                location = cleanLocation,
                // Mode Edit mengunci type dan tidak mengirim p_type ke edit_activity.
                type = if (state.mode == ActivityFormMode.CREATE) state.type.apiValue else null,
                category = state.category.apiValue,
                startAtIso = startIso,
                endAtIso = endIso
            )
        )
    }
}

class ActivityFormViewModel(
    initialMode: ActivityFormMode = ActivityFormMode.CREATE,
    private val activityId: String? = null,
    isOrganizer: Boolean = false,
    private val authRepository: AuthRepository? = null,
    private val activityRepository: ActivityRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ActivityFormUiState(
            mode = initialMode,
            activityId = activityId,
            isOrganizer = isOrganizer
        )
    )
    val uiState: StateFlow<ActivityFormUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var cachedServerNow: Instant? = null

    init {
        if (authRepository != null || (initialMode == ActivityFormMode.EDIT && activityId != null)) {
            loadInitialData()
        }
    }

    fun loadInitialData() {
        val current = _uiState.value
        if (current.isLoadingInitial) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingInitial = true, initialLoadError = null) }
            try {
                val me = authRepository?.getMe()
                if (me != null) {
                    cachedServerNow = runCatching { OffsetDateTime.parse(me.serverNow).toInstant() }.getOrNull()
                    if (!me.emailConfirmed || !me.status.equals("active", ignoreCase = true)) {
                        _requireStatusGate.value = true
                        _uiState.update { it.copy(isLoadingInitial = false) }
                        return@launch
                    }
                }
                val organizer = me?.role.equals("organizer", ignoreCase = true)

                if (current.mode == ActivityFormMode.EDIT && activityId != null && activityRepository != null) {
                    val activity = activityRepository.fetchActivity(activityId)
                    if (activity == null) {
                        _uiState.update {
                            it.copy(
                                isLoadingInitial = false,
                                initialLoadError = "Kegiatan tidak ditemukan atau tidak tersedia."
                            )
                        }
                        return@launch
                    }
                    val uid = me?.id ?: activityRepository.currentUserId()
                    if (uid == null || activity.createdBy != uid) {
                        _uiState.update {
                            it.copy(
                                isLoadingInitial = false,
                                initialLoadError = "Anda tidak memiliki izin mengubah kegiatan ini."
                            )
                        }
                        return@launch
                    }
                    val startWib = ActivityFormValidator.fromIsoToWib(activity.startAt)
                    val endWib = ActivityFormValidator.fromIsoToWib(activity.endAt)
                    _uiState.update {
                        it.copy(
                            isLoadingInitial = false,
                            isOrganizer = organizer,
                            title = activity.title,
                            description = activity.description,
                            location = activity.location,
                            type = ActivityTypeOption.fromApi(activity.type),
                            category = ActivityCategoryOption.fromApi(activity.category),
                            startDateWib = startWib?.first.orEmpty(),
                            startTimeWib = startWib?.second.orEmpty(),
                            endDateWib = endWib?.first.orEmpty(),
                            endTimeWib = endWib?.second.orEmpty(),
                            existingPosterPath = activity.posterPath,
                            pendingPoster = null,
                            removeExistingPoster = false
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoadingInitial = false,
                            isOrganizer = organizer,
                            type = if (!organizer && it.type == ActivityTypeOption.CAMPUS_EVENT) {
                                ActivityTypeOption.OPEN_ACTIVITY
                            } else {
                                it.type
                            }
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        initialLoadError = "Gagal memuat data awal. Silakan coba lagi."
                    )
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value, errorMessage = null) }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update { it.copy(description = value, errorMessage = null) }
    }

    fun onLocationChange(value: String) {
        _uiState.update { it.copy(location = value, errorMessage = null) }
    }

    fun onTypeSelected(type: ActivityTypeOption) {
        _uiState.update { current ->
            if (current.mode == ActivityFormMode.EDIT) return@update current
            if (type == ActivityTypeOption.CAMPUS_EVENT && !current.isOrganizer) return@update current
            current.copy(type = type, errorMessage = null)
        }
    }

    fun onCategorySelected(category: ActivityCategoryOption) {
        _uiState.update { it.copy(category = category, errorMessage = null) }
    }

    fun onStartDateChange(value: String) {
        _uiState.update { it.copy(startDateWib = value, errorMessage = null) }
    }

    fun onStartTimeChange(value: String) {
        _uiState.update { it.copy(startTimeWib = value, errorMessage = null) }
    }

    fun onEndDateChange(value: String) {
        _uiState.update { it.copy(endDateWib = value, errorMessage = null) }
    }

    fun onEndTimeChange(value: String) {
        _uiState.update { it.copy(endTimeWib = value, errorMessage = null) }
    }

    fun onPosterSelected(poster: ProcessedActivityPoster) {
        _uiState.update {
            it.copy(
                pendingPoster = poster,
                removeExistingPoster = false,
                errorMessage = null
            )
        }
    }

    fun onPosterRemoved() {
        _uiState.update { current ->
            current.copy(
                pendingPoster = null,
                removeExistingPoster = current.existingPosterPath != null,
                errorMessage = null
            )
        }
    }

    /** Kirim form ke Supabase RPC create_activity / edit_activity melalui [ActivityRepository]. */
    fun submitToRepository() {
        val repo = activityRepository ?: return
        val current = _uiState.value
        submit(
            onExecute = { payload ->
                val finalPayload = when {
                    current.pendingPoster != null -> {
                        val uid = repo.currentUserId()
                            ?: authRepository?.getMe()?.id
                            ?: throw IllegalStateException("Sesi berakhir. Silakan masuk ulang.")
                        val uploadedPath = repo.uploadActivityPoster(uid, current.pendingPoster)
                        payload.copy(posterPath = uploadedPath, clearPoster = false)
                    }
                    current.mode == ActivityFormMode.EDIT && current.removeExistingPoster -> {
                        payload.copy(posterPath = null, clearPoster = true)
                    }
                    else -> payload
                }

                val result = if (current.mode == ActivityFormMode.CREATE) {
                    repo.createActivity(finalPayload)
                } else {
                    val targetId = requireNotNull(current.activityId) { "ID kegiatan tidak valid." }
                    repo.editActivity(targetId, finalPayload)
                }
                _uiState.update { it.copy(savedActivityId = result.id) }
            },
            serverNow = cachedServerNow ?: Instant.now()
        )
    }

    fun submit(
        onExecute: suspend (ActivityFormPayload) -> Unit,
        serverNow: Instant = Instant.now()
    ) {
        val current = _uiState.value
        if (current.isSubmitting || current.isLoadingInitial) return

        val validation = ActivityFormValidator.validate(current, serverNow)
        val payload = validation.getOrElse { error ->
            _uiState.update {
                it.copy(
                    errorMessage = error.message,
                    successMessage = null,
                    isTimeoutWarning = false
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    successMessage = null,
                    isTimeoutWarning = false
                )
            }

            try {
                onExecute(payload)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = if (it.mode == ActivityFormMode.CREATE) {
                            "Kegiatan berhasil dibuat."
                        } else {
                            "Perubahan kegiatan berhasil disimpan."
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SocketTimeoutException) {
                // Jangan retry create otomatis; arahkan pengguna refresh daftar terlebih dahulu.
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isTimeoutWarning = true,
                        errorMessage = "Koneksi timeout. Jangan kirim ulang otomatis — silakan refresh daftar aktivitas terlebih dahulu."
                    )
                }
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = mapSubmitError(e)
                    )
                }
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

    private fun mapSubmitError(e: Exception): String {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            return when {
                e.statusCode == 400 || msg.contains("INVALID_INPUT") ->
                    "Periksa kembali judul, deskripsi, lokasi, dan rentang waktu (WIB)."
                e.statusCode == 401 -> "Sesi berakhir. Silakan masuk ulang."
                e.statusCode == 403 && msg.contains("ACCOUNT_NOT_ACTIVE") ->
                    "Akun belum aktif."
                e.statusCode == 403 || msg.contains("FORBIDDEN") ->
                    "Anda tidak memiliki izin untuk aksi ini."
                e.statusCode == 404 && (
                    _uiState.value.mode == ActivityFormMode.CREATE ||
                        msg.contains("PGRST202") ||
                        msg.contains("Could not find the function")
                ) ->
                    "Layanan buat kegiatan belum aktif di server (RPC create_activity belum diterapkan)."
                e.statusCode == 404 || msg.contains("NOT_AVAILABLE") ->
                    "Kegiatan sudah tidak tersedia."
                e.statusCode == 409 || msg.contains("ACTIVITY_CLOSED") ->
                    "Kegiatan sudah berakhir atau dibatalkan sehingga tidak dapat diubah."
                else -> "Terjadi kesalahan server. Periksa daftar aktivitas sebelum mengirim ulang."
            }
        }
        val rawMsg = e.message.orEmpty()
        if (rawMsg.contains("activity-posters", ignoreCase = true) ||
            rawMsg.contains("Bucket not found", ignoreCase = true)
        ) {
            return "Bucket poster kegiatan belum aktif di server (migration 004g belum diterapkan). Kamu tetap bisa menyimpan kegiatan tanpa poster."
        }
        return e.message ?: "Gagal menyimpan kegiatan. Silakan coba lagi."
    }

    fun clearMessages() {
        _uiState.update {
            it.copy(errorMessage = null, successMessage = null, isTimeoutWarning = false)
        }
    }
}
