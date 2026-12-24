package com.zyrovent.glauncher.audio

import android.content.Context
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.zyrovent.glauncher.data.PistaAudio
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Motor de audio de GMusic sobre ExoPlayer.
 *
 * Reproduce la URL de audio que resuelve [com.zyrovent.glauncher.data.YouTubeAudio],
 * sin WebView ni reproductor embebido: solo el flujo de sonido. Se encarga del
 * foco de audio, de pausar cuando se desconectan los auriculares y de informar
 * del estado a [GMusicEngine], que es lo que pinta la interfaz.
 */
object GMusicPlayer {

    private const val TAG = "GMusic"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: ExoPlayer? = null
    private var progreso: Job? = null
    private var contexto: Context? = null
    private var cache: SimpleCache? = null
    @Volatile private var videoActual: String? = null

    /** ¿ExoPlayer tiene cargado ese vídeo? */
    fun estaCargado(videoId: String): Boolean = player != null && videoActual == videoId

    /** Volumen (0..1) que se aplica a cada pista nueva. */
    @Volatile
    var volumen: Float = 1f
        private set

    /** Deja el reproductor listo. Se puede llamar varias veces sin coste. */
    fun attach(context: Context) {
        contexto = context.applicationContext
        if (player != null) return
        val exo = ExoPlayer.Builder(context.applicationContext)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus = */ true
        )
        exo.volume = volumen
        exo.addListener(oyente)
        player = exo
        arrancarProgreso()
        Log.i(TAG, "ExoPlayer listo")
    }

    /** Suelta el reproductor (al cerrar el launcher). */
    fun release() {
        progreso?.cancel()
        progreso = null
        player?.release()
        player = null
    }

    /**
     * Caché en disco (200 MB): lo ya escuchado suena al instante y sigue
     * funcionando sin conexión mientras esté guardado.
     */
    private fun cacheDisco(): SimpleCache? {
        cache?.let { return it }
        val contextoActual = contexto ?: return null
        return runCatching {
            SimpleCache(
                File(contextoActual.cacheDir, "gmusic_audio"),
                LeastRecentlyUsedCacheEvictor(200L * 1024 * 1024),
                StandaloneDatabaseProvider(contextoActual)
            ).also { cache = it }
        }.getOrNull()
    }

    /** Carga y reproduce una pista ya resuelta. */
    fun reproducir(
        pista: PistaAudio,
        usarCache: Boolean = true,
        inicioSeg: Int = 0,
        autoPlay: Boolean = true,
        videoId: String? = null
    ) {
        val exo = player ?: return
        videoActual = videoId
        runCatching {
            // Googlevideo rechaza los rangos abiertos de ExoPlayer; esta fuente
            // los parte en trozos de 512 KB que el servidor sí acepta.
            val http = DataSource.Factory {
                ChunkedAudioDataSource(pista.cabeceras, pista.url) {
                    val id = videoId ?: return@ChunkedAudioDataSource null
                    runCatching { com.zyrovent.glauncher.data.YouTubeAudio.pista(id, forzar = true) }
                        .getOrNull()
                }
            }
            val datos = if (usarCache) {
                val almacen = cacheDisco()
                if (almacen != null) {
                    CacheDataSource.Factory()
                        .setCache(almacen)
                        .setUpstreamDataSourceFactory(http)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                        .createDataSource()
                } else {
                    http.createDataSource()
                }
            } else {
                http.createDataSource()
            }

            val fuente = ProgressiveMediaSource.Factory { datos }
                .createMediaSource(MediaItem.fromUri(pista.url))

            exo.stop()
            exo.setMediaSource(fuente)
            if (inicioSeg > 0) exo.seekTo(inicioSeg.coerceAtLeast(0).toLong() * 1000L)
            exo.prepare()
            exo.playWhenReady = autoPlay
            exo.volume = volumen
            if (inicioSeg > 0) GMusicEngine.reportPosition(inicioSeg)
            if (autoPlay) GMusicEngine.report("buffering") else GMusicEngine.report("paused")
            if (pista.duracionSeg > 0) GMusicEngine.reportDuration(pista.duracionSeg.toInt())
        }.onFailure {
            Log.w(TAG, "No se pudo cargar el audio", it)
            GMusicEngine.report("error")
        }
    }

    fun reanudar() {
        Log.i(TAG, "ExoPlayer reanudar: player=${player != null} estado=${player?.playbackState}")
        player?.play()
    }

    fun pausar() {
        Log.i(TAG, "ExoPlayer pausar")
        player?.pause()
    }

    fun detener() {
        videoActual = null
        val exo = player ?: return
        exo.stop()
        exo.clearMediaItems()
        GMusicEngine.reportPosition(0)
    }

    /** Salta a un segundo concreto de la canción. */
    fun buscar(segundos: Long) {
        player?.seekTo(segundos.coerceAtLeast(0L) * 1000L)
    }

    fun volumen(valor: Float) {
        val v = valor.coerceIn(0f, 1f)
        volumen = v
        player?.volume = v
    }

    /** ¿Está sonando ahora mismo? (para pausar durante una llamada). */
    fun isPlaying(): Boolean = player?.isPlaying == true

    /** Posición actual en segundos (para la barra de progreso). */
    fun posicionSeg(): Int = ((player?.currentPosition ?: 0L) / 1000L).toInt()

    /** Duración real de la pista en segundos, si ExoPlayer ya la conoce. */
    fun duracionSeg(): Int {
        val duracion = player?.duration ?: 0L
        return if (duracion > 0) (duracion / 1000L).toInt() else 0
    }

    private fun arrancarProgreso() {
        if (progreso?.isActive == true) return
        progreso = scope.launch {
            while (isActive) {
                player?.let { exo ->
                    if (exo.isPlaying) {
                        GMusicEngine.reportPosition((exo.currentPosition / 1000L).toInt())
                    }
                }
                delay(1000)
            }
        }
    }

    private val oyente = object : Player.Listener {

        override fun onPlaybackStateChanged(estado: Int) {
            val exo = player ?: return
            when (estado) {
                Player.STATE_BUFFERING -> GMusicEngine.report("buffering")
                Player.STATE_READY -> {
                    if (exo.duration > 0) {
                        GMusicEngine.reportDuration((exo.duration / 1000L).toInt())
                    }
                    GMusicEngine.report(if (exo.playWhenReady) "playing" else "paused")
                }
                Player.STATE_ENDED -> GMusicEngine.report("ended")
                else -> Unit
            }
        }

        override fun onIsPlayingChanged(reproduciendo: Boolean) {
            // Evita avisar de "pausado" mientras se está cargando.
            val exo = player ?: return
            if (exo.playbackState == Player.STATE_BUFFERING) return
            GMusicEngine.report(if (reproduciendo) "playing" else "paused")
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(TAG, "Error de reproducción: ${error.errorCodeName}", error)
            GMusicEngine.report("error")
        }
    }
}
