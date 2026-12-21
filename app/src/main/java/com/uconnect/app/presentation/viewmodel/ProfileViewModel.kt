package com.uconnect.app.presentation.viewmodel


import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.data.model.MeDto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.repository.AuthRepository
import com.uconnect.app.data.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val me: MeDto? = null,
    val profile: ProfileDto? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    fun loadMyProfile() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                errorMessage = null
            )

            try {
                val me = authRepository.getMe()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    me = me,
                    profile = me.profile
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal memuat profil. Silakan coba lagi."
                )
            }
        }
    }

    fun saveProfile(
        name: String,
        faculty: String,
        program: String,
        cohort: Int,
        npm: String? = null
    ) {
        if (_uiState.value.isSaving) return

        if (
            name.isBlank() ||
            faculty.isBlank() ||
            program.isBlank() ||
            cohort !in 2000..2100
        ) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Periksa kembali data profil yang dimasukkan."
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isSaving = true,
                errorMessage = null,
                successMessage = null
            )

            try {
                val saved = profileRepository.saveProfile(
                    name = name.trim(),
                    faculty = faculty.trim(),
                    program = program.trim(),
                    cohort = cohort,
                    npm = npm?.trim()?.takeIf { it.isNotEmpty() }
                )

                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    profile = saved,
                    successMessage = "Profil berhasil disimpan."
                )

                loadMyProfile()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ProfileViewModel", "SAVE PROFILE FAILED", e)
                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = "Gagal menyimpan profil: ${e.message ?: "Error tidak diketahui"}"
                )
            }
        }
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            successMessage = null
        )
    }
}
