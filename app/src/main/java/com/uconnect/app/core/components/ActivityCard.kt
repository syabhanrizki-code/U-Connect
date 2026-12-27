package com.uconnect.app.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.theme.UConnectSpacing
import com.uconnect.app.core.theme.UConnectTheme

private val CampusEventAccent = Color(0xFF0F766E)
private val OpenActivityAccent = Color(0xFF059669)
private val DateBadgeRegex = Regex("""\b(\d{1,2})\s+([A-Za-z]{3})""")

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
    modifier: Modifier = Modifier,
    posterPath: String? = null
) {
    val cleanPoster = posterPath?.trim()?.takeIf { it.isNotEmpty() }
    val accentColor = when {
        status == ActivityStatusUi.CANCELLED -> MaterialTheme.colorScheme.error
        status == ActivityStatusUi.ENDED -> MaterialTheme.colorScheme.outline
        type == ActivityTypeUi.CAMPUS_EVENT -> CampusEventAccent
        else -> OpenActivityAccent
    }

    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    ) {
        if (cleanPoster != null) {
            // Varian 1: Dengan Poster — Banner 16:9 di atas + chip melayang halus
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                ) {
                    ActivityPosterImage(
                        posterPath = cleanPoster,
                        contentDescription = "Poster $title",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gradient scrim tipis agar chip selalu terbaca jelas
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.36f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.28f)
                                    )
                                )
                            )
                    )

                    FlowRow(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ActivityTypeLabel(type = type)
                        if (status != ActivityStatusUi.ACTIVE) {
                            ActivityStatusLabel(status = status)
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Text(
                            text = categoryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    ActivityMetaRow(
                        iconRes = R.drawable.ic_schedule,
                        contentDescription = "Waktu",
                        text = timeWibLabel,
                        iconTint = accentColor
                    )

                    ActivityMetaRow(
                        iconRes = R.drawable.ic_location_on,
                        contentDescription = "Lokasi",
                        text = location,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Varian 2: Tanpa Poster — Garis aksen kiri + badge tanggal kalender mini
            val dateBadge = remember(timeWibLabel) { extractDateBadge(timeWibLabel) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.11f),
                        contentColor = accentColor,
                        modifier = Modifier.width(52.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (dateBadge != null) {
                                Text(
                                    text = dateBadge.first,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                                Text(
                                    text = dateBadge.second,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_calendar_month),
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ActivityTypeLabel(type = type)
                            if (status != ActivityStatusUi.ACTIVE) {
                                ActivityStatusLabel(status = status)
                            }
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
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        ActivityMetaRow(
                            iconRes = R.drawable.ic_schedule,
                            contentDescription = "Waktu",
                            text = timeWibLabel,
                            iconTint = accentColor
                        )

                        ActivityMetaRow(
                            iconRes = R.drawable.ic_location_on,
                            contentDescription = "Lokasi",
                            text = location,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityMetaRow(
    iconRes: Int,
    contentDescription: String,
    text: String,
    iconTint: Color
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(UConnectSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun extractDateBadge(timeWibLabel: String): Pair<String, String>? {
    val match = DateBadgeRegex.find(timeWibLabel) ?: return null
    val day = match.groupValues[1].padStart(2, '0')
    val month = match.groupValues[2].uppercase()
    return day to month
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
