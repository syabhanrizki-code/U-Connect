package com.uconnect.app.presentation.screens.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.ParticipantListItem
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.presentation.viewmodel.ActivityParticipantsUiState

/**
 * UI-08: Daftar Peserta Kegiatan (WP-09).
 * Tidak menampilkan NPM/email dan tidak menampilkan jumlah total peserta saat halaman parsial.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityParticipantsScreen(
    uiState: ActivityParticipantsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val shouldLoadMore by remember(uiState.hasMore, uiState.isLoadingMore, uiState.items.size) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            uiState.hasMore && !uiState.isLoadingMore && total > 0 && lastVisible >= total - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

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
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_arrow_back),
                                contentDescription = "Kembali"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Daftar Peserta",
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
        when {
            uiState.isInitialLoading -> {
                LoadingState(
                    message = "Memuat daftar peserta...",
                    modifier = Modifier.padding(padding)
                )
            }

            uiState.errorMessage != null && uiState.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(UConnectSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    ErrorState(
                        title = "Gagal Memuat Peserta",
                        message = uiState.errorMessage,
                        onRetry = onRetry
                    )
                }
            }

            uiState.items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(UConnectSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = "Belum ada peserta",
                        description = "Belum ada mahasiswa yang bergabung pada kegiatan ini."
                    )
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(
                        horizontal = UConnectSpacing.lg,
                        vertical = UConnectSpacing.md
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.items,
                        key = { it.userId }
                    ) { participant ->
                        ParticipantListItem(
                            name = participant.name,
                            program = participant.program,
                            cohort = participant.cohort,
                            photoPath = participant.photoPath
                        )
                    }

                    if (uiState.isLoadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(UConnectSpacing.md),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }

                    uiState.loadMoreError?.let { msg ->
                        item(key = "load_more_error") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(UConnectSpacing.md),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedButton(onClick = onLoadMore) {
                                    Text("Muat Lagi")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
