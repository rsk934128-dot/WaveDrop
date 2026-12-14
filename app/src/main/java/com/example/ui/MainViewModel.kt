package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DiscoveredPeer
import com.example.data.InstalledAppItem
import com.example.data.MediaItem
import com.example.data.MediaKind
import com.example.data.TransferHistoryEntity
import com.example.media.InstalledAppsLoader
import com.example.media.MediaInspector
import com.example.transfer.ReceiveConnectionState
import com.example.transfer.ServerState
import com.example.transfer.TransferEngine
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PreviewMedia(
    val uri: Uri,
    val title: String,
    val kind: MediaKind
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = TransferEngine.getInstance(application)
    val mediaInspector: MediaInspector = engine.mediaInspector
    val appsLoader: InstalledAppsLoader = engine.appsLoader

    val language: StateFlow<AppLanguage> = engine.language
    val deviceName: StateFlow<String> = engine.deviceName
    val history: StateFlow<List<TransferHistoryEntity>> = engine.history
    val selectedQueue: StateFlow<List<MediaItem>> = engine.selectedQueue
    val localIp: StateFlow<String?> = engine.localIp
    val serverState: StateFlow<ServerState> = engine.serverState
    val qrBitmap: StateFlow<Bitmap?> = engine.qrBitmap
    val showShareSheetModal: StateFlow<Boolean> = engine.showShareSheetModal
    val discoveredPeers: StateFlow<List<DiscoveredPeer>> = engine.discoveredPeers
    val isScanningPeers: StateFlow<Boolean> = engine.isScanningPeers
    val receiveState: StateFlow<ReceiveConnectionState> = engine.receiveState

    private val _previewMedia = MutableStateFlow<PreviewMedia?>(null)
    val previewMedia: StateFlow<PreviewMedia?> = _previewMedia.asStateFlow()

    private val _showAppsSheet = MutableStateFlow(false)
    val showAppsSheet: StateFlow<Boolean> = _showAppsSheet.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _isPreparingApps = MutableStateFlow(false)
    val isPreparingApps: StateFlow<Boolean> = _isPreparingApps.asStateFlow()

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (language.value == AppLanguage.BENGALI) {
                AppLanguage.ENGLISH
            } else {
                AppLanguage.BENGALI
            }
            engine.repository.setLanguage(next)
        }
    }

    fun updateDeviceName(name: String) {
        viewModelScope.launch {
            engine.repository.setDeviceName(name)
        }
    }

    fun refreshNetworkStatus() = engine.refreshNetworkStatus()

    fun addMediaUris(uris: List<Uri>, forcedKind: MediaKind? = null) {
        engine.addMediaUris(uris, forcedKind)
    }

    fun openAppsPicker() {
        _showAppsSheet.value = true
        if (_installedApps.value.isEmpty() && !_isLoadingApps.value) {
            _isLoadingApps.value = true
            viewModelScope.launch {
                _installedApps.value = appsLoader.loadLaunchableApps()
                _isLoadingApps.value = false
            }
        }
    }

    fun dismissAppsPicker() {
        _showAppsSheet.value = false
    }

    fun addSelectedApps(apps: List<InstalledAppItem>) {
        if (apps.isEmpty()) return
        _isPreparingApps.value = true
        viewModelScope.launch {
            engine.addSelectedApps(apps)
            _isPreparingApps.value = false
            _showAppsSheet.value = false
        }
    }

    fun removeQueueItem(id: String) = engine.removeQueueItem(id)

    fun clearQueue() = engine.clearQueue()

    fun startWifiShare() = engine.startWifiShare()

    fun openShareSheetModal() = engine.openShareSheetModal()

    fun dismissShareSheetModal() = engine.dismissShareSheetModal()

    fun stopWifiShare() = engine.stopWifiShare()

    fun shareViaSystemApps(chooserTitle: String) = engine.shareViaSystemApps(chooserTitle)

    fun startScanningPeers() = engine.startScanningPeers()

    fun stopScanningPeers() = engine.stopScanningPeers()

    fun connectToDiscoveredPeer(peer: DiscoveredPeer) = engine.connectToDiscoveredPeer(peer)

    fun connectManual(hostInput: String, pinInput: String) = engine.connectManual(hostInput, pinInput)

    fun toggleRemoteSelection(index: Int) = engine.toggleRemoteSelection(index)

    fun downloadSelectedRemoteItems() = engine.downloadSelectedRemoteItems()

    fun resetReceiveState() = engine.resetReceiveState()

    fun openPreview(uri: Uri, title: String, kind: MediaKind) {
        _previewMedia.value = PreviewMedia(uri = uri, title = title, kind = kind)
    }

    fun closePreview() {
        _previewMedia.value = null
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            engine.repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            engine.repository.clearHistory()
        }
    }
}
