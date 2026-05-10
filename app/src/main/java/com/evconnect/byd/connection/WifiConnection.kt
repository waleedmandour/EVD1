package com.evconnect.byd.connection

import android.os.Handler
import android.os.Looper
import com.evconnect.byd.data.model.ConnectionMode
import com.evconnect.byd.data.model.ConnectionStatus
import com.evconnect.byd.data.store.AppStore
import kotlinx.coroutines.*
import okhttp3.*
import okio.ByteString
import java.util.concurrent.TimeUnit

class WifiConnection {
    companion object {
        private const val KEEP_ALIVE_INTERVAL = 30000L
    }

    private var webSocket: WebSocket? = null
    private val client = OkHttpClient.Builder()
        .readTimeout(10, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build()

    private var responseBuffer = StringBuilder()
    private var keepAliveJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var onResponseCallback: ((String) -> Unit)? = null
    private var onConnectionLost: (() -> Unit)? = null

    fun setOnResponseCallback(callback: (String) -> Unit) {
        onResponseCallback = callback
    }

    fun setOnConnectionLost(callback: () -> Unit) {
        onConnectionLost = callback
    }

    fun connect(ip: String = "192.168.0.10", port: Int = 35000) {
        AppStore.setConnectionStatus(ConnectionStatus.CONNECTING)
        AppStore.setConnectionMode(ConnectionMode.WIFI)
        responseBuffer.clear()

        val url = "ws://$ip:$port"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch { initializeAdapter() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                responseBuffer.append(text)

                while (true) {
                    val bufStr = responseBuffer.toString()
                    val crIndex = bufStr.indexOf('\r')
                    val gtIndex = bufStr.indexOf('>')

                    if (crIndex >= 0) {
                        val line = bufStr.substring(0, crIndex).trim()
                        responseBuffer.delete(0, crIndex + 1)
                        if (line.isNotEmpty()) {
                            onResponseCallback?.invoke(line)
                        }
                    } else if (gtIndex >= 0) {
                        val line = bufStr.substring(0, gtIndex).trim()
                        responseBuffer.delete(0, gtIndex + 1)
                        if (line.isNotEmpty()) {
                            onResponseCallback?.invoke(line)
                        }
                        break
                    } else if (responseBuffer.length > 512) {
                        val line = responseBuffer.toString().trim()
                        responseBuffer.clear()
                        if (line.isNotEmpty()) {
                            onResponseCallback?.invoke(line)
                        }
                        break
                    } else {
                        break
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val text = bytes.utf8()
                onMessage(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                stopKeepAlive()
                AppStore.setConnectionStatus(ConnectionStatus.DISCONNECTED)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                stopKeepAlive()
                if (AppStore.connectionStatus.value == ConnectionStatus.CONNECTED) {
                    AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                    onConnectionLost?.invoke()
                } else {
                    AppStore.setConnectionStatus(ConnectionStatus.ERROR)
                }
            }
        })

        // Connection timeout
        scope.launch {
            delay(10000)
            if (AppStore.connectionStatus.value == ConnectionStatus.CONNECTING) {
                webSocket?.close(1000, "Timeout")
                AppStore.setConnectionStatus(ConnectionStatus.ERROR)
            }
        }
    }

    private suspend fun initializeAdapter() {
        val commands = listOf(
            "ATZ" to 3000L,
            "ATE0" to 300L,
            "ATL0" to 300L,
            "ATH0" to 300L,
            "ATS0" to 300L,
            "ATSTFF" to 300L,
            "ATSP6" to 300L,
            "ATDP" to 300L,
            "ATRV" to 300L,
        )

        for ((cmd, delay) in commands) {
            sendCommand(cmd)
            delay(delay)
        }

        withContext(Dispatchers.Main) {
            AppStore.setConnectionStatus(ConnectionStatus.CONNECTED)
            AppStore.setDeviceInfo { it.copy(connectionType = "WiFi") }
            startKeepAlive()
        }
    }

    fun sendCommand(command: String) {
        webSocket?.send("$command\r")
    }

    private fun startKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = scope.launch {
            while (isActive) {
                delay(KEEP_ALIVE_INTERVAL)
                sendCommand("AT")
            }
        }
    }

    private fun stopKeepAlive() {
        keepAliveJob?.cancel()
        keepAliveJob = null
    }

    fun disconnect() {
        stopKeepAlive()
        try { webSocket?.close(1000, "User disconnect") } catch (_: Exception) {}
        webSocket = null
        responseBuffer.clear()
        AppStore.reset()
    }
}
