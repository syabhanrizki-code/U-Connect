package com.uconnect.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.uconnect.app.data.repository.ActivityRepository
import com.uconnect.app.data.repository.AuthRepository

class ActivityFormViewModelFactory(
    private val mode: ActivityFormMode,
    private val activityId: String?,
    private val authRepository: AuthRepository,
    private val activityRepository: ActivityRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ActivityFormViewModel::class.java)) {
            return ActivityFormViewModel(
                initialMode = mode,
                activityId = activityId,
                authRepository = authRepository,
                activityRepository = activityRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
