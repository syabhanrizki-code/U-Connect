package com.uconnect.app.presentation.screens.profile

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uconnect.app.core.utils.ProfilePhotoProcessor
import com.uconnect.app.core.utils.ProcessedProfilePhoto
import com.uconnect.app.presentation.viewmodel.ProfileUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    onLoad: () -> Unit,
    onSave: (String, String, String, Int, String?) -> Unit,
    onUploadPhoto: (ProcessedProfilePhoto) -> Unit,
    onLogout: () -> Unit,
    onTabSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var program by remember { mutableStateOf("") }
    var cohort by remember { mutableStateOf("") }
    var npm by remember { mutableStateOf("") }

    var isEditing by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    var processedPhoto by remember {
        mutableStateOf<ProcessedProfilePhoto?>(null)
    }

    var isProcessingPhoto by remember {
        mutableStateOf(false)
    }

    var photoMessage by remember {
        mutableStateOf<String?>(null)
    }

    val profileBitmap = remember(uiState.profilePhotoBytes) {
        uiState.profilePhotoBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size
            )?.asImageBitmap()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->

        if (uri != null) {
            isProcessingPhoto = true
            processedPhoto = null
            photoMessage = null

            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        ProfilePhotoProcessor.process(
                            resolver = context.contentResolver,
                            uri = uri
                        )
                    }

                    processedPhoto = result
                    photoMessage = "Foto berhasil diproses."

                } catch (e: Exception) {
                    photoMessage = e.message
                        ?: "Gagal memproses foto."

                } finally {
                    isProcessingPhoto = false
                }
            }
        }
    }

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

    LaunchedEffect(uiState.successMessage) {
        if (uiState.successMessage != null) {
            isEditing = false
        }
    }

    val isActive = uiState.me?.status
        .equals("active", ignoreCase = true)

    val displayName = uiState.me?.profile?.name
        ?.takeIf { it.isNotBlank() }
        ?: "Pengguna U-Connect"

    val initials = displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "U" }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                text = "Profil Saya",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        if (profileBitmap != null) {
                            Image(
                                bitmap = profileBitmap,
                                contentDescription = "Foto Profil",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = initials,
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = uiState.me?.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Text(
                        text = if (isActive) {
                            "Akun Aktif"
                        } else {
                            "Akun Pending"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                enabled = isActive &&
                        !isProcessingPhoto &&
                        !uiState.isUploadingPhoto &&
                        !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ganti Foto Profil")
            }

            if (isProcessingPhoto) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Sedang memproses foto...")
            }

            if (uiState.isLoadingPhoto) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Memuat foto profil...")
            }

            photoMessage?.let {
                Text(
                    text = it,
                    color = if (processedPhoto != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            processedPhoto?.let { photo ->

                Text(
                    text = "Format: ${photo.mimeType}\n" +
                            "Ukuran: ${
                                "%.2f".format(
                                    photo.bytes.size / 1024.0
                                )
                            } KB",
                    style = MaterialTheme.typography.bodySmall
                )

                Button(
                    onClick = {
                        onUploadPhoto(photo)
                    },
                    enabled = !uiState.isUploadingPhoto &&
                            !isProcessingPhoto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (uiState.isUploadingPhoto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Unggah Foto Profil")
                    }
                }
            }

            if (uiState.isUploadingPhoto) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedButton(
                onClick = { onTabSelected("activity") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Aktivitas Saya")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Informasi Profil",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                TextButton(
                    onClick = {
                        isEditing = !isEditing

                        if (!isEditing) {
                            name = uiState.me?.profile?.name.orEmpty()
                            faculty = uiState.me?.profile?.faculty.orEmpty()
                            program = uiState.me?.profile?.program.orEmpty()
                            cohort = uiState.me?.profile?.cohort
                                ?.toString().orEmpty()
                            npm = uiState.me?.npm.orEmpty()
                        }
                    },
                    enabled = !uiState.isLoading && !uiState.isSaving
                ) {
                    Text(if (isEditing) "Batal" else "Edit Profil")
                }
            }

            if (uiState.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            uiState.errorMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error
                )
            }

            uiState.successMessage?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.primary
                )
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
                enabled = isEditing,
                label = { Text("Nama lengkap") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = faculty,
                onValueChange = { faculty = it },
                enabled = isEditing,
                label = { Text("Fakultas") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = program,
                onValueChange = { program = it },
                enabled = isEditing,
                label = { Text("Program studi") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = cohort,
                onValueChange = {
                    cohort = it.filter(Char::isDigit).take(4)
                },
                enabled = isEditing,
                label = { Text("Angkatan") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.me?.npm.orEmpty().ifBlank {
                    if (!isActive) npm else ""
                },
                onValueChange = {
                    npm = it.filter(Char::isDigit).take(30)
                },
                enabled = isEditing && !isActive,
                readOnly = isActive,
                label = { Text("NPM") },
                modifier = Modifier.fillMaxWidth()
            )

            if (isEditing) {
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
                    enabled = !uiState.isSaving &&
                            !uiState.isLoading,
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
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Keluar")
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = {
                showLogoutDialog = false
            },
            title = {
                Text("Konfirmasi Keluar")
            },
            text = {
                Text(
                    "Apakah kamu yakin ingin keluar dari akun U-Connect?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text("Ya, Keluar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}