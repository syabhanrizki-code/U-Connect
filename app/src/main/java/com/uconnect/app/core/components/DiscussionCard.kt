package com.uconnect.app.core.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uconnect.app.core.theme.UConnectSpacing

private val LikeRedColor = Color(0xFFEF4444)

data class DiscussionReplyPreviewUi(
    val authorName: String,
    val authorPhotoPath: String? = null,
    val timestampLabel: String,
    val body: String
)

/**
 * Singkatan ringkas program studi untuk tag di header diskusi:
 * - 1 kata pendek (<= 10 huruf, mis. "Manajemen", "TI") ditampilkan langsung.
 * - Multi-kata (mis. "Teknik Informatika" -> "TI", "Pendidikan Agama Islam" -> "PAI")
 *   diambil huruf awal tiap kata (mengabaikan kata sambung), maks. 4 huruf kapital.
 */
fun formatShortProgramTag(rawProgram: String?): String? {
    val clean = rawProgram?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size == 1) {
        return if (clean.length <= 10) clean else clean.take(4).uppercase()
    }
    val stopWords = setOf("dan", "di", "ke", "dari", "yang", "of", "and")
    val significant = words.filterNot { it.lowercase() in stopWords }.ifEmpty { words }
    val abbr = significant.mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .take(4)
    return abbr.ifBlank { clean.take(4).uppercase() }
}

@Composable
fun DiscussionAuthorHeader(
    authorName: String,
    authorSubtitle: String?,
    timestampLabel: String,
    categoryLabel: String,
    authorPhotoPath: String? = null,
    avatarSize: AvatarSize = AvatarSize.SMALL,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = authorName,
            size = avatarSize,
            photoPath = authorPhotoPath
        )
        DiscussionAuthorMeta(
            authorName = authorName,
            authorSubtitle = authorSubtitle,
            timestampLabel = timestampLabel,
            categoryLabel = categoryLabel,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DiscussionAuthorMeta(
    authorName: String,
    authorSubtitle: String?,
    timestampLabel: String,
    categoryLabel: String,
    modifier: Modifier = Modifier
) {
    val shortProgram = formatShortProgramTag(authorSubtitle)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = authorName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (shortProgram != null) {
                Text(
                    text = "· $shortProgram",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = "›",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = categoryLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = timestampLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Bar interaksi ala Threads: tombol Suka (♡/♥) dengan animasi pop + tombol Komentar (💬).
 */
@Composable
fun DiscussionActionBar(
    likeCount: Int,
    isLiked: Boolean,
    commentCount: Int,
    onLikeClick: (() -> Unit)? = null,
    onCommentClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "like_heart_scale"
    )
    val likeColor = if (isLiked) LikeRedColor else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (onLikeClick != null) Modifier.clickable(onClick = onLikeClick)
                    else Modifier
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = if (isLiked) "Batal suka" else "Suka",
                tint = likeColor,
                modifier = Modifier
                    .size(19.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    }
            )
            if (likeCount > 0) {
                Text(
                    text = likeCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isLiked) FontWeight.SemiBold else FontWeight.Medium,
                    color = likeColor
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (onCommentClick != null) Modifier.clickable(onClick = onCommentClick)
                    else Modifier
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = "Komentar",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            if (commentCount > 0) {
                Text(
                    text = commentCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun DiscussionCard(
    authorName: String,
    authorSubtitle: String?,
    timestampLabel: String,
    categoryLabel: String,
    title: String,
    bodySnippet: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    commentCount: Int? = null,
    authorPhotoPath: String? = null,
    latestReply: DiscussionReplyPreviewUi? = null,
    likeCount: Int = 0,
    isLiked: Boolean = false,
    onLikeClick: (() -> Unit)? = null
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier.padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.sm)
        ) {
            DiscussionAuthorHeader(
                authorName = authorName,
                authorSubtitle = authorSubtitle,
                timestampLabel = timestampLabel,
                categoryLabel = categoryLabel,
                authorPhotoPath = authorPhotoPath,
                avatarSize = AvatarSize.SMALL
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = bodySnippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Bar interaksi ala Threads (♡ Like + 💬 Komentar) sebagai pemisah alami sebelum balasan
            DiscussionActionBar(
                likeCount = likeCount,
                isLiked = isLiked,
                commentCount = commentCount ?: 0,
                onLikeClick = onLikeClick,
                onCommentClick = onClick
            )

            if (latestReply != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        UserAvatar(
                            name = latestReply.authorName,
                            size = AvatarSize.XSMALL,
                            photoPath = latestReply.authorPhotoPath
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = latestReply.authorName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "• ${latestReply.timestampLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            Text(
                                text = latestReply.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (commentCount != null && commentCount > 1) {
                                Text(
                                    text = "Lihat semua $commentCount balasan",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
