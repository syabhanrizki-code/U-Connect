package com.uconnect.app.presentation.screens.discussion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.components.AvatarSize
import com.uconnect.app.core.components.CommentItem
import com.uconnect.app.core.components.EmptyState
import com.uconnect.app.core.components.ErrorState
import com.uconnect.app.core.components.LoadingState
import com.uconnect.app.core.components.UserAvatar
import com.uconnect.app.core.theme.UConnectElevation
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscussionDetailScreen(
    uiState: DiscussionDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMoreComments: () -> Unit,
    onEditPostClick: ((String) -> Unit)? = null,
    onConfirmDeletePost: (() -> Unit)? = null,
    onDismissDeleteError: (() -> Unit)? = null,
    onReportPostClick: (() -> Unit)? = null,
    onCommentDraftChange: ((String) -> Unit)? = null,
    onSubmitComment: (() -> Unit)? = null,
    onConfirmDeleteComment: ((String) -> Unit)? = null,
    onDismissCommentActionMessage: (() -> Unit)? = null,
    onReportCommentClick: ((String) -> Unit)? = null,
    onReportReasonChange: ((String) -> Unit)? = null,
    onSubmitReport: (() -> Unit)? = null,
    onDismissReportSheet: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var commentIdToDelete by remember { mutableStateOf<String?>(null) }

    val showPendingFeatureMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    val loadedState = uiState as? DiscussionDetailUiState.Loaded
    LaunchedEffect(loadedState?.deletePostError) {
        val err = loadedState?.deletePostError
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            onDismissDeleteError?.invoke()
        }
    }

    LaunchedEffect(loadedState?.commentActionMessage) {
        val msg = loadedState?.commentActionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onDismissCommentActionMessage?.invoke()
        }
    }

    if (showDeleteConfirmDialog && loadedState != null) {
        AlertDialog(
            onDismissRequest = {
                if (!loadedState.isDeletingPost) showDeleteConfirmDialog = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Hapus postingan?") },
            text = {
                Text("Postingan beserta seluruh komentarnya tidak akan lagi terlihat oleh mahasiswa lain.")
            },
            confirmButton = {
                TextButton(
                    enabled = !loadedState.isDeletingPost,
                    onClick = {
                        showDeleteConfirmDialog = false
                        if (onConfirmDeletePost != null) {
                            onConfirmDeletePost()
                        } else {
                            showPendingFeatureMessage("Fitur hapus postingan tersedia di WP-11")
                        }
                    }
                ) {
                    Text(
                        text = "Hapus",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !loadedState.isDeletingPost,
                    onClick = { showDeleteConfirmDialog = false }
                ) {
                    Text("Batal")
                }
            }
        )
    }

    val activeDeleteCommentId = commentIdToDelete
    if (activeDeleteCommentId != null && loadedState != null) {
        AlertDialog(
            onDismissRequest = { commentIdToDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Hapus komentar?") },
            text = { Text("Komentar Anda akan dihapus dari diskusi ini.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        commentIdToDelete = null
                        onConfirmDeleteComment?.invoke(activeDeleteCommentId)
                    }
                ) {
                    Text(
                        text = "Hapus",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { commentIdToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (loadedState?.reportTarget != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!loadedState.isSubmittingReport) {
                    onDismissReportSheet?.invoke()
                }
            },
            sheetState = sheetState,
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = UConnectSpacing.xl)
                    .padding(bottom = UConnectSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
            ) {
                Text(
                    text = "Laporkan Konten",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Laporan akan ditinjau oleh admin UIKA secara rahasia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
                    Text(
                        text = "Alasan Laporan",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = loadedState.reportReason,
                        onValueChange = { onReportReasonChange?.invoke(it) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !loadedState.isSubmittingReport,
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        isError = loadedState.reportReasonError != null,
                        shape = MaterialTheme.shapes.extraSmall,
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_flag),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        placeholder = {
                            Text("Jelaskan alasan laporan (misal: konten tidak sesuai)...")
                        },
                        supportingText = {
                            val count = loadedState.reportReason.trim().length
                            Text(
                                text = loadedState.reportReasonError
                                    ?: "$count/500 karakter (1–500 karakter wajib diisi)"
                            )
                        }
                    )
                }

                if (loadedState.reportSubmitError != null) {
                    ErrorState(
                        title = "Gagal mengirim laporan",
                        message = loadedState.reportSubmitError
                    )
                }

                Button(
                    onClick = { onSubmitReport?.invoke() },
                    enabled = !loadedState.isSubmittingReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    if (loadedState.isSubmittingReport) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Kirim Laporan")
                    }
                }

                TextButton(
                    onClick = { onDismissReportSheet?.invoke() },
                    enabled = !loadedState.isSubmittingReport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Batal")
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = loadedState?.isDeletingPost != true
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Detail Diskusi",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                actions = {
                    if (loadedState != null) {
                        if (loadedState.isDeletingPost) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = UConnectSpacing.lg)
                                    .size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Box {
                                IconButton(onClick = { menuExpanded = true }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_more_vert),
                                        contentDescription = "Opsi postingan"
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    if (loadedState.isOwnPost) {
                                        DropdownMenuItem(
                                            text = { Text("Ubah Postingan") },
                                            onClick = {
                                                menuExpanded = false
                                                if (onEditPostClick != null) {
                                                    onEditPostClick(loadedState.post.id)
                                                } else {
                                                    showPendingFeatureMessage("Fitur ubah postingan tersedia di WP-11")
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Hapus Postingan",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                showDeleteConfirmDialog = true
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Laporkan Konten",
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                if (onReportPostClick != null) {
                                                    onReportPostClick()
                                                } else {
                                                    showPendingFeatureMessage("Fitur laporkan konten tersedia di WP-13")
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (loadedState != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = UConnectElevation.level1,
                    shadowElevation = UConnectElevation.level2
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = UConnectSpacing.lg, vertical = UConnectSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
                    ) {
                        Text(
                            text = "Tulis Komentar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            OutlinedTextField(
                                value = loadedState.commentDraft,
                                onValueChange = { onCommentDraftChange?.invoke(it) },
                                modifier = Modifier.weight(1f),
                                enabled = !loadedState.isSubmittingComment,
                                singleLine = false,
                                minLines = 1,
                                maxLines = 4,
                                isError = loadedState.commentError != null,
                                shape = MaterialTheme.shapes.extraSmall,
                                placeholder = { Text("Tulis balasan Anda...") }
                            )
                            Button(
                                onClick = { onSubmitComment?.invoke() },
                                enabled = !loadedState.isSubmittingComment &&
                                        loadedState.commentDraft.trim().isNotEmpty(),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                if (loadedState.isSubmittingComment) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Kirim")
                                }
                            }
                        }
                        Text(
                            text = loadedState.commentError ?: "Maks. 1000 karakter (1 tingkat)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (loadedState.commentError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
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
            when (uiState) {
                is DiscussionDetailUiState.Loading -> {
                    item {
                        LoadingState(message = "Memuat detail diskusi...")
                    }
                }
                is DiscussionDetailUiState.Unavailable -> {
                    item {
                        EmptyState(
                            title = "Diskusi tidak tersedia",
                            description = "Postingan mungkin sudah dihapus atau disembunyikan.",
                            actionLabel = "Kembali",
                            onActionClick = onBack
                        )
                    }
                }
                is DiscussionDetailUiState.Error -> {
                    item {
                        ErrorState(
                            title = "Gagal memuat detail diskusi",
                            message = uiState.message,
                            onRetry = onRetry
                        )
                    }
                }
                is DiscussionDetailUiState.Loaded -> {
                    item {
                        FullPostCard(post = uiState.post)
                    }

                    item {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    item {
                        Text(
                            text = "Komentar (${uiState.comments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (uiState.commentsErrorMessage != null && uiState.comments.isEmpty()) {
                        item {
                            ErrorState(
                                title = "Gagal memuat komentar",
                                message = uiState.commentsErrorMessage,
                                onRetry = onRetry
                            )
                        }
                    } else if (uiState.comments.isEmpty()) {
                        item {
                            EmptyState(
                                title = "Belum ada komentar",
                                description = "Diskusi ini belum memiliki komentar."
                            )
                        }
                    } else {
                        items(
                            items = uiState.comments,
                            key = { it.id }
                        ) { comment ->
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                CommentItem(
                                    modifier = Modifier.padding(horizontal = UConnectSpacing.lg, vertical = UConnectSpacing.xs),
                                    authorName = comment.authorName,
                                    timestampLabel = comment.timestampLabel,
                                    body = comment.body,
                                    isOwnComment = comment.isOwnComment,
                                    authorPhotoPath = comment.authorPhotoPath,
                                    onDeleteClick = {
                                        if (uiState.deletingCommentId == null) {
                                            commentIdToDelete = comment.id
                                        }
                                    },
                                    onReportClick = {
                                        if (onReportCommentClick != null) {
                                            onReportCommentClick(comment.id)
                                        } else {
                                            showPendingFeatureMessage("Laporkan komentar tersedia di WP-13")
                                        }
                                    }
                                )
                            }
                        }

                        if (uiState.hasMoreComments) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (uiState.isLoadingMoreComments) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = onLoadMoreComments,
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Muat komentar lainnya")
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
private fun FullPostCard(
    post: DiscussionFeedItemUi,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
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
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            ) {
                Text(
                    text = post.categoryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = post.authorName,
                    size = AvatarSize.SMALL,
                    photoPath = post.authorPhotoPath
                )
                val meta = buildList {
                    add(post.authorName)
                    post.authorSubtitle?.takeIf { it.isNotBlank() }?.let { add(it) }
                    add(post.timestampLabel)
                }.joinToString(" • ")

                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = post.body,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Detail Loaded Owner")
@Composable
private fun DiscussionDetailLoadedPreview() {
    UConnectTheme {
        DiscussionDetailScreen(
            uiState = DiscussionDetailUiState.Loaded(
                post = DiscussionFeedItemUi(
                    id = "1",
                    authorId = "u1",
                    authorName = "Rafi Nugraha",
                    authorSubtitle = "Teknik Informatika",
                    timestampLabel = "12 menit lalu",
                    categoryRaw = "qa",
                    categoryLabel = "Tanya Jawab",
                    title = "Rekomendasi spot tenang dengan stopkontak untuk kerja kelompok?",
                    body = "Teman-teman, selain lantai 2 Perpustakaan Pusat, ada tempat nyaman di sekitar Fakultas Teknik untuk persiapan presentasi UAS minggu depan? Terima kasih."
                ),
                isOwnPost = true,
                comments = listOf(
                    DiscussionCommentItemUi(
                        id = "c1",
                        authorId = "u2",
                        authorName = "Dimas Pratama",
                        timestampLabel = "8 mnt lalu",
                        body = "Di ruang baca dekat lobi gedung teknik biasanya tenang dan banyak colokan.",
                        isOwnComment = false
                    ),
                    DiscussionCommentItemUi(
                        id = "c2",
                        authorId = "u1",
                        authorName = "Rafi Nugraha (Anda)",
                        timestampLabel = "3 mnt lalu",
                        body = "Siap, terima kasih infonya Dimas! Nanti sore saya cek ke sana.",
                        isOwnComment = true
                    )
                )
            ),
            onBack = {},
            onRetry = {},
            onLoadMoreComments = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800, name = "Detail Report Sheet")
@Composable
private fun DiscussionDetailReportSheetPreview() {
    UConnectTheme {
        DiscussionDetailScreen(
            uiState = DiscussionDetailUiState.Loaded(
                post = DiscussionFeedItemUi(
                    id = "1",
                    authorId = "u2",
                    authorName = "Nadia Putri",
                    authorSubtitle = "Manajemen",
                    timestampLabel = "1 jam lalu",
                    categoryRaw = "campus_information",
                    categoryLabel = "Info Kampus",
                    title = "Info Jadwal UKT",
                    body = "Contoh postingan pengguna lain."
                ),
                isOwnPost = false,
                comments = emptyList(),
                reportTarget = ReportTarget.Post("1"),
                reportReason = "Konten mengandung informasi menyesatkan"
            ),
            onBack = {},
            onRetry = {},
            onLoadMoreComments = {}
        )
    }
}