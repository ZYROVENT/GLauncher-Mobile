package com.zyrovent.glauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockRed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyrovent.glauncher.audio.GMusic
import com.zyrovent.glauncher.audio.GMusicEngine
import com.zyrovent.glauncher.audio.GMusicWeb
import com.zyrovent.glauncher.audio.MusicPlaybackBridge
import com.zyrovent.glauncher.data.MusicRepository
import com.zyrovent.glauncher.data.MusicTrack
import com.zyrovent.glauncher.data.Playlist
import com.zyrovent.glauncher.data.PlaylistStore
import com.zyrovent.glauncher.data.YouTubeAudio
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.IconArrowLeft
import com.zyrovent.glauncher.ui.components.IconArrowRight
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.GoogleLoginDialog
import com.zyrovent.glauncher.ui.components.IconList
import com.zyrovent.glauncher.ui.components.IconNote
import com.zyrovent.glauncher.ui.components.IconPause
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.IconPlaylistQueue
import com.zyrovent.glauncher.ui.components.IconSearch
import com.zyrovent.glauncher.ui.components.IconStop
import com.zyrovent.glauncher.ui.components.IconTrash
import com.zyrovent.glauncher.ui.components.IconVolume
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.McTextField
import com.zyrovent.glauncher.ui.components.PixelArt
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.RemoteIcon
import com.zyrovent.glauncher.ui.components.SectionLabel
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.DangerRed
import com.zyrovent.glauncher.ui.theme.Gold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.zyrovent.glauncher.ui.theme.WindowShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import com.zyrovent.glauncher.ui.theme.ControlShape

data class MusicUiState(
    val query: String = "",
    val results: List<MusicTrack> = emptyList(),
    val loading: Boolean = false,
    val current: MusicTrack? = null,
    /** Pista cargada en la WebView; se conserva aunque se pulse DETENER. */
    val engineTrack: MusicTrack? = null,
    /** El usuario quiere que suene (aunque la WebView se haya pausado sola). */
    val quiereSonar: Boolean = false,
    /** La WebView ya está creada, aunque todavía no tenga canción. */
    val warmUp: Boolean = false,
    /** El motor de audio (WebView invisible) está montado. */
    val audioActive: Boolean = false,
    val paused: Boolean = false,
    /** La WebView avisó de que está cargando (buffering). */
    val buffering: Boolean = false,
    /** Último comando enviado al WebView. */
    val command: String = "",
    val commandSeq: Int = 0,
    val status: String = "",
    val error: String? = null,
    val playlists: List<Playlist> = emptyList(),
    /** Playlist que está sonando; null si viene de los resultados de búsqueda. */
    val activePlaylistId: String? = null,
    /** Volumen del reproductor, de 0 a 1. */
    val volume: Float = MusicPlaybackBridge.volume,
    /** Segundo actual de la canción (barra de progreso). */
    val position: Int = 0,
    /** Duración real de la canción en segundos. */
    val duration: Int = 0,
    /** Repetir siempre la misma canción al terminar (en vez de pasar a la siguiente). */
    val repeatOne: Boolean = false,
    /** YouTube pidió iniciar sesión para reproducir sin bloqueos. */
    val avisoLogin: Boolean = false
)

/**
 * Última sesión de GMusic. Vive fuera del ViewModel para que, si Android
 * recrea la actividad al volver del segundo plano, la canción que seguía
 * sonando en la WebView no se detenga ni se pinte como parada.
 */
object MusicSessionStore {
    @Volatile
    var snapshot: MusicUiState? = null
}

class MusicViewModel : ViewModel() {

    private val repository = MusicRepository()

    private val _state = MutableStateFlow(
        MusicSessionStore.snapshot?.copy(
            loading = false,
            buffering = false,
            command = "",
            commandSeq = 0,
            error = null
        ) ?: MusicUiState(playlists = PlaylistStore.load())
    )
    val state: StateFlow<MusicUiState> = _state.asStateFlow()

    init {
        // Guarda cada cambio para sobrevivir a la recreación de la actividad.
        viewModelScope.launch {
            _state.collect { MusicSessionStore.snapshot = it }
        }
        // El reproductor reporta su estado real (cargando, sonando, pausado).
        viewModelScope.launch {
            GMusicEngine.state.collect { report -> applyEngineReport(report) }
        }
        viewModelScope.launch {
            GMusicEngine.duration.collect { segundos ->
                if (segundos > 0) _state.update { it.copy(duration = segundos) }
            }
        }
        viewModelScope.launch {
            GMusicEngine.position.collect { segundos ->
                _state.update { it.copy(position = segundos) }
            }
        }
    }

    /** Crea la WebView al entrar en GMusic para que el primer play no espere. */
    fun warmUp() {
        if (!_state.value.warmUp) _state.update { it.copy(warmUp = true) }
    }

    fun onQuery(value: String) = _state.update { it.copy(query = value) }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) {
            _state.update { it.copy(error = "Escribe un título o un artista.") }
            return
        }
        _state.update { it.copy(loading = true, error = null, status = "Buscando en YouTube…") }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { repository.search(query) } }
                .onSuccess { tracks ->
                    _state.update {
                        it.copy(
                            loading = false,
                            results = tracks,
                            status = "${tracks.size} resultados",
                            error = if (tracks.isEmpty()) "Sin resultados para \"$query\"." else null
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            loading = false,
                            status = "",
                            error = error.message ?: "No se pudo buscar. Revisa la conexión."
                        )
                    }
                }
        }
    }

    /** Empieza a sonar solo el audio, sin abrir ninguna ventana. */
    fun play(track: MusicTrack, playlistId: String? = null) {
        val sameTrack = _state.value.engineTrack?.id == track.id
        _state.update {
            it.copy(
                current = track,
                engineTrack = track,
                warmUp = true,
                audioActive = true,
                paused = false,
                quiereSonar = true,
                buffering = !sameTrack,
                command = "play",
                commandSeq = it.commandSeq + 1,
                error = null,
                activePlaylistId = playlistId,
                status = if (sameTrack) "Reanudando \"${track.title}\"" else "Cargando \"${track.title}\"…",
                position = if (sameTrack) it.position else 0,
                duration = if (sameTrack) it.duration else track.seconds
            )
        }
    }

    fun togglePause() {
        if (_state.value.paused) resume() else pause()
    }

    /** Volumen real del vídeo: se aplica ya al <video> y se recuerda en el estado. */
    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        MusicPlaybackBridge.volume = v
        _state.update { it.copy(volume = v) }
    }

    /** Enciende o apaga «repetir esta canción». */
    fun toggleRepeat() = _state.update { it.copy(repeatOne = !it.repeatOne) }

    /** Vuelve a poner la canción actual desde el principio. */
    fun replay() {
        val track = _state.value.current ?: return
        play(track, _state.value.activePlaylistId)
    }

    /** Salta a un segundo concreto de la canción. */
    fun seek(segundos: Int) {
        if (!_state.value.audioActive) return
        GMusic.buscar(segundos.toLong())
        _state.update { it.copy(position = segundos.coerceAtLeast(0)) }
    }

    fun pause() {
        _state.update { state ->
            if (state.current == null || !state.audioActive) return@update state
            state.copy(
                paused = true,
                quiereSonar = false,
                buffering = false,
                command = "pause",
                commandSeq = state.commandSeq + 1,
                status = "En pausa"
            )
        }
    }

    fun resume() {
        _state.update { state ->
            val track = state.current ?: state.engineTrack ?: return@update state
            state.copy(
                current = track,
                audioActive = true,
                paused = false,
                quiereSonar = true,
                command = "play",
                commandSeq = state.commandSeq + 1,
                status = "Suena \"${track.title}\""
            )
        }
    }

    fun stop() {
        handoff?.cancel()
        handoff = null
        enHandoff = false
        _state.update { state ->
            val wasActive = state.audioActive
            state.copy(
                audioActive = false,
                paused = false,
                quiereSonar = false,
                buffering = false,
                current = null,
                activePlaylistId = null,
                command = if (wasActive) "pause" else state.command,
                commandSeq = if (wasActive) state.commandSeq + 1 else state.commandSeq,
                status = "Audio detenido"
            )
        }
    }

    /** YouTube bloqueó las peticiones sin cuenta: se muestra el aviso de login. */
    fun avisarLogin() {
        if (!_state.value.avisoLogin) _state.update { it.copy(avisoLogin = true) }
    }

    /** Cola actual: la playlist activa o, si no, los resultados de búsqueda. */
    private fun queue(): List<MusicTrack> {
        val current = _state.value
        val playlist = current.playlists.firstOrNull { it.id == current.activePlaylistId }
        return playlist?.tracks ?: current.results
    }

    fun skipNext() {
        val list = queue()
        val currentId = _state.value.current?.id
        if (list.isNotEmpty()) {
            val idx = list.indexOfFirst { it.id == currentId }
            val nextTrack = if (idx in 0 until list.size - 1) list[idx + 1] else list.first()
            play(nextTrack, _state.value.activePlaylistId)
        }
    }

    fun skipPrevious() {
        val list = queue()
        val currentId = _state.value.current?.id
        if (list.isNotEmpty()) {
            val idx = list.indexOfFirst { it.id == currentId }
            val prevTrack = if (idx > 0) list[idx - 1] else list.last()
            play(prevTrack, _state.value.activePlaylistId)
        }
    }

    /** Volumen previo al ducking (cuando otra app pide bajar el volumen). */
    private var volumenAntesDeDuck: Float = 1f

    /** Cambio en curso de la WebView a ExoPlayer al pasar a segundo plano. */
    private var enHandoff: Boolean = false
    private var handoff: Job? = null

    /**
     * Al minimizar el launcher la WebView de YouTube se pausa sola. Para que
     * la música siga sonando se resuelve el audio y se pasa al reproductor
     * directo (ExoPlayer) en la misma posición, sin cortar la canción.
     */
    fun alPasarSegundoPlano() {
        val actual = _state.value
        if (!actual.audioActive) return
        // ExoPlayer ya sigue sonando solo en segundo plano.
        if (GMusic.esDirecto()) return
        val track = actual.engineTrack ?: actual.current ?: return
        val pos = actual.position
        val seguirSonando = actual.quiereSonar
        enHandoff = true
        handoff?.cancel()
        handoff = viewModelScope.launch {
            // Primero la URL que ya está usando la WebView (siempre válida en
            // este móvil); si no, se resuelve por la API de YouTube.
            val capturada = GMusic.pistaCapturada()
            val pista = capturada ?: withContext(Dispatchers.IO) {
                runCatching { YouTubeAudio.pista(track.id) }.getOrNull()
            }
            android.util.Log.i(
                "GMusic",
                "Handoff a ExoPlayer: " + if (capturada != null) "URL de la WebView" else "URL de la API"
            )
            android.util.Log.i("GMusic", "URL audio: ${pista?.url}")
            android.util.Log.i("GMusic", "Agente audio: ${pista?.agente}")
            if (pista == null) {
                enHandoff = false
                return@launch
            }
            if (!_state.value.audioActive) {
                enHandoff = false
                return@launch
            }
            GMusic.cargarDirecto(
                pista = pista,
                usarCache = true,
                inicioSeg = pos,
                autoPlay = seguirSonando,
                videoId = track.id
            )
            // Deja tiempo a que el audio directo arranque y a que se descarten
            // los últimos eventos «paused» que manda la WebView al ocultarse.
            kotlinx.coroutines.delay(1500)
            enHandoff = false
        }
    }

    /** Comandos que llegan desde la notificación o los auriculares. */
    fun onExternalCommand(command: String) {
        when (command) {
            "play" -> resume()
            "pause" -> pause()
            "stop" -> stop()
            "next" -> skipNext()
            "previous" -> skipPrevious()
            "rewind" -> seek((_state.value.position - 10).coerceAtLeast(0))
            "forward" -> seek(_state.value.position + 10)
            "duck" -> {
                volumenAntesDeDuck = _state.value.volume
                setVolume((_state.value.volume * 0.25f).coerceAtLeast(0f))
            }
            "unduck" -> setVolume(volumenAntesDeDuck)
        }
    }

    // ---------------- Playlists ----------------

    fun createPlaylist(name: String): Playlist? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val playlist = Playlist("pl_" + System.currentTimeMillis(), clean)
        val list = _state.value.playlists + playlist
        _state.update { it.copy(playlists = list) }
        PlaylistStore.save(list)
        return playlist
    }

    fun deletePlaylist(id: String) {
        val list = _state.value.playlists.filter { it.id != id }
        _state.update {
            it.copy(
                playlists = list,
                activePlaylistId = if (it.activePlaylistId == id) null else it.activePlaylistId
            )
        }
        PlaylistStore.save(list)
    }

    fun addToPlaylist(playlistId: String, track: MusicTrack) {
        val list = _state.value.playlists.map { playlist ->
            if (playlist.id == playlistId && playlist.tracks.none { it.id == track.id }) {
                playlist.copy(tracks = playlist.tracks + track)
            } else {
                playlist
            }
        }
        _state.update { it.copy(playlists = list) }
        PlaylistStore.save(list)
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) {
        val list = _state.value.playlists.map { playlist ->
            if (playlist.id == playlistId) {
                playlist.copy(tracks = playlist.tracks.filterNot { it.id == trackId })
            } else {
                playlist
            }
        }
        _state.update { it.copy(playlists = list) }
        PlaylistStore.save(list)
    }

    fun playPlaylist(playlistId: String) {
        val playlist = _state.value.playlists.firstOrNull { it.id == playlistId } ?: return
        playlist.tracks.firstOrNull()?.let { play(it, playlistId) }
    }

    fun playPlaylistTrack(playlistId: String, track: MusicTrack) = play(track, playlistId)

    /** Traduce lo que cuenta la WebView a estado visible de la interfaz. */
    /**
     * La canción terminó.
     *
     * Antes se quedaba en «Canción terminada» y el reproductor se paraba ahí
     * para siempre. Ahora, si está activado «repetir», vuelve a empezar la
     * misma; si no, pasa sola a la siguiente de la cola (o a la primera si
     * era la última), que es lo que se espera de un reproductor.
     */
    private fun alTerminar() {
        val actual = _state.value
        if (!actual.audioActive) return
        val repetir = actual.repeatOne
        _state.update {
            it.copy(
                paused = true,
                buffering = false,
                status = if (repetir) "Repitiendo «${it.current?.title.orEmpty()}»" else "Canción terminada"
            )
        }
        when {
            repetir -> replay()
            queue().size > 1 -> skipNext()
            else -> Unit
        }
    }

    private fun applyEngineReport(report: String) {
        if (report.isBlank()) return
        // Mientras se cambia a ExoPlayer, la WebView avisa de que se pausa al
        // quedar oculta: ese aviso no debe parar la reproducción.
        if (enHandoff && report == "paused") return
        if (report == "ended") {
            alTerminar()
            return
        }
        _state.update { state ->
            if (!state.audioActive) return@update state
            when (report) {
                "playing" -> state.copy(
                    paused = false,
                    quiereSonar = true,
                    buffering = false,
                    status = "Suena \"${state.current?.title.orEmpty()}\""
                )

                "buffering" -> state.copy(buffering = true, status = "Cargando audio…")
                "paused" -> state.copy(paused = true, buffering = false, status = "En pausa")
                "blocked" -> state.copy(
                    paused = true,
                    buffering = false,
                    status = "YouTube pidió tocar reproducir: usa REANUDAR"
                )

                "error" -> state.copy(
                    paused = true,
                    buffering = false,
                    avisoLogin = true,
                    error = "No se pudo reproducir. Si YouTube pide iniciar sesión, " +
                        "entra con tu cuenta de Google. Próximamente funcionará sin iniciar sesión."
                )

                else -> state
            }
        }
    }
}

@Composable
fun MusicScreen(vm: MusicViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val current = state.current

    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    val compact = LocalConfiguration.current.screenHeightDp < 420 ||
        LocalConfiguration.current.screenWidthDp < 700
    val contexto = LocalContext.current
    var mostrarLoginGoogle by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) } // 0 = resultados, 1 = playlists
    var creatingPlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var addingTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var expandedPlaylist by remember { mutableStateOf<String?>(null) }

    var currentPage by remember { mutableStateOf(1) }
    // El volumen sale del ViewModel: así sobrevive al cambiar de pestaña y
    // llega de verdad al <video> de YouTube.
    val volume = state.volume

    // Deja la WebView lista antes del primer play.
    LaunchedEffect(Unit) { vm.warmUp() }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (compact) 6.dp else 10.dp,
                    vertical = if (compact) 5.dp else 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            // ---- Cuadro Principal GMusic según el boceto de la libreta ----
            BedrockWindow(
                title = "Gmusic",
                                        subtitle = if (current != null) "Reproduciendo: ${current.title}" else if (material) "Tu música, en segundo plano" else "Tu reproductor Bedrock",
                icon = IconNote,
                modifier = Modifier.fillMaxWidth().weight(1f),
                fillHeight = true,
                trailing = {
                    McButton(
                        text = "Cuenta",
                        onClick = { mostrarLoginGoogle = true },
                        icon = IconHead,
                        tone = McButtonTone.Ghost,
                        height = if (compact) 26.dp else 30.dp,
                        modifier = Modifier.width(if (compact) 94.dp else 104.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    McTag(
                        when {
                            !state.audioActive -> "DETENIDO"
                            state.buffering -> "CARGANDO"
                            state.paused -> "EN PAUSA"
                            else -> "SONANDO"
                        },
                        when {
                            state.buffering -> Gold
                            state.audioActive && !state.paused -> BedrockGreen
                            else -> BedrockTextDim
                        }
                    )
                }
            ) {
                // En Listas no se muestra el buscador: solo el botón para volver
                // a Canciones, así la lista de playlists gana espacio.
                if (tab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            McTextField(
                                value = state.query,
                                onValueChange = vm::onQuery,
                                placeholder = "Buscar...",
                                verticalPadding = if (compact) 5.dp else 7.dp
                            )
                        }
                        McButton(
                            text = if (state.loading) "..." else "Buscar",
                            onClick = vm::search,
                            enabled = !state.loading,
                            icon = IconSearch,
                            tone = McButtonTone.Success,
                            height = if (compact) 30.dp else 32.dp,
                            modifier = Modifier.width(if (compact) 98.dp else 118.dp)
                        )
                        McButton(
                            text = "Listas",
                            onClick = { tab = 1 },
                            icon = IconPlaylistQueue,
                            tone = McButtonTone.Ghost,
                            height = if (compact) 30.dp else 32.dp,
                            modifier = Modifier.width(if (compact) 86.dp else 96.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        McButton(
                            text = "Canciones",
                            onClick = { tab = 0 },
                            icon = IconList,
                            tone = McButtonTone.Ghost,
                            height = if (compact) 30.dp else 32.dp,
                            modifier = Modifier.width(if (compact) 104.dp else 118.dp)
                        )
                    }
                }

                // Aviso cuando YouTube pide cuenta: explica el error y que se
                // arreglará pronto para que funcione sin iniciar sesión.
                if (state.avisoLogin) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ControlShape)
                            .background(Gold.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            PixelText(
                                text = "YouTube pide iniciar sesión",
                                color = Gold,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                            PixelText(
                                text = "Sin cuenta la reproducción falla o se pausa sola. " +
                                    "Entra con tu cuenta de Google. Próximamente se arreglará " +
                                    "para que funcione sin iniciar sesión.",
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2
                            )
                        }
                        McButton(
                            text = "Entrar",
                            onClick = { mostrarLoginGoogle = true },
                            icon = IconHead,
                            tone = McButtonTone.Success,
                            height = if (compact) 28.dp else 32.dp,
                            modifier = Modifier.width(if (compact) 82.dp else 96.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Lista de resultados / Playlists ocupando todo el ancho central
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (tab == 0) {
                        if (state.results.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                PixelText(
                                    text = if (state.loading) "Buscando en YouTube..." else "Escribe arriba y toca Buscar para encontrar música.",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(state.results, key = { _, t -> t.id }) { index, track ->
                                    MusicRow(
                                        index = index + 1,
                                        track = track,
                                        active = current?.id == track.id,
                                        paused = current?.id == track.id && state.paused,
                                        onClick = { vm.play(track) },
                                        onAdd = { addingTrack = track }
                                    )
                                }
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .border(1.dp, BedrockBorderSoft)
                                                .background(BedrockVoid.copy(alpha = 0.6f))
                                                .clickable { if (currentPage > 1) currentPage-- },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PixelIcon(art = IconArrowLeft, size = 10.dp, tint = BedrockText)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 6.dp)
                                                .border(1.dp, BedrockBorderSoft)
                                                .background(BedrockVoid.copy(alpha = 0.6f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            PixelText(
                                                text = "Page $currentPage",
                                                color = BedrockGreen,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .border(1.dp, BedrockBorderSoft)
                                                .background(BedrockVoid.copy(alpha = 0.6f))
                                                .clickable { currentPage++ },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PixelIcon(art = IconArrowRight, size = 10.dp, tint = BedrockText)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            McButton(
                                text = "+ NUEVA PLAYLIST",
                                onClick = {
                                    newPlaylistName = ""
                                    creatingPlaylist = true
                                },
                                tone = McButtonTone.Success,
                                height = 32.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (state.playlists.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    PixelText(
                                        text = "Aún no tienes listas de reproducción creadas.",
                                        color = BedrockTextDim,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    itemsIndexed(state.playlists, key = { _, p -> p.id }) { _, playlist ->
                                        PlaylistRow(
                                            playlist = playlist,
                                            expanded = expandedPlaylist == playlist.id,
                                            playing = state.activePlaylistId == playlist.id && state.audioActive,
                                            currentId = current?.id,
                                            onToggle = {
                                                expandedPlaylist =
                                                    if (expandedPlaylist == playlist.id) null else playlist.id
                                            },
                                            onPlay = { vm.playPlaylist(playlist.id) },
                                            onDelete = { vm.deletePlaylist(playlist.id) },
                                            onPlayTrack = { vm.playPlaylistTrack(playlist.id, it) },
                                            onRemoveTrack = { vm.removeFromPlaylist(playlist.id, it.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Reproductor inferior en dos filas para que respire: carátula,
                // título, progreso y cola arriba; transporte y volumen abajo.
                val duracionTotal = if (state.duration > 0) state.duration else (current?.seconds ?: 0)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(if (material) BedrockRow.copy(alpha = 0.55f) else BedrockVoid.copy(alpha = 0.85f))
                        .then(
                            if (material) Modifier
                            else Modifier.border(1.dp, BedrockBorderSoft)
                        )
                        .padding(
                            horizontal = if (material) 12.dp else 8.dp,
                            vertical = if (material) (if (compact) 6.dp else 9.dp) else 5.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (material) (if (compact) 36.dp else 44.dp) else 26.dp)
                                .clip(ControlShape)
                                .then(if (material) Modifier else Modifier.border(1.dp, BedrockBorderSoft)),
                            contentAlignment = Alignment.Center
                        ) {
                            RemoteIcon(
                                url = current?.thumbnail,
                                size = if (material) (if (compact) 34.dp else 42.dp) else 24.dp,
                                fallback = IconNote
                            )
                        }
                        Spacer(Modifier.width(if (material) 10.dp else 8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            PixelText(
                                text = current?.title ?: "Smoke it...",
                                color = if (current != null) BedrockText else BedrockTextDim,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PixelText(
                                    text = tiempoTexto(state.position),
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Spacer(Modifier.width(6.dp))
                                BarraProgreso(
                                    posicion = state.position,
                                    duracion = duracionTotal,
                                    onSeek = vm::seek,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                PixelText(
                                    text = tiempoTexto(duracionTotal),
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        // Botón de cola / Playlists
                        Box(
                            modifier = Modifier
                                .size(if (material) 32.dp else 24.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .then(if (material) Modifier.background(BedrockPanel.copy(alpha = 0.7f)) else Modifier)
                                .clickable { tab = if (tab == 0) 1 else 0 },
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon(art = IconPlaylistQueue, size = 15.dp, tint = BedrockHighlight)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.weight(1f))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (material) 10.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TransportButton(
                                icon = IconArrowLeft,
                                enabled = state.audioActive,
                                width = if (material) 42.dp else 34.dp,
                                onClick = vm::skipPrevious
                            )
                            TransportButton(
                                icon = if (state.paused) IconPlay else IconPause,
                                enabled = state.audioActive,
                                width = if (material) 48.dp else 40.dp,
                                tone = BedrockGreen,
                                playing = state.audioActive && !state.paused,
                                onClick = vm::togglePause
                            )
                            TransportButton(
                                icon = IconArrowRight,
                                enabled = state.audioActive,
                                width = if (material) 42.dp else 34.dp,
                                onClick = vm::skipNext
                            )
                        }
                        Spacer(Modifier.weight(1.4f))

                        PixelIcon(art = IconVolume, size = 14.dp, tint = BedrockHighlight)
                        Spacer(Modifier.width(6.dp))
                        BoxWithConstraints(
                            modifier = Modifier
                                .width(if (compact) 72.dp else (if (material) 108.dp else 96.dp))
                                .height(26.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        vm.setVolume(offset.x / size.width)
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures { change, _ ->
                                        change.consume()
                                        vm.setVolume(change.position.x / size.width)
                                    }
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            val anchoBarra = maxWidth
                            val radio = if (material) RoundedCornerShape(50) else RoundedCornerShape(0.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (material) 5.dp else 8.dp)
                                    .clip(radio)
                                    .then(if (material) Modifier else Modifier.border(1.dp, BedrockBorderSoft))
                                    .background(if (material) BedrockTextDim.copy(alpha = 0.25f) else BedrockBar)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = volume)
                                    .height(if (material) 5.dp else 8.dp)
                                    .clip(radio)
                                    .background(BedrockGreen)
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = (anchoBarra * volume) - (if (material) 6.dp else 4.dp))
                                    .size(if (material) 12.dp else 8.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (material) BedrockGreen else BedrockHighlight)
                                    .then(if (material) Modifier else Modifier.border(1.dp, BedrockVoid))
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }

        // ---- Modal: crear playlist ----
        if (creatingPlaylist) {
            ModalBox(onDismiss = { creatingPlaylist = false }) {
                PixelText("NUEVA PLAYLIST", color = BedrockText, style = MaterialTheme.typography.titleMedium)
                McTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = "Nombre de la lista",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    McButton(
                        "CANCELAR",
                        onClick = { creatingPlaylist = false },
                        tone = McButtonTone.Ghost,
                        height = 38.dp,
                        modifier = Modifier.weight(1f)
                    )
                    McButton(
                        "CREAR",
                        onClick = {
                            vm.createPlaylist(newPlaylistName)
                            creatingPlaylist = false
                            tab = 1
                        },
                        icon = IconCheck,
                        tone = McButtonTone.Success,
                        height = 38.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // ---- Modal: añadir canción a playlist ----
        addingTrack?.let { track ->
            ModalBox(onDismiss = { addingTrack = null }) {
                PixelText(
                    "AÑADIR A PLAYLIST",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleMedium
                )
                PixelText(track.title, color = BedrockTextDim, style = MaterialTheme.typography.bodySmall, maxLines = 2)

                if (state.playlists.isEmpty()) {
                    PixelText(
                        "Todavía no hay playlists. Crea una abajo.",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                } else {
                    state.playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BedrockRow)
                                .border(1.dp, BedrockBorderSoft)
                                .clickable {
                                    vm.addToPlaylist(playlist.id, track)
                                    addingTrack = null
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelText(playlist.name, color = BedrockText, modifier = Modifier.weight(1f))
                            PixelText("${playlist.tracks.size}", color = BedrockGreen)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    McButton(
                        "CERRAR",
                        onClick = { addingTrack = null },
                        tone = McButtonTone.Ghost,
                        height = 36.dp,
                        modifier = Modifier.weight(1f)
                    )
                    McButton(
                        "CREAR Y AÑADIR",
                        onClick = {
                            vm.createPlaylist(track.uploader.ifBlank { "Mi lista" })
                                ?.let { vm.addToPlaylist(it.id, track) }
                            addingTrack = null
                            tab = 1
                        },
                        tone = McButtonTone.Success,
                        height = 36.dp,
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        }

        // ---- Modal: iniciar sesión con Google ----
        if (mostrarLoginGoogle) {
            GoogleLoginDialog(
                onDismiss = { mostrarLoginGoogle = false },
                onContinuar = { cuenta ->
                    mostrarLoginGoogle = false
                    GMusicWeb.abrirLogin(contexto, cuenta)
                }
            )
        }
    }
}

@Composable
private fun ModalBox(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

/** Botón cuadrado de icono: nunca empuja el texto de al lado. */
@Composable
private fun IconAction(
    icon: PixelArt,
    tint: Color = BedrockText,
    background: Color = BedrockVoid,
    size: Dp = 34.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(6.dp))
            .background(background.copy(alpha = 0.9f))
            .border(1.dp, BedrockBorderSoft, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(art = icon, size = size * 0.55f, tint = tint)
    }
}

@Composable
private fun MusicRow(
    index: Int,
    track: MusicTrack,
    active: Boolean,
    paused: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit
) {
    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    val compact = LocalConfiguration.current.screenHeightDp < 420 ||
        LocalConfiguration.current.screenWidthDp < 700
    val borderColor = if (active) BedrockGreen else BedrockBorderSoft.copy(alpha = 0.5f)

    Row(
        Modifier
            .fillMaxWidth()
            .height(if (compact) 48.dp else 56.dp)
            .clip(ControlShape)
            .background(
                when {
                    material && active -> BedrockGreen.copy(alpha = 0.16f)
                    material -> BedrockRow.copy(alpha = 0.5f)
                    active -> BedrockRow
                    else -> BedrockVoid.copy(alpha = 0.5f)
                }
            )
            .then(
                if (material) Modifier
                else Modifier.border(if (active) 2.dp else 1.dp, borderColor)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (material) 12.dp else 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            PixelText(
                text = index.toString(),
                color = if (active) BedrockGreen else BedrockTextDim,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        RemoteIcon(url = track.thumbnail, size = 40.dp, fallback = IconNote, modifier = Modifier.width(40.dp))
        Box(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            PixelText(
                text = track.title,
                color = if (active) BedrockGreen else BedrockText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
            PixelText(
                text = "${track.uploader} · ${track.durationLabel}",
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
        }
        IconAction(icon = IconPlay, tint = if (active && !paused) BedrockGreen else BedrockText, onClick = onClick)
        Box(Modifier.width(6.dp))
        IconAction(icon = IconNote, tint = Gold, onClick = onAdd)
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    expanded: Boolean,
    playing: Boolean,
    currentId: String?,
    onToggle: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onPlayTrack: (MusicTrack) -> Unit,
    onRemoveTrack: (MusicTrack) -> Unit
) {
    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(
                when {
                    material && playing -> BedrockGreen.copy(alpha = 0.16f)
                    material -> BedrockRow.copy(alpha = 0.5f)
                    playing -> BedrockRow
                    else -> BedrockVoid.copy(alpha = 0.45f)
                }
            )
            .then(
                if (material) Modifier
                else Modifier.border(if (playing) 2.dp else 1.dp, if (playing) BedrockGreen else BedrockBorderSoft)
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelText(
                text = if (expanded) "▾" else "▸",
                color = BedrockTextDim,
                modifier = Modifier.width(18.dp)
            )
            Column(Modifier.weight(1f)) {
                PixelText(playlist.name, color = BedrockText, maxLines = 1)
                PixelText(
                    text = "${playlist.tracks.size} canciones",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconAction(icon = IconPlay, tint = BedrockGreen, onClick = onPlay)
            Box(Modifier.width(6.dp))
            IconAction(icon = IconTrash, tint = DangerRed, onClick = onDelete)
        }

        if (expanded) {
            if (playlist.tracks.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(10.dp)) {
                    PixelText(
                        "Playlist vacía: añade canciones con el botón + de los resultados.",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }
            } else {
                playlist.tracks.forEachIndexed { index, track ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelText(
                            text = "${index + 1}",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.width(20.dp)
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { onPlayTrack(track) }
                        ) {
                            PixelText(
                                text = track.title,
                                color = if (track.id == currentId) BedrockGreen else BedrockText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                            PixelText(
                                text = track.uploader,
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                        }
                        IconAction(icon = IconClose, tint = BedrockTextDim, size = 28.dp, onClick = { onRemoveTrack(track) })
                    }
                }
            }
        }
    }
}

/**
 * Botón de transporte del reproductor. Usa iconos limpios y, en Material You,
 * el botón de play se rellena con el color de acento y late mientras suena.
 */
@Composable
private fun TransportButton(
    icon: PixelArt,
    enabled: Boolean = true,
    width: Dp = 38.dp,
    tone: Color = BedrockText,
    playing: Boolean = false,
    onClick: () -> Unit
) {
    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    val pulse = rememberInfiniteTransition(label = "transportPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (playing) 1.06f else 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(700),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "transportScale"
    )
    val filled = material && tone == BedrockGreen

    Box(
        modifier = Modifier
            .width(width)
            .height(38.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(ControlShape)
            .background(
                when {
                    filled -> BedrockGreen
                    enabled -> BedrockRow
                    else -> BedrockPanel
                }
            )
            .border(1.dp, if (filled) BedrockGreen else BedrockBorderSoft, ControlShape)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(
            art = icon,
            size = 15.dp,
            tint = when {
                !enabled -> BedrockTextDim
                filled -> BedrockVoid
                else -> tone
            }
        )
    }
}


/** 125 -> "2:05". */
private fun tiempoTexto(segundos: Int): String {
    val total = segundos.coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

/**
 * Barra de progreso de la canción: toca o arrastra para saltar a otro punto.
 * Con ExoPlayer el salto es inmediato.
 */
@Composable
private fun BarraProgreso(
    posicion: Int,
    duracion: Int,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    val fraccion = if (duracion > 0) (posicion.toFloat() / duracion).coerceIn(0f, 1f) else 0f
    BoxWithConstraints(
        modifier = modifier
            .height(12.dp)
            .pointerInput(duracion) {
                detectTapGestures { punto ->
                    if (duracion > 0 && size.width > 0) {
                        onSeek(((punto.x / size.width) * duracion).toInt())
                    }
                }
            }
            .pointerInput(duracion) {
                detectHorizontalDragGestures { cambio, _ ->
                    cambio.consume()
                    if (duracion > 0 && size.width > 0) {
                        onSeek(((cambio.position.x / size.width) * duracion).toInt())
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val radio = if (material) RoundedCornerShape(50) else RoundedCornerShape(0.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (material) 5.dp else 4.dp)
                .clip(radio)
                .background(if (material) BedrockTextDim.copy(alpha = 0.25f) else BedrockBar)
        )
        Box(
            Modifier
                .fillMaxWidth(fraccion)
                .height(if (material) 5.dp else 4.dp)
                .clip(radio)
                .background(BedrockGreen)
        )
        Box(
            Modifier
                .offset(x = (maxWidth * fraccion) - (if (material) 6.dp else 3.dp))
                .size(if (material) 12.dp else 6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(if (material) BedrockGreen else BedrockHighlight)
        )
    }
}
