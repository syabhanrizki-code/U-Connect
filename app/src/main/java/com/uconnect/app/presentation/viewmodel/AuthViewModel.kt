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
    val successMessage: String? = null,
    val destinationGate: Gate? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    // LOGIN
    fun login(email: String, password: String) {
        if (_uiState.value.isLoading) return

        val cleanEmail = email.trim()

        if (!isValidEmail(cleanEmail)) {
            showError("Masukkan alamat email yang valid.")
            return
        }

        if (password.length < 8) {
            showError("Kata sandi minimal 8 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState(isLoading = true)

            var stage = "LOGIN_AUTH"

            try {
                Log.d("UCONNECT_AUTH", "Memulai proses login.")

                authRepository.login(cleanEmail, password)

                stage = "GET_ME"
                Log.d("UCONNECT_AUTH", "Login berhasil, mengambil data akun.")

                val me = authRepository.getMe()

                stage = "ACCOUNT_GATE"

                val accountGate = gate(
                    confirmed = me.emailConfirmed,
                    status = me.status
                )

                if (accountGate == Gate.RESTRICTED) {
                    stage = "LOGOUT_RESTRICTED"
                    authRepository.logout()
                }

                Log.d(
                    "UCONNECT_AUTH",
                    "Gate berhasil ditentukan: $accountGate"
                )

                _uiState.value = LoginUiState(
                    destinationGate = accountGate
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                val errorMessage = exception.message.orEmpty()

                Log.e(
                    "UCONNECT_AUTH",
                    "Login gagal pada tahap $stage. " +
                            "Tipe error: ${exception::class.simpleName}"
                )

                if (
                    stage == "LOGIN_AUTH" &&
                    errorMessage.contains(
                        "email_not_confirmed",
                        ignoreCase = true
                    )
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
                        "Logout tambahan gagal. Tipe error: " +
                                "${logoutException::class.simpleName}"
                    )
                }

                showError(
                    "Login gagal. Periksa email dan kata sandi, lalu coba lagi."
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
        if (_uiState.value.isLoading) return

        val cleanEmail = email.trim()

        if (!isValidEmail(cleanEmail)) {
            showError("Masukkan alamat email yang valid.")
            return
        }

        if (password.length < 8) {
            showError("Kata sandi minimal 8 karakter.")
            return
        }

        if (password != confirmPassword) {
            showError("Konfirmasi kata sandi tidak sama.")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState(isLoading = true)

            Log.d(
                "UCONNECT_REGISTER",
                "Memulai proses signup."
            )

            try {
                authRepository.signup(cleanEmail, password)

                Log.d(
                    "UCONNECT_REGISTER",
                    "Signup berhasil."
                )

                _uiState.value = LoginUiState(
                    destinationGate = Gate.VERIFY_EMAIL,
                    successMessage =
                        "Pendaftaran berhasil. Silakan periksa email untuk verifikasi."
                )

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                Log.e(
                    "UCONNECT_REGISTER",
                    "Signup gagal. Tipe error: " +
                            "${exception::class.simpleName}"
                )

                showError(
                    "Pendaftaran gagal. Periksa data yang dimasukkan atau coba lagi."
                )
            }
        }
    }

    // VALIDASI EMAIL
    private fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() &&
                android.util.Patterns.EMAIL_ADDRESS
                    .matcher(email)
                    .matches()
    }

    // ERROR STATE
    private fun showError(message: String) {
        _uiState.value = LoginUiState(
            errorMessage = message
        )
    }

    // RESET ERROR
    fun clearError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null
        )
    }

    // RESET NAVIGATION
    fun clearDestination() {
        _uiState.value = _uiState.value.copy(
            destinationGate = null
        )
    }
}