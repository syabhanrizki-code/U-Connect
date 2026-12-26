package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DiscoveryActivityItem(
    val id: String,
    val title: String,
    val type: ActivityTypeUi,
    val status: ActivityStatusUi,
    val categoryLabel: String,
    val timeWibLabel: String,
    val location: String,
    val posterPath: String? = null
)

data class ActivityDiscoveryUiState(
    val query: String = "",
    val selectedType: String? = null,
    val selectedCategory: String? = null,
    val items: List<DiscoveryActivityItem> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreError: String? = null,
    val isActiveAccount: Boolean = false
) {
    val hasActiveFilters: Boolean
        get() = query.isNotBlank() || selectedType != null || selectedCategory != null
}

object ActivityDiscoveryLogic {

    const val PAGE_SIZE = 20
    const val SEARCH_DEBOUNCE_MS = 350L

    private val WIB_ZONE = ZoneId.of("Asia/Jakarta")
    private val LOCALE_ID = Locale("id", "ID")
    private val CARD_TIME_FMT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy • HH:mm", LOCALE_ID)

    /** Gabungkan halaman baru sambil membuang ID duplikat (urutan terjaga). */
    fun deduplicateAppend(
        existing: List<DiscoveryActivityItem>,
        incoming: List<DiscoveryActivityItem>
    ): List<DiscoveryActivityItem> {
        if (incoming.isEmpty()) return existing
        val seen = existing.mapTo(HashSet(existing.size + incoming.size)) { it.id }
        val uniqueIncoming = incoming.filter { seen.add(it.id) }
        return if (uniqueIncoming.isEmpty()) existing else existing + uniqueIncoming
    }

    fun toUiItem(dto: ActivityDto): DiscoveryActivityItem {
        val typeUi = if (dto.type.equals("campus_event", ignoreCase = true)) {
            ActivityTypeUi.CAMPUS_EVENT
        } else {
            ActivityTypeUi.OPEN_ACTIVITY
        }
        val statusUi = ActivityDetailLogic.resolveStatus(dto, dto.serverNow)
        val timeLabel = runCatching {
            val startWib = OffsetDateTime.parse(dto.startAt).atZoneSameInstant(WIB_ZONE)
            "${startWib.format(CARD_TIME_FMT)} WIB"
        }.getOrElse { dto.startAt }

        return DiscoveryActivityItem(
            id = dto.id,
            title = dto.title,
            type = typeUi,
            status = statusUi,
            categoryLabel = ActivityCategoryOption.fromApi(dto.category).label,
            timeWibLabel = timeLabel,
            location = dto.location,
            posterPath = dto.posterPath
        )
    }

    fun shouldContinuePagination(fetchedCount: Int, pageSize: Int = PAGE_SIZE): Boolean {
        return fetchedCount >= pageSize && fetchedCount > 0
    }
}

class ActivityDiscoveryViewModel(
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ActivityDiscoveryUiState())
    val uiState: StateFlow<ActivityDiscoveryUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var currentOffset: Int = 0
    private var fetchJob: Job? = null
    private var requestToken: Long = 0L

    init {
        checkAccountAndLoad()
    }

    private fun checkAccountAndLoad() {
        viewModelScope.launch {
            runCatching { authRepository.getMe() }
                .onSuccess { me ->
                    if (!me.emailConfirmed || !me.status.equals("active", ignoreCase = true)) {
                        _requireStatusGate.value = true
                        return@launch
                    }
                    _uiState.update { it.copy(isActiveAccount = true) }
                }
            loadFirstPage(showInitialLoading = true)
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        currentOffset = 0
        scheduleDebouncedSearch()
    }

    fun onSearchSubmit() {
        fetchJob?.cancel()
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    fun onTypeSelected(type: String?) {
        if (_uiState.value.selectedType == type) return
        _uiState.update { it.copy(selectedType = type) }
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    fun onCategorySelected(category: String?) {
        if (_uiState.value.selectedCategory == category) return
        _uiState.update { it.copy(selectedCategory = category) }
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    fun onResetFilters() {
        if (!_uiState.value.hasActiveFilters) return
        _uiState.update {
            it.copy(query = "", selectedType = null, selectedCategory = null)
        }
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    fun refresh() {
        currentOffset = 0
        loadFirstPage(showInitialLoading = _uiState.value.items.isEmpty())
    }

    private fun scheduleDebouncedSearch() {
        fetchJob?.cancel()
        val token = ++requestToken
        fetchJob = viewModelScope.launch {
            delay(ActivityDiscoveryLogic.SEARCH_DEBOUNCE_MS)
            executeFirstPage(token = token, showInitialLoading = _uiState.value.items.isEmpty())
        }
    }

    private fun loadFirstPage(showInitialLoading: Boolean) {
        fetchJob?.cancel()
        val token = ++requestToken
        fetchJob = viewModelScope.launch {
            executeFirstPage(token = token, showInitialLoading = showInitialLoading)
        }
    }

    private suspend fun executeFirstPage(token: Long, showInitialLoading: Boolean) {
        val snapshot = _uiState.value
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
            val dtos = activityRepository.listActivities(
                upcoming = false,
                limit = ActivityDiscoveryLogic.PAGE_SIZE,
                offset = 0,
                search = snapshot.query,
                category = snapshot.selectedCategory,
                type = snapshot.selectedType
            )

            if (token != requestToken) return

            val mapped = dtos.map(ActivityDiscoveryLogic::toUiItem)
            currentOffset = dtos.size
            _uiState.update {
                it.copy(
                    items = mapped,
                    isInitialLoading = false,
                    isRefreshing = false,
                    hasMore = ActivityDiscoveryLogic.shouldContinuePagination(dtos.size),
                    errorMessage = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (token != requestToken) return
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

    fun loadMore() {
        val current = _uiState.value
        if (current.isInitialLoading || current.isRefreshing || current.isLoadingMore || !current.hasMore) {
            return
        }

        val token = requestToken
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
            try {
                val dtos = activityRepository.listActivities(
                    upcoming = false,
                    limit = ActivityDiscoveryLogic.PAGE_SIZE,
                    offset = currentOffset,
                    search = current.query,
                    category = current.selectedCategory,
                    type = current.selectedType
                )

                if (token != requestToken) return@launch

                val incoming = dtos.map(ActivityDiscoveryLogic::toUiItem)
                val merged = ActivityDiscoveryLogic.deduplicateAppend(_uiState.value.items, incoming)
                currentOffset += dtos.size

                _uiState.update {
                    it.copy(
                        items = merged,
                        isLoadingMore = false,
                        hasMore = ActivityDiscoveryLogic.shouldContinuePagination(dtos.size)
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
        if (e is RestException && e.statusCode == 401) {
            return "Sesi berakhir. Silakan masuk ulang."
        }
        return "Gagal memuat daftar kegiatan. Periksa koneksi dan coba lagi."
    }
}
