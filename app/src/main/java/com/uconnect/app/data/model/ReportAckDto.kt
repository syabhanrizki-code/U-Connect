package com.uconnect.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ReportAckDto(
    val id: String,
    val status: String = "pending"
)