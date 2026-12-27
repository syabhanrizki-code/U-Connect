package com.uconnect.app.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.utils.ProcessedProfilePhoto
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
    val isUploadingPhoto: Boolean = false,
    val isLoadingPhoto: Boolean = false,

    val me: MeDto? = null,
    val profile: ProfileDto? = null,

    val profilePhotoBytes: ByteArray? = null,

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

                loadProfilePhoto(me.profile?.photoPath)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                Log.e(
                    "ProfileViewModel",
                    "LOAD PROFILE FAILED",
                    e
                )

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage =
                        "Gagal memuat profil. Silakan coba lagi."
                )
            }
        }
    }

    private suspend fun loadProfilePhoto(path: String?) {

        if (path.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                profilePhotoBytes = null,
                isLoadingPhoto = false
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            isLoadingPhoto = true
        )

        try {
            val bytes = profileRepository.downloadProfilePhoto(path)

            require(bytes.isNotEmpty()) {
                "File foto yang diunduh kosong."
            }

            _uiState.value = _uiState.value.copy(
                profilePhotoBytes = bytes,
                isLoadingPhoto = false
            )

            Log.d(
                "ProfileViewModel",
                "PROFILE PHOTO DOWNLOADED: ${bytes.size} bytes"
            )

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {

            Log.e(
                "ProfileViewModel",
                "DOWNLOAD PROFILE PHOTO FAILED",
                e
            )

            _uiState.value = _uiState.value.copy(
                profilePhotoBytes = null,
                isLoadingPhoto = false
            )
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

        val currentMe = _uiState.value.me
        val isActive = currentMe?.status
            .equals("active", ignoreCase = true)

        val cleanName = name.trim()
        val cleanFaculty = faculty.trim()
        val cleanProgram = program.trim()
        val cleanNpm = npm?.trim().orEmpty()

        val validationError = when {
            cleanName.length !in 1..100 ->
                "Nama harus terdiri dari 1–100 karakter."

            cleanFaculty.length !in 1..100 ->
                "Fakultas harus terdiri dari 1–100 karakter."

            cleanProgram.length !in 1..100 ->
                "Program studi harus terdiri dari 1–100 karakter."

            cohort !in 2000..2100 ->
                "Angkatan harus berada pada rentang 2000–2100."

            !isActive &&
                    !Regex("^[0-9]{4,30}$").matches(cleanNpm) ->
                "NPM harus terdiri dari 4–30 digit angka."

            else -> null
        }

        if (validationError != null) {
            _uiState.value = _uiState.value.copy(
                errorMessage = validationError,
                successMessage = null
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
                    name = cleanName,
                    faculty = cleanFaculty,
                    program = cleanProgram,
                    cohort = cohort,
                    npm = if (isActive) null else cleanNpm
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

                Log.e(
                    "ProfileViewModel",
                    "SAVE PROFILE FAILED",
                    e
                )

                val message = if (
                    e.message?.contains(
                        "NPM_EXISTS",
                        ignoreCase = true
                    ) == true
                ) {
                    "NPM sudah digunakan. Silakan hubungi administrator."
                } else {
                    "Gagal menyimpan profil. Silakan coba lagi."
                }

                _uiState.value = _uiState.value.copy(
                    isSaving = false,
                    errorMessage = message
                )
            }
        }
    }

    fun uploadProfilePhoto(photo: ProcessedProfilePhoto) {

        if (_uiState.value.isUploadingPhoto) return

        val currentMe = _uiState.value.me
        val userId = currentMe?.id

        if (userId.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Data pengguna belum tersedia."
            )
            return
        }

        if (!currentMe.status.equals("active", ignoreCase = true)) {
            _uiState.value = _uiState.value.copy(
                errorMessage = "Hanya akun aktif yang dapat mengunggah foto profil."
            )
            return
        }

        viewModelScope.launch {

            _uiState.value = _uiState.value.copy(
                isUploadingPhoto = true,
                errorMessage = null,
                successMessage = null
            )

            try {
                profileRepository.uploadAndSaveProfilePhoto(
                    userId = userId,
                    photo = photo
                )

                val refreshedMe = authRepository.getMe()

                _uiState.value = _uiState.value.copy(
                    me = refreshedMe,
                    profile = refreshedMe.profile,
                    profilePhotoBytes = null
                )

                loadProfilePhoto(
                    refreshedMe.profile?.photoPath
                )

                _uiState.value = _uiState.value.copy(
                    isUploadingPhoto = false,
                    successMessage = "Foto profil berhasil diperbarui."
                )

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                Log.e(
                    "ProfileViewModel",
                    "UPLOAD PROFILE PHOTO FAILED",
                    e
                )

                _uiState.value = _uiState.value.copy(
                    isUploadingPhoto = false,
                    errorMessage =
                        "Gagal memperbarui foto profil. Periksa koneksi dan izin Storage."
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