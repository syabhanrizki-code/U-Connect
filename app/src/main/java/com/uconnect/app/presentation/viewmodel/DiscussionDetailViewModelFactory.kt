package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.uconnect.app.data.repository.DiscussionRepository

class DiscussionDetailViewModelFactory(
    private val postId: String,
    private val repository: DiscussionRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DiscussionDetailViewModel::class.java)) {
            return DiscussionDetailViewModel(postId, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}