package com.uconnect.app.core.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uconnect.app.R

enum class AvatarSize(val dp: Dp) {
    SMALL(32.dp),
    MEDIUM(40.dp),
    LARGE(56.dp),
    XLARGE(80.dp)
}

@Composable
fun UserAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: AvatarSize = AvatarSize.MEDIUM
) {
    val initials = extractInitials(name)
    val textStyle = when (size) {
        AvatarSize.SMALL -> MaterialTheme.typography.labelMedium
        AvatarSize.MEDIUM -> MaterialTheme.typography.labelLarge
        AvatarSize.LARGE -> MaterialTheme.typography.titleMedium
        AvatarSize.XLARGE -> MaterialTheme.typography.headlineSmall
    }

    Surface(
        modifier = modifier.size(size.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (initials.isNotEmpty()) {
                Text(
                    text = initials,
                    style = textStyle,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person),
                    contentDescription = "Avatar pengguna",
                    modifier = Modifier.size(size.dp * 0.55f)
                )
            }
        }
    }
}

private fun extractInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> ""
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}