package project.uconnectsandbox.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.uconnect.app.core.theme.UConnectBackground
import com.uconnect.app.core.theme.UConnectError
import com.uconnect.app.core.theme.UConnectErrorContainer
import com.uconnect.app.core.theme.UConnectInverseOnSurface
import com.uconnect.app.core.theme.UConnectInversePrimary
import com.uconnect.app.core.theme.UConnectInverseSurface
import com.uconnect.app.core.theme.UConnectOnBackground
import com.uconnect.app.core.theme.UConnectOnError
import com.uconnect.app.core.theme.UConnectOnErrorContainer
import com.uconnect.app.core.theme.UConnectOnPrimary
import com.uconnect.app.core.theme.UConnectOnPrimaryContainer
import com.uconnect.app.core.theme.UConnectOnSecondary
import com.uconnect.app.core.theme.UConnectOnSecondaryContainer
import com.uconnect.app.core.theme.UConnectOnSurface
import com.uconnect.app.core.theme.UConnectOnSurfaceVariant
import com.uconnect.app.core.theme.UConnectOnTertiary
import com.uconnect.app.core.theme.UConnectOnTertiaryContainer
import com.uconnect.app.core.theme.UConnectOutline
import com.uconnect.app.core.theme.UConnectOutlineVariant
import com.uconnect.app.core.theme.UConnectPrimary
import com.uconnect.app.core.theme.UConnectPrimaryContainer
import com.uconnect.app.core.theme.UConnectScrim
import com.uconnect.app.core.theme.UConnectSecondary
import com.uconnect.app.core.theme.UConnectSecondaryContainer
import com.uconnect.app.core.theme.UConnectShapes
import com.uconnect.app.core.theme.UConnectSurface
import com.uconnect.app.core.theme.UConnectSurfaceContainer
import com.uconnect.app.core.theme.UConnectSurfaceContainerHigh
import com.uconnect.app.core.theme.UConnectSurfaceContainerHighest
import com.uconnect.app.core.theme.UConnectSurfaceContainerLow
import com.uconnect.app.core.theme.UConnectSurfaceContainerLowest
import com.uconnect.app.core.theme.UConnectSurfaceVariant
import com.uconnect.app.core.theme.UConnectTertiary
import com.uconnect.app.core.theme.UConnectTertiaryContainer
import com.uconnect.app.core.theme.UConnectTypography

private val UConnectLightColorScheme = lightColorScheme(
    primary = UConnectPrimary,
    onPrimary = UConnectOnPrimary,
    primaryContainer = UConnectPrimaryContainer,
    onPrimaryContainer = UConnectOnPrimaryContainer,
    secondary = UConnectSecondary,
    onSecondary = UConnectOnSecondary,
    secondaryContainer = UConnectSecondaryContainer,
    onSecondaryContainer = UConnectOnSecondaryContainer,
    tertiary = UConnectTertiary,
    onTertiary = UConnectOnTertiary,
    tertiaryContainer = UConnectTertiaryContainer,
    onTertiaryContainer = UConnectOnTertiaryContainer,
    background = UConnectBackground,
    onBackground = UConnectOnBackground,
    surface = UConnectSurface,
    onSurface = UConnectOnSurface,
    surfaceVariant = UConnectSurfaceVariant,
    onSurfaceVariant = UConnectOnSurfaceVariant,
    surfaceContainerLowest = UConnectSurfaceContainerLowest,
    surfaceContainerLow = UConnectSurfaceContainerLow,
    surfaceContainer = UConnectSurfaceContainer,
    surfaceContainerHigh = UConnectSurfaceContainerHigh,
    surfaceContainerHighest = UConnectSurfaceContainerHighest,
    outline = UConnectOutline,
    outlineVariant = UConnectOutlineVariant,
    error = UConnectError,
    onError = UConnectOnError,
    errorContainer = UConnectErrorContainer,
    onErrorContainer = UConnectOnErrorContainer,
    inverseSurface = UConnectInverseSurface,
    inverseOnSurface = UConnectInverseOnSurface,
    inversePrimary = UConnectInversePrimary,
    scrim = UConnectScrim
)

@Composable
fun UConnectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UConnectLightColorScheme,
        typography = UConnectTypography,
        shapes = UConnectShapes,
        content = content
    )
}