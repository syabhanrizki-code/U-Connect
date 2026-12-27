package com.uconnect.app.presentation.screens.discussion

data class PostEditorUiState(
    val postId: String? = null,
    val isLoadingInitial: Boolean = false,
    val initialLoadError: String? = null,
    val isPostUnavailable: Boolean = false,
    val selectedCategory: String? = null,
    val title: String = "",
    val body: String = "",
    val categoryError: String? = null,
    val titleError: String? = null,
    val bodyError: String? = null,
    val submitError: String? = null,
    val isTimeoutAmbiguous: Boolean = false,
    val isSubmitting: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val savedPostId: String? = null
) {
    val isEditMode: Boolean get() = postId != null
}