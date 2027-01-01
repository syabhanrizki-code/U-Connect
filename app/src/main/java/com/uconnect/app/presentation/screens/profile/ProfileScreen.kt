package com.uconnect.app.presentation.screens.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uconnect.app.core.components.ActivityCard
import com.uconnect.app.core.components.DiscussionCard
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.navigation.UConnectBottomNavigationBar
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.presentation.viewmodel.MyActivitiesTab
import com.uconnect.app.presentation.viewmodel.MyActivitiesUiState
import com.uconnect.app.presentation.viewmodel.ProfileDiscussionsUiState
import com.uconnect.app.presentation.viewmodel.ProfileUiState

private enum class ProfileHistoryTab(val label: String) {
    CREATED("Dibuat"),
    JOINED("Diikuti"),
    DISCUSSIONS("Diskusi")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    myActivitiesUiState: MyActivitiesUiState,
    myDiscussionsUiState: ProfileDiscussionsUiState = ProfileDiscussionsUiState(isLoading = false),
    onLoad: () -> Unit,
    onEditProfileClick: () -> Unit,
    onActivityTabSelected: (MyActivitiesTab) -> Unit,
    onRetryActivities: () -> Unit,
    onLoadMoreActivities: () -> Unit,
    onActivityClick: (String) -> Unit,
    onRetryDiscussions: () -> Unit = {},
    onDiscussionClick: (String) -> Unit = {},
    onLikeDiscussionClick: (String) -> Unit = {},
    onLogout: () -> Unit,
    onTabSelected: (String) -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    var selectedHistoryTab by remember { mutableStateOf(ProfileHistoryTab.CREATED) }
    val listState = rememberLazyListState()

    val shouldLoadMore by remember(
        selectedHistoryTab,
        myActivitiesUiState.hasMore,
        myActivitiesUiState.isLoadingMore,
        myActivitiesUiState.items.size
    ) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            selectedHistoryTab != ProfileHistoryTab.DISCUSSIONS &&
                myActivitiesUiState.hasMore &&
                !myActivitiesUiState.isLoadingMore &&
                total > 0 &&
                lastVisible >= total - 3
        }
    }

    LaunchedEffect(Unit) {
        onLoad()
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMoreActivities()
    }

    val profileBitmap = remember(uiState.profilePhotoBytes) {
        uiState.profilePhotoBytes?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    val isActive = uiState.me?.status.equals("active", ignoreCase = true)
    val displayName = uiState.me?.profile?.name?.takeIf { it.isNotBlank() } ?: "Pengguna U-Connect"
    val program = uiState.me?.profile?.program?.takeIf { it.isNotBlank() }
    val cohort = uiState.me?.profile?.cohort?.toString()?.takeIf { it.isNotBlank() }
    val academicSummary = listOfNotNull(
        program,
        cohort?.let { "Angkatan $it" }
    ).joinToString(" • ")

    val initials = displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "U" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = "Profil Saya",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    TextButton(onClick = { showLogoutDialog = true }) {
                        Text(
                            text = "Keluar",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        },
        bottomBar = {
            UConnectBottomNavigationBar(
                selectedRoute = "profile",
                onRouteSelected = onTabSelected
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = UConnectSpacing.lg,
                end = UConnectSpacing.lg,
                top = UConnectSpacing.sm,
                bottom = UConnectSpacing.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            if (uiState.isLoading) {
                item(key = "profile_loading") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // 1. Kartu Ringkasan Profil + 1 Tombol Edit Profil (termasuk Ganti Foto di dalamnya)
            item(key = "profile_header_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileBitmap != null) {
                                Image(
                                    bitmap = profileBitmap,
                                    contentDescription = "Foto Profil",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = initials,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (academicSummary.isNotBlank()) {
                            Text(
                                text = academicSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (!uiState.me?.email.isNullOrBlank()) {
                            Text(
                                text = uiState.me.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = if (isActive) "Akun Aktif" else "Akun Pending",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        OutlinedButton(
                            onClick = onEditProfileClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Edit Profil",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Pemisah antara Profil dan Riwayat (Aktivitas & Diskusi)
            item(key = "profile_activities_divider") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "Riwayat Saya",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PrimaryTabRow(
                        selectedTabIndex = selectedHistoryTab.ordinal,
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        ProfileHistoryTab.entries.forEach { tab ->
                            Tab(
                                selected = selectedHistoryTab == tab,
                                onClick = {
                                    selectedHistoryTab = tab
                                    when (tab) {
                                        ProfileHistoryTab.CREATED -> onActivityTabSelected(MyActivitiesTab.CREATED)
                                        ProfileHistoryTab.JOINED -> onActivityTabSelected(MyActivitiesTab.JOINED)
                                        ProfileHistoryTab.DISCUSSIONS -> onRetryDiscussions()
                                    }
                                },
                                text = { Text(tab.label) }
                            )
                        }
                    }
                    if (selectedHistoryTab != ProfileHistoryTab.DISCUSSIONS && myActivitiesUiState.isRefreshing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 3. Konten Riwayat Saya (Dibuat / Diikuti / Diskusi)
            if (selectedHistoryTab == ProfileHistoryTab.DISCUSSIONS) {
                when {
                    myDiscussionsUiState.isLoading -> {
                        item(key = "my_disc_loading") {
                            LoadingState(message = "Memuat diskusi saya...")
                        }
                    }

                    myDiscussionsUiState.errorMessage != null && myDiscussionsUiState.posts.isEmpty() -> {
                        item(key = "my_disc_error") {
                            ErrorState(
                                title = "Gagal Memuat Diskusi Saya",
                                message = myDiscussionsUiState.errorMessage,
                                onRetry = onRetryDiscussions
                            )
                        }
                    }

                    myDiscussionsUiState.posts.isEmpty() -> {
                        item(key = "my_disc_empty") {
                            EmptyState(
                                title = "Belum ada diskusi yang dibuat",
                                description = "Postingan diskusi yang kamu buat akan muncul di sini."
                            )
                        }
                    }

                    else -> {
                        items(
                            items = myDiscussionsUiState.posts,
                            key = { "post_${it.id}" }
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
                                onLikeClick = { onLikeDiscussionClick(post.id) },
                                onClick = { onDiscussionClick(post.id) }
                            )
                        }
                    }
                }
            } else when {
                myActivitiesUiState.isInitialLoading -> {
                    item(key = "my_act_loading") {
                        LoadingState(message = "Memuat aktivitas saya...")
                    }
                }

                myActivitiesUiState.errorMessage != null && myActivitiesUiState.items.isEmpty() -> {
                    item(key = "my_act_error") {
                        ErrorState(
                            title = "Gagal Memuat Aktivitas Saya",
                            message = myActivitiesUiState.errorMessage,
                            onRetry = onRetryActivities
                        )
                    }
                }

                myActivitiesUiState.items.isEmpty() -> {
                    item(key = "my_act_empty") {
                        EmptyState(
                            title = if (myActivitiesUiState.selectedTab == MyActivitiesTab.CREATED) {
                                "Belum ada kegiatan yang dibuat"
                            } else {
                                "Belum ada kegiatan yang diikuti"
                            },
                            description = if (myActivitiesUiState.selectedTab == MyActivitiesTab.CREATED) {
                                "Kegiatan yang kamu buat akan muncul di sini."
                            } else {
                                "Kegiatan yang kamu ikuti akan muncul di sini."
                            }
                        )
                    }
                }

                else -> {
                    items(
                        items = myActivitiesUiState.items,
                        key = { it.id }
                    ) { item ->
                        if (item.isHiddenPlaceholder) {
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

                    if (myActivitiesUiState.isLoadingMore) {
                        item(key = "my_act_loading_more") {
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

                    myActivitiesUiState.loadMoreError?.let { msg ->
                        item(key = "my_act_load_more_error") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedButton(onClick = onLoadMoreActivities) {
                                    Text("Muat Lagi")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Konfirmasi Keluar") },
            text = { Text("Apakah kamu yakin ingin keluar dari akun U-Connect?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text(
                        text = "Ya, Keluar",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
