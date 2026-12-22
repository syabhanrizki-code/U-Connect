package com.uconnect.app.data.repository

import com.uconnect.app.data.model.MeDto

interface AuthRepository {

    suspend fun login(
        email: String,
        password: String
    )

    suspend fun signup(
        email: String,
        password: String
    )

    suspend fun getMe(): MeDto

    suspend fun logout()

    fun hasSession(): Boolean
}