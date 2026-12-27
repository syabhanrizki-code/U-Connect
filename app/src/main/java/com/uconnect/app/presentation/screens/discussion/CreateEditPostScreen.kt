package com.uconnect.app.presentation.screens.discussion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateEditPostScreen(
    uiState: PostEditorUiState,
    onCategorySelected: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetryLoad: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDiscardDialog by remember { mutableStateOf(false) }

    val handleBackAction: () -> Unit = {
        if (uiState.isSubmitting) {
            // Tahan navigasi saat request sedang berjalan
        } else if (uiState.hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = !uiState.isSubmitting) {
        handleBackAction()
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Buang perubahan?") },
            text = { Text("Draf diskusi yang belum disimpan akan hilang jika Anda keluar.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text(
                        text = "Buang",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Lanjut Menulis")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = handleBackAction,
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
                            text = if (uiState.isEditMode) "Ubah Diskusi" else "Buat Diskusi",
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            when {
                uiState.isLoadingInitial -> {
                    LoadingState(message = "Memuat data postingan...")
                }
                uiState.isPostUnavailable -> {
                    EmptyState(
                        title = "Postingan tidak tersedia",
                        description = "Postingan mungkin sudah dihapus atau disembunyikan.",
                        actionLabel = "Kembali",
                        onActionClick = onNavigateBack
                    )
                }
                uiState.initialLoadError != null -> {
                    ErrorState(
                        title = "Gagal memuat postingan",
                        message = uiState.initialLoadError,
                        onRetry = onRetryLoad
                    )
                }
                else -> {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(UConnectSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
                                Text(
                                    text = "Kategori Diskusi (Wajib Pilih 1)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
                                ) {
                                    ForumCategories.all.forEach { category ->
                                        val selected = uiState.selectedCategory == category.value
                                        FilterChip(
                                            selected = selected,
                                            onClick = { onCategorySelected(category.value) },
                                            enabled = !uiState.isSubmitting,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            shape = MaterialTheme.shapes.small,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            ),
                                            leadingIcon = if (selected) {
                                                {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_check),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            label = {
                                                Text(
                                                    text = category.label,
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                        )
                                    }
                                }
                                if (uiState.categoryError != null) {
                                    Text(
                                        text = uiState.categoryError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
                                Text(
                                    text = "Judul Diskusi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedTextField(
                                    value = uiState.title,
                                    onValueChange = onTitleChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !uiState.isSubmitting,
                                    singleLine = true,
                                    isError = uiState.titleError != null,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    placeholder = {
                                        Text("Tulis judul diskusi...")
                                    },
                                    supportingText = {
                                        val count = uiState.title.trim().length
                                        Text(
                                            text = uiState.titleError
                                                ?: "$count/120 karakter (1–120 karakter)"
                                        )
                                    }
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
                                Text(
                                    text = "Isi Diskusi (Teks Saja)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedTextField(
                                    value = uiState.body,
                                    onValueChange = onBodyChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !uiState.isSubmitting,
                                    singleLine = false,
                                    minLines = 4,
                                    maxLines = 10,
                                    isError = uiState.bodyError != null,
                                    shape = MaterialTheme.shapes.extraSmall,
                                    placeholder = {
                                        Text("Tulis pertanyaan atau info kampus...")
                                    },
                                    supportingText = {
                                        val count = uiState.body.trim().length
                                        Text(
                                            text = uiState.bodyError
                                                ?: "$count/4000 karakter (tanpa unggah gambar)"
                                        )
                                    }
                                )
                            }

                            if (uiState.submitError != null) {
                                ErrorState(
                                    title = if (uiState.isTimeoutAmbiguous) {
                                        "Koneksi terputus saat mengirim"
                                    } else {
                                        "Gagal menyimpan diskusi"
                                    },
                                    message = uiState.submitError
                                )
                            }

                            Spacer(modifier = Modifier.height(UConnectSpacing.xs))

                            Button(
                                onClick = onSubmit,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                if (uiState.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = if (uiState.isEditMode) {
                                            "Simpan Perubahan"
                                        } else {
                                            "Publikasikan Diskusi"
                                        }
                                    )
                                }
                            }

                            TextButton(
                                onClick = handleBackAction,
                                enabled = !uiState.isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(text = "Batal")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Create Mode")
@Composable
private fun CreatePostPreview() {
    UConnectTheme {
        CreateEditPostScreen(
            uiState = PostEditorUiState(
                selectedCategory = "qa",
                title = "Tips menghadapi sidang tugas akhir?",
                body = "Ada saran persiapan materi dan slide presentasi?"
            ),
            onCategorySelected = {},
            onTitleChange = {},
            onBodyChange = {},
            onSubmit = {},
            onRetryLoad = {},
            onNavigateBack = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Validation Error")
@Composable
private fun CreatePostErrorPreview() {
    UConnectTheme {
        CreateEditPostScreen(
            uiState = PostEditorUiState(
                categoryError = "Pilih salah satu kategori diskusi.",
                titleError = "Judul wajib diisi (1–120 karakter).",
                bodyError = "Isi diskusi wajib diisi (1–4000 karakter)."
            ),
            onCategorySelected = {},
            onTitleChange = {},
            onBodyChange = {},
            onSubmit = {},
            onRetryLoad = {},
            onNavigateBack = {}
        )
    }
}