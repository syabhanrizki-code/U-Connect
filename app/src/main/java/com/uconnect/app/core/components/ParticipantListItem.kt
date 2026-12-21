package com.uconnect.app.core.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

@Composable
fun ParticipantListItem(
    name: String?,
    program: String?,
    cohort: String?,
    modifier: Modifier = Modifier,
    roleTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val displayName = name?.takeIf { it.isNotBlank() } ?: "Mahasiswa tidak tersedia"
    val subtitleParts = buildList {
        program?.takeIf { it.isNotBlank() }?.let { add(it) }
        cohort?.takeIf { it.isNotBlank() }?.let { add("Angkatan $it") }
    }
    val subtitle = subtitleParts.joinToString(" • ")

    val clickableModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }

    ListItem(
        modifier = clickableModifier.fillMaxWidth(),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        leadingContent = {
            UserAvatar(
                name = name.orEmpty(),
                size = AvatarSize.MEDIUM
            )
        },
        headlineContent = {
            Text(
                text = displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        supportingContent = if (subtitle.isNotEmpty()) {
            {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            null
        },
        trailingContent = if (!roleTag.isNullOrBlank()) {
            {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Text(
                        text = roleTag,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            null
        }
    )
}

@Preview(showBackground = true, widthDp = 320, name = "320dp Narrow")
@Preview(showBackground = true, widthDp = 360, name = "360dp Standard")
@Preview(showBackground = true, widthDp = 412, fontScale = 1.3f, name = "412dp Large Font")
@Composable
private fun ParticipantListItemPreview() {
    UConnectTheme {
        Column(verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)) {
            ParticipantListItem(
                name = "Aulia Rahma",
                program = "Sistem Informasi",
                cohort = "2023",
                roleTag = "Penyelenggara"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ParticipantListItem(
                name = "Dimas Pratama",
                program = "Teknik Informatika",
                cohort = "2024"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ParticipantListItem(
                name = null,
                program = null,
                cohort = null
            )
        }
    }
}