package com.zyrovent.glauncher.data

import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertTrue

/** Comprueba contra YouTube real que el extractor devuelve audio utilizable. */
class YouTubeAudioTest {

    /** El servidor debe entregar bytes con las cabeceras que manda GMusic. */
    @Test
    fun elServidorEntregaElAudio() {
        val pista = YouTubeAudio.pista("dQw4w9WgXcQ")
        val conexion = URL(pista.url).openConnection() as HttpURLConnection
        pista.cabeceras.forEach { (clave, valor) -> conexion.setRequestProperty(clave, valor) }
        conexion.setRequestProperty("Range", "bytes=0-2047")
        conexion.connectTimeout = 15_000
        conexion.readTimeout = 15_000
        conexion.connect()
        val codigo = conexion.responseCode
        val bytes = conexion.inputStream.use { it.readBytes().size }
        println("HTTP $codigo · bytes=$bytes · ${conexion.contentType}")
        assertTrue("HTTP de audio: $codigo", codigo == 200 || codigo == 206)
        assertTrue("Debe llegar audio", bytes > 500)
    }

    @Test
    fun resuelveOtroVideoDistinto() {
        val pista = YouTubeAudio.pista("kJQP7kiw5Fk")
        println("MIME2: ${pista.mimeType} bitrate=${pista.bitrate} dur=${pista.duracionSeg}s")
        assertTrue("Debe traer URL", pista.url.startsWith("http"))
        assertTrue("Debe traer duración", pista.duracionSeg > 0)
    }

    @Test
    fun resuelveAudioDeUnVideoConocido() {
        val pista = YouTubeAudio.pista("dQw4w9WgXcQ")
        println("URL: ${pista.url.take(120)}")
        println("MIME: ${pista.mimeType} bitrate=${pista.bitrate} dur=${pista.duracionSeg}s opus=${pista.esOpus}")
        assertTrue("La URL debe ser absoluta", pista.url.startsWith("http"))
        assertTrue("Debe traer la duración", pista.duracionSeg > 0)
        assertTrue("Debe ser audio", pista.mimeType.contains("audio") || pista.esOpus)
    }
}
