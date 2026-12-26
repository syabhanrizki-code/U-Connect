package com.uconnect.app.presentation.screens.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.ActivityStatusLabel
import com.uconnect.app.core.components.ActivityTypeLabel
import com.uconnect.app.core.components.AvatarSize
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.UserAvatar
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.presentation.viewmodel.ActivityDetailUiState

/**
 * UI-06: Halaman Detail Kegiatan & Aksi Pemilik (WP-07).
 * - Hasil `[]` / hidden menampilkan state "Kegiatan tidak tersedia" tanpa crash.
 * - Menu pemilik (Ubah, Batalkan) hanya tampil untuk pemilik saat published & belum ended.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityDetailScreen(
    uiState: ActivityDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onEditClick: (String) -> Unit,
    onConfirmCancel: () -> Unit,
    onDismissCancelError: () -> Unit,
    onJoinClick: () -> Unit = {},
    onLeaveClick: () -> Unit = {},
    onDismissParticipationError: () -> Unit = {},
    onViewParticipantsClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showCancelDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = UConnectSpacing.sm, vertical = UConnectSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = "Kembali"
                    )
                }
                Text(
                    text = "Detail Kegiatan",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    ) { padding ->
        when (uiState) {
            ActivityDetailUiState.Loading -> {
                LoadingState(
                    message = "Memuat detail kegiatan...",
                    modifier = Modifier.padding(padding)
                )
            }

            ActivityDetailUiState.Unavailable -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(UConnectSpacing.xl),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
                    ) {
                        Text(
                            text = "Kegiatan tidak tersedia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Kegiatan ini tidak ditemukan, telah disembunyikan, atau sudah dibatalkan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onBack) {
                            Text("Kembali")
                        }
                    }
                }
            }

            is ActivityDetailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(UConnectSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        title = "Gagal Memuat Detail",
                        message = uiState.message,
                        onRetry = onRetry
                    )
                }
            }

            is ActivityDetailUiState.Loaded -> {
                val activity = uiState.activity
                val creatorName = uiState.creator?.name
                    ?.takeIf { it.isNotBlank() }
                    ?: "Penyelenggara"

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(UConnectSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(UConnectSpacing.lg)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
                    ) {
                        ActivityTypeLabel(type = uiState.typeUi)
                        ActivityStatusLabel(status = uiState.statusUi)
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = uiState.categoryLabel,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = activity.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    uiState.cancelError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(UConnectSpacing.md),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissCancelError) {
                                    Text("Tutup")
                                }
                            }
                        }
                    }

                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(UConnectSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.sm)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_schedule),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = uiState.timeRangeWib,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_location_on),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = activity.location,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
                        Text(
                            text = "Deskripsi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = activity.description.ifBlank { "Tidak ada deskripsi." },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = creatorName,
                            size = AvatarSize.MEDIUM,
                            photoPath = uiState.creator?.photoPath
                        )
                        Column {
                            Text(
                                text = creatorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val sub = listOfNotNull(
                                uiState.creator?.faculty?.takeIf { it.isNotBlank() },
                                uiState.creator?.program?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    uiState.participationError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(UConnectSpacing.md),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissParticipationError) {
                                    Text("Tutup")
                                }
                            }
                        }
                    }

                    if (uiState.canParticipate) {
                        if (uiState.isJoined) {
                            OutlinedButton(
                                onClick = onLeaveClick,
                                enabled = !uiState.isParticipationUpdating && !uiState.isCancelling,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (uiState.isParticipationUpdating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Batal Ikut")
                                }
                            }
                        } else {
                            Button(
                                onClick = onJoinClick,
                                enabled = !uiState.isParticipationUpdating && !uiState.isCancelling,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (uiState.isParticipationUpdating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Gabung Kegiatan")
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (uiState.statusUi == com.uconnect.app.core.components.ActivityStatusUi.CANCELLED) {
                                "Kegiatan dibatalkan — pendaftaran ditutup."
                            } else {
                                "Kegiatan sudah berakhir — pendaftaran ditutup."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = { onViewParticipantsClick(activity.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lihat Daftar Peserta")
                    }

                    if (uiState.canManageOwnerActions) {
                        HorizontalDivider()
                        Text(
                            text = "Kelola Kegiatan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
                        ) {
                            OutlinedButton(
                                onClick = { onEditClick(activity.id) },
                                enabled = !uiState.isCancelling && !uiState.isParticipationUpdating,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Ubah")
                            }
                            Button(
                                onClick = { showCancelDialog = true },
                                enabled = !uiState.isCancelling && !uiState.isParticipationUpdating,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (uiState.isCancelling) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onError
                                    )
                                } else {
                                    Text("Batalkan")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(UConnectSpacing.md))
                }
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Batalkan Kegiatan?") },
            text = {
                Text(
                    "Kegiatan yang dibatalkan tidak dapat diaktifkan kembali dan peserta tidak lagi dapat bergabung."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelDialog = false
                        onConfirmCancel()
                    }
                ) {
                    Text(
                        text = "Ya, Batalkan",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Kembali")
                }
            }
        )
    }
}
