package com.uconnect.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class UnreadCountDto(
    val count: Int = 0
)