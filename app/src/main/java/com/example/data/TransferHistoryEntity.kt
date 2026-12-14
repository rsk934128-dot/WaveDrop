package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val mediaKind: String, // "VIDEO" or "AUDIO"
    val sizeBytes: Long,
    val direction: String, // "SENT" or "RECEIVED"
    val peerName: String,
    val method: String, // "WIFI_HTTP" or "QUICK_SHARE"
    val localUri: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)
