package com.uconnect.app.core.components


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.uconnect.app.R

enum class ActivityStatusUi(val label: String) {
    ACTIVE("Aktif"),
    CANCELLED("Dibatalkan"),
    ENDED("Selesai")
}

@Composable
fun ActivityStatusLabel(
    status: ActivityStatusUi,
    modifier: Modifier = Modifier
) {
    val containerColor = when (status) {
        ActivityStatusUi.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
        ActivityStatusUi.CANCELLED -> MaterialTheme.colorScheme.errorContainer
        ActivityStatusUi.ENDED -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (status) {
        ActivityStatusUi.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
        ActivityStatusUi.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
        ActivityStatusUi.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconRes = when (status) {
        ActivityStatusUi.ACTIVE -> R.drawable.ic_check
        ActivityStatusUi.CANCELLED -> R.drawable.ic_close
        ActivityStatusUi.ENDED -> R.drawable.ic_schedule
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}