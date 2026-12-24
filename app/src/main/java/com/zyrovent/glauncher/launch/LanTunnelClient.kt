package com.zyrovent.glauncher.launch

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.*
import java.net.*
import java.util.*

/**
 * Cliente del Relay WebSocket de GLauncher.
 * Permite exponer un mundo LAN de Minecraft a través de
 * https://glauncher-api.onrender.com sin abrir puertos.
 *
 * Modos:
 *  - HOST: startHost()  → genera un código de sala de 6 letras y puentea
 *          jugadores remotos a tu Minecraft local.
 *  - JOIN: startJoin()  → escucha en 127.0.0.1:localPort y puentea al host.
 */
object LanTunnelClient {

    private const val TAG = "LanTunnelClient"
    const val DEFAULT_RELAY = "https://glauncher-api.onrender.com"

    // ── Estado público ────────────────────────────────────────────────────────
    private val _roomCode = MutableStateFlow<String?>(null)
    val roomCode: StateFlow<String?> = _roomCode.asStateFlow()

    /** Para el que se une: "127.0.0.1:<puerto>" donde Minecraft debe conectarse. */
    private val _localJoinAddress = MutableStateFlow<String?>(null)
    val localJoinAddress: StateFlow<String?> = _localJoinAddress.asStateFlow()

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    // ── Internos ──────────────────────────────────────────────────────────────
    private var scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var hostWs: SimpleWsClient? = null
    private var joinWs: SimpleWsClient? = null
    private var joinServerSocket: ServerSocket? = null

    // peerId → socket local hacia MC (modo host)
    private val peerSockets = Collections.synchronizedMap(mutableMapOf<String, Socket>())

    // ── API pública ───────────────────────────────────────────────────────────

    /**
     * Modo HOST: abre túnel para que jugadores lejanos se unan a tu mundo.
     * @param relayBaseUrl  URL base del relay (sin /relay), p.ej. "https://glauncher-api.onrender.com"
     * @param localMinecraftPort  Puerto donde Minecraft escucha en este dispositivo (p.ej. 25565)
     */
    fun startHost(relayBaseUrl: String = DEFAULT_RELAY, localMinecraftPort: Int) {
        stopTunnel()
        _status.value = "Conectando al relay..."

        val wsUrl = toWssUrl(relayBaseUrl) + "/relay?role=host"
        Log.i(TAG, "HOST → $wsUrl")

        hostWs = SimpleWsClient(wsUrl,
            onOpen = { _status.value = "Sala creando..." },
            onText = { msg ->
                try {
                    val json = JSONObject(msg)
                    when (json.optString("type")) {
                        "room" -> {
                            val code = json.getString("code")
                            _roomCode.value = code
                            _status.value = "Sala abierta: $code"
                            Log.i(TAG, "Sala lista: $code")
                        }
                        "peer" -> {
                            val peerId = json.getString("peerId")
                            Log.i(TAG, "Nuevo jugador: ${peerId.take(8)}")
                            scope.launch { bridgeHostPeer(peerId, localMinecraftPort) }
                        }
                        "peer_left" -> {
                            val peerId = json.getString("peerId")
                            peerSockets.remove(peerId)?.also { runCatching { it.close() } }
                            Log.i(TAG, "Jugador salió: ${peerId.take(8)}")
                        }
                        "error" -> _status.value = "Error relay: ${json.optString("message")}"
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "JSON inválido del relay: $msg")
                }
            },
            onBinary = { /* host sólo recibe texto JSON y datos puenteados, no binario directo */ },
            onClose = {
                _status.value = "Túnel cerrado"
                _roomCode.value = null
            },
            onError = { e ->
                _status.value = "Error: ${e.message ?: "desconocido"}"
                _roomCode.value = null
            }
        )
        hostWs!!.connect()
    }

    /**
     * Modo JOIN: crea un ServerSocket local y puentea al host del relay.
     * El jugador debe conectar su Minecraft a 127.0.0.1:<localPort>.
     * @param relayBaseUrl URL base del relay
     * @param code         Código de sala de 6 letras
     * @param localPort    Puerto local donde Minecraft se conectará (default 25565)
     */
    fun startJoin(relayBaseUrl: String = DEFAULT_RELAY, code: String, localPort: Int = 25565) {
        stopTunnel()
        _status.value = "Uniéndose a sala $code..."

        val wsUrl = toWssUrl(relayBaseUrl) + "/relay?role=join&room=${code.trim().uppercase()}"
        Log.i(TAG, "JOIN → $wsUrl")

        // ServerSocket local que Minecraft usará
        val ss = try {
            ServerSocket(localPort)
        } catch (e: Exception) {
            _status.value = "No se pudo abrir puerto $localPort"
            return
        }
        joinServerSocket = ss

        var myPeerId: String? = null
        // Buffer: datos que llegan del relay antes de que MC se conecte
        val pendingFromRelay = ArrayDeque<ByteArray>()
        var mcSocketRef: Socket? = null

        joinWs = SimpleWsClient(wsUrl,
            onOpen = { _status.value = "Conectando..." },
            onText = { msg ->
                try {
                    val json = JSONObject(msg)
                    when (json.optString("type")) {
                        "joined" -> {
                            myPeerId = json.getString("peerId")
                            _localJoinAddress.value = "127.0.0.1:$localPort"
                            _status.value = "Listo → entra a 127.0.0.1:$localPort en Minecraft"
                            Log.i(TAG, "Unido, peerId=${myPeerId!!.take(8)}")
                            // Esperar conexión de MC en segundo plano
                            scope.launch { acceptMcConnection(ss, pendingFromRelay) { mcSocketRef = it } }
                        }
                        "error" -> {
                            _status.value = "Error: ${json.optString("message")}"
                            runCatching { ss.close() }
                        }
                    }
                } catch (_: Exception) {}
            },
            onBinary = { data ->
                // Datos del host → reenviar a MC
                val mc = mcSocketRef
                if (mc != null && !mc.isClosed) {
                    runCatching { mc.getOutputStream().also { it.write(data); it.flush() } }
                } else {
                    pendingFromRelay.addLast(data)
                }
            },
            onClose = {
                _status.value = "Desconectado del relay"
                _localJoinAddress.value = null
                runCatching { ss.close() }
            },
            onError = { e ->
                _status.value = "Error: ${e.message}"
                _localJoinAddress.value = null
                runCatching { ss.close() }
            }
        )

        // Puentear datos de MC → relay
        scope.launch {
            // Esperamos a que mc esté disponible (máx 60s)
            val deadline = System.currentTimeMillis() + 60_000L
            while (mcSocketRef == null && System.currentTimeMillis() < deadline) delay(200)
            val mc = mcSocketRef ?: return@launch
            val buf = ByteArray(16384)
            val input = mc.getInputStream()
            try {
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    joinWs?.sendBinary(buf.copyOf(n))
                }
            } catch (_: Exception) {}
        }

        joinWs!!.connect()
    }

    fun stopTunnel() {
        hostWs?.close(); hostWs = null
        joinWs?.close(); joinWs = null
        runCatching { joinServerSocket?.close() }; joinServerSocket = null
        peerSockets.values.forEach { runCatching { it.close() } }
        peerSockets.clear()
        scope.cancel()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        _roomCode.value = null
        _localJoinAddress.value = null
        _status.value = ""
    }

    // ── Lógica interna ────────────────────────────────────────────────────────

    /**
     * HOST: cuando llega un peer, conectamos a Minecraft local y hacemos bridge.
     * Protocolo binario: cada frame que el host envía al relay lleva
     *   peerId(36 bytes UTF-8) + payload
     */
    private fun bridgeHostPeer(peerId: String, localMcPort: Int) {
        val mcSock = try {
            Socket("127.0.0.1", localMcPort).apply { tcpNoDelay = true }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo conectar a MC local para peer ${peerId.take(8)}: ${e.message}")
            return
        }
        peerSockets[peerId] = mcSock

        val peerIdBytes = peerId.toByteArray(Charsets.UTF_8) // siempre 36 bytes

        // MC → relay (con framing peerId)
        scope.launch {
            val buf = ByteArray(16384)
            val input = mcSock.getInputStream()
            try {
                var n: Int
                while (input.read(buf).also { n = it } != -1) {
                    val frame = peerIdBytes + buf.copyOf(n)
                    hostWs?.sendBinary(frame)
                }
            } catch (_: Exception) {}
            peerSockets.remove(peerId)
        }
    }

    /** JOIN: espera que Minecraft se conecte al ServerSocket local */
    private fun acceptMcConnection(
        ss: ServerSocket,
        pending: ArrayDeque<ByteArray>,
        onConnected: (Socket) -> Unit
    ) {
        try {
            val mc = ss.accept()
            mc.tcpNoDelay = true
            onConnected(mc)
            Log.i(TAG, "MC conectado al ServerSocket local")
            // Enviar datos pendientes que llegaron del relay antes de que MC se conectara
            synchronized(pending) {
                val out = mc.getOutputStream()
                while (pending.isNotEmpty()) {
                    val d = pending.removeFirst()
                    out.write(d); out.flush()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "ServerSocket cerrado o error: ${e.message}")
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Convierte https:// → wss://, http:// → ws:// */
    private fun toWssUrl(base: String): String {
        val b = base.trimEnd('/')
        return when {
            b.startsWith("https://") -> b.replace("https://", "wss://")
            b.startsWith("http://")  -> b.replace("http://", "ws://")
            else -> b
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    // SimpleWsClient — cliente WebSocket mínimo sin dependencias externas
    // RFC 6455: handshake HTTP + frames con máscara (cliente→servidor)
    // ══════════════════════════════════════════════════════════════════════════
    private class SimpleWsClient(
        private val url: String,
        private val onOpen: () -> Unit,
        private val onText: (String) -> Unit,
        private val onBinary: (ByteArray) -> Unit,
        private val onClose: () -> Unit,
        private val onError: (Exception) -> Unit
    ) {
        private var socket: Socket? = null
        @Volatile private var running = false
        private var outputStream: OutputStream? = null
        private val sendLock = Any()

        fun connect() {
            Thread(::run, "WsClient").start()
        }

        fun close() {
            running = false
            runCatching { socket?.close() }
        }

        fun sendText(text: String) {
            val data = text.toByteArray(Charsets.UTF_8)
            sendFrame(0x1, data)
        }

        fun sendBinary(data: ByteArray) {
            sendFrame(0x2, data)
        }

        private fun run() {
            try {
                val uri = URI(url)
                val host = uri.host
                val port = when {
                    uri.port != -1 -> uri.port
                    uri.scheme == "wss" -> 443
                    else -> 80
                }
                val path = if (uri.rawPath.isNullOrEmpty()) "/" else uri.rawPath +
                        (if (uri.rawQuery != null) "?${uri.rawQuery}" else "")

                val sock = if (uri.scheme == "wss") {
                    javax.net.ssl.SSLSocketFactory.getDefault()
                        .createSocket(host, port) as Socket
                } else {
                    Socket(host, port)
                }
                socket = sock
                sock.tcpNoDelay = true
                running = true

                // ── HTTP Upgrade handshake ─────────────────────────────────
                val key = Base64.getEncoder().encodeToString(
                    ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
                )
                val output = sock.getOutputStream()
                outputStream = output
                val handshake = "GET $path HTTP/1.1\r\n" +
                        "Host: $host\r\n" +
                        "Upgrade: websocket\r\n" +
                        "Connection: Upgrade\r\n" +
                        "Sec-WebSocket-Key: $key\r\n" +
                        "Sec-WebSocket-Version: 13\r\n\r\n"
                output.write(handshake.toByteArray(Charsets.UTF_8))
                output.flush()

                // Leer respuesta HTTP
                val input = DataInputStream(BufferedInputStream(sock.getInputStream()))
                val response = StringBuilder()
                var prev = ' '
                while (true) {
                    val c = input.read().toChar()
                    response.append(c)
                    if (prev == '\r' && c == '\n' && response.endsWith("\r\n\r\n")) break
                    prev = c
                }
                if (!response.contains("101")) {
                    throw IOException("Handshake WS falló: ${response.take(80)}")
                }

                onOpen()

                // ── Bucle de lectura de frames ─────────────────────────────
                while (running) {
                    val b0 = input.read()
                    val b1 = input.read()
                    if (b0 == -1 || b1 == -1) break

                    val fin = (b0 and 0x80) != 0
                    val opcode = b0 and 0x0F
                    val masked = (b1 and 0x80) != 0
                    var payloadLen = (b1 and 0x7F).toLong()

                    payloadLen = when (payloadLen.toInt()) {
                        126 -> ((input.read() shl 8) or input.read()).toLong()
                        127 -> {
                            var len = 0L
                            for (i in 0..7) len = (len shl 8) or input.read().toLong()
                            len
                        }
                        else -> payloadLen
                    }

                    val mask = if (masked) ByteArray(4).also { input.readFully(it) } else null
                    val payload = ByteArray(payloadLen.toInt()).also { input.readFully(it) }

                    if (mask != null) {
                        for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
                    }

                    when (opcode) {
                        0x1 -> onText(payload.toString(Charsets.UTF_8))   // texto
                        0x2 -> onBinary(payload)                           // binario
                        0x8 -> { running = false; break }                  // close
                        0x9 -> sendFrame(0xA, payload)                     // ping → pong
                        0xA -> { /* pong ignorado */ }
                    }
                }
            } catch (e: Exception) {
                if (running) onError(e)
            } finally {
                running = false
                runCatching { socket?.close() }
                onClose()
            }
        }

        private fun sendFrame(opcode: Int, data: ByteArray) {
            synchronized(sendLock) {
                val out = outputStream ?: return
                try {
                    val mask = ByteArray(4).also { java.security.SecureRandom().nextBytes(it) }
                    val masked = ByteArray(data.size) { i ->
                        (data[i].toInt() xor mask[i % 4].toInt()).toByte()
                    }
                    val header = ByteArrayOutputStream()
                    header.write(0x80 or opcode) // FIN + opcode
                    when {
                        data.size < 126 -> {
                            header.write(0x80 or data.size) // MASK + len
                        }
                        data.size < 65536 -> {
                            header.write(0x80 or 126)
                            header.write(data.size shr 8)
                            header.write(data.size and 0xFF)
                        }
                        else -> {
                            header.write(0x80 or 127)
                            val l = data.size.toLong()
                            for (i in 7 downTo 0) header.write(((l shr (i * 8)) and 0xFF).toInt())
                        }
                    }
                    header.write(mask)
                    header.write(masked)
                    out.write(header.toByteArray())
                    out.flush()
                } catch (_: Exception) {}
            }
        }
    }
}
