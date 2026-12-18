
package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.MeDto
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.postgrest

class SupabaseAuthRepository : AuthRepository {

    private val client = SupabaseClientProvider.client

    override suspend fun login(email: String, password: String) {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    override suspend fun getMe(): MeDto {
        return client.postgrest
            .rpc("get_me")
            .decodeSingle<MeDto>()
    }

    override suspend fun logout() {
        client.auth.signOut()
    }
}
