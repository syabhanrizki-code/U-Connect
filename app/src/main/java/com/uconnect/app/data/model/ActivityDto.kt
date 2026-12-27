package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ActivityDto(
    val id: String,
    @SerialName("created_by")
    val createdBy: String,
    val title: String,
    val description: String = "",
    val type: String,
    val category: String,
    @SerialName("start_at")
    val startAt: String,
    @SerialName("end_at")
    val endAt: String,
    val location: String,
    @SerialName("poster_path")
    val posterPath: String? = null,
    val status: String,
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