package com.zyrovent.glauncher.ui.screens

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zyrovent.glauncher.audio.GMusic
import com.zyrovent.glauncher.audio.GMusicEngine
import com.zyrovent.glauncher.audio.MusicPlaybackBridge
import com.zyrovent.glauncher.audio.MusicService
import com.zyrovent.glauncher.data.YouTubeAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Motor de audio de GMusic.
 *
 * Vive en [com.zyrovent.glauncher.ui.LauncherRoot] y no se desmonta al cambiar
 * de pantalla, así que la música sigue sonando mientras se juega o se revisan
 * ajustes. El sonido lo pone una WebView ([com.zyrovent.glauncher.audio.GMusicWeb])
 * que carga la página de YouTube con CSS y JS inyectados; si un vídeo no se
 * puede reproducir ahí, se resuelve la URL de audio ([YouTubeAudio]) y se
 * reproduce con ExoPlayer como respaldo.
 *
 * Mientras suena, [MusicService] mantiene el proceso en primer plano con una
 * notificación de control, de modo que al salir del launcher el audio continúa.
 */
@Composable
fun MusicAudioEngine(
    vm: MusicViewModel,
    modifier: Modifier = Modifier,
    /** Hay una partida en curso: aquí no se dibuja nada, no hace falta. */
    @Suppress("UNUSED_PARAMETER") gameActive: Boolean = false
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val track = state.engineTrack

    // Comandos desde la notificación o los auriculares.
    DisposableEffect(Unit) {
        GMusic.preparar(context)
        MusicPlaybackBridge.onCommand = { command -> vm.onExternalCommand(command) }
        MusicPlaybackBridge.onSeek = { segundos -> vm.seek(segundos) }
        onDispose {
            if (MusicPlaybackBridge.onCommand != null) MusicPlaybackBridge.onCommand = null
            if (MusicPlaybackBridge.onSeek != null) MusicPlaybackBridge.onSeek = null
        }
    }

    // Al minimizar (onStop) se pasa al reproductor directo para que la música
    // siga sonando en segundo plano; la WebView de YouTube se pausa sola.
    val cicloVida = LocalLifecycleOwner.current
    DisposableEffect(cicloVida) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) vm.alPasarSegundoPlano()
        }
        cicloVida.lifecycle.addObserver(observador)
        onDispose { cicloVida.lifecycle.removeObserver(observador) }
    }

    // La WebView que suena NO se monta aquí: vive en una capa nativa de
    // MainActivity (ver el comentario allí). Metida en Compose como AndroidView
    // rompía el dibujado de la pantalla de juego en este equipo y todo salía
    // negro.

    // Notificación de reproducción (y proceso en primer plano) mientras suena.
    LaunchedEffect(state.audioActive, state.current?.id, state.paused) {
        val current = state.current
        if (state.audioActive && current != null) {
            MusicService.show(
                context = context.applicationContext,
                title = current.title,
                subtitle = current.uploader,
                playing = !state.paused,
                thumbnailUrl = current.thumbnail,
                durationSeconds = if (state.duration > 0) state.duration else current.seconds
            )
        } else {
            MusicService.hide(context.applicationContext)
        }
    }

    // Carga la pista. Primero con ExoPlayer (audio directo): arranca al
    // instante, no tiene los silencios ni las pausas solas de la WebView y
    // sigue sonando en segundo plano. Si la API de YouTube falla, se usa la
    // WebView de YouTube como respaldo.
    LaunchedEffect(track?.id, state.audioActive) {
        val actual = track
        if (!state.audioActive || actual == null) {
            GMusic.detener()
            return@LaunchedEffect
        }

        // Al volver al launcher (o recrearse la pantalla) el reproductor puede
        // seguir con la canción cargada: no se recarga ni se reinicia.
        if (GMusic.estaCargado(actual.id)) {
            if (state.paused) GMusic.pausar() else GMusic.reanudar()
            return@LaunchedEffect
        }

        val deseaSonar = !state.paused
        val inicio = if (state.position > 1) state.position else 0
        var intento = 0
        while (intento < 2) {
            val pista = withContext(Dispatchers.IO) {
                runCatching { YouTubeAudio.pista(actual.id, forzar = intento > 0) }.getOrNull()
            }
            if (pista != null) {
                Log.i("GMusic", "URL audio: ${pista.url}")
                GMusic.cargarDirecto(
                    pista = pista,
                    usarCache = intento == 0,
                    inicioSeg = inicio,
                    autoPlay = deseaSonar,
                    videoId = actual.id
                )
                val resultado = withTimeoutOrNull(12_000) {
                    GMusicEngine.state.first {
                        it == "playing" || it == "error" || (!deseaSonar && it == "paused")
                    }
                }
                // Si sigue cargando (null) se le deja terminar; solo se cambia
                // de motor si dio error.
                if (resultado != "error") return@LaunchedEffect
                Log.i("GMusic", "El audio directo falló; reintentando")
            }
            intento++
        }

        Log.i("GMusic", "El audio directo no está disponible; usando la WebView")
        vm.avisarLogin()
        GMusic.cargarWeb(actual.id)

        val esperar = suspend {
            withTimeoutOrNull(12_000) {
                GMusicEngine.state.first { it == "playing" || it == "error" }
            }
        }
        var arranque = esperar()
        if (arranque == "playing") return@LaunchedEffect
        if (arranque == null) {
            Log.i("GMusic", "El reproductor no arrancó a tiempo; recargando una vez")
            GMusic.cargarWeb(actual.id)
            arranque = esperar()
            if (arranque == "playing") return@LaunchedEffect
        }
        if (arranque == "error") GMusicEngine.report("error")
    }

    // Play / pausa / parar pedidos desde la interfaz o la notificación.
    LaunchedEffect(state.commandSeq) {
        Log.i("GMusic", "Comando: ${state.command} (directo=${GMusic.esDirecto()})")
        when (state.command) {
            "pause" -> GMusic.pausar()
            "play" -> GMusic.reanudar()
            "stop" -> GMusic.detener()
        }
    }

    // El volumen se aplica al motor activo y se recuerda para el siguiente.
    LaunchedEffect(state.volume) {
        GMusic.volumen(state.volume)
    }

    // Sin vista: solo audio. Se deja un Box vacío para conservar el contrato.
    Box(modifier.size(0.dp))
}
