package com.uconnect.app.presentation.screens.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uconnect.app.presentation.viewmodel.ActivityCategoryOption
import com.uconnect.app.presentation.viewmodel.ActivityFormMode
import com.uconnect.app.presentation.viewmodel.ActivityFormUiState
import com.uconnect.app.presentation.viewmodel.ActivityFormValidator
import com.uconnect.app.presentation.viewmodel.ActivityTypeOption

/**
 * UI-07: Form Create & Edit Activity (kerangka WP-06).
 * Belum disambungkan ke RPC create_activity / edit_activity (menunggu Migration 004).
 */
@OptIn(ExperimentalLayoutApi::class)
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
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditMode = uiState.mode == ActivityFormMode.EDIT
    val formTitle = if (isEditMode) "Ubah Kegiatan" else "Buat Kegiatan"

    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onBack,
                    enabled = !uiState.isSubmitting
                ) {
                    Text("Batal")
                }
            }

            uiState.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            uiState.successMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChange,
                singleLine = true,
                enabled = !uiState.isSubmitting,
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
                enabled = !uiState.isSubmitting,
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
                enabled = !uiState.isSubmitting,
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActivityTypeOption.entries.forEach { option ->
                        val isAllowed = when {
                            isEditMode -> false
                            option == ActivityTypeOption.CAMPUS_EVENT -> uiState.isOrganizer
                            else -> true
                        }
                        FilterChip(
                            selected = uiState.type == option,
                            onClick = { onTypeSelected(option) },
                            enabled = isAllowed && !uiState.isSubmitting,
                            label = { Text(option.label) }
                        )
                    }
                }
                if (!isEditMode && !uiState.isOrganizer) {
                    Text(
                        text = "Event Kampus hanya tersedia untuk akun organizer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            enabled = !uiState.isSubmitting,
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Waktu Mulai (WIB / Asia/Jakarta)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.startDateWib,
                        onValueChange = onStartDateChange,
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        label = { Text("Tanggal") },
                        placeholder = { Text("YYYY-MM-DD") },
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = uiState.startTimeWib,
                        onValueChange = onStartTimeChange,
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        label = { Text("Jam") },
                        placeholder = { Text("HH:mm") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Waktu Selesai (WIB / Asia/Jakarta)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.endDateWib,
                        onValueChange = onEndDateChange,
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        label = { Text("Tanggal") },
                        placeholder = { Text("YYYY-MM-DD") },
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = uiState.endTimeWib,
                        onValueChange = onEndTimeChange,
                        singleLine = true,
                        enabled = !uiState.isSubmitting,
                        label = { Text("Jam") },
                        placeholder = { Text("HH:mm") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Button(
                onClick = onSubmit,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(if (isEditMode) "Simpan Perubahan" else "Buat Kegiatan")
                }
            }
        }
    }
}
