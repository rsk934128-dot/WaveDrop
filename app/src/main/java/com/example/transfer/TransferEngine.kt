package com.example.transfer

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.example.data.AppDatabase
import com.example.data.DiscoveredPeer
import com.example.data.InstalledAppItem
import com.example.data.MediaItem
import com.example.data.MediaKind
import com.example.data.RemoteMediaItem
import com.example.data.ShareManifest
import com.example.data.TransferHistoryEntity
import com.example.data.TransferRepository
import com.example.media.InstalledAppsLoader
import com.example.media.MediaInspector
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ReceiveConnectionState {
    data object Idle : ReceiveConnectionState
    data object Connecting : ReceiveConnectionState
    data class Connected(
        val host: String,
        val port: Int,
        val code: String,
        val manifest: ShareManifest,
        val selectedIndices: Set<Int>
    ) : ReceiveConnectionState
    data class Downloading(
        val host: String,
        val port: Int,
        val code: String,
        val manifest: ShareManifest,
        val progress: DownloadProgress
    ) : ReceiveConnectionState
    data class Completed(
        val peerName: String,
        val savedFiles: List<DownloadedFileResult>
    ) : ReceiveConnectionState
    data class Error(val message: String) : ReceiveConnectionState
}

/**
 * Application-scoped singleton engine so active Wi-Fi sharing and file downloads
 * keep running seamlessly even when the user exits or backgrounds the Activity.
 */
class TransferEngine private constructor(private val appContext: Context) {

    private val engineScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val db = AppDatabase.getInstance(appContext)
    val repository = TransferRepository(appContext, db.transferHistoryDao())
    val mediaInspector = MediaInspector(appContext)
    val appsLoader = InstalledAppsLoader(appContext)
    val nsdManager = NsdDiscoveryManager(appContext)
    private val transferClient = WifiTransferClient(appContext)

    private val shareServer = LocalShareServer(appContext) { servedItem ->
        engineScope.launch {
            repository.recordTransfer(
                TransferHistoryEntity(
                    fileName = servedItem.displayName,
                    mediaKind = servedItem.kind.name,
                    sizeBytes = servedItem.sizeBytes,
                    direction = "SENT",
                    peerName = "Wi-Fi Peer",
                    method = "WIFI_HTTP",
                    localUri = servedItem.uri.toString()
                )
            )
        }
    }

    val language: StateFlow<AppLanguage> = repository.language.stateIn(
        engineScope,
        SharingStarted.Eagerly,
        AppLanguage.BENGALI
    )

    val deviceName: StateFlow<String> = repository.deviceName.stateIn(
        engineScope,
        SharingStarted.Eagerly,
        "Android Phone"
    )

    val history: StateFlow<List<TransferHistoryEntity>> = repository.history.stateIn(
        engineScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _selectedQueue = MutableStateFlow<List<MediaItem>>(emptyList())
    val selectedQueue: StateFlow<List<MediaItem>> = _selectedQueue.asStateFlow()

    private val _localIp = MutableStateFlow(NetworkUtils.getLocalIpv4Address())
    val localIp: StateFlow<String?> = _localIp.asStateFlow()

    val serverState: StateFlow<ServerState> = shareServer.state

    private val _qrBitmap = MutableStateFlow<Bitmap?>(null)
    val qrBitmap: StateFlow<Bitmap?> = _qrBitmap.asStateFlow()

    private val _showShareSheetModal = MutableStateFlow(false)
    val showShareSheetModal: StateFlow<Boolean> = _showShareSheetModal.asStateFlow()

    val discoveredPeers: StateFlow<List<DiscoveredPeer>> = nsdManager.peers
    val isScanningPeers: StateFlow<Boolean> = nsdManager.isScanning

    private val _receiveState = MutableStateFlow<ReceiveConnectionState>(ReceiveConnectionState.Idle)
    val receiveState: StateFlow<ReceiveConnectionState> = _receiveState.asStateFlow()

    fun refreshNetworkStatus() {
        _localIp.value = NetworkUtils.getLocalIpv4Address()
    }

    fun addMediaUris(uris: List<Uri>, forcedKind: MediaKind? = null) {
        if (uris.isEmpty()) return
        engineScope.launch {
            val existing = _selectedQueue.value.map { it.uri.toString() }.toMutableSet()
            val added = mutableListOf<MediaItem>()
            for (uri in uris) {
                if (existing.add(uri.toString())) {
                    val item = mediaInspector.inspectUri(uri, forcedKind)
                    if (item != null) {
                        added.add(item)
                    }
                }
            }
            if (added.isNotEmpty()) {
                _selectedQueue.update { current ->
                    val updated = current + added
                    if (shareServer.state.value.isRunning) {
                        shareServer.updateItems(updated)
                    }
                    updated
                }
            }
        }
    }

    suspend fun addSelectedApps(apps: List<InstalledAppItem>) {
        if (apps.isEmpty()) return
        val existing = _selectedQueue.value.map { it.id }.toMutableSet()
        val added = mutableListOf<MediaItem>()
        for (app in apps) {
            val item = appsLoader.prepareApkShareItem(app)
            if (item != null && existing.add(item.id)) {
                added.add(item)
            }
        }
        if (added.isNotEmpty()) {
            _selectedQueue.update { current ->
                val updated = current + added
                if (shareServer.state.value.isRunning) {
                    shareServer.updateItems(updated)
                }
                updated
            }
        }
    }

    fun removeQueueItem(id: String) {
        _selectedQueue.update { current ->
            val updated = current.filterNot { it.id == id }
            if (updated.isEmpty() && shareServer.state.value.isRunning) {
                stopWifiShare()
            } else if (shareServer.state.value.isRunning) {
                shareServer.updateItems(updated)
            }
            updated
        }
    }

    fun clearQueue() {
        stopWifiShare()
        _selectedQueue.value = emptyList()
    }

    fun startWifiShare() {
        val items = _selectedQueue.value
        if (items.isEmpty()) return
        refreshNetworkStatus()
        engineScope.launch {
            val started = shareServer.start(items, deviceName.value)
            _qrBitmap.value = QrCodeGenerator.generateQrBitmap(started.shareUrl, 512)
            _showShareSheetModal.value = true
            ensureForegroundServiceRunning()
        }
    }

    fun openShareSheetModal() {
        if (shareServer.state.value.isRunning) {
            _showShareSheetModal.value = true
        }
    }

    fun dismissShareSheetModal() {
        _showShareSheetModal.value = false
    }

    fun stopWifiShare() {
        shareServer.stop()
        _qrBitmap.value = null
        _showShareSheetModal.value = false
        stopServiceIfIdle()
    }

    fun stopAllBackgroundTransfers() {
        shareServer.stop()
        _qrBitmap.value = null
        _showShareSheetModal.value = false
        if (_receiveState.value is ReceiveConnectionState.Downloading) {
            _receiveState.value = ReceiveConnectionState.Idle
        }
        stopForegroundService()
    }

    fun shareViaSystemApps(chooserTitle: String) {
        val items = _selectedQueue.value
        if (items.isEmpty()) return
        SystemShareHelper.launchSystemShare(appContext, items, chooserTitle)
        engineScope.launch {
            repository.recordTransfers(
                items.map { item ->
                    TransferHistoryEntity(
                        fileName = item.displayName,
                        mediaKind = item.kind.name,
                        sizeBytes = item.sizeBytes,
                        direction = "SENT",
                        peerName = "Quick Share / App",
                        method = "QUICK_SHARE",
                        localUri = item.uri.toString()
                    )
                }
            )
        }
    }

    fun startScanningPeers() {
        refreshNetworkStatus()
        nsdManager.startDiscovery()
    }

    fun stopScanningPeers() {
        nsdManager.stopDiscovery()
    }

    fun connectToDiscoveredPeer(peer: DiscoveredPeer) {
        connectManual(hostInput = "${peer.host}:${peer.port}", pinInput = peer.sessionCode)
    }

    fun connectManual(hostInput: String, pinInput: String) {
        val parsed = parseHostPortPin(hostInput, pinInput)
        if (parsed == null) {
            _receiveState.value = ReceiveConnectionState.Error("Invalid IP / URL or PIN")
            return
        }
        val (host, port, pin) = parsed
        _receiveState.value = ReceiveConnectionState.Connecting
        engineScope.launch {
            val result = transferClient.fetchManifest(host, port, pin)
            result.onSuccess { manifest ->
                _receiveState.value = ReceiveConnectionState.Connected(
                    host = host,
                    port = port,
                    code = pin,
                    manifest = manifest,
                    selectedIndices = manifest.items.map { it.index }.toSet()
                )
            }.onFailure { err ->
                _receiveState.value = ReceiveConnectionState.Error(
                    err.message ?: "Unable to connect"
                )
            }
        }
    }

    fun toggleRemoteSelection(index: Int) {
        val current = _receiveState.value as? ReceiveConnectionState.Connected ?: return
        val next = if (index in current.selectedIndices) {
            current.selectedIndices - index
        } else {
            current.selectedIndices + index
        }
        _receiveState.value = current.copy(selectedIndices = next)
    }

    fun downloadSelectedRemoteItems() {
        val current = _receiveState.value as? ReceiveConnectionState.Connected ?: return
        val toDownload: List<RemoteMediaItem> = current.manifest.items.filter {
            it.index in current.selectedIndices
        }
        if (toDownload.isEmpty()) return

        ensureForegroundServiceRunning()

        engineScope.launch {
            _receiveState.value = ReceiveConnectionState.Downloading(
                host = current.host,
                port = current.port,
                code = current.code,
                manifest = current.manifest,
                progress = DownloadProgress(
                    currentFileIndex = 1,
                    totalFiles = toDownload.size,
                    currentFileName = toDownload.first().name,
                    bytesTransferred = 0L,
                    totalBytes = toDownload.sumOf { it.sizeBytes }
                )
            )

            val result = transferClient.downloadItems(
                host = current.host,
                port = current.port,
                code = current.code,
                items = toDownload
            ) { progress ->
                _receiveState.value = ReceiveConnectionState.Downloading(
                    host = current.host,
                    port = current.port,
                    code = current.code,
                    manifest = current.manifest,
                    progress = progress
                )
            }

            result.onSuccess { savedList ->
                repository.recordTransfers(
                    savedList.map { saved ->
                        TransferHistoryEntity(
                            fileName = saved.item.name,
                            mediaKind = saved.item.kind,
                            sizeBytes = saved.item.sizeBytes,
                            direction = "RECEIVED",
                            peerName = current.manifest.deviceName,
                            method = "WIFI_HTTP",
                            localUri = saved.savedUri.toString()
                        )
                    }
                )
                _receiveState.value = ReceiveConnectionState.Completed(
                    peerName = current.manifest.deviceName,
                    savedFiles = savedList
                )
            }.onFailure { err ->
                _receiveState.value = ReceiveConnectionState.Error(
                    err.message ?: "Download failed"
                )
            }

            stopServiceIfIdle()
        }
    }

    fun resetReceiveState() {
        _receiveState.value = ReceiveConnectionState.Idle
        stopServiceIfIdle()
    }

    private fun ensureForegroundServiceRunning() {
        val intent = Intent(appContext, WaveDropForegroundService::class.java).apply {
            action = WaveDropForegroundService.ACTION_START_OR_SYNC
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(intent)
            } else {
                appContext.startService(intent)
            }
        }
    }

    private fun stopServiceIfIdle() {
        val serverActive = shareServer.state.value.isRunning
        val downloadActive = _receiveState.value is ReceiveConnectionState.Downloading
        if (!serverActive && !downloadActive) {
            stopForegroundService()
        }
    }

    private fun stopForegroundService() {
        val intent = Intent(appContext, WaveDropForegroundService::class.java)
        runCatching {
            appContext.stopService(intent)
        }
    }

    private fun parseHostPortPin(rawHost: String, rawPin: String): Triple<String, Int, String>? {
        val trimmed = rawHost.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return runCatching {
                val uri = Uri.parse(trimmed)
                val host = uri.host ?: return null
                val port = if (uri.port > 0) uri.port else 8899
                val code = uri.getQueryParameter("code")?.takeIf { it.isNotBlank() }
                    ?: rawPin.trim()
                if (code.length < 4) return null
                Triple(host, port, code)
            }.getOrNull()
        }

        val parts = trimmed.split(":")
        val host = parts[0].trim()
        val port = parts.getOrNull(1)?.toIntOrNull() ?: 8899
        val pin = rawPin.trim()
        if (host.isBlank() || pin.length < 4) return null
        return Triple(host, port, pin)
    }

    companion object {
        @Volatile
        private var INSTANCE: TransferEngine? = null

        fun getInstance(context: Context): TransferEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TransferEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
