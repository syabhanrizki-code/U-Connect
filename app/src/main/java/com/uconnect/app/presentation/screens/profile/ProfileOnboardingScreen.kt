package com.uconnect.app.presentation.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uconnect.app.R
import com.uconnect.app.presentation.viewmodel.ProfileUiState

private val OnboardingMintBg = Color(0xFFF0FDF4)
private val OnboardingDarkGreen = Color(0xFF0F291E)
private val OnboardingPrimaryGreen = Color(0xFF047857)
private val OnboardingMutedGreen = Color(0xFF5B7468)
private val OnboardingCardBorder = Color(0xFFB7D3C4)
private val OnboardingChipBg = Color(0xFFD1FAE5)

@Composable
fun ProfileOnboardingScreen(
    uiState: ProfileUiState,
    onLoad: () -> Unit,
    onSave: (String, String, String, Int, String?) -> Unit,
    onBack: (() -> Unit)? = null,
    onLogout: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var npm by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var program by remember { mutableStateOf("") }
    var cohortText by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var hasInitialized by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onLoad()
    }

    LaunchedEffect(uiState.profile, uiState.me) {
        if (!hasInitialized && uiState.me != null) {
            name = uiState.profile?.name.orEmpty()
            faculty = uiState.profile?.faculty.orEmpty()
            program = uiState.profile?.program.orEmpty()
            cohortText = uiState.profile?.cohort?.takeIf { it > 0 }?.toString().orEmpty()
            hasInitialized = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OnboardingMintBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.uconnect_logo_mark),
            contentDescription = "Logo U-Connect",
            modifier = Modifier.size(64.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "U-Connect",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = OnboardingDarkGreen
        )

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = OnboardingChipBg
        ) {
            Text(
                text = "Verifikasi Mahasiswa UIKA",
                color = OnboardingPrimaryGreen,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, OnboardingCardBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Lengkapi Profil Kamu",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = OnboardingDarkGreen
                )

                Text(
                    text = "Isi data mahasiswa UIKA di bawah ini untuk langsung mengaktifkan akun kamu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF46534D)
                )

                if (uiState.isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = OnboardingPrimaryGreen
                    )
                }

                uiState.me?.email?.takeIf { it.isNotBlank() }?.let { email ->
                    OutlinedTextField(
                        value = email,
                        onValueChange = {},
                        label = { Text("Email Terdaftar") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = OnboardingMutedGreen
                            )
                        },
                        enabled = false,
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        localError = null
                    },
                    label = { Text("Nama Lengkap") },
                    placeholder = { Text("Contoh: Ahmad Fauzi") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = OnboardingMutedGreen
                        )
                    },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = npm,
                    onValueChange = { next ->
                        npm = next.filter { it.isDigit() }
                        localError = null
                    },
                    label = { Text("NPM") },
                    placeholder = { Text("4–30 digit angka") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = OnboardingMutedGreen
                        )
                    },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = faculty,
                    onValueChange = {
                        faculty = it
                        localError = null
                    },
                    label = { Text("Fakultas") },
                    placeholder = { Text("Contoh: Teknik dan Sains") },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = program,
                    onValueChange = {
                        program = it
                        localError = null
                    },
                    label = { Text("Program Studi") },
                    placeholder = { Text("Contoh: Teknik Informatika") },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = cohortText,
                    onValueChange = { next ->
                        cohortText = next.filter { it.isDigit() }.take(4)
                        localError = null
                    },
                    label = { Text("Angkatan") },
                    placeholder = { Text("Contoh: 2023") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = OnboardingMutedGreen
                        )
                    },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                val displayedError = localError ?: uiState.errorMessage
                displayedError?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                uiState.successMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OnboardingChipBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = OnboardingPrimaryGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "$msg Mengarahkan ke Beranda...",
                                color = OnboardingDarkGreen,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val cohort = cohortText.trim().toIntOrNull()
                        if (cohort == null) {
                            localError = "Angkatan harus berupa tahun (2000–2100)."
                            return@Button
                        }
                        localError = null
                        onSave(name, faculty, program, cohort, npm)
                    },
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OnboardingPrimaryGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Simpan Profil",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (onBack != null) {
                    OutlinedButton(
                        onClick = onBack,
                        enabled = !uiState.isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                    ) {
                        Text("Kembali")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
            onClick = onLogout,
            enabled = !uiState.isSaving
        ) {
            Text(
                text = "Keluar dari Akun",
                color = OnboardingMutedGreen,
                textAlign = TextAlign.Center
            )
        }
    }
}
