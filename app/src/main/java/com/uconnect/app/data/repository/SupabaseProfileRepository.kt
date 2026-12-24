package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.core.utils.ProcessedProfilePhoto
import com.uconnect.app.data.model.ProfileDto
import com.uconnect.app.data.model.PublicProfileDto
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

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

        return json.decodeFromString(response.data)
    }

    override suspend fun uploadAndSaveProfilePhoto(
        userId: String,
        photo: ProcessedProfilePhoto
    ): String {

        require(userId.isNotBlank()) {
            "ID pengguna tidak valid."
        }

        require(photo.bytes.isNotEmpty()) {
            "Data foto kosong."
        }

        require(photo.bytes.size <= 2 * 1024 * 1024) {
            "Ukuran foto melebihi 2 MiB."
        }

        val fileName =
            "${UUID.randomUUID()}.${photo.extension}"

        val path = "$userId/$fileName"

        val contentType = when (photo.mimeType) {
            "image/jpeg" -> ContentType.Image.JPEG
            "image/png" -> ContentType.Image.PNG
            "image/webp" -> ContentType("image", "webp")

            else -> throw IllegalArgumentException(
                "Format foto tidak didukung."
            )
        }

        client.storage
            .from("profile-photos")
            .upload(path, photo.bytes) {
                upsert = false
                this.contentType = contentType
            }

        client.postgrest.rpc(
            function = "set_profile_photo",
            parameters = buildJsonObject {
                put("p_path", path)
            }
        )

        return path
    }

    override suspend fun downloadProfilePhoto(
        path: String
    ): ByteArray {

        require(path.isNotBlank()) {
            "Path foto kosong."
        }

        return client.storage
            .from("profile-photos")
            .downloadAuthenticated(path)
    }
}