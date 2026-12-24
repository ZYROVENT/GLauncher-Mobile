package com.zyrovent.glauncher.audio

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fuente de audio para ExoPlayer que descarga en trozos pequeños.
 *
 * Googlevideo ahora rechaza con 403 las peticiones `Range: bytes=0-` y los
 * rangos muy grandes, pero acepta rangos de hasta 1 MB. ExoPlayer pide rangos
 * abiertos, así que esta fuente parte cada petición en trozos de 512 KB y los
 * une de forma transparente para el reproductor.
 */
class ChunkedAudioDataSource(
    headersIniciales: Map<String, String>,
    private val urlInicial: String? = null,
    /** Vuelve a resolver una URL de audio si googlevideo empieza a dar 403. */
    private val refrescarUrl: (() -> com.zyrovent.glauncher.data.PistaAudio?)? = null
) : DataSource {

    private var headers: Map<String, String> = headersIniciales
    private var urlPropia: String? = urlInicial
    private var uri: Uri? = null
    private var conexion: HttpURLConnection? = null
    private var entrada: InputStream? = null
    private var posicion: Long = 0L
    private var finPedido: Long = C.LENGTH_UNSET.toLong()
    private var total: Long = C.LENGTH_UNSET.toLong()

    override fun addTransferListener(transferListener: TransferListener) {
        // No hace falta: ExoPlayer solo lo usa para estadísticas.
    }

    override fun getUri(): Uri? = uri

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        urlPropia = dataSpec.uri.toString()
        posicion = dataSpec.position.coerceAtLeast(0L)
        finPedido = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            posicion + dataSpec.length - 1L
        } else {
            C.LENGTH_UNSET.toLong()
        }
        total = C.LENGTH_UNSET.toLong()
        abrirTrozo()
        return if (finPedido == C.LENGTH_UNSET.toLong()) {
            C.LENGTH_UNSET.toLong()
        } else {
            finPedido - posicion + 1L
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        while (true) {
            val flujo = entrada
            if (flujo == null) {
                if (terminado()) return C.RESULT_END_OF_INPUT
                abrirTrozo()
                continue
            }
            val leidos = try {
                flujo.read(buffer, offset, length)
            } catch (error: IOException) {
                cerrarConexion()
                throw error
            }
            if (leidos > 0) {
                posicion += leidos
                return leidos
            }
            // Se acabó este trozo: se abre el siguiente si queda audio.
            cerrarConexion()
            if (terminado()) return C.RESULT_END_OF_INPUT
            abrirTrozo()
        }
    }

    private fun terminado(): Boolean {
        if (finPedido != C.LENGTH_UNSET.toLong() && posicion > finPedido) return true
        if (total != C.LENGTH_UNSET.toLong() && posicion >= total) return true
        return false
    }

    private fun abrirTrozo() {
        var intento = 0
        while (true) {
            val direccion = urlPropia ?: throw IOException("URL de audio vacía")
            val ultimo = if (finPedido == C.LENGTH_UNSET.toLong()) {
                posicion + TROZO - 1L
            } else {
                minOf(posicion + TROZO - 1L, finPedido)
            }
            val http = URL(direccion).openConnection() as HttpURLConnection
            http.connectTimeout = 15_000
            http.readTimeout = 25_000
            http.instanceFollowRedirects = true
            for ((clave, valor) in headers) http.setRequestProperty(clave, valor)
            http.setRequestProperty("Range", "bytes=$posicion-$ultimo")
            http.setRequestProperty("Accept-Encoding", "identity")
            val codigo = http.responseCode
            if (codigo == 403) {
                android.util.Log.i("GMusic", "Chunk 403: bytes=$posicion-$ultimo total=$total intento=$intento")
            }
            if (codigo == 403 && intento < 1 && refrescarUrl != null) {
                http.disconnect()
                intento++
                val nueva = refrescarUrl.invoke()
                if (nueva != null) {
                    urlPropia = nueva.url
                    headers = nueva.cabeceras
                    continue
                }
            }
            if (codigo != 200 && codigo != 206) {
                http.disconnect()
                throw IOException("El audio devolvió HTTP $codigo")
            }
            http.getHeaderField("Content-Range")
                ?.substringAfterLast('/')
                ?.trim()
                ?.toLongOrNull()
                ?.let { if (it > 0) total = it }
            conexion = http
            entrada = http.inputStream
            return
        }
    }

    private fun cerrarConexion() {
        runCatching { entrada?.close() }
        entrada = null
        runCatching { conexion?.disconnect() }
        conexion = null
    }

    override fun close() {
        cerrarConexion()
        uri = null
        urlPropia = null
    }

    companion object {
        private const val TROZO = 512L * 1024L
    }
}
