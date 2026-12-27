package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.data.repository.ActivityParticipantDto
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ParticipantItemUi(
    val userId: String,
    val name: String?,
    val program: String?,
    val cohort: String?,
    val photoPath: String? = null
)

data class ActivityParticipantsUiState(
    val items: List<ParticipantItemUi> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreError: String? = null
)

object ActivityParticipantsLogic {
    const val PAGE_SIZE = 20

    fun toUiItem(dto: ActivityParticipantDto): ParticipantItemUi {
        val profile = dto.profiles
        return ParticipantItemUi(
            userId = dto.userId,
            name = profile?.name,
            program = profile?.program,
            cohort = profile?.cohort?.toString(),
            photoPath = profile?.photoPath
        )
    }

    fun deduplicateAppend(
        existing: List<ParticipantItemUi>,
        incoming: List<ParticipantItemUi>
    ): List<ParticipantItemUi> {
        if (incoming.isEmpty()) return existing
        val seen = existing.mapTo(HashSet(existing.size + incoming.size)) { it.userId }
        val unique = incoming.filter { seen.add(it.userId) }
        return if (unique.isEmpty()) existing else existing + unique
    }
}

class ActivityParticipantsViewModel(
    private val activityId: String,
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityParticipantsUiState())
    val uiState: StateFlow<ActivityParticipantsUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var currentOffset = 0

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInitialLoading = true,
                    isLoadingMore = false,
                    errorMessage = null,
                    loadMoreError = null
                )
            }
            currentOffset = 0
            try {
                val me = authRepository.getMe()
                if (!me.emailConfirmed || !me.status.equals("active", ignoreCase = true)) {
                    _requireStatusGate.value = true
                    return@launch
                }

                val dtos = activityRepository.fetchParticipants(
                    activityId = activityId,
                    limit = ActivityParticipantsLogic.PAGE_SIZE,
                    offset = 0
                )
                currentOffset = dtos.size
                _uiState.update {
                    it.copy(
                        items = dtos.map(ActivityParticipantsLogic::toUiItem),
                        isInitialLoading = false,
                        hasMore = dtos.size >= ActivityParticipantsLogic.PAGE_SIZE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        errorMessage = mapError(e)
                    )
                }
            }
        }
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.isInitialLoading || current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            try {
                val dtos = activityRepository.fetchParticipants(
                    activityId = activityId,
                    limit = ActivityParticipantsLogic.PAGE_SIZE,
                    offset = currentOffset
                )
                currentOffset += dtos.size
                val merged = ActivityParticipantsLogic.deduplicateAppend(
                    _uiState.value.items,
                    dtos.map(ActivityParticipantsLogic::toUiItem)
                )
                _uiState.update {
                    it.copy(
                        items = merged,
                        isLoadingMore = false,
                        hasMore = dtos.size >= ActivityParticipantsLogic.PAGE_SIZE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        loadMoreError = mapError(e)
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

    private fun mapError(e: Exception): String {
        if (e is RestException && e.statusCode == 401) {
            return "Sesi berakhir. Silakan masuk ulang."
        }
        return "Gagal memuat daftar peserta. Periksa koneksi dan coba lagi."
    }
}
