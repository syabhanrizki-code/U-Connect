package com.uconnect.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class OkAckDto(
    val ok: Boolean = true
)