package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.MeDto
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.Json

class SupabaseAuthRepository : AuthRepository {

    private val client = SupabaseClientProvider.client

    override suspend fun login(email: String, password: String) {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    override suspend fun signup(email: String, password: String) {
        client.auth.signUpWith(Email, redirectUrl = "uconnect://auth/verify") {
            this.email = email
            this.password = password
        }
    }

    override suspend fun getMe(): MeDto {
        val response = client.postgrest
            .rpc("get_me")

        return Json {
            ignoreUnknownKeys = true
        }.decodeFromString<MeDto>(response.data)
    }

    override suspend fun logout() {
        client.auth.signOut()
    }

    override fun hasSession(): Boolean {
        return client.auth.currentSessionOrNull() != null
    }
}