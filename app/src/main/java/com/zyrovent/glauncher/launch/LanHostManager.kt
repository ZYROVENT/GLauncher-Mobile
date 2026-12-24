package com.zyrovent.glauncher.launch

import android.content.Context
import android.net.wifi.WifiManager
import android.text.format.Formatter
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.NetworkInterface

/**
 * Información de un servidor LAN de Minecraft activo en la red local.
 */
data class LanHostInfo(
    val ip: String,
    val port: Int,
    val motd: String = "Partida en LAN de GLauncher",
    val isHosting: Boolean = true
)

/**
 * Gestor de Partidas en LAN de Minecraft.
 *
 * 1. Detecta cuando el cliente abre un mundo en LAN analizando las líneas de log:
 *    (ej: "Opened local game on 54321", "Started local game on port 54321", "Opened a world on port...").
 * 2. Obtiene la IP local (Wi-Fi o Hotspot) del dispositivo.
 * 3. Ejecuta un servicio de Multicast en 224.0.2.60:4445 enviando paquetes de descubrimiento
 *    con el formato estándar de Minecraft: [MOTD]...[/MOTD][AD]puerto[/AD]
 *    para que otros dispositivos en la red vean la partida en la pestaña "Multijugador".
 */
object LanHostManager {

    private const val TAG = "LanHostManager"
    private const val MULTICAST_GROUP = "224.0.2.60"
    private const val MULTICAST_PORT = 4445

    private val _activeHost = MutableStateFlow<LanHostInfo?>(null)
    val activeHost: StateFlow<LanHostInfo?> = _activeHost.asStateFlow()

    private var broadcastJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    /**
     * Partidas en LAN que se ven en la red (del celular o de un PC con
     * Minecraft). Es la otra mitad del modo LAN: antes solo se anunciaba, ahora
     * también se escucha, para poder decir «conéctate a 192.168.1.40:54321».
     */
    private val _descubiertos = MutableStateFlow<List<LanHostInfo>>(emptyList())
    val descubiertos: StateFlow<List<LanHostInfo>> = _descubiertos.asStateFlow()

    private var escuchaJob: Job? = null

    /**
     * Frases con las que Minecraft avisa de que hay un mundo abierto en LAN:
     *
     *  - 1.8 / 1.9:   "Started serving on 54321"
     *  - 1.12+:       "Started serving on port 54321"
     *  - 1.16+ (es):  "Servidor local iniciado en el puerto 54321"
     *  - 1.19+:       "Local game hosted on port 54321"
     *
     * Se pide la frase y luego cualquier número de 4-5 cifras (o "*:54321"),
     * así da igual cómo lo redacte la versión o el idioma del cliente.
     */
    private val lanLogRegex = Regex(
        """(?i)(?:started\s+serving\s+on|local\s+game\s+hosted\s+on|opened\s+(?:a\s+)?(?:local\s+)?(?:game|world)\s+on|started\s+local\s+game|serving\s+on|lan\s+world|juego\s+local\s+(?:alojado|iniciado|abierto)|partida\s+local\s+(?:abierta|iniciada|alojada)|servidor\s+local\s+(?:iniciado|abierto|alojado)|mundo\s+local\s+abierto)[^0-9*]{0,24}(?:\*:)?(\d{4,5})"""
    )

    /**
     * Procesa cada línea de log de Minecraft para detectar apertura de partida LAN.
     */
    fun processLogLine(context: Context, line: String, defaultUsername: String) {
        val match = lanLogRegex.find(line) ?: return
        val port = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return
        if (port !in 1024..65535) return
        // Si ya está anunciado ese mismo puerto no se reinicia nada (Minecraft
        // repite la línea en algunos subprocesos y el aviso parpadearía).
        if (_activeHost.value?.port == port) return

        // El mundo en LAN abre un socket en localhost; si de verdad está
        // escuchando se anuncia, y si aún no (el log sale un instante antes)
        // se reintenta un par de veces. Esto evita avisos falsos cuando la
        // partida no se llegó a abrir.
        CoroutineScope(Dispatchers.IO).launch {
            var escucha = false
            repeat(6) {
                escucha = runCatching {
                    java.net.Socket().use { socket ->
                        socket.connect(java.net.InetSocketAddress("127.0.0.1", port), 400)
                    }
                    true
                }.getOrDefault(false)
                if (!escucha) delay(400)
            }
            if (escucha && _activeHost.value?.port != port) {
                startLanBroadcast(context, port, "$defaultUsername - GLauncher World")
            } else if (!escucha) {
                Log.i(TAG, "El puerto $port no está escuchando: no era un mundo en LAN")
            }
        }
    }

    /**
     * Inicia el anuncio LAN y publica la información para que la UI muestre el modal / aviso.
     */
    fun startLanBroadcast(context: Context, port: Int, motd: String) {
        val ip = getLocalIpAddress(context) ?: "127.0.0.1"
        val info = LanHostInfo(ip = ip, port = port, motd = motd, isHosting = true)
        _activeHost.value = info
        Log.i(TAG, "Partida LAN detectada en $ip:$port ($motd)")

        broadcastJob?.cancel()
        broadcastJob = CoroutineScope(Dispatchers.IO).launch {
            acquireMulticastLock(context)
            try {
                val group = InetAddress.getByName(MULTICAST_GROUP)
                val socket = MulticastSocket()
                socket.timeToLive = 4

                val message = "[MOTD]$motd[/MOTD][AD]$port[/AD]"
                val bytes = message.toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(bytes, bytes.size, group, MULTICAST_PORT)

                Log.i(TAG, "Transmitiendo descubrimiento LAN a $MULTICAST_GROUP:$MULTICAST_PORT...")

                while (isActive && _activeHost.value != null) {
                    try {
                        socket.send(packet)
                    } catch (e: Exception) {
                        Log.w(TAG, "Error enviando paquete multicast LAN: ${e.message}")
                    }
                    delay(1500) // Minecraft envía cada 1.5 segundos
                }
                socket.close()
            } catch (e: Exception) {
                Log.e(TAG, "Error iniciando socket multicast LAN", e)
            } finally {
                releaseMulticastLock()
            }
        }
    }

    /**
     * Escucha los anuncios de Minecraft en la red (puerto 4445, grupo
     * 224.0.2.60) y los va apuntando. Cada partida se refresca cada vez que su
     * dueño la anuncia, y desaparece sola si lleva 12 s sin dar señales.
     */
    fun empezarDeteccion(context: Context) {
        if (escuchaJob?.isActive == true) return
        escuchaJob = CoroutineScope(Dispatchers.IO).launch {
            acquireMulticastLock(context)
            val socket = runCatching {
                MulticastSocket(MULTICAST_PORT).apply {
                    reuseAddress = true
                    joinGroup(InetAddress.getByName(MULTICAST_GROUP))
                }
            }.getOrNull() ?: return@launch

            val buffer = ByteArray(1024)
            val vistos = mutableMapOf<String, Pair<LanHostInfo, Long>>()
            try {
                while (isActive) {
                    val paquete = DatagramPacket(buffer, buffer.size)
                    runCatching {
                        socket.soTimeout = 2000
                        socket.receive(paquete)
                    }
                    val texto = runCatching {
                        String(paquete.data, 0, paquete.length, Charsets.UTF_8)
                    }.getOrNull().orEmpty()
                    val puerto = Regex("\\[AD](\\d{2,5})\\[/AD]").find(texto)
                        ?.groupValues?.getOrNull(1)?.toIntOrNull()
                    val motd = Regex("\\[MOTD](.*?)\\[/MOTD]").find(texto)
                        ?.groupValues?.getOrNull(1).orEmpty()
                    val ip = paquete.address?.hostAddress
                    if (puerto != null && ip != null) {
                        val info = LanHostInfo(
                            ip = ip,
                            port = puerto,
                            motd = motd.ifBlank { "Mundo en LAN" },
                            isHosting = false
                        )
                        vistos["$ip:$puerto"] = info to System.currentTimeMillis()
                    }
                    // Limpieza de los que ya no están.
                    val ahora = System.currentTimeMillis()
                    vistos.entries.removeAll { ahora - it.value.second > 12_000 }
                    _descubiertos.value = vistos.values.map { it.first }.sortedBy { it.ip }
                }
            } finally {
                runCatching { socket.leaveGroup(InetAddress.getByName(MULTICAST_GROUP)) }
                runCatching { socket.close() }
            }
        }
    }

    fun pararDeteccion() {
        escuchaJob?.cancel()
        escuchaJob = null
        _descubiertos.value = emptyList()
    }

    fun stopLan() {
        broadcastJob?.cancel()
        broadcastJob = null
        _activeHost.value = null
        releaseMulticastLock()
        Log.i(TAG, "Servicio LAN detenido.")
    }

    private fun acquireMulticastLock(context: Context) {
        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("GLauncherLanLock")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            multicastLock?.let {
                if (it.isHeld) it.release()
            }
            multicastLock = null
        }
    }

    /**
     * Obtiene la dirección IPv4 local del dispositivo (Wi-Fi o punto de acceso).
     */
    fun getLocalIpAddress(context: Context): String? {
        try {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val ipInt = wifi?.connectionInfo?.ipAddress ?: 0
            if (ipInt != 0) {
                @Suppress("DEPRECATION")
                val formatted = Formatter.formatIpAddress(ipInt)
                if (formatted != "0.0.0.0") return formatted
            }

            // Buscar en interfaces activas (wlan0, eth0, ap0, etc.)
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        return addr.hostAddress
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error obteniendo IP local: ${e.message}")
        }
        return null
    }

    /**
     * Detecta la IP de una red virtual (Tailscale, ZeroTier, tun0, etc.) para jugar con amigos lejanos.
     */
    fun getVirtualVpnIp(): String? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        for (iface in interfaces) {
            if (!iface.isUp || iface.isLoopback) continue
            val name = iface.name.lowercase()
            if (name.startsWith("tun") || name.startsWith("zt") || name.startsWith("tailscale") || name.startsWith("wg")) {
                for (addr in iface.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        return addr.hostAddress
                    }
                }
            }
        }
        null
    }.getOrNull()

    /**
     * Consulta la IP pública de internet (útil si se abren puertos en el router).
     */
    suspend fun fetchPublicIp(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (java.net.URL("https://api.ipify.org").openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
            }
            if (conn.responseCode == 200) {
                conn.inputStream.bufferedReader().use { it.readText().trim() }.takeIf { it.isNotBlank() }
            } else null
        }.getOrNull()
    }
}
