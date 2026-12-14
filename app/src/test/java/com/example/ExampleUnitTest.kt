package com.example

import com.example.data.FormatUtils
import com.example.data.MediaKind
import com.example.data.RemoteMediaItem
import com.example.data.ShareManifest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun format_bytes_and_duration_work_accurately() {
        assertEquals("512 KB", FormatUtils.formatBytes(512L * 1024L))
        assertEquals("2.5 MB", FormatUtils.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("3:05", FormatUtils.formatDuration(185_000L))
    }

    @Test
    fun manifest_round_trips_all_media_kinds() {
        val manifest = ShareManifest(
            deviceName = "Pixel",
            sessionCode = "4821",
            items = listOf(
                RemoteMediaItem(0, "clip.mp4", 1_048_576L, 12_000L, "video/mp4", MediaKind.VIDEO.name),
                RemoteMediaItem(1, "song.mp3", 512_000L, 180_000L, "audio/mpeg", MediaKind.AUDIO.name),
                RemoteMediaItem(2, "photo.jpg", 256_000L, 0L, "image/jpeg", MediaKind.IMAGE.name),
                RemoteMediaItem(3, "WaveDrop_1.0.apk", 8_388_608L, 0L, "application/vnd.android.package-archive", MediaKind.APP.name),
                RemoteMediaItem(4, "notes.pdf", 128_000L, 0L, "application/pdf", MediaKind.FILE.name)
            )
        )
        val encoded = Json.encodeToString(manifest)
        val decoded = Json.decodeFromString<ShareManifest>(encoded)
        assertEquals(manifest, decoded)
    }
}
