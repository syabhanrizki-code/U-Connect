package com.uconnect.app.presentation.screens.home

import com.uconnect.app.core.components.ActivityStatusUi
import com.uconnect.app.core.components.ActivityTypeUi
import com.uconnect.app.core.components.DiscussionReplyPreviewUi

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data class Success<T>(val items: List<T>) : SectionState<T>
    data object Empty : SectionState<Nothing>
    data class Error(val message: String) : SectionState<Nothing>
}

data class HomeActivityItem(
    val id: String,
    val title: String,
    val type: ActivityTypeUi,
    val status: ActivityStatusUi,
    val categoryLabel: String,
    val timeWibLabel: String,
    val location: String,
    val posterPath: String? = null
)

data class HomeDiscussionItem(
    val id: String,
    val authorName: String,
    val authorSubtitle: String?,
    val timestampLabel: String,
    val categoryLabel: String,
    val title: String,
    val bodySnippet: String,
    val commentCount: Int? = null,
    val authorPhotoPath: String? = null,
    val latestReply: DiscussionReplyPreviewUi? = null,
    val likeCount: Int = 0,
    val isLikedByMe: Boolean = false
)

data class HomeUiState(
    val userName: String = "Mahasiswa",
    val userPhotoPath: String? = null,
    val unreadNotificationCount: Int = 0,
    val activitiesState: SectionState<HomeActivityItem> = SectionState.Loading,
    val discussionsState: SectionState<HomeDiscussionItem> = SectionState.Loading
)

// [MOCK] Data sementara sebelum integrasi backend WP-04 (Saka) siap
object HomeMockData {
    val loadedState = HomeUiState(
        userName = "Rafi",
        unreadNotificationCount = 3,
        activitiesState = SectionState.Success(
            listOf(
                HomeActivityItem(
                    id = "mock-act-1",
                    title = "Seminar Nasional AI & Cloud UIKA 2026",
                    type = ActivityTypeUi.CAMPUS_EVENT,
                    status = ActivityStatusUi.ACTIVE,
                    categoryLabel = "Akademik",
                    timeWibLabel = "Rab, 23 Des 2026 • 09:00 WIB",
                    location = "Auditorium Prof. Abdullah Siddiq"
                ),
                HomeActivityItem(
                    id = "mock-act-2",
                    title = "Belajar Bareng Kotlin & Compose",
                    type = ActivityTypeUi.OPEN_ACTIVITY,
                    status = ActivityStatusUi.ACTIVE,
                    categoryLabel = "Akademik",
                    timeWibLabel = "Kam, 24 Des 2026 • 15:30 WIB",
                    location = "Perpustakaan Pusat UIKA Lt. 2"
                )
            )
        ),
        discussionsState = SectionState.Success(
            listOf(
                HomeDiscussionItem(
                    id = "mock-post-1",
                    authorName = "Saban Rizki",
                    authorSubtitle = "Teknik Informatika",
                    timestampLabel = "15 menit lalu",
                    categoryLabel = "Tanya Jawab",
                    title = "Rekomendasi tempat diskusi kelompok dekat Fakultas Teknik?",
                    bodySnippet = "Ada yang tahu spot tenang dengan colokan listrik untuk persiapan UAS minggu depan?",
                    commentCount = 12
                ),
                HomeDiscussionItem(
                    id = "mock-post-2",
                    authorName = "Aulia Rahma",
                    authorSubtitle = "Sistem Informasi",
                    timestampLabel = "1 jam lalu",
                    categoryLabel = "Info Kampus",
                    title = "Jadwal pengumpulan berkas KRS semester genap",
                    bodySnippet = "Info dari bagian akademik, batas akhir verifikasi berkas minggu depan di jam kerja.",
                    commentCount = 5
                )
            )
        )
    )

    val partialErrorState = HomeUiState(
        userName = "Rafi",
        unreadNotificationCount = 0,
        activitiesState = SectionState.Loading,
        discussionsState = SectionState.Error(
            "Terjadi gangguan jaringan saat mengambil data forum."
        )
    )
}