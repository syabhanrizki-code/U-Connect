
package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MeDto(
    val id: String,
    val email: String,

    @SerialName("email_confirmed")
    val emailConfirmed: Boolean,

    val status: String,
    val role: String? = null,

    @SerialName("server_now")
    val serverNow: String,

    val npm: String? = null,
    val profile: ProfileDto? = null
)

@Serializable
data class ProfileDto(
    val id: String,
    val name: String? = null,
    val faculty: String? = null,
    val program: String? = null,
    val cohort: Int? = null,

    @SerialName("photo_path")
    val photoPath: String? = null
)
