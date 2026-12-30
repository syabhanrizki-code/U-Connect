package com.uconnect.app.presentation.screens.discussion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.DiscussionCard
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.UConnectPullToRefreshBox
import com.uconnect.app.core.theme.UConnectElevation
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiscussionFeedScreen(
    uiState: DiscussionFeedUiState,
    onCategorySelected: (String?) -> Unit,
    onPostClick: (String) -> Unit,
    onCreatePostClick: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onTabSelected: (Int) -> Unit,
    onLikeClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = "Diskusi Kampus",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    IconButton(
                        onClick = onRetry,
                        enabled = !uiState.isLoading && !uiState.isRefreshing
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_refresh),
                            contentDescription = "Muat ulang diskusi",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreatePostClick,
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = "Buat diskusi baru"
                )
            }
        },
        bottomBar = {
            DiscussionBottomNavigationBar(
                selectedIndex = 2,
                onTabSelected = onTabSelected
            )
        }
    ) { innerPadding ->
        UConnectPullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRetry,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = UConnectSpacing.lg,
                end = UConnectSpacing.lg,
                top = 0.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm)
                ) {
                    items(ForumCategories.all, key = { it.value }) { category ->
                        val selected = uiState.selectedCategory == category.value
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = if (selected) null else category.value
                                onCategorySelected(next)
                            },
                            shape = RoundedCornerShape(999.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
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
            }

            when {
                uiState.isLoading -> {
                    item {
                        LoadingState(message = "Memuat diskusi kampus...")
                    }
                }
                uiState.errorMessage != null && uiState.posts.isEmpty() -> {
                    item {
                        ErrorState(
                            title = "Gagal memuat diskusi",
                            message = uiState.errorMessage,
                            onRetry = onRetry
                        )
                    }
                }
                uiState.posts.isEmpty() -> {
                    item {
                        EmptyState(
                            title = "Belum ada diskusi",
                            description = if (uiState.selectedCategory != null) {
                                "Belum ada postingan pada kategori ${ForumCategories.labelOf(uiState.selectedCategory)}."
                            } else {
                                "Jadilah mahasiswa pertama yang memulai diskusi kampus."
                            },
                            actionLabel = if (uiState.selectedCategory != null) {
                                "Tampilkan Semua Kategori"
                            } else {
                                "Buat Diskusi"
                            },
                            onActionClick = {
                                if (uiState.selectedCategory != null) {
                                    onCategorySelected(null)
                                } else {
                                    onCreatePostClick()
                                }
                            }
                        )
                    }
                }
                else -> {
                    items(
                        items = uiState.posts,
                        key = { it.id }
                    ) { post ->
                        DiscussionCard(
                            authorName = post.authorName,
                            authorSubtitle = post.authorSubtitle,
                            timestampLabel = post.timestampLabel,
                            categoryLabel = post.categoryLabel,
                            title = post.title,
                            bodySnippet = post.body,
                            commentCount = post.commentCount,
                            authorPhotoPath = post.authorPhotoPath,
                            latestReply = post.latestReply,
                            likeCount = post.likeCount,
                            isLiked = post.isLikedByMe,
                            onLikeClick = { onLikeClick(post.id) },
                            onClick = { onPostClick(post.id) }
                        )
                    }

                    if (uiState.errorMessage != null) {
                        item {
                            ErrorState(
                                title = "Gagal memuat halaman berikutnya",
                                message = uiState.errorMessage,
                                onRetry = onLoadMore
                            )
                        }
                    } else if (uiState.hasMore) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = UConnectSpacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (uiState.isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = onLoadMore,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(text = "Muat lebih banyak")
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

@Composable
private fun DiscussionBottomNavigationBar(
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit
) {
    val items = listOf(
        Triple("Beranda", R.drawable.ic_home, 0),
        Triple("Aktivitas", R.drawable.ic_calendar_month, 1),
        Triple("Diskusi", R.drawable.ic_forum, 2),
        Triple("Profil", R.drawable.ic_person, 3)
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = UConnectElevation.level2
    ) {
        items.forEach { (label, iconRes, index) ->
            NavigationBarItem(
                selected = selectedIndex == index,
                onClick = { onTabSelected(index) },
                icon = {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = label
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Feed Loaded 360dp")
@Preview(showBackground = true, widthDp = 320, heightDp = 720, name = "Feed Loaded 320dp")
@Composable
private fun DiscussionFeedLoadedPreview() {
    UConnectTheme {
        DiscussionFeedScreen(
            uiState = DiscussionFeedUiState(
                selectedCategory = "general",
                isLoading = false,
                posts = listOf(
                    DiscussionFeedItemUi(
                        id = "1",
                        authorId = "u1",
                        authorName = "Rafi Nugraha",
                        authorSubtitle = "Teknik Informatika",
                        timestampLabel = "12 menit lalu",
                        categoryRaw = "qa",
                        categoryLabel = "Tanya Jawab",
                        title = "Rekomendasi spot tenang dengan stopkontak untuk kerja kelompok?",
                        body = "Teman-teman, selain lantai 2 Perpustakaan Pusat, ada tempat nyaman di sekitar Fakultas Teknik?"
                    ),
                    DiscussionFeedItemUi(
                        id = "2",
                        authorId = "u2",
                        authorName = "Nadia Putri",
                        authorSubtitle = "Manajemen",
                        timestampLabel = "1 jam lalu",
                        categoryRaw = "campus_information",
                        categoryLabel = "Info Kampus",
                        title = "Info jadwal UAS semester ini",
                        body = "Berdasarkan pengumuman BAAK UIKA, jadwal ujian sudah bisa dicek di portal."
                    )
                )
            ),
            onCategorySelected = {},
            onPostClick = {},
            onCreatePostClick = {},
            onRetry = {},
            onLoadMore = {},
            onTabSelected = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Feed Empty")
@Composable
private fun DiscussionFeedEmptyPreview() {
    UConnectTheme {
        DiscussionFeedScreen(
            uiState = DiscussionFeedUiState(
                selectedCategory = "lost_found",
                isLoading = false,
                posts = emptyList()
            ),
            onCategorySelected = {},
            onPostClick = {},
            onCreatePostClick = {},
            onRetry = {},
            onLoadMore = {},
            onTabSelected = {}
        )
    }
}