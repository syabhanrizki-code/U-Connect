package com.uconnect.app.presentation.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.uconnect.app.core.components.AnimatedUConnectLogo
import com.uconnect.app.core.components.AvatarSize
import com.uconnect.app.core.components.DiscussionCard
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.SectionHeader
import com.uconnect.app.core.components.UConnectPullToRefreshBox
import com.uconnect.app.core.components.UserAvatar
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
    onRefresh: () -> Unit = {},
    onCreateDiscussionClick: () -> Unit = {},
    onCreateActivityClick: () -> Unit = {},
    onLikeDiscussionClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRefreshing = uiState.activitiesState is SectionState.Loading &&
        uiState.discussionsState is SectionState.Loading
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
                        AnimatedUConnectLogo(
                            modifier = Modifier.height(26.dp),
                            durationMillis = 720,
                            startDelayMillis = 150L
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
        UConnectPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            item {
                FriendlyWelcomeCard(
                    userName = uiState.userName,
                    userPhotoPath = uiState.userPhotoPath,
                    onCreateDiscussionClick = onCreateDiscussionClick,
                    onCreateActivityClick = onCreateActivityClick
                )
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
                            likeCount = post.likeCount,
                            isLiked = post.isLikedByMe,
                            onLikeClick = { onLikeDiscussionClick(post.id) },
                            onClick = { onDiscussionClick(post.id) }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FriendlyWelcomeCard(
    userName: String,
    userPhotoPath: String?,
    onCreateDiscussionClick: () -> Unit,
    onCreateActivityClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Halo, $userName!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ada info atau kegiatan seru hari ini?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.uconnect_logo_mark),
                    contentDescription = null,
                    modifier = Modifier
                        .size(42.dp)
                        .alpha(0.24f)
                )
            }

            // Quick Composer Bar ala Threads (ketuk untuk langsung buat diskusi)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCreateDiscussionClick),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = userName,
                        size = AvatarSize.SMALL,
                        photoPath = userPhotoPath
                    )
                    Text(
                        text = "Mulai diskusi atau tanya sesuatu...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2 Shortcut Cepat sejajar: Buat Diskusi & Buat Kegiatan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(
                    iconRes = R.drawable.ic_forum,
                    label = "Buat Diskusi",
                    onClick = onCreateDiscussionClick,
                    modifier = Modifier.weight(1f)
                )
                QuickActionPill(
                    iconRes = R.drawable.ic_calendar_month,
                    label = "Buat Kegiatan",
                    onClick = onCreateActivityClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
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