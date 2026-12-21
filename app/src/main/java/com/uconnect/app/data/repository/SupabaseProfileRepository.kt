package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.PublicProfileDto
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseProfileRepository : ProfileRepository {

    private val client = SupabaseClientProvider.client

    private val json = Json {
        ignoreUnknownKeys = true
    }

    override suspend fun getPublicProfile(
        userId: String
    ): PublicProfileDto? {
        val response = client.postgrest
            .from("profiles")
            .select {
                filter {
                    eq("id", userId)
                }
            }

        return json.decodeFromString<List<PublicProfileDto>>(
            response.data
        ).firstOrNull()
    }

    override suspend fun saveProfile(
        name: String,
        faculty: String,
        program: String,
        cohort: Int,
        npm: String?
    ): ProfileDto {
        val response = client.postgrest.rpc(
            function = "save_profile",
            parameters = buildJsonObject {
                put("p_name", name)
                put("p_faculty", faculty)
                put("p_program", program)
                put("p_cohort", cohort)

                if (npm != null) {
                    put("p_npm", npm)
                }
            }
        )

        return json.decodeFromString<ProfileDto>(
            response.data
        )
    }
}
