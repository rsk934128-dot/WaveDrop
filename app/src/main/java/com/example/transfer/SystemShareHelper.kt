package com.example.transfer

import android.content.ClipData
import android.content.Context
import android.content.Intent
import com.example.data.MediaItem
import com.example.data.MediaKind

object SystemShareHelper {
    fun launchSystemShare(
        context: Context,
        items: List<MediaItem>,
        chooserTitle: String
    ) {
        if (items.isEmpty()) return

        val distinctKinds = items.map { it.kind }.toSet()
        val mimeType = if (distinctKinds.size == 1) {
            when (distinctKinds.first()) {
                MediaKind.VIDEO -> "video/*"
                MediaKind.AUDIO -> "audio/*"
                MediaKind.IMAGE -> "image/*"
                MediaKind.APP -> "application/vnd.android.package-archive"
                MediaKind.FILE -> "*/*"
            }
        } else {
            "*/*"
        }

        val shareIntent = if (items.size == 1) {
            val item = items.first()
            Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { mimeType }
                putExtra(Intent.EXTRA_STREAM, item.uri)
                clipData = ClipData.newRawUri(item.displayName, item.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val uris = ArrayList(items.map { it.uri })
            val clipData = ClipData.newRawUri(items.first().displayName, items.first().uri).apply {
                items.drop(1).forEach { addItem(ClipData.Item(it.uri)) }
            }
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                this.clipData = clipData
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
