package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NotificationDto(
    val id: String,
    @SerialName("recipient_id")
    val recipientId: String,
    val kind: String,
    @SerialName("target_id")
    val targetId: String,
    @SerialName("source_actor_id")
    val sourceActorId: String,
    @SerialName("created_at")
    val createdAt: String,
    @SerialName("read_at")
    val readAt: String? = null
)