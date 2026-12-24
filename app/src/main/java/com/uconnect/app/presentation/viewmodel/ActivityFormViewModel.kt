package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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
    val endAtIso: String
)

data class ActivityFormUiState(
    val mode: ActivityFormMode = ActivityFormMode.CREATE,
    val activityId: String? = null,
    val isOrganizer: Boolean = false,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val type: ActivityTypeOption = ActivityTypeOption.OPEN_ACTIVITY,
    val category: ActivityCategoryOption = ActivityCategoryOption.ACADEMIC,
    val startDateWib: String = "",
    val startTimeWib: String = "",
    val endDateWib: String = "",
    val endTimeWib: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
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
                IllegalArgumentException("Format waktu mulai tidak valid. Gunakan YYYY-MM-DD dan HH:mm (WIB).")
            )

        val endIso = toWibIso8601(state.endDateWib, state.endTimeWib)
            ?: return Result.failure(
                IllegalArgumentException("Format waktu selesai tidak valid. Gunakan YYYY-MM-DD dan HH:mm (WIB).")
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
    activityId: String? = null,
    isOrganizer: Boolean = false
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ActivityFormUiState(
            mode = initialMode,
            activityId = activityId,
            isOrganizer = isOrganizer
        )
    )
    val uiState: StateFlow<ActivityFormUiState> = _uiState.asStateFlow()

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

    /**
     * Validasi dan jalankan aksi submit (stub / akan disambungkan ke ActivityRepository
     * setelah Migration 004 dari Zaki tersedia di dev).
     */
    fun submit(
        onExecute: suspend (ActivityFormPayload) -> Unit,
        serverNow: Instant = Instant.now()
    ) {
        val current = _uiState.value
        if (current.isSubmitting) return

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
            } catch (e: java.net.SocketTimeoutException) {
                // Jangan retry create otomatis; arahkan pengguna refresh daftar terlebih dahulu.
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isTimeoutWarning = true,
                        errorMessage = "Koneksi timeout. Jangan kirim ulang otomatis — silakan refresh daftar aktivitas terlebih dahulu."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.message ?: "Gagal menyimpan kegiatan. Silakan coba lagi."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update {
            it.copy(errorMessage = null, successMessage = null, isTimeoutWarning = false)
        }
    }
}
