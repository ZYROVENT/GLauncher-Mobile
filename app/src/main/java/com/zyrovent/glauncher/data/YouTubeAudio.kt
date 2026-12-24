package com.zyrovent.glauncher.data

import com.zyrovent.glauncher.BuildConfig
import org.json.JSONObject

/** Una pista de audio lista para reproducir con ExoPlayer. */
data class PistaAudio(
    val url: String,
    val mimeType: String,
    val bitrate: Int,
    val duracionSeg: Long,
    val esOpus: Boolean,
    val agente: String = AGENTE
) {
    /** Cabeceras que YouTube exige para servir el archivo. */
    val cabeceras: Map<String, String>
        get() = mapOf(
            "User-Agent" to agente,
            "Referer" to "https://www.youtube.com/",
            "Origin" to "https://www.youtube.com"
        )

    companion object {
        const val AGENTE =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/121.0.0.0 Mobile Safari/537.36"
    }
}

/**
 * Resuelve la URL de audio de un vídeo de YouTube sin mostrar el reproductor
 * embebido.
 *
 * Se habla directamente con la API interna `youtubei/v1/player` usando clientes
 * móviles (iOS y Android), que devuelven las URLs de `googlevideo` ya firmadas:
 * no hay que descifrar firmas ni ejecutar JavaScript, y no se depende de
 * librerías externas. Los clientes WEB sí devuelven `signatureCipher`, por eso
 * se evitan.
 *
 * Las URLs caducan (unas horas), así que se cachean unos minutos y se vuelven a
 * resolver cuando falla la reproducción.
 */
object YouTubeAudio {

    private const val TTL_MS = 20 * 60 * 1000L
    private const val MAX_BITRATE = 192_000

    private const val PLAYER_URL =
        "https://www.youtube.com/youtubei/v1/player" +
            "?key=AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8&prettyPrint=false"

    private data class Cliente(
        val nombre: String,
        val version: String,
        val agente: String,
        /** Campos extra que identifican al dispositivo en el contexto. */
        val dispositivo: String
    )

    /**
     * Clientes que entregan URLs directas. Se prueban en orden: si YouTube
     * rechaza uno (por ejemplo, pidiendo verificación), se pasa al siguiente.
     */
    private val clientes = listOf(
        // IOS_PRODUCER entrega AAC directo sin token y funciona con vídeos
        // infantiles (que VISIONOS rechaza).
        Cliente(
            nombre = "IOS_PRODUCER",
            version = "0.147.945",
            agente = "com.google.ios.youtubeproducer/0.147.945 " +
                "(iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            dispositivo = "\"deviceMake\":\"Apple\",\"deviceModel\":\"iPhone16,2\"," +
                "\"osName\":\"iPhone\",\"osVersion\":\"18.3.2.22D82\""
        ),
        // VISIONOS entrega URLs directas sin la limitación de 1 MB que YouTube
        // aplica a ANDROID/IOS sin token de prueba de origen.
        Cliente(
            nombre = "VISIONOS",
            version = "1.02",
            agente = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 " +
                "(KHTML, like Gecko) Version/26.0 Safari/605.1.15",
            dispositivo = "\"deviceMake\":\"Apple\",\"deviceModel\":\"RealityDevice17,1\"," +
                "\"osName\":\"visionOS\",\"osVersion\":\"26.5.23O471\""
        ),
        Cliente(
            nombre = "IOS",
            version = "20.10.4",
            agente = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
            dispositivo = "\"deviceModel\":\"iPhone16,2\",\"osName\":\"iPhone\"," +
                "\"osVersion\":\"18.3.2.22D82\""
        ),
        Cliente(
            nombre = "ANDROID_VR",
            version = "1.62.27",
            agente = "com.google.android.apps.youtube.vr.oculus/1.62.27 " +
                "(Linux; U; Android 12; es_ES; Quest 3; Build/SQ3A.220605.009.A1) gzip",
            dispositivo = "\"androidSdkVersion\":32,\"osName\":\"Android\"," +
                "\"osVersion\":\"12\""
        ),
        Cliente(
            nombre = "ANDROID",
            version = "20.10.38",
            agente = "com.google.android.youtube/20.10.38 (Linux; U; Android 11) gzip",
            dispositivo = "\"androidSdkVersion\":30,\"osName\":\"Android\"," +
                "\"osVersion\":\"11\""
        ),
        Cliente(
            nombre = "TVHTML5",
            version = "7.20260707.07.00",
            agente = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold " +
                "(unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)",
            dispositivo = "\"platform\":\"TV\""
        ),
        Cliente(
            nombre = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            version = "2.0",
            agente = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            dispositivo = "\"platform\":\"TV\""
        )
    )

    private data class Entrada(val pista: PistaAudio, val expira: Long)

    private val cache = HashMap<String, Entrada>()

    /** Identificador de visitante que YouTube usa para no pedir verificación. */
    @Volatile private var visitante: String? = null

    private fun visitanteId(): String? {
        visitante?.let { return it }
        return runCatching {
            val cuerpo = "{\"context\":{\"client\":{\"clientName\":\"WEB\"," +
                "\"clientVersion\":\"2.20260114.08.00\",\"hl\":\"es\",\"gl\":\"ES\"}}}"
            val json = JSONObject(
                Tls.postJson(
                    "https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false",
                    cuerpo,
                    userAgent = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/121.0.0.0 Mobile Safari/537.36"
                )
            )
            val id = json.optString("visitorData").ifBlank {
                json.optJSONObject("responseContext")?.optString("visitorData").orEmpty()
            }
            if (id.isNotBlank()) visitante = id
            id.ifBlank { null }
        }.getOrNull()
    }

    /** Se mantiene por compatibilidad: ya no hay que inicializar nada. */
    @Suppress("UNUSED_PARAMETER")
    fun preparar() = Unit

    /**
     * Devuelve la mejor pista de audio del vídeo, priorizando AAC en MP4 (lo
     * reproducen todos los móviles) y, si no hay, Opus.
     *
     * @throws Exception si YouTube no devuelve ningún audio reproducible.
     */
    fun pista(videoId: String, forzar: Boolean = false): PistaAudio {
        if (forzar) invalidar(videoId)
        synchronized(cache) {
            cache[videoId]?.let { entrada ->
                if (entrada.expira > System.currentTimeMillis()) return entrada.pista
                cache.remove(videoId)
            }
        }

        // Primero se resuelve aquí: el móvil usa una IP doméstica y YouTube le
        // entrega el audio sin pedir login. Render es datacenter y suele recibir
        // "inicia sesión para confirmar que no eres un bot".
        var ultimoError: Exception? = null
        for (cliente in clientes) {
            try {
                val pista = resolver(videoId, cliente)
                synchronized(cache) {
                    cache[videoId] = Entrada(pista, System.currentTimeMillis() + TTL_MS)
                }
                return pista
            } catch (error: Exception) {
                android.util.Log.i("GMusic", "Cliente ${cliente.nombre} falló: ${error.message}")
                ultimoError = error
                runCatching { Thread.sleep(350) }
            }
        }

        throw ultimoError ?: IllegalStateException("YouTube no devolvió audio para este vídeo")
    }

    /** Olvida la URL cacheada: la próxima reproducción la vuelve a resolver. */
    fun invalidar(videoId: String) {
        synchronized(cache) { cache.remove(videoId) }
    }

    private fun resolver(videoId: String, cliente: Cliente): PistaAudio {
        val visitor = visitanteId()?.let { ",\"visitorData\":\"$it\"" } ?: ""
        val cuerpo = """{"context":{"client":{"clientName":"${cliente.nombre}",""" +
            """"clientVersion":"${cliente.version}",${cliente.dispositivo},"hl":"es","gl":"ES"$visitor}},""" +
            """"videoId":"$videoId","contentCheckOk":true,"racyCheckOk":true}"""

        // Las cookies de la WebView de YouTube evitan el «confirma que no eres
        // un bot» en redes marcadas por YouTube.
        val cookies = runCatching {
            android.webkit.CookieManager.getInstance()
                .getCookie("https://www.youtube.com")
        }.getOrNull().orEmpty()
        val cabeceras = HashMap<String, String>()
        if (cookies.isNotBlank()) cabeceras["Cookie"] = cookies
        visitanteId()?.let { cabeceras["X-Goog-Visitor-Id"] = it }
        val json = JSONObject(
            Tls.postJson(
                PLAYER_URL,
                cuerpo,
                userAgent = cliente.agente,
                extraHeaders = cabeceras
            )
        )

        val estado = json.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        if (!estado.equals("OK", ignoreCase = true)) {
            val motivo = json.optJSONObject("playabilityStatus")
                ?.optString("reason")
                .orEmpty()
            throw IllegalStateException(
                motivo.ifBlank { "YouTube rechazó el vídeo ($estado)" }
            )
        }

        val streaming = json.optJSONObject("streamingData")
            ?: throw IllegalStateException("YouTube no devolvió audio para este vídeo")

        val formatos = ArrayList<JSONObject>()
        val lista = streaming.optJSONArray("adaptiveFormats")
        if (lista != null) {
            for (indice in 0 until lista.length()) {
                lista.optJSONObject(indice)?.let { formatos.add(it) }
            }
        }

        val audios = formatos.filter { formato ->
            formato.optString("mimeType").startsWith("audio/") &&
                formato.optString("url").startsWith("http")
        }
        if (audios.isEmpty()) {
            throw IllegalStateException("YouTube no devolvió audio para este vídeo")
        }

        val elegida = elegir(audios)
        val mime = elegida.optString("mimeType").substringBefore(";")
        val duracion = duracionSegundos(json, elegida)
        val urlAudio = elegida.optString("url")

        // Algunos clientes devuelven URLs que googlevideo rechaza con 403:
        // se prueba a descargar el primer trozo y, si falla, se pasa al
        // siguiente cliente.
        comprobarUrl(urlAudio, cliente.agente)
        android.util.Log.i("GMusic", "Audio resuelto con cliente ${cliente.nombre}")

        return PistaAudio(
            url = urlAudio,
            mimeType = mime,
            bitrate = elegida.optInt("bitrate"),
            duracionSeg = duracion,
            esOpus = mime.contains("webm", ignoreCase = true) ||
                elegida.optString("mimeType").contains("opus", ignoreCase = true),
            agente = cliente.agente
        )
    }

    /** Lanza una petición corta al archivo para confirmar que sirve (no 403). */
    private fun comprobarUrl(url: String, agente: String) {
        val conexion = Tls.open(url, agente, 6000)
        try {
            conexion.setRequestProperty("Range", "bytes=0-1023")
            conexion.setRequestProperty("Referer", "https://www.youtube.com/")
            conexion.setRequestProperty("Origin", "https://www.youtube.com")
            val codigo = conexion.responseCode
            if (codigo != 200 && codigo != 206) {
                throw IllegalStateException("El audio devolvió HTTP $codigo")
            }
        } finally {
            conexion.disconnect()
        }
    }

    /** Duración: `videoDetails.lengthSeconds` o la que traiga el formato. */
    private fun duracionSegundos(json: JSONObject, formato: JSONObject): Long {
        json.optJSONObject("videoDetails")
            ?.optString("lengthSeconds")
            ?.toLongOrNull()
            ?.let { if (it > 0) return it }
        val ms = formato.optString("approxDurationMs").toLongOrNull() ?: 0L
        return ms / 1000L
    }

    /**
     * AAC/MP4 por delante de Opus (más compatible con los decodificadores del
     * móvil), y dentro de cada familia el mejor bitrate que no sea excesivo.
     */
    private fun elegir(audios: List<JSONObject>): JSONObject {
        fun esMp4(formato: JSONObject): Boolean =
            formato.optString("mimeType").contains("mp4", ignoreCase = true)

        fun bitrate(formato: JSONObject): Int = formato.optInt("bitrate")

        val ordenadas = audios.sortedWith(
            compareByDescending<JSONObject> { esMp4(it) }
                .thenByDescending { bitrate(it).coerceAtMost(MAX_BITRATE) }
        )
        return ordenadas.firstOrNull { esMp4(it) && bitrate(it) in 1..MAX_BITRATE }
            ?: ordenadas.first()
    }
}
