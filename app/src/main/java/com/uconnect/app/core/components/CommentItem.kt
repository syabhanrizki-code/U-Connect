package com.uconnect.app.core.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@Composable
fun CommentItem(
    authorName: String?,
    timestampLabel: String,
    body: String,
    isOwnComment: Boolean,
    onDeleteClick: () -> Unit,
    onReportClick: () -> Unit,
    modifier: Modifier = Modifier,
    authorPhotoPath: String? = null
) {
    val displayAuthor = authorName?.takeIf { it.isNotBlank() } ?: "Mahasiswa tidak tersedia"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = UConnectSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md),
        verticalAlignment = Alignment.Top
    ) {
        UserAvatar(
            name = authorName.orEmpty(),
            size = AvatarSize.SMALL,
            photoPath = authorPhotoPath,
            modifier = Modifier.padding(top = 2.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayAuthor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• $timestampLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (isOwnComment) {
            IconButton(onClick = onDeleteClick) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_delete),
                    contentDescription = "Hapus komentar",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            IconButton(onClick = onReportClick) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_flag),
                    contentDescription = "Laporkan komentar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, name = "320dp Narrow")
@Preview(showBackground = true, widthDp = 360, name = "360dp Standard")
@Preview(showBackground = true, widthDp = 412, fontScale = 1.3f, name = "412dp Large Font")
@Composable
private fun CommentItemPreview() {
    UConnectTheme {
        Column(modifier = Modifier.padding(horizontal = UConnectSpacing.lg)) {
            CommentItem(
                authorName = "Dimas Pratama",
                timestampLabel = "5 mnt lalu",
                body = "Di lantai 2 Perpustakaan Pusat UIKA biasanya sepi dan banyak stopkontak.",
                isOwnComment = false,
                onDeleteClick = {},
                onReportClick = {}
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CommentItem(
                authorName = "Kevin",
                timestampLabel = "Baru saja",
                body = "Terima kasih infonya! Nanti sore saya langsung ke sana.",
                isOwnComment = true,
                onDeleteClick = {},
                onReportClick = {}
            )
        }
    }
}