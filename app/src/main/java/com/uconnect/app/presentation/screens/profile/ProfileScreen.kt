package com.uconnect.app.presentation.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uconnect.app.presentation.viewmodel.ProfileUiState

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onLoad: () -> Unit,
    onSave: (String, String, String, Int, String?) -> Unit,
    onLogout: () -> Unit,
    onTabSelected: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var program by remember { mutableStateOf("") }
    var cohort by remember { mutableStateOf("") }
    var npm by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        onLoad()
    }

    LaunchedEffect(uiState.me) {
        uiState.me?.let { me ->
            name = me.profile?.name.orEmpty()
            faculty = me.profile?.faculty.orEmpty()
            program = me.profile?.program.orEmpty()
            cohort = me.profile?.cohort?.toString().orEmpty()
            npm = me.npm.orEmpty()
        }
    }

    val isActive = uiState.me?.status == "active"

    Scaffold(
        bottomBar = {
            NavigationBar {
                listOf(
                    "home" to "Beranda",
                    "activity" to "Aktivitas",
                    "discussion" to "Diskusi",
                    "profile" to "Profil"
                ).forEach { (route, label) ->
                    NavigationBarItem(
                        selected = route == "profile",
                        onClick = { onTabSelected(route) },
                        icon = {},
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Profil Saya",
                style = MaterialTheme.typography.headlineMedium
            )

            if (uiState.isLoading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            uiState.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            uiState.successMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary)
            }

            OutlinedTextField(
                value = uiState.me?.email.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama lengkap") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = faculty,
                onValueChange = { faculty = it },
                label = { Text("Fakultas") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = program,
                onValueChange = { program = it },
                label = { Text("Program studi") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = cohort,
                onValueChange = { cohort = it.filter(Char::isDigit).take(4) },
                label = { Text("Angkatan") },
                modifier = Modifier.fillMaxWidth()
            )

            if (!isActive) {
                OutlinedTextField(
                    value = npm,
                    onValueChange = { npm = it.filter(Char::isDigit).take(30) },
                    label = { Text("NPM") },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = uiState.me?.npm.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("NPM") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    onSave(
                        name,
                        faculty,
                        program,
                        cohort.toIntOrNull() ?: 0,
                        if (isActive) null else npm
                    )
                },
                enabled = !uiState.isSaving && !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Simpan Profil")
                }
            }

            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Keluar")
            }
        }
    }
}
