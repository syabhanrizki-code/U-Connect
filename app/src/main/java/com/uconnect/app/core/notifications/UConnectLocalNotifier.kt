package com.uconnect.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.uconnect.app.MainActivity
import com.uconnect.app.R
import com.uconnect.app.data.repository.NotificationRepository
import com.uconnect.app.data.repository.NotificationWithActor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

object UConnectLocalNotifier {

    private const val CHANNEL_ID = "uconnect_activity_updates"
    private const val CHANNEL_NAME = "Aktivitas & Diskusi U-Connect"
    private const val CHANNEL_DESCRIPTION =
        "Notifikasi komentar baru pada diskusi dan peserta baru pada kegiatan Anda."
    private const val PREFS_NAME = "uconnect_local_notif"
    private const val KEY_INITIALIZED = "initialized"
    private const val KEY_SEEN_IDS = "seen_ids"
    private const val MAX_SEEN_IDS = 100
    private const val POLL_INTERVAL_MS = 15_000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESCRIPTION
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showSystemNotification(
        context: Context,
        notificationId: String,
        title: String,
        message: String
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notifications)
            .setColor(0xFF047857.toInt())
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(notificationId.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore cleanly.
        }
    }

    fun clearSeenNotifications(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    internal fun processFetchedNotifications(
        context: Context,
        items: List<NotificationWithActor>
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet())
            ?.toMutableSet()
            ?: mutableSetOf()

        if (!initialized) {
            val initialIds = items.map { it.notification.id }
                .distinct()
                .take(MAX_SEEN_IDS)
                .toSet()
            prefs.edit()
                .putBoolean(KEY_INITIALIZED, true)
                .putStringSet(KEY_SEEN_IDS, initialIds)
                .apply()
            return
        }

        val unseenUnread = items.filter {
            it.notification.readAt == null && it.notification.id !in seenIds
        }

        if (unseenUnread.isEmpty()) return

        unseenUnread.asReversed().forEach { item ->
            val (title, message) = formatNotificationCopy(item)
            showSystemNotification(
                context = context,
                notificationId = item.notification.id,
                title = title,
                message = message
            )
            seenIds.add(item.notification.id)
        }

        val trimmedIds = (items.map { it.notification.id } + seenIds)
            .distinct()
            .take(MAX_SEEN_IDS)
            .toSet()

        prefs.edit()
            .putStringSet(KEY_SEEN_IDS, trimmedIds)
            .apply()
    }

    internal fun formatNotificationCopy(item: NotificationWithActor): Pair<String, String> {
        val actorName = item.actor?.name?.takeIf { it.isNotBlank() } ?: "Mahasiswa"
        return when (item.notification.kind) {
            "new_comment" -> "Komentar Baru di Diskusi Anda" to
                "$actorName mengomentari diskusi Anda."
            "new_participant" -> "Peserta Baru Bergabung" to
                "$actorName bergabung pada kegiatan Anda."
            else -> "Notifikasi U-Connect" to
                "$actorName berinteraksi dengan aktivitas Anda."
        }
    }

    internal const val DEFAULT_POLL_INTERVAL_MS = POLL_INTERVAL_MS
}

@Composable
fun UConnectNotificationMonitor(isActiveSession: Boolean) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val repository = remember { NotificationRepository() }
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(isActiveSession) {
        if (!isActiveSession) return@LaunchedEffect

        UConnectLocalNotifier.ensureChannel(appContext)

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasRequestedPermission &&
            !UConnectLocalNotifier.hasNotificationPermission(appContext)
        ) {
            hasRequestedPermission = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        while (isActive) {
            try {
                val items = repository.fetchNotifications(limit = 10, offset = 0)
                UConnectLocalNotifier.processFetchedNotifications(appContext, items)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Transient network/session error; retry on next poll interval.
            }
            delay(UConnectLocalNotifier.DEFAULT_POLL_INTERVAL_MS)
        }
    }
}
