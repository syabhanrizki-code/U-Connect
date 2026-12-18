package com.uconnect.app.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing
import project.uconnectsandbox.core.theme.UConnectTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityCard(
    title: String,
    type: ActivityTypeUi,
    status: ActivityStatusUi,
    categoryLabel: String,
    timeWibLabel: String,
    location: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
            // Pakai FlowRow supaya aman di layar sempit 320 dp (tidak terpotong)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(UConnectSpacing.xs)
            ) {
                ActivityTypeLabel(type = type)
                ActivityStatusLabel(status = status)
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_schedule),
                    contentDescription = "Waktu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = timeWibLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_location_on),
                    contentDescription = "Lokasi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, name = "320dp Narrow")
@Preview(showBackground = true, widthDp = 360, name = "360dp Standard")
@Preview(showBackground = true, widthDp = 412, name = "412dp Wide")
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f, name = "360dp Large Font")
@Composable
private fun ActivityCardPreview() {
    UConnectTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ActivityCard(
                title = "Workshop Android Jetpack Compose Bersama Komunitas PPB UIKA",
                type = ActivityTypeUi.CAMPUS_EVENT,
                status = ActivityStatusUi.ACTIVE,
                categoryLabel = "Akademik",
                timeWibLabel = "Sab, 20 Des • 09:00–12:00 WIB",
                location = "Aula Fakultas Teknik UIKA",
                onClick = {}
            )
            ActivityCard(
                title = "Belajar Bareng Kotlin & Supabase",
                type = ActivityTypeUi.OPEN_ACTIVITY,
                status = ActivityStatusUi.CANCELLED,
                categoryLabel = "Organisasi",
                timeWibLabel = "Min, 21 Des • 13:00–15:00 WIB",
                location = "Perpustakaan Pusat Lt. 2",
                onClick = {}
            )
        }
    }
}