
package com.uconnect.app.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uconnect.app.core.navigation.Gate
import com.uconnect.app.core.navigation.gate
import com.uconnect.app.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val destinationGate: Gate? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null

    // LOGIN
    fun login(email: String, password: String) {
        if (!isValidEmail(email)) {
            showError("Format email tidak valid.")
            return
        }

        if (password.length < 8) {
            showError("Password minimal 8 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState(isLoading = true)

            try {
                authRepository.login(email, password)

                val me = authRepository.getMe()

                val accountGate = gate(
                    confirmed = me.emailConfirmed,
                    status = me.status
                )

                if (accountGate == Gate.RESTRICTED) {
                    try {
                        authRepository.logout()
                    } catch (exception: Exception) {
                        Log.e(
                            "UCONNECT_AUTH",
                            "Gagal membersihkan sesi Restricted.",
                            exception
                        )
                    }
                }

                _uiState.value = LoginUiState(
                    destinationGate = accountGate
                )

            } catch (exception: Exception) {
                Log.e(
                    "UCONNECT_AUTH",
                    "Login gagal: ${exception.javaClass.simpleName}"
                )

                _uiState.value = LoginUiState(
                    errorMessage = "Login gagal. Periksa email dan password kamu."
                )
            }
        }
    }

    // REGISTER
    fun register(
        email: String,
        password: String,
        confirmPassword: String
    ) {
        if (!isValidEmail(email)) {
            showError("Format email tidak valid.")
            return
        }

        if (password.length < 8) {
            showError("Password minimal 8 karakter.")
            return
        }

        if (password != confirmPassword) {
            showError("Konfirmasi password tidak sama.")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState(isLoading = true)

            try {
                authRepository.signup(email, password)

                _uiState.value = LoginUiState(
                    successMessage = "Pendaftaran berhasil. Silakan periksa email untuk verifikasi.",
                    destinationGate = Gate.VERIFY_EMAIL
                )

            } catch (exception: Exception) {
                Log.e(
                    "UCONNECT_AUTH",
                    "Register gagal: ${exception.javaClass.simpleName}"
                )

                _uiState.value = LoginUiState(
                    errorMessage = "Pendaftaran gagal. Silakan coba kembali."
                )
            }
        }
    }

    // REFRESH STATUS AKUN SAAT APLIKASI KEMBALI AKTIF
    fun refreshAccountGate(
        shouldNavigateToHome: Boolean = false
    ) {
        if (_uiState.value.isLoading) return
        if (refreshJob?.isActive == true) return

        refreshJob = viewModelScope.launch {
            try {
                if (!authRepository.hasSession()) {
                    return@launch
                }

                val me = authRepository.getMe()

                val accountGate = gate(
                    confirmed = me.emailConfirmed,
                    status = me.status
                )

                if (accountGate == Gate.RESTRICTED) {
                    try {
                        authRepository.logout()
                    } catch (exception: Exception) {
                        Log.e(
                            "UCONNECT_AUTH",
                            "Gagal membersihkan sesi Restricted.",
                            exception
                        )
                    }
                }

                if (
                    accountGate != Gate.ACTIVE ||
                    shouldNavigateToHome
                ) {
                    _uiState.value = LoginUiState(
                        destinationGate = accountGate
                    )
                }

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                Log.e(
                    "UCONNECT_AUTH",
                    "Refresh status akun gagal: ${exception.javaClass.simpleName}"
                )
            }
        }
    }

    // VALIDASI EMAIL
    private fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS
            .matcher(email)
            .matches()
    }

    // TAMPILKAN ERROR
    private fun showError(message: String) {
        _uiState.value = LoginUiState(
            errorMessage = message
        )
    }

    // BERSIHKAN ERROR
    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }

    // BERSIHKAN TUJUAN NAVIGASI
    fun clearDestination() {
        _uiState.value = _uiState.value.copy(
            destinationGate = null
        )
    }
}
