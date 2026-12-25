package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository

class ActivityDiscoveryViewModelFactory(
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ActivityDiscoveryViewModel::class.java)) {
            return ActivityDiscoveryViewModel(
                authRepository = authRepository,
                activityRepository = activityRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
