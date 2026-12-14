package com.example.transfer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class WaveDropForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var startedForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            TransferEngine.getInstance(applicationContext).stopAllBackgroundTransfers()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            serverState = TransferEngine.getInstance(applicationContext).serverState.value,
            receiveState = TransferEngine.getInstance(applicationContext).receiveState.value
        )

        if (!startedForeground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    initialNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, initialNotification)
            }
            startedForeground = true
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, initialNotification)
        }

        observeEngineState()
        return START_STICKY
    }

    private fun observeEngineState() {
        if (observerJob != null) return
        val engine = TransferEngine.getInstance(applicationContext)
        observerJob = serviceScope.launch {
            combine(
                engine.serverState,
                engine.receiveState,
                engine.language
            ) { server, receive, _ ->
                server to receive
            }.collect { (server, receive) ->
                val isDownloading = receive is ReceiveConnectionState.Downloading
                if (!server.isRunning && !isDownloading) {
                    stopForegroundCompat()
                    stopSelf()
                    return@collect
                }
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(server, receive))
            }
        }
    }

    private fun buildNotification(
        serverState: ServerState,
        receiveState: ReceiveConnectionState
    ): Notification {
        val engine = TransferEngine.getInstance(applicationContext)
        val strings = stringsFor(engine.language.value)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, WaveDropForegroundService::class.java).apply {
            action = ACTION_STOP_ALL
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, strings.notifStopAction, stopPendingIntent)

        when {
            receiveState is ReceiveConnectionState.Downloading -> {
                val p = receiveState.progress
                val percent = if (p.totalBytes > 0L) {
                    ((p.bytesTransferred * 100L) / p.totalBytes).toInt().coerceIn(0, 100)
                } else 0
                builder
                    .setContentTitle(strings.notifDownloadingTitle)
                    .setContentText("${p.currentFileIndex}/${p.totalFiles} • ${p.currentFileName} ($percent%)")
                    .setProgress(100, percent, p.totalBytes <= 0L)
            }

            serverState.isRunning -> {
                builder
                    .setContentTitle(strings.notifSharingTitle)
                    .setContentText(strings.notifSharingBody(serverState.sessionCode, serverState.servedCount))
                    .setProgress(0, 0, false)
            }

            else -> {
                builder
                    .setContentTitle(strings.appName)
                    .setContentText(strings.backgroundActiveHint)
            }
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = stringsFor(TransferEngine.getInstance(applicationContext).language.value)
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.notifChannelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WaveDrop::TransferWakeLock").apply {
                acquire(60 * 60 * 1000L)
            }
        }
        runCatching {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "WaveDrop::TransferWifiLock").apply {
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
        wakeLock = null
        wifiLock = null
    }

    private fun stopForegroundCompat() {
        startedForeground = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        observerJob?.cancel()
        observerJob = null
        releaseLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "wavedrop_transfer_channel"
        const val NOTIFICATION_ID = 7701
        const val ACTION_START_OR_SYNC = "com.example.action.START_OR_SYNC"
        const val ACTION_STOP_ALL = "com.example.action.STOP_ALL"
    }
}
