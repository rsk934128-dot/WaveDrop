package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.data.MediaItem
import com.example.data.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class MediaInspector(private val context: Context) {

    private val thumbnailCache = object : LruCache<String, Bitmap>(32) {}

    suspend fun inspectUri(uri: Uri, forcedKind: MediaKind? = null): MediaItem? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = "File_${System.currentTimeMillis()}"
                var sizeBytes = 0L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex >= 0) {
                            displayName = cursor.getString(nameIndex) ?: displayName
                        }
                        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                            sizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }

                val detectedMime = resolver.getType(uri)
                val lowerName = displayName.lowercase()
                val inferredKind = forcedKind ?: when {
                    detectedMime?.startsWith("video/") == true -> MediaKind.VIDEO
                    detectedMime?.startsWith("audio/") == true -> MediaKind.AUDIO
                    detectedMime?.startsWith("image/") == true -> MediaKind.IMAGE
                    detectedMime == "application/vnd.android.package-archive" ||
                        lowerName.endsWith(".apk") -> MediaKind.APP
                    lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") ||
                        lowerName.endsWith(".mov") || lowerName.endsWith(".webm") ||
                        lowerName.endsWith(".avi") -> MediaKind.VIDEO
                    lowerName.endsWith(".mp3") || lowerName.endsWith(".wav") ||
                        lowerName.endsWith(".m4a") || lowerName.endsWith(".aac") ||
                        lowerName.endsWith(".ogg") || lowerName.endsWith(".flac") -> MediaKind.AUDIO
                    lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                        lowerName.endsWith(".png") || lowerName.endsWith(".webp") ||
                        lowerName.endsWith(".gif") || lowerName.endsWith(".heic") -> MediaKind.IMAGE
                    else -> MediaKind.FILE
                }

                val mimeType = detectedMime ?: when (inferredKind) {
                    MediaKind.VIDEO -> "video/mp4"
                    MediaKind.AUDIO -> "audio/mpeg"
                    MediaKind.IMAGE -> "image/jpeg"
                    MediaKind.APP -> "application/vnd.android.package-archive"
                    MediaKind.FILE -> "application/octet-stream"
                }

                var durationMs = 0L
                var resolution: String? = null
                var subtitle: String? = null

                when (inferredKind) {
                    MediaKind.VIDEO, MediaKind.AUDIO -> {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri)
                            durationMs = retriever.extractMetadata(
                                MediaMetadataRetriever.METADATA_KEY_DURATION
                            )?.toLongOrNull() ?: 0L

                            if (inferredKind == MediaKind.VIDEO) {
                                val w = retriever.extractMetadata(
                                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                                )?.toIntOrNull()
                                val h = retriever.extractMetadata(
                                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                                )?.toIntOrNull()
                                if (w != null && h != null && w > 0 && h > 0) {
                                    resolution = "${w}x${h}"
                                }
                            }
                        } catch (_: Throwable) {
                            // Ignore metadata failures on uncommon containers
                        } finally {
                            runCatching { retriever.release() }
                        }
                    }

                    MediaKind.IMAGE -> {
                        runCatching {
                            resolver.openInputStream(uri)?.use { stream ->
                                val opts = BitmapFactory.Options().apply {
                                    inJustDecodeBounds = true
                                }
                                BitmapFactory.decodeStream(stream, null, opts)
                                if (opts.outWidth > 0 && opts.outHeight > 0) {
                                    resolution = "${opts.outWidth}x${opts.outHeight}"
                                }
                            }
                        }
                    }

                    MediaKind.APP -> {
                        subtitle = "APK"
                    }

                    MediaKind.FILE -> {
                        val ext = displayName.substringAfterLast('.', "").uppercase()
                        if (ext.isNotBlank() && ext.length <= 6) {
                            subtitle = ext
                        }
                    }
                }

                MediaItem(
                    id = "${uri}_${UUID.randomUUID()}",
                    uri = uri,
                    displayName = displayName,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    mimeType = mimeType,
                    kind = inferredKind,
                    resolution = resolution,
                    subtitle = subtitle
                )
            }.getOrNull()
        }

    suspend fun getVideoThumbnail(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val key = "vid_$uri"
        thumbnailCache.get(key)?.let { return@withContext it }

        val bitmap = runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(
                    500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.frameAtTime
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()

        if (bitmap != null) {
            thumbnailCache.put(key, bitmap)
        }
        bitmap
    }

    suspend fun getImageThumbnail(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val key = "img_$uri"
        thumbnailCache.get(key)?.let { return@withContext it }

        val bitmap = runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            var sampleSize = 1
            val maxDim = 256
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }.getOrNull()

        if (bitmap != null) {
            thumbnailCache.put(key, bitmap)
        }
        bitmap
    }
}
