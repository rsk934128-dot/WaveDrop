package com.example.transfer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.data.DiscoveredPeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentLinkedQueue

class NsdDiscoveryManager(context: Context) {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()

    @Volatile
    private var isResolving = false

    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    fun startDiscovery() {
        stopDiscovery()
        _peers.value = emptyList()
        val manager = nsdManager ?: return

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isScanning.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("_wavedrop._tcp") &&
                    service.serviceName.startsWith("WD_")
                ) {
                    resolveQueue.add(service)
                    processNextResolve()
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                _peers.value = _peers.value.filterNot { it.serviceName == service.serviceName }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isScanning.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isScanning.value = false
            }
        }

        discoveryListener = listener
        runCatching {
            manager.discoverServices("_wavedrop._tcp.", NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            _isScanning.value = false
        }
    }

    @Synchronized
    private fun processNextResolve() {
        if (isResolving) return
        val next = resolveQueue.poll() ?: return
        val manager = nsdManager ?: return
        isResolving = true

        @Suppress("DEPRECATION")
        manager.resolveService(next, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                isResolving = false
                processNextResolve()
            }

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                val hostAddress = serviceInfo.host?.hostAddress
                if (!hostAddress.isNullOrBlank()) {
                    val peer = parsePeer(
                        serviceName = serviceInfo.serviceName,
                        host = hostAddress,
                        port = serviceInfo.port
                    )
                    if (peer != null) {
                        val updated = _peers.value
                            .filterNot { it.serviceName == peer.serviceName } + peer
                        _peers.value = updated
                    }
                }
                isResolving = false
                processNextResolve()
            }
        })
    }

    private fun parsePeer(serviceName: String, host: String, port: Int): DiscoveredPeer? {
        // Expected format: WD_<pin>_<deviceName>
        val segments = serviceName.split("_", limit = 3)
        if (segments.size < 3) return null
        val pin = segments[1]
        val deviceName = segments[2]
        return DiscoveredPeer(
            serviceName = serviceName,
            deviceName = deviceName,
            sessionCode = pin,
            host = host,
            port = port
        )
    }

    fun stopDiscovery() {
        resolveQueue.clear()
        isResolving = false
        _isScanning.value = false
        val manager = nsdManager ?: return
        val listener = discoveryListener ?: return
        discoveryListener = null
        runCatching {
            manager.stopServiceDiscovery(listener)
        }
    }
}
