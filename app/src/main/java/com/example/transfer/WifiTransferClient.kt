package com.example.transfer

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.MediaKind
import com.example.data.RemoteMediaItem
import com.example.data.ShareManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class DownloadProgress(
    val currentFileIndex: Int = 0,
    val totalFiles: Int = 0,
    val currentFileName: String = "",
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L
)

data class DownloadedFileResult(
    val item: RemoteMediaItem,
    val savedUri: Uri
)

class WifiTransferClient(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchManifest(host: String, port: Int, code: String): Result<ShareManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("http://$host:$port/api/manifest?code=$code")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 10000
                    requestMethod = "GET"
                }
                try {
                    val status = conn.responseCode
                    if (status != HttpURLConnection.HTTP_OK) {
                        val errMsg = if (status == 403) "Invalid PIN code" else "HTTP $status"
                        throw IllegalStateException(errMsg)
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    json.decodeFromString<ShareManifest>(body)
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun downloadItems(
        host: String,
        port: Int,
        code: String,
        items: List<RemoteMediaItem>,
        onProgress: (DownloadProgress) -> Unit
    ): Result<List<DownloadedFileResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val results = mutableListOf<DownloadedFileResult>()
            val totalBatchBytes = items.sumOf { it.sizeBytes.coerceAtLeast(1L) }
            var batchBytesDone = 0L
            val startMs = System.currentTimeMillis()

            items.forEachIndexed { idx, remoteItem ->
                val url = URL("http://$host:$port/api/file/${remoteItem.index}?code=$code")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 30000
                    requestMethod = "GET"
                }

                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                        throw IllegalStateException("Failed downloading ${remoteItem.name} (${conn.responseCode})")
                    }

                    val savedUri = saveStreamToDevice(
                        remoteItem = remoteItem,
                        inputStream = BufferedInputStream(conn.inputStream, 65536),
                        onChunk = { delta ->
                            batchBytesDone += delta
                            val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000.0)
                                .coerceAtLeast(0.25)
                            val speed = (batchBytesDone / elapsedSec).toLong()
                            onProgress(
                                DownloadProgress(
                                    currentFileIndex = idx + 1,
                                    totalFiles = items.size,
                                    currentFileName = remoteItem.name,
                                    bytesTransferred = batchBytesDone,
                                    totalBytes = totalBatchBytes,
                                    speedBytesPerSec = speed
                                )
                            )
                        }
                    )
                    results.add(DownloadedFileResult(remoteItem, savedUri))
                } finally {
                    conn.disconnect()
                }
            }
            results
        }
    }

    private fun saveStreamToDevice(
        remoteItem: RemoteMediaItem,
        inputStream: BufferedInputStream,
        onChunk: (Long) -> Unit
    ): Uri {
        val kind = runCatching { MediaKind.valueOf(remoteItem.kind) }.getOrDefault(MediaKind.FILE)
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val (collection, relativeDir) = when (kind) {
                MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_MOVIES}/WaveDrop"
                MediaKind.AUDIO -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_MUSIC}/WaveDrop"
                MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_PICTURES}/WaveDrop"
                MediaKind.APP, MediaKind.FILE -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                    "${Environment.DIRECTORY_DOWNLOADS}/WaveDrop"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, remoteItem.name)
                put(MediaStore.MediaColumns.MIME_TYPE, remoteItem.mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create MediaStore entry")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        val read = inputStream.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        onChunk(read.toLong())
                    }
                    out.flush()
                } ?: throw IllegalStateException("Could not open MediaStore stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                return uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val subDir = when (kind) {
                MediaKind.VIDEO -> Environment.DIRECTORY_MOVIES
                MediaKind.AUDIO -> Environment.DIRECTORY_MUSIC
                MediaKind.IMAGE -> Environment.DIRECTORY_PICTURES
                MediaKind.APP, MediaKind.FILE -> Environment.DIRECTORY_DOWNLOADS
            }
            val targetDir = File(context.getExternalFilesDir(subDir), "WaveDrop").apply {
                mkdirs()
            }
            val targetFile = File(targetDir, remoteItem.name)
            FileOutputStream(targetFile).use { out ->
                val buffer = ByteArray(65536)
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    onChunk(read.toLong())
                }
                out.flush()
            }
            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
        }
    }
}
