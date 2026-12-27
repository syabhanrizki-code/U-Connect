package com.uconnect.app.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@Composable
fun NotificationItem(
    title: String,
    message: String,
    timestampLabel: String,
    isRead: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int = R.drawable.ic_notifications
) {
    val containerColor = if (isRead) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val iconContainerColor = if (isRead) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val iconTint = if (isRead) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    val borderColor = if (isRead) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    }

    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = containerColor
        ),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UConnectSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = iconContainerColor,
                contentColor = iconTint
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isRead) FontWeight.Medium else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isRead) {
                        Surface(
                            modifier = Modifier
                                .padding(start = UConnectSpacing.sm)
                                .size(8.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {}
                    }
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = timestampLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, name = "320dp Narrow")
@Preview(showBackground = true, widthDp = 360, name = "360dp Standard")
@Preview(showBackground = true, widthDp = 412, fontScale = 1.3f, name = "412dp Large Font")
@Composable
private fun NotificationItemPreview() {
    UConnectTheme {
        Column(
            modifier = Modifier.padding(UConnectSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UConnectSpacing.md)
        ) {
            NotificationItem(
                title = "Komentar Baru pada Diskusi",
                message = "Dimas Pratama mengomentari postingan Anda: \"Di lantai 2 Perpustakaan...\"",
                timestampLabel = "Baru saja",
                isRead = false,
                onClick = {}
            )
            NotificationItem(
                title = "Peserta Baru Bergabung",
                message = "Aulia Rahma bergabung pada Belajar Bareng Kotlin & Compose.",
                timestampLabel = "2 jam lalu",
                isRead = true,
                onClick = {}
            )
        }
    }
}