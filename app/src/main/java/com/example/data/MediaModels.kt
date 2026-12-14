package com.example.data

import android.net.Uri
import kotlinx.serialization.Serializable
import java.util.Locale

enum class MediaKind {
    VIDEO,
    AUDIO,
    IMAGE,
    APP,
    FILE
}

data class MediaItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val mimeType: String,
    val kind: MediaKind,
    val resolution: String? = null,
    val subtitle: String? = null,
    val packageName: String? = null
)

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val sourceApkPath: String,
    val sizeBytes: Long,
    val isSystemApp: Boolean
)

@Serializable
data class RemoteMediaItem(
    val index: Int,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val mimeType: String,
    val kind: String
)

@Serializable
data class ShareManifest(
    val deviceName: String,
    val sessionCode: String,
    val items: List<RemoteMediaItem>
)

data class DiscoveredPeer(
    val serviceName: String,
    val deviceName: String,
    val sessionCode: String,
    val host: String,
    val port: Int
)

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
