package com.uconnect.app.presentation.screens.notification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.NotificationItem
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    uiState: NotificationUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onNotificationClick: (NotificationItemUi) -> Unit,
    onDismissSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onDismissSnackbar()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                            text = "Notifikasi",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !uiState.isLoading && !uiState.isRefreshing
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_refresh),
                                contentDescription = "Muat ulang notifikasi"
                            )
                        }
                    }
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            when {
                uiState.isLoading -> {
                    item {
                        LoadingState(message = "Memuat notifikasi...")
                    }
                }
                uiState.errorMessage != null && uiState.items.isEmpty() -> {
                    item {
                        ErrorState(
                            title = "Gagal memuat notifikasi",
                            message = uiState.errorMessage,
                            onRetry = onRefresh
                        )
                    }
                }
                uiState.items.isEmpty() -> {
                    item {
                        EmptyState(
                            title = "Belum ada notifikasi",
                            description = "Anda akan melihat pembaruan komentar dan peserta baru di sini."
                        )
                    }
                }
                else -> {
                    val unread = uiState.unreadItems
                    val read = uiState.readItems

                    if (unread.isNotEmpty()) {
                        item {
                            Text(
                                text = "Belum Dibaca (${unread.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(
                            items = unread,
                            key = { it.id }
                        ) { item ->
                            NotificationItem(
                                title = item.title,
                                message = item.message,
                                timestampLabel = item.timestampLabel,
                                isRead = false,
                                iconRes = if (item.kind == "new_participant") {
                                    R.drawable.ic_person
                                } else {
                                    R.drawable.ic_forum
                                },
                                onClick = { onNotificationClick(item) }
                            )
                        }
                    }

                    if (read.isNotEmpty()) {
                        item {
                            Text(
                                text = "Sudah Dibaca",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = if (unread.isNotEmpty()) UConnectSpacing.sm else 0.dp)
                            )
                        }
                        items(
                            items = read,
                            key = { it.id }
                        ) { item ->
                            NotificationItem(
                                title = item.title,
                                message = item.message,
                                timestampLabel = item.timestampLabel,
                                isRead = true,
                                iconRes = if (item.kind == "new_participant") {
                                    R.drawable.ic_person
                                } else {
                                    R.drawable.ic_forum
                                },
                                onClick = { onNotificationClick(item) }
                            )
                        }
                    }

                    if (uiState.hasMore) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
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
                                        Text("Muat notifikasi lainnya")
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

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Mixed Unread/Read")
@Composable
private fun NotificationCenterLoadedPreview() {
    UConnectTheme {
        NotificationCenterScreen(
            uiState = NotificationUiState(
                isLoading = false,
                unreadCount = 2,
                items = listOf(
                    NotificationItemUi(
                        id = "n1",
                        kind = "new_comment",
                        targetId = "p1",
                        title = "Komentar Baru di Diskusi Anda",
                        message = "Dimas Pratama mengomentari postingan diskusi Anda.",
                        timestampLabel = "8 menit lalu",
                        isRead = false
                    ),
                    NotificationItemUi(
                        id = "n2",
                        kind = "new_participant",
                        targetId = "a1",
                        title = "Peserta Baru Bergabung",
                        message = "Siti Aisyah bergabung pada aktivitas Anda.",
                        timestampLabel = "25 menit lalu",
                        isRead = false
                    ),
                    NotificationItemUi(
                        id = "n3",
                        kind = "new_comment",
                        targetId = "p2",
                        title = "Komentar Baru di Diskusi Anda",
                        message = "Bagas Pratama mengomentari postingan diskusi Anda.",
                        timestampLabel = "Kemarin • 16:40 WIB",
                        isRead = true
                    )
                )
            ),
            onBack = {},
            onRefresh = {},
            onLoadMore = {},
            onNotificationClick = {},
            onDismissSnackbar = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Empty State")
@Composable
private fun NotificationCenterEmptyPreview() {
    UConnectTheme {
        NotificationCenterScreen(
            uiState = NotificationUiState(
                isLoading = false,
                items = emptyList()
            ),
            onBack = {},
            onRefresh = {},
            onLoadMore = {},
            onNotificationClick = {},
            onDismissSnackbar = {}
        )
    }
}