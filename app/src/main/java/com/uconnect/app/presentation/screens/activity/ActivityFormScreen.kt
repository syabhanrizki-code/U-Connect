package com.uconnect.app.presentation.screens.activity

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import com.uconnect.app.core.components.ActivityPosterImage
import com.uconnect.app.core.utils.ActivityPosterProcessor
import com.uconnect.app.core.utils.ProcessedActivityPoster
import com.uconnect.app.presentation.viewmodel.ActivityCategoryOption
import com.uconnect.app.presentation.viewmodel.ActivityFormMode
import com.uconnect.app.presentation.viewmodel.ActivityFormUiState
import com.uconnect.app.presentation.viewmodel.ActivityFormValidator
import com.uconnect.app.presentation.viewmodel.ActivityTypeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class DateTimeTarget {
    START_DATE,
    START_TIME,
    END_DATE,
    END_TIME
}

/**
 * UI-07: Form Create & Edit Activity (WP-06) + Poster Opsional (004g).
 * Menggunakan Material 3 DatePicker & TimePicker dengan tampilan WIB (Asia/Jakarta).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ActivityFormScreen(
    uiState: ActivityFormUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onTypeSelected: (ActivityTypeOption) -> Unit,
    onCategorySelected: (ActivityCategoryOption) -> Unit,
    onStartDateChange: (String) -> Unit,
    onStartTimeChange: (String) -> Unit,
    onEndDateChange: (String) -> Unit,
    onEndTimeChange: (String) -> Unit,
    onPosterSelected: (ProcessedActivityPoster) -> Unit = {},
    onPosterRemoved: () -> Unit = {},
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditMode = uiState.mode == ActivityFormMode.EDIT
    val formTitle = if (isEditMode) "Ubah Kegiatan" else "Buat Kegiatan"

    var isProcessingPoster by remember { mutableStateOf(false) }
    var posterError by remember { mutableStateOf<String?>(null) }
    val formEnabled = !uiState.isSubmitting &&
        !uiState.isLoadingInitial &&
        !isProcessingPoster &&
        uiState.initialLoadError == null

    var activePicker by remember { mutableStateOf<DateTimeTarget?>(null) }

    val posterPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingPoster = true
            posterError = null
            scope.launch {
                try {
                    val processed = withContext(Dispatchers.IO) {
                        ActivityPosterProcessor.process(
                            resolver = context.contentResolver,
                            uri = uri
                        )
                    }
                    onPosterSelected(processed)
                } catch (e: Exception) {
                    posterError = e.message ?: "Gagal memproses gambar poster."
                } finally {
                    isProcessingPoster = false
                }
            }
        }
    }

    val pendingPosterBitmap = remember(uiState.pendingPoster) {
        uiState.pendingPoster?.bytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }
    val activeExistingPoster = uiState.existingPosterPath
        ?.takeIf { !uiState.removeExistingPoster && it.isNotBlank() }
    val hasAnyPoster = pendingPosterBitmap != null || activeExistingPoster != null

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            enabled = !uiState.isSubmitting
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_arrow_back),
                                contentDescription = "Kembali"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = formTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        }
    ) { padding ->
        if (uiState.isLoadingInitial) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.isSubmitting || isProcessingPoster) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.initialLoadError?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            uiState.errorMessage?.let { message ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            uiState.successMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Bagian Poster Kegiatan (Opsional)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Poster Kegiatan (Opsional)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Maks 2 MB • JPG/PNG/WebP • Rasio asli tetap terjaga",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (pendingPosterBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            Image(
                                bitmap = pendingPosterBitmap,
                                contentDescription = "Pratinjau poster kegiatan",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        uiState.pendingPoster?.let { info ->
                            val sizeKb = "%.0f KB".format(info.bytes.size / 1024.0)
                            Text(
                                text = "Siap diunggah • ${info.width}×${info.height}px • $sizeKb",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else if (activeExistingPoster != null) {
                        ActivityPosterImage(
                            posterPath = activeExistingPoster,
                            contentDescription = "Poster kegiatan saat ini",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    posterError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                posterPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = formEnabled,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (hasAnyPoster) "Ganti Poster" else "Pilih Poster")
                        }

                        if (hasAnyPoster) {
                            OutlinedButton(
                                onClick = {
                                    posterError = null
                                    onPosterRemoved()
                                },
                                enabled = formEnabled,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChange,
                singleLine = true,
                enabled = formEnabled,
                label = { Text("Judul kegiatan") },
                supportingText = {
                    Text("${uiState.title.trim().length}/${ActivityFormValidator.MAX_TITLE_LEN}")
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChange,
                singleLine = false,
                minLines = 4,
                maxLines = 8,
                enabled = formEnabled,
                label = { Text("Deskripsi") },
                supportingText = {
                    Text("${uiState.description.trim().length}/${ActivityFormValidator.MAX_DESCRIPTION_LEN}")
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = uiState.location,
                onValueChange = onLocationChange,
                singleLine = true,
                enabled = formEnabled,
                label = { Text("Lokasi") },
                supportingText = {
                    Text("${uiState.location.trim().length}/${ActivityFormValidator.MAX_LOCATION_LEN}")
                },
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isEditMode) "Jenis kegiatan (terkunci)" else "Jenis kegiatan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val visibleTypes = if (isEditMode) {
                    listOf(uiState.type)
                } else if (uiState.isOrganizer) {
                    ActivityTypeOption.entries
                } else {
                    listOf(ActivityTypeOption.OPEN_ACTIVITY)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleTypes.forEach { option ->
                        FilterChip(
                            selected = uiState.type == option,
                            onClick = { onTypeSelected(option) },
                            enabled = !isEditMode && formEnabled,
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kategori",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActivityCategoryOption.entries.forEach { option ->
                        FilterChip(
                            selected = uiState.category == option,
                            onClick = { onCategorySelected(option) },
                            enabled = formEnabled,
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            WibDateTimeRow(
                label = "Waktu Mulai (WIB)",
                dateValue = uiState.startDateWib,
                timeValue = uiState.startTimeWib,
                enabled = formEnabled,
                onPickDate = { activePicker = DateTimeTarget.START_DATE },
                onPickTime = { activePicker = DateTimeTarget.START_TIME }
            )

            WibDateTimeRow(
                label = "Waktu Selesai (WIB)",
                dateValue = uiState.endDateWib,
                timeValue = uiState.endTimeWib,
                enabled = formEnabled,
                onPickDate = { activePicker = DateTimeTarget.END_DATE },
                onPickTime = { activePicker = DateTimeTarget.END_TIME }
            )

            Button(
                onClick = onSubmit,
                enabled = formEnabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = if (isEditMode) "Simpan Perubahan" else "Buat Kegiatan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    when (activePicker) {
        DateTimeTarget.START_DATE, DateTimeTarget.END_DATE -> {
            val isStart = activePicker == DateTimeTarget.START_DATE
            val initialMillis = parseDateMillisOrToday(
                if (isStart) uiState.startDateWib else uiState.endDateWib
            )
            val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { activePicker = null },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dateState.selectedDateMillis?.let { millis ->
                                val formatted = Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate()
                                    .format(DateTimeFormatter.ISO_LOCAL_DATE)
                                if (isStart) onStartDateChange(formatted) else onEndDateChange(formatted)
                            }
                            activePicker = null
                        }
                    ) { Text("Pilih") }
                },
                dismissButton = {
                    TextButton(onClick = { activePicker = null }) { Text("Batal") }
                }
            ) {
                DatePicker(state = dateState)
            }
        }

        DateTimeTarget.START_TIME, DateTimeTarget.END_TIME -> {
            val isStart = activePicker == DateTimeTarget.START_TIME
            val initialTime = parseTimeOrDefault(
                if (isStart) uiState.startTimeWib else uiState.endTimeWib
            )
            val timeState = rememberTimePickerState(
                initialHour = initialTime.hour,
                initialMinute = initialTime.minute,
                is24Hour = true
            )
            AlertDialog(
                onDismissRequest = { activePicker = null },
                title = { Text(if (isStart) "Pilih Jam Mulai (WIB)" else "Pilih Jam Selesai (WIB)") },
                text = { TimePicker(state = timeState) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val formatted = "%02d:%02d".format(timeState.hour, timeState.minute)
                            if (isStart) onStartTimeChange(formatted) else onEndTimeChange(formatted)
                            activePicker = null
                        }
                    ) { Text("Pilih") }
                },
                dismissButton = {
                    TextButton(onClick = { activePicker = null }) { Text("Batal") }
                }
            )
        }

        null -> Unit
    }
}

@Composable
private fun WibDateTimeRow(
    label: String,
    dateValue: String,
    timeValue: String,
    enabled: Boolean,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onPickDate,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.3f)
            ) {
                Text(dateValue.ifBlank { "Pilih Tanggal" })
            }
            OutlinedButton(
                onClick = onPickTime,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(if (timeValue.isBlank()) "Pilih Jam" else "$timeValue WIB")
            }
        }
    }
}

private fun parseDateMillisOrToday(dateStr: String): Long {
    val date = runCatching { LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE) }
        .getOrElse { LocalDate.now(ActivityFormValidator.WIB_ZONE) }
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun parseTimeOrDefault(timeStr: String): LocalTime {
    return runCatching { LocalTime.parse(timeStr, DateTimeFormatter.ofPattern("HH:mm")) }
        .getOrElse { LocalTime.of(9, 0) }
}
