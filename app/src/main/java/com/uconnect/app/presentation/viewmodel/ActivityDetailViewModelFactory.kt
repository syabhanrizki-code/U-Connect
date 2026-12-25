package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository
import com.uconnect.app.data.repository.ProfileRepository

class ActivityDetailViewModelFactory(
    private val activityId: String,
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository,
    private val profileRepository: ProfileRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ActivityDetailViewModel::class.java)) {
            return ActivityDetailViewModel(
                activityId = activityId,
                authRepository = authRepository,
                activityRepository = activityRepository,
                profileRepository = profileRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
