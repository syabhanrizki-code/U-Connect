package com.uconnect.app.data.repository

import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.PublicProfileDto

interface ProfileRepository {

    suspend fun getPublicProfile(userId: String): PublicProfileDto?

    suspend fun saveProfile(
        name: String,
        faculty: String,
        program: String,
        cohort: Int,
        npm: String? = null
    ): ProfileDto
}
