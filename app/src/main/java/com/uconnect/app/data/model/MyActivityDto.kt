package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO khusus untuk RPC get_my_activities (UI-09 / WP-09).
 * Saat is_hidden = true, server mengirim null untuk field konten agar tidak bocor.
 */
@Serializable
data class MyActivityDto(
    val id: String,
    @SerialName("created_by")
    val createdBy: String? = null,
    val title: String? = null,
    val description: String? = null,
    val type: String? = null,
    val category: String? = null,
    @SerialName("start_at")
    val startAt: String? = null,
    @SerialName("end_at")
    val endAt: String? = null,
    val location: String? = null,
    @SerialName("poster_path")
    val posterPath: String? = null,
    val status: String? = null,
    @SerialName("is_hidden")
    val isHidden: Boolean = false,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("effective_status")
    val effectiveStatus: String? = null,
    @SerialName("server_now")
    val serverNow: String? = null
)
