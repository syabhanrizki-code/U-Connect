package com.uconnect.app.presentation.screens.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.uconnect.app.core.components.ActivityCard
import com.uconnect.app.core.components.ActivityCategoryFilterRow
import com.uconnect.app.core.components.ActivitySearchBar
import com.uconnect.app.core.components.ActivityTypeFilterRow
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.UConnectPullToRefreshBox
import com.uconnect.app.core.navigation.UConnectBottomNavigationBar
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.presentation.viewmodel.ActivityDiscoveryUiState

/**
 * UI-05: Halaman Daftar & Pencarian Aktivitas (WP-05).
 * Memakai komponen stateless Kevin di core/components/ dan memegang state di ActivityDiscoveryViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityDiscoveryScreen(
    uiState: ActivityDiscoveryUiState,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onTypeSelected: (String?) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onActivityClick: (String) -> Unit,
    onCreateClick: () -> Unit,
    onTabSelected: (Int) -> Unit,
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
        if (shouldLoadMore) {
            onLoadMore()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = "Aktivitas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            )
        },
        floatingActionButton = {
            if (uiState.isActiveAccount) {
                FloatingActionButton(onClick = onCreateClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = "Buat Kegiatan"
                    )
                }
            }
        },
        bottomBar = {
            UConnectBottomNavigationBar(
                selectedIndex = 1,
                onTabIndexSelected = onTabSelected
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = UConnectSpacing.lg)
        ) {
            ActivitySearchBar(
                query = uiState.query,
                onQueryChange = onQueryChange,
                onSearch = onSearchSubmit
            )

            ActivityTypeFilterRow(
                selectedType = uiState.selectedType,
                onTypeSelected = onTypeSelected,
                modifier = Modifier.padding(top = UConnectSpacing.xs)
            )

            ActivityCategoryFilterRow(
                selectedCategory = uiState.selectedCategory,
                onCategorySelected = onCategorySelected,
                onResetFilters = onResetFilters,
                showResetAction = uiState.hasActiveFilters
            )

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
                        message = "Memuat daftar kegiatan...",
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
                            title = "Gagal Memuat Kegiatan",
                            message = uiState.errorMessage,
                            onRetry = onRetry
                        )
                    }
                }

                uiState.items.isEmpty() && uiState.hasActiveFilters -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyState(
                            title = "Tidak ada hasil",
                            description = "Tidak ada kegiatan yang cocok dengan pencarian atau filter saat ini.",
                            actionLabel = "Reset Filter",
                            onActionClick = onResetFilters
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
                            title = "Belum ada kegiatan",
                            description = "Belum ada kegiatan yang tersedia saat ini."
                        )
                    }
                }

                else -> {
                    UConnectPullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRetry,
                        modifier = Modifier.weight(1f)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = UConnectSpacing.sm,
                                bottom = UConnectSpacing.xxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
                        ) {
                        items(
                            items = uiState.items,
                            key = { it.id }
                        ) { item ->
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
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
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
}
