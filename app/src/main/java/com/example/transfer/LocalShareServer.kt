package com.example.transfer

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.data.FormatUtils
import com.example.data.MediaItem
import com.example.data.MediaKind
import com.example.data.RemoteMediaItem
import com.example.data.ShareManifest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

data class ServerState(
    val isRunning: Boolean = false,
    val ipAddress: String? = null,
    val port: Int = 8899,
    val sessionCode: String = "",
    val shareUrl: String = "",
    val servedCount: Int = 0
)

class LocalShareServer(
    private val context: Context,
    private val onFileServed: (MediaItem) -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private var scope: CoroutineScope? = null
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    @Volatile
    private var currentItems: List<MediaItem> = emptyList()

    @Volatile
    private var currentDeviceName: String = "WaveDrop"

    @Volatile
    private var currentCode: String = ""

    private val _state = MutableStateFlow(ServerState())
    val state: StateFlow<ServerState> = _state.asStateFlow()

    fun start(items: List<MediaItem>, deviceName: String): ServerState {
        stop()
        currentItems = items
        currentDeviceName = deviceName
        val pin = (1000..9999).random().toString()
        currentCode = pin

        val socket = runCatching { ServerSocket(8899) }.getOrElse {
            ServerSocket(0)
        }
        serverSocket = socket
        val port = socket.localPort
        val ip = NetworkUtils.getLocalIpv4Address() ?: "127.0.0.1"
        val shareUrl = "http://$ip:$port/?code=$pin"

        val serverScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scope = serverScope

        val startedState = ServerState(
            isRunning = true,
            ipAddress = ip,
            port = port,
            sessionCode = pin,
            shareUrl = shareUrl,
            servedCount = 0
        )
        _state.value = startedState

        registerNsdService(port, pin, deviceName)

        acceptJob = serverScope.launch {
            while (isActive && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    launch {
                        handleClient(client)
                    }
                } catch (_: Throwable) {
                    if (socket.isClosed) break
                }
            }
        }
        return startedState
    }

    fun updateItems(items: List<MediaItem>) {
        currentItems = items
    }

    fun stop() {
        unregisterNsdService()
        runCatching { acceptJob?.cancel() }
        runCatching { serverSocket?.close() }
        runCatching { scope?.cancel() }
        acceptJob = null
        serverSocket = null
        scope = null
        _state.value = ServerState()
    }

    private fun registerNsdService(port: Int, pin: String, deviceName: String) {
        val manager = nsdManager ?: return
        val cleanName = deviceName.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "Phone" }
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "WD_${pin}_${cleanName.take(18)}"
            serviceType = "_wavedrop._tcp."
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        runCatching {
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching {
            manager.unregisterService(listener)
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 30_000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val out = BufferedOutputStream(socket.getOutputStream())

            val requestLine = reader.readLine() ?: return
            // Drain headers
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
            }

            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                writeTextResponse(out, 400, "Bad Request", "text/plain", "Bad Request")
                return
            }

            val rawTarget = parts[1]
            val pathAndQuery = rawTarget.split("?", limit = 2)
            val path = pathAndQuery[0]
            val queryParams = parseQuery(pathAndQuery.getOrNull(1))
            val providedCode = queryParams["code"] ?: ""

            when {
                path == "/" || path == "/index.html" -> {
                    if (providedCode != currentCode) {
                        writeTextResponse(
                            out,
                            200,
                            "OK",
                            "text/html; charset=utf-8",
                            buildPinPromptHtml()
                        )
                    } else {
                        writeTextResponse(
                            out,
                            200,
                            "OK",
                            "text/html; charset=utf-8",
                            buildPortalHtml(currentDeviceName, currentCode, currentItems)
                        )
                    }
                }

                path == "/api/manifest" -> {
                    if (providedCode != currentCode) {
                        writeTextResponse(out, 403, "Forbidden", "application/json", """{"error":"invalid_code"}""")
                        return
                    }
                    val manifest = ShareManifest(
                        deviceName = currentDeviceName,
                        sessionCode = currentCode,
                        items = currentItems.mapIndexed { idx, item ->
                            RemoteMediaItem(
                                index = idx,
                                name = item.displayName,
                                sizeBytes = item.sizeBytes,
                                durationMs = item.durationMs,
                                mimeType = item.mimeType,
                                kind = item.kind.name
                            )
                        }
                    )
                    writeTextResponse(
                        out,
                        200,
                        "OK",
                        "application/json; charset=utf-8",
                        json.encodeToString(manifest)
                    )
                }

                path.startsWith("/api/file/") -> {
                    if (providedCode != currentCode) {
                        writeTextResponse(out, 403, "Forbidden", "text/plain", "Invalid PIN")
                        return
                    }
                    val index = path.removePrefix("/api/file/").toIntOrNull()
                    val item = index?.let { currentItems.getOrNull(it) }
                    if (item == null) {
                        writeTextResponse(out, 404, "Not Found", "text/plain", "File not found")
                        return
                    }
                    streamMediaItem(out, item)
                }

                else -> {
                    writeTextResponse(out, 404, "Not Found", "text/plain", "Not Found")
                }
            }
        }
    }

    private fun streamMediaItem(out: BufferedOutputStream, item: MediaItem) {
        val resolver = context.contentResolver
        val input = runCatching { resolver.openInputStream(item.uri) }.getOrNull()
        if (input == null) {
            writeTextResponse(out, 404, "Not Found", "text/plain", "Unable to open media")
            return
        }

        val safeName = item.displayName.replace("\"", "_")
        val encodedName = URLEncoder.encode(safeName, "UTF-8").replace("+", "%20")
        val headerBuilder = StringBuilder()
        headerBuilder.append("HTTP/1.1 200 OK\r\n")
        headerBuilder.append("Content-Type: ${item.mimeType}\r\n")
        if (item.sizeBytes > 0L) {
            headerBuilder.append("Content-Length: ${item.sizeBytes}\r\n")
        }
        headerBuilder.append("Content-Disposition: attachment; filename=\"$safeName\"; filename*=UTF-8''$encodedName\r\n")
        headerBuilder.append("Connection: close\r\n\r\n")

        out.write(headerBuilder.toString().toByteArray(Charsets.UTF_8))

        BufferedInputStream(input, 65536).use { bis ->
            val buffer = ByteArray(65536)
            while (true) {
                val read = bis.read(buffer)
                if (read == -1) break
                out.write(buffer, 0, read)
            }
        }
        out.flush()

        _state.value = _state.value.copy(servedCount = _state.value.servedCount + 1)
        onFileServed(item)
    }

    private fun writeTextResponse(
        out: BufferedOutputStream,
        status: Int,
        reason: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun parseQuery(query: String?): Map<String, String> {
        if (query.isNullOrBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val kv = pair.split("=", limit = 2)
            if (kv.size == 2) {
                URLDecoder.decode(kv[0], "UTF-8") to URLDecoder.decode(kv[1], "UTF-8")
            } else null
        }.toMap()
    }

    private fun buildPinPromptHtml(): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8"/>
          <meta name="viewport" content="width=device-width,initial-scale=1"/>
          <title>WaveDrop</title>
          <style>
            body{margin:0;background:#070B18;color:#F1F5FF;font-family:system-ui,-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;}
            .card{background:#0E1528;border:1px solid #2B3C63;border-radius:24px;padding:28px;max-width:380px;width:100%;text-align:center;}
            h1{margin:0 0 8px;color:#00E5FF;font-size:24px;}
            p{margin:0 0 20px;color:#9FB0D1;font-size:14px;}
            input{width:100%;box-sizing:border-box;padding:14px;border-radius:14px;border:1px solid #2B3C63;background:#141E36;color:#fff;font-size:20px;text-align:center;letter-spacing:6px;margin-bottom:14px;}
            button{width:100%;padding:14px;border-radius:14px;border:none;background:#00E5FF;color:#001F26;font-weight:700;font-size:16px;cursor:pointer;}
          </style>
        </head>
        <body>
          <form class="card" method="GET" action="/">
            <h1>WaveDrop</h1>
            <p>Enter the 4-digit PIN shown on the sender phone</p>
            <input name="code" type="tel" maxlength="4" placeholder="1234" required />
            <button type="submit">Unlock Files</button>
          </form>
        </body>
        </html>
    """.trimIndent()

    private fun buildPortalHtml(deviceName: String, code: String, items: List<MediaItem>): String {
        val rows = items.mapIndexed { idx, item ->
            val (badge, color) = when (item.kind) {
                MediaKind.VIDEO -> "VIDEO" to "#00E5FF"
                MediaKind.AUDIO -> "AUDIO" to "#FF6B6B"
                MediaKind.IMAGE -> "PHOTO" to "#FFB74D"
                MediaKind.APP -> "APP • APK" to "#1CE8A7"
                MediaKind.FILE -> (item.subtitle ?: "FILE") to "#A78BFA"
            }
            val escapedName = item.displayName
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            val subDetails = buildList {
                add(FormatUtils.formatBytes(item.sizeBytes))
                if (item.durationMs > 0L) add(FormatUtils.formatDuration(item.durationMs))
                item.subtitle?.takeIf { item.kind == MediaKind.APP }?.let { add(it) }
            }.joinToString(" • ")
            """
            <div class="item">
              <div class="meta">
                <span class="badge" style="color:$color;border-color:$color">$badge</span>
                <div class="name">$escapedName</div>
                <div class="sub">$subDetails</div>
              </div>
              <a class="btn" href="/api/file/$idx?code=$code">Download</a>
            </div>
            """.trimIndent()
        }.joinToString("\n")

        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8"/>
          <meta name="viewport" content="width=device-width,initial-scale=1"/>
          <title>WaveDrop • $deviceName</title>
          <style>
            body{margin:0;background:#070B18;color:#F1F5FF;font-family:system-ui,-apple-system,sans-serif;padding:20px;}
            .wrap{max-width:640px;margin:0 auto;}
            .hdr{background:linear-gradient(135deg,#0E1528,#142544);border:1px solid #2B3C63;border-radius:24px;padding:22px;margin-bottom:18px;}
            h1{margin:0;color:#00E5FF;font-size:24px;}
            p{margin:6px 0 0;color:#9FB0D1;font-size:14px;}
            .item{display:flex;align-items:center;justify-content:space-between;gap:12px;background:#0E1528;border:1px solid #233357;border-radius:18px;padding:16px;margin-bottom:12px;}
            .meta{min-width:0;flex:1;}
            .badge{display:inline-block;font-size:10px;font-weight:700;padding:2px 8px;border-radius:999px;border:1px solid;margin-bottom:6px;}
            .name{font-weight:600;font-size:15px;word-break:break-word;}
            .sub{color:#9FB0D1;font-size:12px;margin-top:4px;}
            .btn{background:#00E5FF;color:#001F26;text-decoration:none;font-weight:700;padding:10px 16px;border-radius:12px;white-space:nowrap;font-size:14px;}
          </style>
        </head>
        <body>
          <div class="wrap">
            <div class="hdr">
              <h1>WaveDrop • $deviceName</h1>
              <p>${items.size} files ready for high-speed download</p>
            </div>
            $rows
          </div>
        </body>
        </html>
        """.trimIndent()
    }
}
