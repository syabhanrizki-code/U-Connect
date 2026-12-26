package com.uconnect.app.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing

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
    val shortProgram = formatShortProgramTag(authorSubtitle)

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
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = authorName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (shortProgram != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Text(
                            text = shortProgram,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "›",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.labelLarge,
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
    authorPhotoPath: String? = null
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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

            if (commentCount != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_forum),
                        contentDescription = "Jumlah komentar",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$commentCount komentar",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}