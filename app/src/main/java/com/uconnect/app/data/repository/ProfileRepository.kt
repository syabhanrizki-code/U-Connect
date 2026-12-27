package com.uconnect.app.data.repository

import com.uconnect.app.core.utils.ProcessedProfilePhoto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.PublicProfileDto

interface ProfileRepository {

    suspend fun getPublicProfile(
        userId: String
    ): PublicProfileDto?

    suspend fun saveProfile(
        name: String,
        faculty: String,
        program: String,
        cohort: Int,
        npm: String? = null
    ): ProfileDto

    suspend fun uploadAndSaveProfilePhoto(
        userId: String,
        photo: ProcessedProfilePhoto
    ): String

    suspend fun downloadProfilePhoto(
        path: String
    ): ByteArray
}