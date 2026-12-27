package com.uconnect.app.core.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uconnect.app.R
import com.uconnect.app.core.config.SupabaseClientProvider
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class AvatarSize(val dp: Dp) {
    XSMALL(24.dp),
    SMALL(32.dp),
    MEDIUM(40.dp),
    LARGE(56.dp),
    XLARGE(80.dp)
}

object AvatarPhotoCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    fun get(path: String): ImageBitmap? = cache[path]

    fun put(path: String, bitmap: ImageBitmap) {
        if (cache.size > 80) {
            cache.clear()
        }
        cache[path] = bitmap
    }

    fun clear() {
        cache.clear()
    }
}

@Composable
fun UserAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: AvatarSize = AvatarSize.MEDIUM,
    photoPath: String? = null
) {
    val isPreview = LocalInspectionMode.current
    val cleanPath = photoPath?.trim()?.takeIf { it.isNotEmpty() }
    var bitmap by remember(cleanPath) {
        mutableStateOf(cleanPath?.let { AvatarPhotoCache.get(it) })
    }

    LaunchedEffect(cleanPath, isPreview) {
        if (isPreview || cleanPath == null || bitmap != null) return@LaunchedEffect
        try {
            val loaded = withContext(Dispatchers.IO) {
                val bytes = SupabaseClientProvider.client.storage
                    .from("profile-photos")
                    .downloadAuthenticated(cleanPath)
                if (bytes.isNotEmpty()) {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } else {
                    null
                }
            }
            if (loaded != null) {
                AvatarPhotoCache.put(cleanPath, loaded)
                bitmap = loaded
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Fallback ke inisial jika foto gagal dimuat atau tidak memiliki izin.
        }
    }

    val initials = extractInitials(name)
    val textStyle = when (size) {
        AvatarSize.XSMALL -> MaterialTheme.typography.labelSmall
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
            val currentBitmap = bitmap
            if (currentBitmap != null) {
                Image(
                    bitmap = currentBitmap,
                    contentDescription = "Foto profil $name",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (initials.isNotEmpty()) {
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
