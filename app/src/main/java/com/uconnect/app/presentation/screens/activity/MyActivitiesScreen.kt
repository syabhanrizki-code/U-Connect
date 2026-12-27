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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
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
import com.uconnect.app.core.components.ActivityCard
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.presentation.viewmodel.MyActivitiesTab
import com.uconnect.app.presentation.viewmodel.MyActivitiesUiState

/**
 * UI-09: Riwayat Aktivitas Saya (tab Dibuat & Diikuti) (WP-09).
 * Item hidden tampil sebagai placeholder "Kegiatan tidak tersedia" tanpa membocorkan judul/lokasi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyActivitiesScreen(
    uiState: MyActivitiesUiState,
    onBack: () -> Unit,
    onTabSelected: (MyActivitiesTab) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onActivityClick: (String) -> Unit,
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
                            text = "Aktivitas Saya",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )

                PrimaryTabRow(
                    selectedTabIndex = uiState.selectedTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    MyActivitiesTab.entries.forEach { tab ->
                        Tab(
                            selected = uiState.selectedTab == tab,
                            onClick = { onTabSelected(tab) },
                            text = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = UConnectSpacing.lg)
        ) {
            if (uiState.isRefreshing) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = UConnectSpacing.xs)
                )
            }

            when {
                uiState.isInitialLoading -> {
                    LoadingState(
                        message = "Memuat aktivitas saya...",
                        modifier = Modifier.weight(1f)
                    )
                }

                uiState.errorMessage != null && uiState.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorState(
                            title = "Gagal Memuat Aktivitas Saya",
                            message = uiState.errorMessage,
                            onRetry = onRetry
                        )
                    }
                }

                uiState.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            title = if (uiState.selectedTab == MyActivitiesTab.CREATED) {
                                "Belum ada kegiatan yang dibuat"
                            } else {
                                "Belum ada kegiatan yang diikuti"
                            },
                            description = if (uiState.selectedTab == MyActivitiesTab.CREATED) {
                                "Kegiatan yang kamu buat akan muncul di sini."
                            } else {
                                "Kegiatan yang kamu ikuti akan muncul di sini."
                            }
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            top = UConnectSpacing.md,
                            bottom = UConnectSpacing.xxl
                        ),
                        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
                    ) {
                        items(
                            items = uiState.items,
                            key = { it.id }
                        ) { item ->
                            if (item.isHiddenPlaceholder) {
                                HiddenActivityPlaceholderCard()
                            } else {
                                ActivityCard(
                                    title = item.title,
                                    type = item.type,
                                    status = item.status,
                                    categoryLabel = item.categoryLabel,
                                    timeWibLabel = item.timeWibLabel,
                                    location = item.location,
                                    posterPath = item.posterPath,
                                    onClick = { onActivityClick(item.id) }
                                )
                            }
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
                                    modifier = Modifier.fillMaxWidth(),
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
}

@Composable
private fun HiddenActivityPlaceholderCard() {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
        ) {
            Text(
                text = "Kegiatan tidak tersedia",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Kegiatan ini telah disembunyikan oleh moderator.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
