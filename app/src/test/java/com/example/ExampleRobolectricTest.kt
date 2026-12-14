package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FormatUtils
import com.example.data.ShareManifest
import com.example.data.RemoteMediaItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read WaveDrop app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("WaveDrop", appName)
    }

    @Test
    fun `format bytes and duration work accurately`() {
        assertEquals("512 KB", FormatUtils.formatBytes(512L * 1024L))
        assertEquals("2.5 MB", FormatUtils.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("3:05", FormatUtils.formatDuration(185_000L))
    }

    @Test
    fun `manifest round trips via kotlinx serialization`() {
        val manifest = ShareManifest(
            deviceName = "Pixel",
            sessionCode = "4821",
            items = listOf(
                RemoteMediaItem(
                    index = 0,
                    name = "clip.mp4",
                    sizeBytes = 1_048_576L,
                    durationMs = 12_000L,
                    mimeType = "video/mp4",
                    kind = "VIDEO"
                )
            )
        )
        val encoded = Json.encodeToString(manifest)
        val decoded = Json.decodeFromString<ShareManifest>(encoded)
        assertEquals(manifest, decoded)
    }
}
