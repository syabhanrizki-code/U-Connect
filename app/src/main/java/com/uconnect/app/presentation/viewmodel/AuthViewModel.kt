
package com.uconnect.app.presentation.viewmodel

import android.util.Log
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

            var stage = "LOGIN_AUTH"

            try {
                Log.d("UCONNECT_AUTH", "Memulai proses login")

                authRepository.login(email.trim(), password)

                stage = "GET_ME"
                Log.d("UCONNECT_AUTH", "Login berhasil, mengambil data akun")

                val me = authRepository.getMe()

                stage = "ACCOUNT_GATE"

                val accountGate = gate(
                    confirmed = me.emailConfirmed,
                    status = me.status
                )

                if (accountGate == Gate.BLOCKED) {
                    stage = "LOGOUT_BLOCKED"
                    authRepository.logout()
                }

                _uiState.value = LoginUiState(
                    destinationGate = accountGate
                )

                Log.d("UCONNECT_AUTH", "Gate berhasil ditentukan: $accountGate")

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                val errorMessage = exception.message.orEmpty()

                Log.e(
                    "UCONNECT_AUTH",
                    "Gagal pada tahap $stage: $errorMessage",
                    exception
                )

                if (
                    stage == "LOGIN_AUTH" &&
                    errorMessage.contains("email_not_confirmed", ignoreCase = true)
                ) {
                    Log.d(
                        "UCONNECT_AUTH",
                        "Email belum dikonfirmasi. Mengarahkan ke VERIFY_EMAIL."
                    )

                    _uiState.value = LoginUiState(
                        destinationGate = Gate.VERIFY_EMAIL
                    )
                    return@launch
                }

                try {
                    authRepository.logout()
                } catch (logoutException: Exception) {
                    Log.e(
                        "UCONNECT_AUTH",
                        "Logout tambahan gagal: ${logoutException.message}"
                    )
                }

                _uiState.value = LoginUiState(
                    errorMessage = "Login atau pemeriksaan akun gagal. Periksa Logcat."
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun clearDestination() {
        _uiState.value = _uiState.value.copy(destinationGate = null)
    }
}
