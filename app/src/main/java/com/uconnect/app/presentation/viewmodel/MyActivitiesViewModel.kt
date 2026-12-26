package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.model.MyActivityDto
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MyActivitiesTab(val kind: String, val label: String) {
    CREATED("created", "Dibuat"),
    JOINED("joined", "Diikuti")
}

data class MyActivityItemUi(
    val id: String,
    val isHiddenPlaceholder: Boolean,
    val title: String,
    val type: ActivityTypeUi,
    val status: ActivityStatusUi,
    val categoryLabel: String,
    val timeWibLabel: String,
    val location: String,
    val posterPath: String? = null
)

data class MyActivitiesUiState(
    val selectedTab: MyActivitiesTab = MyActivitiesTab.CREATED,
    val items: List<MyActivityItemUi> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreError: String? = null
)

object MyActivitiesLogic {
    const val PAGE_SIZE = 20

    /**
     * Item hidden (is_hidden == true atau effective_status == "hidden")
     * diubah menjadi placeholder tanpa membocorkan judul, deskripsi, atau lokasi.
     */
    fun toUiItem(dto: MyActivityDto, fallbackServerNow: String?): MyActivityItemUi {
        val isHidden = dto.isHidden || dto.effectiveStatus.equals("hidden", ignoreCase = true)
        if (isHidden || dto.title == null || dto.startAt == null || dto.endAt == null) {
            return MyActivityItemUi(
                id = dto.id,
                isHiddenPlaceholder = true,
                title = "",
                type = ActivityTypeUi.OPEN_ACTIVITY,
                status = ActivityStatusUi.ENDED,
                categoryLabel = "",
                timeWibLabel = "",
                location = ""
            )
        }
        val activityDto = ActivityDto(
            id = dto.id,
            createdBy = dto.createdBy.orEmpty(),
            title = dto.title,
            description = dto.description.orEmpty(),
            type = dto.type ?: "open_activity",
            category = dto.category ?: "other",
            startAt = dto.startAt,
            endAt = dto.endAt,
            location = dto.location.orEmpty(),
            posterPath = dto.posterPath,
            status = dto.status ?: "published",
            isHidden = dto.isHidden,
            createdAt = dto.createdAt,
            updatedAt = dto.updatedAt,
            effectiveStatus = dto.effectiveStatus,
            serverNow = dto.serverNow
        )
        val base = ActivityDiscoveryLogic.toUiItem(activityDto)
        val statusUi = ActivityDetailLogic.resolveStatus(activityDto, dto.serverNow ?: fallbackServerNow)
        return MyActivityItemUi(
            id = base.id,
            isHiddenPlaceholder = false,
            title = base.title,
            type = base.type,
            status = statusUi,
            categoryLabel = base.categoryLabel,
            timeWibLabel = base.timeWibLabel,
            location = base.location,
            posterPath = base.posterPath
        )
    }

    fun deduplicateAppend(
        existing: List<MyActivityItemUi>,
        incoming: List<MyActivityItemUi>
    ): List<MyActivityItemUi> {
        if (incoming.isEmpty()) return existing
        val seen = existing.mapTo(HashSet(existing.size + incoming.size)) { it.id }
        val unique = incoming.filter { seen.add(it.id) }
        return if (unique.isEmpty()) existing else existing + unique
    }
}

class MyActivitiesViewModel(
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyActivitiesUiState())
    val uiState: StateFlow<MyActivitiesUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var currentOffset = 0
    private var fetchJob: Job? = null
    private var requestToken = 0L

    init {
        refresh()
    }

    fun selectTab(tab: MyActivitiesTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update { it.copy(selectedTab = tab, items = emptyList()) }
        currentOffset = 0
        loadFirstPage(showInitialLoading = true)
    }

    fun refresh() {
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    private fun loadFirstPage(showInitialLoading: Boolean) {
        fetchJob?.cancel()
        val token = ++requestToken
        val tab = _uiState.value.selectedTab

        fetchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isInitialLoading = showInitialLoading,
                    isRefreshing = !showInitialLoading,
                    isLoadingMore = false,
                    errorMessage = null,
                    loadMoreError = null
                )
            }
            try {
                val me = authRepository.getMe()
                if (!me.emailConfirmed || !me.status.equals("active", ignoreCase = true)) {
                    _requireStatusGate.value = true
                    return@launch
                }

                val dtos = activityRepository.getMyActivities(
                    kind = tab.kind,
                    limit = MyActivitiesLogic.PAGE_SIZE,
                    offset = 0
                )
                if (token != requestToken) return@launch

                currentOffset = dtos.size
                _uiState.update {
                    it.copy(
                        items = dtos.map { dto -> MyActivitiesLogic.toUiItem(dto, me.serverNow) },
                        isInitialLoading = false,
                        isRefreshing = false,
                        hasMore = dtos.size >= MyActivitiesLogic.PAGE_SIZE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != requestToken) return@launch
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        errorMessage = mapError(e)
                    )
                }
            }
        }
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.isInitialLoading || current.isRefreshing || current.isLoadingMore || !current.hasMore) {
            return
        }
        val token = requestToken
        val tab = current.selectedTab

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            try {
                val dtos = activityRepository.getMyActivities(
                    kind = tab.kind,
                    limit = MyActivitiesLogic.PAGE_SIZE,
                    offset = currentOffset
                )
                if (token != requestToken) return@launch

                currentOffset += dtos.size
                val merged = MyActivitiesLogic.deduplicateAppend(
                    _uiState.value.items,
                    dtos.map { dto -> MyActivitiesLogic.toUiItem(dto, null) }
                )
                _uiState.update {
                    it.copy(
                        items = merged,
                        isLoadingMore = false,
                        hasMore = dtos.size >= MyActivitiesLogic.PAGE_SIZE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != requestToken) return@launch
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
        if (e is RestException) {
            val msg = e.message.orEmpty()
            if (e.statusCode == 401) return "Sesi berakhir. Silakan masuk ulang."
            if (e.statusCode == 404 && (msg.contains("PGRST202") || msg.contains("Could not find the function"))) {
                return "Layanan Aktivitas Saya belum aktif di server (RPC get_my_activities belum diterapkan)."
            }
        }
        return "Gagal memuat riwayat kegiatan. Periksa koneksi dan coba lagi."
    }
}
