package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.MediaKind
import com.example.transfer.ReceiveConnectionState
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InstalledAppsSheet
import com.example.ui.screens.LiveShareQrSheet
import com.example.ui.screens.MediaPlayerDialog
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.SendScreen
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.serialization.Serializable

@Serializable
data object SendRoute

@Serializable
data object ReceiveRoute

@Serializable
data object HistoryRoute

private data class NavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val deviceName by viewModel.deviceName.collectAsStateWithLifecycle()
    val queue by viewModel.selectedQueue.collectAsStateWithLifecycle()
    val localIp by viewModel.localIp.collectAsStateWithLifecycle()
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val qrBitmap by viewModel.qrBitmap.collectAsStateWithLifecycle()
    val showShareSheet by viewModel.showShareSheetModal.collectAsStateWithLifecycle()
    val discoveredPeers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningPeers.collectAsStateWithLifecycle()
    val receiveState by viewModel.receiveState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val previewMedia by viewModel.previewMedia.collectAsStateWithLifecycle()
    val showAppsSheet by viewModel.showAppsSheet.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val isPreparingApps by viewModel.isPreparingApps.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val strings = remember(language) { stringsFor(language) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    var showDeviceNameDialog by remember { mutableStateOf(false) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        pendingNotificationAction?.invoke()
        pendingNotificationAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingNotificationAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    val isTransferActive = serverState.isRunning || receiveState is ReceiveConnectionState.Downloading
    BackHandler(enabled = isTransferActive) {
        (context as? Activity)?.moveTaskToBack(true)
    }

    val tabs = listOf(
        NavTab(
            route = SendRoute,
            label = strings.tabSend,
            selectedIcon = Icons.Rounded.Send,
            unselectedIcon = Icons.Outlined.Send,
            testTag = "nav_send_tab"
        ),
        NavTab(
            route = ReceiveRoute,
            label = strings.tabReceive,
            selectedIcon = Icons.Rounded.DownloadForOffline,
            unselectedIcon = Icons.Outlined.DownloadForOffline,
            testTag = "nav_receive_tab"
        ),
        NavTab(
            route = HistoryRoute,
            label = strings.tabHistory,
            selectedIcon = Icons.Rounded.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "nav_history_tab"
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                WaveDropTopBar(
                    deviceName = deviceName,
                    languageBadge = language.badge,
                    tagline = strings.tagline,
                    onEditDeviceName = { showDeviceNameDialog = true },
                    onToggleLanguage = { viewModel.toggleLanguage() }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 4.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = SendRoute,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<SendRoute> {
                        SendScreen(
                            queue = queue,
                            localIp = localIp,
                            serverState = serverState,
                            strings = strings,
                            mediaInspector = viewModel.mediaInspector,
                            appsLoader = viewModel.appsLoader,
                            onAddVideos = { uris ->
                                viewModel.addMediaUris(uris, MediaKind.VIDEO)
                            },
                            onAddAudio = { uris ->
                                viewModel.addMediaUris(uris, MediaKind.AUDIO)
                            },
                            onAddPhotos = { uris ->
                                viewModel.addMediaUris(uris, MediaKind.IMAGE)
                            },
                            onAddOtherFiles = { uris ->
                                viewModel.addMediaUris(uris, null)
                            },
                            onOpenAppsPicker = viewModel::openAppsPicker,
                            onRemoveItem = viewModel::removeQueueItem,
                            onClearQueue = viewModel::clearQueue,
                            onPreviewItem = { item ->
                                viewModel.openPreview(item.uri, item.displayName, item.kind)
                            },
                            onStartWifiShare = {
                                runWithNotificationPermission { viewModel.startWifiShare() }
                            },
                            onOpenActiveQrSheet = viewModel::openShareSheetModal,
                            onQuickShare = {
                                viewModel.shareViaSystemApps(strings.quickShareChooserTitle)
                            }
                        )
                    }

                    composable<ReceiveRoute> {
                        ReceiveScreen(
                            discoveredPeers = discoveredPeers,
                            isScanning = isScanning,
                            receiveState = receiveState,
                            strings = strings,
                            onStartScan = viewModel::startScanningPeers,
                            onStopScan = viewModel::stopScanningPeers,
                            onConnectPeer = viewModel::connectToDiscoveredPeer,
                            onConnectManual = viewModel::connectManual,
                            onToggleFileSelection = viewModel::toggleRemoteSelection,
                            onDownloadSelected = {
                                runWithNotificationPermission { viewModel.downloadSelectedRemoteItems() }
                            },
                            onResetConnection = viewModel::resetReceiveState,
                            onPreviewSavedUri = viewModel::openPreview
                        )
                    }

                    composable<HistoryRoute> {
                        HistoryScreen(
                            history = history,
                            strings = strings,
                            onPlayEntry = viewModel::openPreview,
                            onDeleteEntry = viewModel::deleteHistoryItem,
                            onClearHistory = viewModel::clearHistory
                        )
                    }
                }
            }
        }
    }

    if (showShareSheet && serverState.isRunning) {
        LiveShareQrSheet(
            serverState = serverState,
            qrBitmap = qrBitmap,
            strings = strings,
            onDismiss = viewModel::dismissShareSheetModal,
            onStopServer = viewModel::stopWifiShare
        )
    }

    previewMedia?.let { media ->
        MediaPlayerDialog(
            media = media,
            strings = strings,
            onDismiss = viewModel::closePreview
        )
    }

    if (showAppsSheet) {
        InstalledAppsSheet(
            apps = installedApps,
            isLoading = isLoadingApps,
            isPreparing = isPreparingApps,
            appsLoader = viewModel.appsLoader,
            strings = strings,
            onDismiss = viewModel::dismissAppsPicker,
            onConfirmSelection = viewModel::addSelectedApps
        )
    }

    if (showDeviceNameDialog) {
        var draft by remember(deviceName) { mutableStateOf(deviceName) }
        AlertDialog(
            onDismissRequest = { showDeviceNameDialog = false },
            title = { Text(strings.deviceNameTitle) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(24) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDeviceName(draft)
                        showDeviceNameDialog = false
                    },
                    modifier = Modifier.testTag("save_device_name_button")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeviceNameDialog = false }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun WaveDropTopBar(
    deviceName: String,
    languageBadge: String,
    tagline: String,
    onEditDeviceName: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Waves,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "WaveDrop",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onEditDeviceName() }
                        .testTag("edit_device_name_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = deviceName.take(12),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .testTag("language_toggle_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = languageBadge,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
