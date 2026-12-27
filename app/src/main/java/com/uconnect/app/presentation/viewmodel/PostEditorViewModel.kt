package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.data.repository.DiscussionRepository
import com.uconnect.app.presentation.screens.discussion.ForumCategories
import com.uconnect.app.presentation.screens.discussion.PostEditorUiState
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PostEditorViewModel(
    private val postId: String?,
    private val repository: DiscussionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PostEditorUiState(postId = postId))
    val uiState: StateFlow<PostEditorUiState> = _uiState.asStateFlow()

    private val _requireStatusGate = MutableStateFlow(false)
    val requireStatusGate: StateFlow<Boolean> = _requireStatusGate.asStateFlow()

    private var initialCategory: String? = null
    private var initialTitle: String = ""
    private var initialBody: String = ""

    init {
        if (postId != null) {
            loadPostForEdit()
        }
    }

    fun loadPostForEdit() {
        val targetId = postId ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingInitial = true,
                    initialLoadError = null,
                    isPostUnavailable = false
                )
            }
            try {
                val item = repository.fetchPostDetail(targetId)
                if (item == null) {
                    _uiState.update {
                        it.copy(isLoadingInitial = false, isPostUnavailable = true)
                    }
                    return@launch
                }
                val currentUserId = repository.getCurrentUserId()
                if (currentUserId == null || item.post.authorId != currentUserId) {
                    _uiState.update {
                        it.copy(
                            isLoadingInitial = false,
                            initialLoadError = "Anda tidak memiliki izin mengubah postingan ini."
                        )
                    }
                    return@launch
                }
                initialCategory = item.post.category
                initialTitle = item.post.title
                initialBody = item.post.body

                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        selectedCategory = item.post.category,
                        title = item.post.title,
                        body = item.post.body,
                        hasUnsavedChanges = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                _uiState.update {
                    it.copy(
                        isLoadingInitial = false,
                        initialLoadError = "Gagal memuat postingan untuk diubah."
                    )
                }
            }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { state ->
            state.copy(
                selectedCategory = category,
                categoryError = null,
                submitError = null,
                hasUnsavedChanges = checkDirty(category, state.title, state.body)
            )
        }
    }

    fun updateTitle(next: String) {
        _uiState.update { state ->
            state.copy(
                title = next,
                titleError = null,
                submitError = null,
                hasUnsavedChanges = checkDirty(state.selectedCategory, next, state.body)
            )
        }
    }

    fun updateBody(next: String) {
        _uiState.update { state ->
            state.copy(
                body = next,
                bodyError = null,
                submitError = null,
                hasUnsavedChanges = checkDirty(state.selectedCategory, state.title, next)
            )
        }
    }

    fun submit() {
        val current = _uiState.value
        if (current.isSubmitting || current.isLoadingInitial) return

        val trimmedTitle = current.title.trim()
        val trimmedBody = current.body.trim()
        val category = current.selectedCategory

        val categoryError = if (category == null || ForumCategories.all.none { it.value == category }) {
            "Pilih salah satu kategori diskusi."
        } else null

        val titleError = when {
            trimmedTitle.isEmpty() -> "Judul diskusi wajib diisi."
            trimmedTitle.length > 120 -> "Judul maksimal 120 karakter (saat ini ${trimmedTitle.length})."
            else -> null
        }

        val bodyError = when {
            trimmedBody.isEmpty() -> "Isi diskusi wajib diisi."
            trimmedBody.length > 4000 -> "Isi diskusi maksimal 4000 karakter (saat ini ${trimmedBody.length})."
            else -> null
        }

        if (categoryError != null || titleError != null || bodyError != null) {
            _uiState.update {
                it.copy(
                    categoryError = categoryError,
                    titleError = titleError,
                    bodyError = bodyError
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    submitError = null,
                    isTimeoutAmbiguous = false
                )
            }
            try {
                val saved = if (postId == null) {
                    repository.createPost(
                        title = trimmedTitle,
                        body = trimmedBody,
                        category = category!!
                    )
                } else {
                    repository.editPost(
                        postId = postId,
                        title = trimmedTitle,
                        body = trimmedBody,
                        category = category!!
                    )
                }
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        hasUnsavedChanges = false,
                        savedPostId = saved.id
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleGateError(e)
                val isTimeoutOrNetwork = e !is RestException || e.statusCode >= 500
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isTimeoutAmbiguous = isTimeoutOrNetwork,
                        submitError = mapSubmitError(e, isTimeoutOrNetwork)
                    )
                }
            }
        }
    }

    private fun checkDirty(category: String?, title: String, body: String): Boolean {
        return category != initialCategory || title != initialTitle || body != initialBody
    }

    private fun handleGateError(e: Exception) {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            if (e.statusCode == 401 || msg.contains("ACCOUNT_NOT_ACTIVE") || msg.contains("SESSION_REQUIRED")) {
                _requireStatusGate.value = true
            }
        }
    }

    private fun mapSubmitError(e: Exception, isTimeoutOrNetwork: Boolean): String {
        if (e is RestException) {
            val msg = e.message.orEmpty()
            return when {
                e.statusCode == 400 || msg.contains("INVALID_INPUT") ->
                    "Periksa kembali kategori, judul, dan isi diskusi."
                e.statusCode == 401 -> "Sesi berakhir. Silakan masuk ulang."
                e.statusCode == 403 && msg.contains("ACCOUNT_NOT_ACTIVE") ->
                    "Akun belum aktif."
                e.statusCode == 403 || msg.contains("FORBIDDEN") ->
                    "Anda tidak berhak mengubah postingan ini."
                e.statusCode == 404 || msg.contains("NOT_AVAILABLE") ->
                    "Postingan sudah tidak tersedia atau telah dihapus."
                e.statusCode == 429 ->
                    "Terlalu banyak permintaan. Coba sebentar lagi."
                else -> "Terjadi kesalahan server. Periksa daftar diskusi sebelum mengirim ulang agar tidak ganda."
            }
        }
        return if (isTimeoutOrNetwork) {
            "Koneksi terputus atau timeout. Periksa daftar diskusi terlebih dahulu sebelum mencoba mengirim ulang agar postingan tidak ganda."
        } else {
            "Gagal menyimpan diskusi."
        }
    }
}