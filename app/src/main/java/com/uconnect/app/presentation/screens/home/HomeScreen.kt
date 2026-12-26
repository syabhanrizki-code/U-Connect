package com.uconnect.app.presentation.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.ActivityCard
import com.uconnect.app.core.components.DiscussionCard
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.SectionHeader
import com.uconnect.app.core.theme.UConnectElevation
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onNotificationClick: () -> Unit,
    onSeeAllActivitiesClick: () -> Unit,
    onActivityClick: (String) -> Unit,
    onRetryActivities: () -> Unit,
    onSeeAllDiscussionsClick: () -> Unit,
    onDiscussionClick: (String) -> Unit,
    onRetryDiscussions: () -> Unit,
    onTabSelected: (Int) -> Unit,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.uconnect_logo_mark),
                            contentDescription = "Logo U-Connect",
                            modifier = Modifier.height(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "U-Connect",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNotificationClick) {
                        BadgedBox(
                            badge = {
                                if (uiState.unreadNotificationCount > 0) {
                                    Badge {
                                        val countText = if (uiState.unreadNotificationCount > 99) {
                                            "99+"
                                        } else {
                                            uiState.unreadNotificationCount.toString()
                                        }
                                        Text(text = countText)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_notifications),
                                contentDescription = "Notifikasi",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            HomeBottomNavigationBar(
                selectedIndex = 0,
                onTabSelected = onTabSelected
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            item {
                FriendlyWelcomeCard(userName = uiState.userName)
            }

            item {
                SectionHeader(
                    title = "Aktivitas Mendatang",
                    actionLabel = "Lihat semua",
                    onActionClick = onSeeAllActivitiesClick
                )
            }

            when (val activities = uiState.activitiesState) {
                is SectionState.Loading -> {
                    item {
                        LoadingState(message = "Memuat aktivitas mendatang...")
                    }
                }
                is SectionState.Empty -> {
                    item {
                        EmptyState(
                            title = "Belum ada aktivitas mendatang",
                            description = "Jelajahi tab Aktivitas untuk melihat kegiatan kampus lainnya.",
                            actionLabel = "Jelajahi Aktivitas",
                            onActionClick = onSeeAllActivitiesClick
                        )
                    }
                }
                is SectionState.Error -> {
                    item {
                        ErrorState(
                            title = "Gagal memuat aktivitas mendatang",
                            message = activities.message,
                            onRetry = onRetryActivities
                        )
                    }
                }
                is SectionState.Success -> {
                    items(
                        items = activities.items.take(3),
                        key = { it.id }
                    ) { activity ->
                        ActivityCard(
                            title = activity.title,
                            type = activity.type,
                            status = activity.status,
                            categoryLabel = activity.categoryLabel,
                            timeWibLabel = activity.timeWibLabel,
                            location = activity.location,
                            posterPath = activity.posterPath,
                            onClick = { onActivityClick(activity.id) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(UConnectSpacing.xs))
                SectionHeader(
                    title = "Diskusi Terbaru",
                    actionLabel = "Lihat semua",
                    onActionClick = onSeeAllDiscussionsClick
                )
            }

            when (val discussions = uiState.discussionsState) {
                is SectionState.Loading -> {
                    item {
                        LoadingState(message = "Memuat diskusi terbaru...")
                    }
                }
                is SectionState.Empty -> {
                    item {
                        EmptyState(
                            title = "Belum ada diskusi terbaru",
                            description = "Mulai obrolan baru bersama mahasiswa UIKA di tab Diskusi.",
                            actionLabel = "Buka Diskusi",
                            onActionClick = onSeeAllDiscussionsClick
                        )
                    }
                }
                is SectionState.Error -> {
                    item {
                        ErrorState(
                            title = "Gagal memuat diskusi terbaru",
                            message = discussions.message,
                            onRetry = onRetryDiscussions
                        )
                    }
                }
                is SectionState.Success -> {
                    items(
                        items = discussions.items.take(3),
                        key = { it.id }
                    ) { post ->
                        DiscussionCard(
                            authorName = post.authorName,
                            authorSubtitle = post.authorSubtitle,
                            timestampLabel = post.timestampLabel,
                            categoryLabel = post.categoryLabel,
                            title = post.title,
                            bodySnippet = post.bodySnippet,
                            commentCount = post.commentCount,
                            authorPhotoPath = post.authorPhotoPath,
                            latestReply = post.latestReply,
                            onClick = { onDiscussionClick(post.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendlyWelcomeCard(
    userName: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(UConnectSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
            ) {
                Text(
                    text = "Halo, $userName!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Temukan kegiatan menarik dan terhubung dengan komunitas kampusmu.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Image(
                painter = painterResource(id = R.drawable.uconnect_logo_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(56.dp)
                    .alpha(0.25f)
            )
        }
    }
}

@Composable
private fun HomeBottomNavigationBar(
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

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Loaded 360dp")
@Preview(showBackground = true, widthDp = 320, heightDp = 720, name = "Loaded 320dp")
@Composable
private fun HomeScreenLoadedPreview() {
    UConnectTheme {
        HomeScreen(
            uiState = HomeMockData.loadedState,
            onNotificationClick = {},
            onSeeAllActivitiesClick = {},
            onActivityClick = {},
            onRetryActivities = {},
            onSeeAllDiscussionsClick = {},
            onDiscussionClick = {},
            onRetryDiscussions = {},
            onTabSelected = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Partial Error 360dp")
@Composable
private fun HomeScreenPartialErrorPreview() {
    UConnectTheme {
        HomeScreen(
            uiState = HomeMockData.partialErrorState,
            onNotificationClick = {},
            onSeeAllActivitiesClick = {},
            onActivityClick = {},
            onRetryActivities = {},
            onSeeAllDiscussionsClick = {},
            onDiscussionClick = {},
            onRetryDiscussions = {},
            onTabSelected = {}
        )
    }
}