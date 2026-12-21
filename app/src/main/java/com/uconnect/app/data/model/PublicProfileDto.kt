package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PublicProfileDto(
    val id: String,
    val name: String? = null,
    val faculty: String? = null,
    val program: String? = null,
    val cohort: Int? = null,

    @SerialName("photo_path")
    val photoPath: String? = null
)
