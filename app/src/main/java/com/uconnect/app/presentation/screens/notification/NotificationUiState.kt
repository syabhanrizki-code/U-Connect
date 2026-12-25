package com.uconnect.app.presentation.screens.notification

data class NotificationItemUi(
    val id: String,
    val kind: String,
    val targetId: String,
    val title: String,
    val message: String,
    val timestampLabel: String,
    val isRead: Boolean
)

sealed interface NotificationNavigationTarget {
    data class PostDetail(val postId: String) : NotificationNavigationTarget
    data class ActivityDetail(val activityId: String) : NotificationNavigationTarget
}

data class NotificationUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val items: List<NotificationItemUi> = emptyList(),
    val unreadCount: Int = 0,
    val processingNotificationId: String? = null,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val navigationTarget: NotificationNavigationTarget? = null
) {
    val unreadItems: List<NotificationItemUi>
        get() = items.filter { !it.isRead }

    val readItems: List<NotificationItemUi>
        get() = items.filter { it.isRead }
}