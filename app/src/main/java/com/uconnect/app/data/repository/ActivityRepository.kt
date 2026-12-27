package com.uconnect.app.data.repository

import com.uconnect.app.core.config.SupabaseClientProvider
import com.uconnect.app.core.utils.ProcessedActivityPoster
import com.uconnect.app.data.model.ActivityDto
import com.uconnect.app.data.model.MyActivityDto
import com.uconnect.app.data.model.PublicProfileDto
import com.uconnect.app.presentation.viewmodel.ActivityFormPayload
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

@Serializable
data class CancelActivityAckDto(
    val id: String? = null,
    val status: String? = null
)

/** DTO peserta kegiatan (UI-08). Sengaja tanpa npm dan email. */
@Serializable
data class ActivityParticipantDto(
    @SerialName("activity_id")
    val activityId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("joined_at")
    val joinedAt: String,
    val profiles: PublicProfileDto? = null
)

@Serializable
data class ActivityParticipantRefDto(
    @SerialName("activity_id")
    val activityId: String
)

/**
 * Pembangun parameter RPC create_activity / edit_activity (DOC-04, Migration 004b/004c).
 * Dipisah sebagai fungsi murni agar dapat diuji tanpa jaringan.
 */
object ActivityRpcParams {

    /** Kolom select peserta tanpa npm dan email (DOC-04 §23 / WP-09). */
    const val PARTICIPANT_SELECT_COLUMNS =
        "activity_id,user_id,joined_at,profiles(id,name,faculty,program,cohort,photo_path)"

    fun forMyActivities(kind: String, limit: Int = 20, offset: Int = 0): JsonObject {
        return buildJsonObject {
            put("p_kind", kind)
            put("p_limit", limit)
            put("p_offset", offset)
        }
    }

    fun forCreate(payload: ActivityFormPayload): JsonObject {
        val type = requireNotNull(payload.type) {
            "type wajib diisi saat membuat kegiatan."
        }
        return buildJsonObject {
            put("p_title", payload.title)
            put("p_description", payload.description)
            put("p_type", type)
            put("p_category", payload.category)
            put("p_start_at", payload.startAtIso)
            put("p_end_at", payload.endAtIso)
            put("p_location", payload.location)
            payload.posterPath?.trim()?.takeIf { it.isNotEmpty() }?.let {
                put("p_poster_path", it)
            }
        }
    }

    /**
     * edit_activity TIDAK menerima p_type (jenis kegiatan terkunci).
     * Fungsi ini sengaja tidak pernah menulis kunci p_type, apa pun isi payload.
     */
    fun forEdit(activityId: String, payload: ActivityFormPayload): JsonObject {
        return buildJsonObject {
            put("p_activity_id", activityId)
            put("p_title", payload.title)
            put("p_description", payload.description)
            put("p_category", payload.category)
            put("p_start_at", payload.startAtIso)
            put("p_end_at", payload.endAtIso)
            put("p_location", payload.location)
            if (payload.clearPoster) {
                put("p_clear_poster", true)
            } else {
                payload.posterPath?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    put("p_poster_path", it)
                }
            }
        }
    }

    fun forCancel(activityId: String): JsonObject {
        return buildJsonObject {
            put("p_activity_id", activityId)
        }
    }

    /**
     * join_activity dan leave_activity hanya menerima p_activity_id.
     * Dilarang mengirim user_id dari klien; backend membaca auth.uid().
     */
    fun forParticipation(activityId: String): JsonObject {
        return buildJsonObject {
            put("p_activity_id", activityId)
        }
    }

    fun forList(
        upcoming: Boolean = false,
        limit: Int = 20,
        offset: Int = 0,
        search: String? = null,
        category: String? = null,
        type: String? = null
    ): JsonObject {
        val cleanSearch = search?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val cleanType = type?.trim()?.takeIf { it.isNotEmpty() }
        return buildJsonObject {
            put("p_upcoming", upcoming)
            put("p_limit", limit)
            put("p_offset", offset)
            if (cleanSearch != null) put("p_search", cleanSearch) else put("p_search", JsonNull)
            if (cleanCategory != null) put("p_category", cleanCategory) else put("p_category", JsonNull)
            if (cleanType != null) put("p_type", cleanType) else put("p_type", JsonNull)
        }
    }
}

/**
 * Akses data kegiatan untuk UI-05, UI-06, dan UI-07. Semua panggilan API hanya lewat Repository.
 * Tidak ada retry otomatis: pemanggil menentukan sikap saat timeout.
 */
interface ActivityRepository {
    fun currentUserId(): String?
    suspend fun listActivities(
        upcoming: Boolean = false,
        limit: Int = 20,
        offset: Int = 0,
        search: String? = null,
        category: String? = null,
        type: String? = null
    ): List<ActivityDto>
    suspend fun fetchParticipants(
        activityId: String,
        limit: Int = 20,
        offset: Int = 0
    ): List<ActivityParticipantDto>
    suspend fun getMyActivities(
        kind: String,
        limit: Int = 20,
        offset: Int = 0
    ): List<MyActivityDto>
    suspend fun createActivity(payload: ActivityFormPayload): ActivityDto
    suspend fun editActivity(activityId: String, payload: ActivityFormPayload): ActivityDto
    suspend fun cancelActivity(activityId: String): String
    suspend fun joinActivity(activityId: String)
    suspend fun leaveActivity(activityId: String)
    suspend fun isUserJoined(activityId: String, userId: String): Boolean
    suspend fun fetchActivity(activityId: String): ActivityDto?
    suspend fun uploadActivityPoster(userId: String, poster: ProcessedActivityPoster): String {
        throw UnsupportedOperationException("Upload poster belum tersedia pada implementasi ini.")
    }
}

class SupabaseActivityRepository : ActivityRepository {

    private val client = SupabaseClientProvider.client
    private val json = Json { ignoreUnknownKeys = true }

    override fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    override suspend fun listActivities(
        upcoming: Boolean,
        limit: Int,
        offset: Int,
        search: String?,
        category: String?,
        type: String?
    ): List<ActivityDto> {
        val response = client.postgrest.rpc(
            function = "list_activities",
            parameters = ActivityRpcParams.forList(
                upcoming = upcoming,
                limit = limit,
                offset = offset,
                search = search,
                category = category,
                type = type
            )
        )
        return json.decodeFromString<List<ActivityDto>>(response.data)
    }

    override suspend fun fetchParticipants(
        activityId: String,
        limit: Int,
        offset: Int
    ): List<ActivityParticipantDto> {
        val safeLimit = limit.coerceIn(1, 50).toLong()
        val safeOffset = offset.coerceAtLeast(0).toLong()
        val response = client.postgrest.from("activity_participants")
            .select(Columns.raw(ActivityRpcParams.PARTICIPANT_SELECT_COLUMNS)) {
                filter { eq("activity_id", activityId) }
                order("joined_at", Order.ASCENDING)
                order("user_id", Order.ASCENDING)
                range(safeOffset, safeOffset + safeLimit - 1)
            }
        return json.decodeFromString<List<ActivityParticipantDto>>(response.data)
    }

    override suspend fun getMyActivities(
        kind: String,
        limit: Int,
        offset: Int
    ): List<MyActivityDto> {
        val response = client.postgrest.rpc(
            function = "get_my_activities",
            parameters = ActivityRpcParams.forMyActivities(
                kind = kind,
                limit = limit,
                offset = offset
            )
        )
        return json.decodeFromString<List<MyActivityDto>>(response.data)
    }

    override suspend fun createActivity(payload: ActivityFormPayload): ActivityDto {
        val response = client.postgrest.rpc(
            function = "create_activity",
            parameters = ActivityRpcParams.forCreate(payload)
        )
        return json.decodeFromString<ActivityDto>(response.data)
    }

    override suspend fun editActivity(
        activityId: String,
        payload: ActivityFormPayload
    ): ActivityDto {
        val response = client.postgrest.rpc(
            function = "edit_activity",
            parameters = ActivityRpcParams.forEdit(activityId, payload)
        )
        return json.decodeFromString<ActivityDto>(response.data)
    }

    override suspend fun cancelActivity(activityId: String): String {
        val response = client.postgrest.rpc(
            function = "cancel_activity",
            parameters = ActivityRpcParams.forCancel(activityId)
        )
        val ack = json.decodeFromString<CancelActivityAckDto>(response.data)
        return ack.status ?: "cancelled"
    }

    override suspend fun joinActivity(activityId: String) {
        client.postgrest.rpc(
            function = "join_activity",
            parameters = ActivityRpcParams.forParticipation(activityId)
        )
    }

    override suspend fun leaveActivity(activityId: String) {
        client.postgrest.rpc(
            function = "leave_activity",
            parameters = ActivityRpcParams.forParticipation(activityId)
        )
    }

    override suspend fun isUserJoined(activityId: String, userId: String): Boolean {
        val response = client.postgrest.from("activity_participants")
            .select(io.github.jan.supabase.postgrest.query.Columns.list("activity_id")) {
                filter {
                    eq("activity_id", activityId)
                    eq("user_id", userId)
                }
            }
        return json.decodeFromString<List<ActivityParticipantRefDto>>(response.data).isNotEmpty()
    }

    /** Hasil `[]` berarti tidak tersedia / hidden (RLS), bukan error. */
    override suspend fun fetchActivity(activityId: String): ActivityDto? {
        val response = client.postgrest.from("activities").select {
            filter { eq("id", activityId) }
        }
        return json.decodeFromString<List<ActivityDto>>(response.data).firstOrNull()
    }

    override suspend fun uploadActivityPoster(
        userId: String,
        poster: ProcessedActivityPoster
    ): String {
        require(userId.isNotBlank()) { "ID pengguna tidak valid." }
        require(poster.bytes.isNotEmpty()) { "Data poster kosong." }
        require(poster.bytes.size <= 2 * 1024 * 1024) { "Ukuran poster melebihi 2 MiB." }

        val path = "$userId/${UUID.randomUUID()}.${poster.extension}"
        val contentType = when (poster.mimeType) {
            "image/jpeg" -> ContentType.Image.JPEG
            "image/png" -> ContentType.Image.PNG
            "image/webp" -> ContentType("image", "webp")
            else -> throw IllegalArgumentException("Format poster tidak didukung.")
        }

        client.storage
            .from("activity-posters")
            .upload(path, poster.bytes) {
                upsert = false
                this.contentType = contentType
            }

        return path
    }
}
