package com.uconnect.app.presentation.screens.profile

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.utils.ProcessedProfilePhoto
import com.uconnect.app.core.utils.ProfilePhotoProcessor
import com.uconnect.app.presentation.viewmodel.ProfileUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Halaman khusus Informasi & Edit Profil (termasuk ganti foto profil).
 * Dipisahkan dari tab Profil agar halaman utama Profil fokus pada ringkasan identitas + Aktivitas Saya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileInfoScreen(
    uiState: ProfileUiState,
    onLoad: () -> Unit,
    onSave: (String, String, String, Int, String?) -> Unit,
    onUploadPhoto: (ProcessedProfilePhoto) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var program by remember { mutableStateOf("") }
    var cohort by remember { mutableStateOf("") }
    var npm by remember { mutableStateOf("") }

    var isEditing by remember { mutableStateOf(false) }
    var processedPhoto by remember { mutableStateOf<ProcessedProfilePhoto?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoMessage by remember { mutableStateOf<String?>(null) }

    val profileBitmap = remember(uiState.profilePhotoBytes) {
        uiState.profilePhotoBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    val previewBitmap = remember(processedPhoto) {
        processedPhoto?.bytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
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
                    photoMessage = "Foto siap diunggah."
                } catch (e: Exception) {
                    photoMessage = e.message ?: "Gagal memproses foto."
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
            if (uiState.successMessage.contains("foto", ignoreCase = true)) {
                processedPhoto = null
                photoMessage = null
            }
        }
    }

    val isActive = uiState.me?.status.equals("active", ignoreCase = true)
    val displayName = uiState.me?.profile?.name?.takeIf { it.isNotBlank() } ?: "Pengguna U-Connect"
    val initials = displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "U" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_arrow_back),
                                contentDescription = "Kembali"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Informasi Profil",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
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
            // Bagian Foto Profil
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        val activeBitmap = previewBitmap ?: profileBitmap
                        if (activeBitmap != null) {
                            Image(
                                bitmap = activeBitmap,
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
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ganti Foto Profil")
                    }

                    if (isProcessingPhoto || uiState.isLoadingPhoto || uiState.isUploadingPhoto) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
                            text = "Format: ${photo.mimeType} • ${"%.0f".format(photo.bytes.size / 1024.0)} KB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { onUploadPhoto(photo) },
                            enabled = !uiState.isUploadingPhoto && !isProcessingPhoto,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isUploadingPhoto) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Unggah Foto Profil")
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.errorMessage?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            uiState.successMessage?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Data Mahasiswa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                TextButton(
                    onClick = {
                        isEditing = !isEditing
                        if (!isEditing) {
                            name = uiState.me?.profile?.name.orEmpty()
                            faculty = uiState.me?.profile?.faculty.orEmpty()
                            program = uiState.me?.profile?.program.orEmpty()
                            cohort = uiState.me?.profile?.cohort?.toString().orEmpty()
                            npm = uiState.me?.npm.orEmpty()
                        }
                    },
                    enabled = !uiState.isLoading && !uiState.isSaving
                ) {
                    Text(if (isEditing) "Batal" else "Edit Data")
                }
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
                onValueChange = { cohort = it.filter(Char::isDigit).take(4) },
                enabled = isEditing,
                label = { Text("Angkatan") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.me?.npm.orEmpty().ifBlank { if (!isActive) npm else "" },
                onValueChange = { npm = it.filter(Char::isDigit).take(30) },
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
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = "Simpan Perubahan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
