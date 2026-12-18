
package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.navigation.Gate
import com.uconnect.app.core.navigation.gate
import com.uconnect.app.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val destinationGate: Gate? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(email: String, password: String) {
        if (_uiState.value.isLoading) return

        if (email.isBlank() || !email.contains("@")) {
            _uiState.value = LoginUiState(
                errorMessage = "Masukkan alamat email yang valid."
            )
            return
        }

        if (password.length < 8) {
            _uiState.value = LoginUiState(
                errorMessage = "Kata sandi minimal 8 karakter."
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState(isLoading = true)

            try {
                // 1. Login melalui Supabase Auth
                authRepository.login(email.trim(), password)

                // 2. Ambil data akun dari backend
                val me = authRepository.getMe()

                // 3. Tentukan gate berdasarkan data server
                val accountGate = gate(
                    confirmed = me.emailConfirmed,
                    status = me.status
                )

                // 4. Akun restricted/rejected langsung logout
                if (accountGate == Gate.BLOCKED) {
                    authRepository.logout()
                }

                // 5. Simpan tujuan navigasi
                _uiState.value = LoginUiState(
                    destinationGate = accountGate
                )

            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                // Jangan biarkan sesi aktif tanpa verifikasi status akun
                try {
                    authRepository.logout()
                } catch (_: Exception) {
                    // Abaikan kegagalan logout tambahan
                }

                _uiState.value = LoginUiState(
                    errorMessage = "Login atau pemeriksaan akun gagal. Silakan coba lagi."
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }

    fun clearDestination() {
        _uiState.value = _uiState.value.copy(
            destinationGate = null
        )
    }
}
