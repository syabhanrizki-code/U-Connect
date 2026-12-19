package com.uconnect.app.core.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class ActivityTypeUi(val label: String) {
    CAMPUS_EVENT("Event Kampus"),
    OPEN_ACTIVITY("Aktivitas Terbuka")
}

@Composable
fun ActivityTypeLabel(
    type: ActivityTypeUi,
    modifier: Modifier = Modifier
) {
    val containerColor = when (type) {
        ActivityTypeUi.CAMPUS_EVENT -> MaterialTheme.colorScheme.tertiaryContainer
        ActivityTypeUi.OPEN_ACTIVITY -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when (type) {
        ActivityTypeUi.CAMPUS_EVENT -> MaterialTheme.colorScheme.onTertiaryContainer
        ActivityTypeUi.OPEN_ACTIVITY -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = type.label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}