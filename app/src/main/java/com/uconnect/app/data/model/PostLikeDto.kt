package com.uconnect.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PostLikeRowDto(
    @SerialName("post_id")
    val postId: String,
    @SerialName("user_id")
    val userId: String
)

@Serializable
data class TogglePostLikeAckDto(
    @SerialName("post_id")
    val postId: String,
    val liked: Boolean,
    @SerialName("like_count")
    val likeCount: Int
)
