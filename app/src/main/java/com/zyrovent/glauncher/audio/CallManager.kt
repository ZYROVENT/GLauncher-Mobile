package com.zyrovent.glauncher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.util.Log
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.media.RingtoneManager
import com.zyrovent.glauncher.data.CallHistory
import com.zyrovent.glauncher.data.CallSignaling
import com.zyrovent.glauncher.data.EntradaLlamada
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription

/**
 * Llamadas de voz 1:1 del GChat con WebRTC.
 *
 * El audio va P2P: aquí se captura el micrófono, se negocian oferta/respuesta y
 * los candidatos ICE, que viajan por el backend propio ([CallSignaling]). La
 * señalización se sondea cada segundo mientras hay una llamada en curso, así que
 * no hace falta websocket en el cliente.
 */
object CallManager {

    private const val TAG = "GLauncher-Llamadas"

    enum class Phase { IDLE, DIALLING, RINGING, CONNECTING, CONNECTED }

    data class State(
        val phase: Phase = Phase.IDLE,
        val peerId: String = "",
        val peerName: String = "",
        /** Ids de todos los que están en la llamada (en grupal hay más de uno). */
        val participants: List<String> = emptyList(),
        /** Nombre visible de cada participante, por id. */
        val names: Map<String, String> = emptyMap(),
        val muted: Boolean = false,
        val speaker: Boolean = true,
        /** Momento en el que empezó la llamada, para el contador. */
        val since: Long = 0L,
        val error: String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    /** Si la UI del launcher está en primer plano (para no notificar de más). */
    private var appVisible = true
    /** La llamada en curso la recibimos nosotros (no la hicimos). */
    private var entranteActual = false
    /** La música sonaba cuando empezó la llamada: hay que reanudarla al colgar. */
    private var musicaEnPausaPorLlamada = false
    private var token: String = ""
    private var pollJob: Job? = null

    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    /** Una conexión por participante: en llamada grupal hay varias a la vez. */
    private val pares = mutableMapOf<String, PeerConnection>()
    private var audioManager: AudioManager? = null

    /** Oferta recibida esperando que el usuario acepte. */
    private var ofertaPendiente: String? = null
    /** Quién mandó esa oferta pendiente. */
    private var ofertaPendienteDe: String = ""

    /** Timbre y vibración de la llamada entrante. */
    private var timbre: android.media.Ringtone? = null
    private var vibrador: Vibrator? = null

    /** Versión del manejador de audio del sistema, para restaurar al colgar. */
    private var modoAudioPrevio: Int = AudioManager.MODE_NORMAL
    private var altavozPrevio: Boolean = false
    /** Foco de audio pedido a Android: sin él, otras apps siguen sonando. */
    private var focoAudio: AudioFocusRequest? = null
    private var focoAudioLegacy: AudioManager.OnAudioFocusChangeListener? = null
    /** Conexiones ICE que están ahora mismo transmitiendo. */
    private val conectados = mutableSetOf<String>()
    /** Esperas de reconexión por participante, para no duplicarlas. */
    private val esperasReconexion = mutableMapOf<String, Job>()
    /**
     * Candidatos ICE que llegan antes de tener la descripción remota. Se
     * guardan y se aplican en cuanto se acepta la oferta o la respuesta: si se
     * tiran, la llamada suena pero no llega a conectar nunca.
     */
    private val candidatosPendientes = mutableMapOf<String, MutableList<IceCandidate>>()

    private val rtcConfig: PeerConnection.RTCConfiguration by lazy {
        PeerConnection.RTCConfiguration(
            listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        ).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            iceTransportsType = PeerConnection.IceTransportsType.ALL
        }
    }

    // ---------------------------------------------------------------- sesión

    /** Prepara WebRTC y la sesión: hay que llamarlo cuando hay login. */
    fun attach(context: Context, sessionToken: String) {
        appContext = context.applicationContext
        token = sessionToken
        Log.i(TAG, "Motor de llamadas listo · sesión=${token.isNotBlank()}")
        if (factory == null) {
            // La carga de las librerías nativas de WebRTC va fuera del hilo de UI.
            scope.launch { if (factory == null) inicializarWebRtc(context.applicationContext) }
        }
        CallHistory.attach(context.applicationContext)
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        arrancarSondeo()
    }

    /** El launcher pasa a primer plano o vuelve a segundo plano. */
    fun marcarVisible(visible: Boolean) {
        appVisible = visible
        if (visible) appContext?.let { CallNotifications.ocultar(it) }
    }

    fun detach() {
        colgar(enviarSenal = false)
        pollJob?.cancel()
        pollJob = null
        token = ""
    }

    private fun inicializarWebRtc(context: Context) {
        runCatching {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(context)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            factory = PeerConnectionFactory.builder().createPeerConnectionFactory()
        }.onFailure {
            _state.value = _state.value.copy(error = "No se pudo iniciar el motor de voz: ${it.message}")
        }
    }

    private fun arrancarSondeo() {
        if (pollJob?.isActive == true) return
        Log.i(TAG, "Sondeo de llamadas activo")
        pollJob = scope.launch {
            while (isActive) {
                if (token.isNotBlank()) {
                    runCatching { CallSignaling.pending(token) }
                        .onSuccess { senales ->
                            if (senales.isNotEmpty()) {
                                Log.i(TAG, "Señales recibidas: ${senales.size}")
                            }
                            senales.forEach(::procesarSenal)
                        }
                        .onFailure { Log.w(TAG, "No se pudo consultar la cola: ${it.message}") }
                }
                // Con una llamada en marcha se pregunta más seguido (la
                // respuesta y los candidatos ICE llegan antes, la llamada se
                // establece en menos tiempo); en reposo se ahorra batería.
                delay(
                    when (_state.value.phase) {
                        Phase.IDLE -> 700L
                        Phase.CONNECTED -> 1200L
                        else -> 350L
                    }
                )
            }
        }
    }

    // ------------------------------------------------------------- salientes

    fun llamar(peerId: String, peerName: String) {
        Log.i(TAG, "Llamando a $peerName ($peerId) · token=${token.isNotBlank()} · fase=${_state.value.phase}")
        if (_state.value.phase != Phase.IDLE) return
        ofertaPendiente = null
        entranteActual = false
        silenciarMusica()
        _state.value = State(
            phase = Phase.DIALLING,
            peerId = peerId,
            peerName = peerName,
            participants = listOf(peerId),
            names = mapOf(peerId to peerName)
        )
        scope.launch {
            runCatching {
                prepararAudio()
                crearConexion(peerId)
                crearOferta(peerId)
            }.onFailure {
                Log.e(TAG, "No se pudo iniciar la llamada", it)
                fallar("No se pudo iniciar la llamada: ${it.message}")
            }
        }
    }

    // ------------------------------------------------------------- entrantes

    fun aceptar() {
        sonarTimbre(false)
        appContext?.let { CallNotifications.ocultar(it) }
        val oferta = ofertaPendiente ?: return
        val id = ofertaPendienteDe.ifBlank { _state.value.peerId }
        scope.launch {
            runCatching {
                prepararAudio()
                crearConexion(id)
                val remota = SessionDescription(SessionDescription.Type.OFFER, oferta)
                pares[id]?.setRemoteDescription(observadorRemoto(id, "aceptar"), remota)
                responderOferta(id)
                _state.value = _state.value.copy(phase = Phase.CONNECTING)
            }.onFailure { fallar("No se pudo aceptar: ${it.message}") }
        }
    }

    fun rechazar() {
        val id = _state.value.peerId
        if (id.isNotBlank() && token.isNotBlank()) {
            scope.launch { runCatching { CallSignaling.send(token, id, CallSignaling.Kind.HANGUP) } }
        }
        limpiar()
    }

    fun colgar(enviarSenal: Boolean = true) {
        val actual = _state.value
        if (actual.phase == Phase.IDLE) return
        if (enviarSenal && token.isNotBlank()) {
            // En grupal hay que avisar a todos, no solo al primero.
            val destinos = (actual.participants + pares.keys + actual.peerId)
                .filter { it.isNotBlank() }
                .distinct()
            scope.launch {
                destinos.forEach { destino ->
                    runCatching { CallSignaling.send(token, destino, CallSignaling.Kind.HANGUP) }
                }
            }
        }
        limpiar()
    }

    fun alternarSilencio() {
        val nuevo = !_state.value.muted
        audioTrack?.setEnabled(!nuevo)
        _state.value = _state.value.copy(muted = nuevo)
    }

    fun alternarAltavoz() {
        val nuevo = !_state.value.speaker
        audioManager?.let { gestor ->
            if (nuevo) gestor.isSpeakerphoneOn = true else gestor.isSpeakerphoneOn = false
        }
        _state.value = _state.value.copy(speaker = nuevo)
    }

    // ----------------------------------------------------------------- audio

    private fun prepararAudio() {
        val gestor = audioManager ?: return
        if (modoAudioPrevio == AudioManager.MODE_NORMAL) {
            modoAudioPrevio = gestor.mode
            altavozPrevio = gestor.isSpeakerphoneOn
        }
        gestor.mode = AudioManager.MODE_IN_COMMUNICATION
        gestor.isSpeakerphoneOn = _state.value.speaker
        pedirFocoAudio(gestor)
    }

    /**
     * Pide el audio al sistema: lo demás (música, videos, juegos de fondo) se
     * silencia mientras hablas, como hace cualquier app de llamadas.
     */
    private fun pedirFocoAudio(gestor: AudioManager) {
        if (Build.VERSION.SDK_INT >= 26) {
            if (focoAudio != null) return
            val peticion = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
            focoAudio = peticion.takeIf {
                gestor.requestAudioFocus(it) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } else {
            if (focoAudioLegacy != null) return
            val escucha = AudioManager.OnAudioFocusChangeListener { }
            @Suppress("DEPRECATION")
            val concedido = gestor.requestAudioFocus(
                escucha,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (concedido) focoAudioLegacy = escucha
        }
    }

    private fun soltarFocoAudio() {
        val gestor = audioManager
        if (gestor != null) {
            if (Build.VERSION.SDK_INT >= 26) {
                focoAudio?.let { gestor.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                focoAudioLegacy?.let { gestor.abandonAudioFocus(it) }
            }
        }
        focoAudio = null
        focoAudioLegacy = null
    }

    private fun restaurarAudio() {
        audioManager?.let { gestor ->
            gestor.mode = modoAudioPrevio
            gestor.isSpeakerphoneOn = altavozPrevio
        }
        modoAudioPrevio = AudioManager.MODE_NORMAL
        soltarFocoAudio()
    }

    // --------------------------------------------------------------- WebRTC

    private fun crearConexion(destino: String): PeerConnection {
        if (factory == null) appContext?.let { inicializarWebRtc(it) }
        val fabrica = factory ?: error("WebRTC no está listo")
        pares.remove(destino)?.close()
        candidatosPendientes.remove(destino)
        val conexion = fabrica.createPeerConnection(rtcConfig, observador(destino))
            ?: error("No se pudo crear la conexión")
        pares[destino] = conexion
        val fuente = audioSource ?: fabrica.createAudioSource(
            MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                // Quita el zumbido grave de fondo (ventiladores, motos, aire).
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googTypingNoiseDetection", "true"))
            }
        ).also { audioSource = it }
        val pista = audioTrack ?: fabrica.createAudioTrack("glauncher-audio", fuente).also {
            audioTrack = it
        }
        pista.setEnabled(!_state.value.muted)
        conexion.addTrack(pista, listOf("glauncher-stream"))
        return conexion
    }

    /** Añade a otra persona a la llamada en curso: malla, una conexión por par. */
    fun anadirAmigo(peerId: String, peerName: String) {
        val actual = _state.value
        if (actual.phase == Phase.IDLE || peerId.isBlank()) return
        if (actual.participants.contains(peerId) || pares.containsKey(peerId)) return
        Log.i(TAG, "Añadiendo a $peerName ($peerId) al grupo")
        scope.launch {
            runCatching {
                crearConexion(peerId)
                crearOferta(peerId)
                val s = _state.value
                _state.value = s.copy(
                    participants = (s.participants + peerId).distinct(),
                    names = s.names + (peerId to peerName)
                )
            }.onFailure { Log.w(TAG, "No se pudo añadir a $peerName: ${it.message}") }
        }
    }

    /** Nos añadieron a un grupo: se responde la oferta sin timbre ni aviso. */
    private fun unirAlGrupo(id: String, nombre: String, oferta: String) {
        if (id.isBlank() || pares.containsKey(id)) return
        Log.i(TAG, "Uniéndome al grupo con $nombre ($id)")
        scope.launch {
            runCatching {
                prepararAudio()
                crearConexion(id)
                pares[id]?.setRemoteDescription(
                    observadorRemoto(id, "grupo"),
                    SessionDescription(SessionDescription.Type.OFFER, oferta)
                )
                responderOferta(id)
                val s = _state.value
                _state.value = s.copy(
                    participants = (s.participants + id).distinct(),
                    names = s.names + (id to nombre)
                )
            }.onFailure { Log.w(TAG, "No se pudo unir $nombre: ${it.message}") }
        }
    }

    /** Saca a alguien del grupo; si era el último, se termina la llamada. */
    private fun quitarParticipante(id: String) {
        pares.remove(id)?.close()
        candidatosPendientes.remove(id)
        val actual = _state.value
        val restantes = actual.participants.filter { it != id && pares.containsKey(it) }
        if (restantes.isEmpty()) {
            limpiar()
            return
        }
        _state.value = actual.copy(
            participants = restantes,
            names = actual.names - id,
            peerId = if (actual.peerId == id) restantes.first() else actual.peerId,
            peerName = if (actual.peerId == id) actual.names[id] ?: actual.peerName else actual.peerName
        )
    }

    /** SDP listo: se manda al otro extremo según sea oferta o respuesta. */
    /** Solo interesa el fallo al aplicar la descripción remota. */
    private fun observadorRemoto(destino: String, etiqueta: String) = object : SdpObserver {
        override fun onSetSuccess() {
            Log.i(TAG, "Descripción remota aplicada ($etiqueta)")
            vaciarCandidatos(destino)
        }
        override fun onSetFailure(error: String?) = fallar("No se pudo aplicar la $etiqueta: $error")
        override fun onCreateSuccess(descripcion: SessionDescription?) = Unit
        override fun onCreateFailure(error: String?) = Unit
    }

    /** Aplica los candidatos ICE que llegaron antes de la descripción remota. */
    private fun vaciarCandidatos(destino: String) {
        val lista = candidatosPendientes.remove(destino) ?: return
        val par = pares[destino] ?: return
        lista.forEach { candidato -> runCatching { par.addIceCandidate(candidato) } }
        Log.i(TAG, "${lista.size} candidatos ICE aplicados de $destino")
    }

    private fun enviarDescripcion(destino: String, local: SessionDescription) {
        val payload = JSONObject().put("sdp", local.description).toString()
        when (local.type) {
            SessionDescription.Type.OFFER -> enviarSenal(destino, CallSignaling.Kind.OFFER, payload)
            SessionDescription.Type.ANSWER -> enviarSenal(destino, CallSignaling.Kind.ANSWER, payload)
            else -> Unit
        }
    }

    /** Fija la descripción local y, cuando WebRTC la acepta, la envía. */
    private fun fijarYEnviar(destino: String, local: SessionDescription) {
        pares[destino]?.setLocalDescription(
            object : SdpObserver {
                override fun onSetSuccess() {
                    Log.i(TAG, "Descripción local fijada: ${local.type}")
                    enviarDescripcion(destino, local)
                }

                override fun onSetFailure(error: String?) =
                    fallar("No se pudo fijar la descripción: $error")

                override fun onCreateSuccess(descripcion: SessionDescription?) = Unit
                override fun onCreateFailure(error: String?) = Unit
            },
            local
        )
    }

    private fun restriccionesAudio() = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
    }

    private fun crearOferta(destino: String) {
        pares[destino]?.createOffer(
            object : SdpObserver {
                override fun onCreateSuccess(descripcion: SessionDescription?) {
                    val local = descripcion ?: return
                    Log.i(TAG, "Oferta creada · ${local.description.length} bytes")
                    fijarYEnviar(destino, local)
                }

                override fun onCreateFailure(error: String?) =
                    fallar("No se pudo crear la oferta: $error")

                override fun onSetSuccess() = Unit
                override fun onSetFailure(error: String?) = Unit
            },
            restriccionesAudio()
        )
    }

    private fun responderOferta(destino: String) {
        pares[destino]?.createAnswer(
            object : SdpObserver {
                override fun onCreateSuccess(descripcion: SessionDescription?) {
                    val local = descripcion ?: return
                    Log.i(TAG, "Respuesta creada · ${local.description.length} bytes")
                    fijarYEnviar(destino, local)
                }

                override fun onCreateFailure(error: String?) =
                    fallar("No se pudo responder: $error")

                override fun onSetSuccess() = Unit
                override fun onSetFailure(error: String?) = Unit
            },
            restriccionesAudio()
        )
    }

    private fun enviarSenal(destino: String, kind: CallSignaling.Kind, payload: String?) {
        val peerId = destino
        if (peerId.isBlank() || token.isBlank()) return
        scope.launch {
            runCatching { CallSignaling.send(token, peerId, kind, payload) }
                .onSuccess { Log.i(TAG, "Enviada señal ${kind.valor} a $peerId") }
                .onFailure {
                    Log.w(TAG, "Falló la señal ${kind.valor}: ${it.message}")
                    if (kind != CallSignaling.Kind.ICE) fallar("Sin conexión con el servidor")
                }
        }
    }

    private fun observador(destino: String) = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            Log.i(TAG, "Conexión ICE: $state")
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> {
                    conectados += destino
                    esperasReconexion.remove(destino)?.cancel()
                    // Basta con que uno conecte para que la llamada cuente.
                    val actual = _state.value
                    _state.value = actual.copy(
                        phase = Phase.CONNECTED,
                        since = if (actual.since > 0L) actual.since else System.currentTimeMillis(),
                        participants = (actual.participants + destino).distinct()
                    )
                }
                PeerConnection.IceConnectionState.DISCONNECTED -> {
                    // Un corte de red de un segundo (cambiar de WiFi a datos,
                    // pasar por un túnel) no debe colgar la llamada: se espera
                    // unos segundos y, si vuelve, sigue como si nada.
                    conectados -= destino
                    esperarReconexion(destino, intentarIce = false)
                }

                PeerConnection.IceConnectionState.FAILED -> {
                    conectados -= destino
                    esperarReconexion(destino, intentarIce = true)
                }

                else -> Unit
            }
        }

                    private fun esperarReconexion(destino: String, intentarIce: Boolean) {
                esperasReconexion.remove(destino)?.cancel()
                esperasReconexion[destino] = scope.launch {
                    delay(6000)
                    if (conectados.contains(destino)) return@launch
                    val par = pares[destino]
                    if (par == null) {
                        esperasReconexion.remove(destino)
                        return@launch
                    }
                    if (intentarIce) {
                        // Se prueba a renegociar los candidatos antes de rendirse.
                        Log.i(TAG, "Reintentando ICE con $destino")
                        runCatching { par.restartIce() }
                        delay(5000)
                        if (conectados.contains(destino)) {
                            esperasReconexion.remove(destino)
                            return@launch
                        }
                    }
                    // En grupal, perder a uno no corta la llamada a los demás.
                    if (_state.value.participants.size <= 1) {
                        fallar("Se perdió la conexión")
                    } else {
                        quitarParticipante(destino)
                    }
                    esperasReconexion.remove(destino)
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
        override fun onIceCandidate(candidate: IceCandidate?) {
            val datos = candidate ?: return
            // El PC histórico espera `candidate` y el móvil `sdp`: mandamos los
            // dos para que la llamada conecte en cualquier dirección.
            val payload = JSONObject()
                .put("sdp", datos.sdp)
                .put("candidate", datos.sdp)
                .put("sdpMid", datos.sdpMid)
                .put("sdpMLineIndex", datos.sdpMLineIndex)
                .toString()
            enviarSenal(destino, CallSignaling.Kind.ICE, payload)
        }

        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
        override fun onAddStream(stream: MediaStream?) = Unit
        override fun onRemoveStream(stream: MediaStream?) = Unit
        override fun onDataChannel(channel: DataChannel?) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) = Unit
        override fun onTrack(transceiver: RtpTransceiver?) = Unit
    }

    // --------------------------------------------------------- mensajes

    private fun procesarSenal(senal: CallSignaling.Signal) {
        Log.i(TAG, "Señal ${senal.kind} de ${senal.username} (${senal.from})")
        when (senal.kind) {
            CallSignaling.Kind.OFFER.valor -> {
                val oferta = leerSdp(senal.payload) ?: return
                val actual = _state.value
                val nombre = senal.username.ifBlank { "Amigo" }
                when {
                    // Nadie en llamada: es una llamada normal, con timbre.
                    actual.phase == Phase.IDLE -> {
                        ofertaPendiente = oferta
                        ofertaPendienteDe = senal.from
                        silenciarMusica()
                        sonarTimbre(true)
                        entranteActual = true
                        if (!appVisible) {
                            appContext?.let { contexto ->
                                CallNotifications.mostrar(contexto, nombre)
                            }
                        }
                        _state.value = State(
                            phase = Phase.RINGING,
                            peerId = senal.from,
                            peerName = nombre,
                            participants = listOf(senal.from),
                            names = mapOf(senal.from to nombre)
                        )
                    }
                    // Ya estamos en llamada: nos están metiendo en el grupo.
                    actual.phase == Phase.CONNECTED ||
                    actual.phase == Phase.CONNECTING ||
                    actual.phase == Phase.DIALLING -> unirAlGrupo(senal.from, nombre, oferta)

                    // Estamos recibiendo otra llamada: se rechaza (no hay espera).
                    else -> if (token.isNotBlank()) {
                        scope.launch {
                            runCatching {
                                CallSignaling.send(token, senal.from, CallSignaling.Kind.HANGUP)
                            }
                        }
                    }
                }
            }

            CallSignaling.Kind.ANSWER.valor -> {
                val sdp = leerSdp(senal.payload) ?: return
                pares[senal.from]?.setRemoteDescription(
                    observadorRemoto(senal.from, "respuesta"),
                    SessionDescription(SessionDescription.Type.ANSWER, sdp)
                )
                _state.value = _state.value.copy(phase = Phase.CONNECTING)
            }

            CallSignaling.Kind.ICE.valor -> {
                val datos = runCatching { JSONObject(senal.payload.orEmpty()) }.getOrNull() ?: return
                val textoCandidato = datos.optString("sdp")
                    .ifBlank { datos.optString("candidate") }
                if (textoCandidato.isBlank()) return
                val candidato = IceCandidate(
                    datos.optString("sdpMid"),
                    datos.optInt("sdpMLineIndex"),
                    textoCandidato
                )
                val par = pares[senal.from]
                val aplicado = par != null && runCatching { par.addIceCandidate(candidato) }
                    .getOrDefault(false)
                // Sin descripción remota (o si el par aún no existe) el candidato
                // se guarda: aplicarlo ya fallaría y se perdería la conexión.
                if (!aplicado) {
                    candidatosPendientes.getOrPut(senal.from) { mutableListOf() }.add(candidato)
                }
            }

            CallSignaling.Kind.HANGUP.valor -> {
                quitarParticipante(senal.from)
            }
        }
    }

    private fun leerSdp(payload: String?): String? =
        runCatching { JSONObject(payload.orEmpty()).optString("sdp") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    /** Suena el timbre del sistema y vibra mientras entra la llamada. */
    /** Baja la música mientras hay llamada (entrante o saliente). */
    private fun silenciarMusica() {
        if (musicaEnPausaPorLlamada) return
        val sonando = runCatching { GMusic.isPlaying() }.getOrDefault(false)
        if (sonando) {
            musicaEnPausaPorLlamada = true
            GMusic.pausar()
        }
    }

    /** Devuelve la música como estaba al colgar. */
    private fun restaurarMusica() {
        if (!musicaEnPausaPorLlamada) return
        musicaEnPausaPorLlamada = false
        runCatching { GMusic.reanudar() }
    }

    private fun sonarTimbre(activar: Boolean) {
        val contexto = appContext
        if (activar) {
            runCatching {
                if (contexto == null) return
                timbre = timbre ?: RingtoneManager.getRingtone(
                    contexto,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                )
                timbre?.isLooping = true
                timbre?.play()
                vibrador = contexto.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator
                val patron = longArrayOf(0, 700, 500)
                if (Build.VERSION.SDK_INT >= 26) {
                    vibrador?.vibrate(VibrationEffect.createWaveform(patron, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vibrador?.vibrate(patron, 0)
                }
            }
        } else {
            runCatching {
                timbre?.stop()
                timbre = null
                vibrador?.cancel()
                vibrador = null
            }
        }
    }

    /** Apunta la llamada que acaba de terminar en el historial local. */
    private fun registrarHistorial() {
        val actual = _state.value
        if (actual.phase == Phase.IDLE || actual.peerId.isBlank()) return
        val conectada = actual.since > 0L
        val duracion = if (conectada) {
            ((System.currentTimeMillis() - actual.since) / 1000L).coerceAtLeast(0L)
        } else {
            0L
        }
        CallHistory.registrar(
            EntradaLlamada(
                peerId = actual.peerId,
                peerName = actual.peerName.ifBlank { "Amigo" },
                saliente = !entranteActual,
                perdida = entranteActual && !conectada,
                inicio = if (conectada) actual.since else System.currentTimeMillis(),
                duracionSeg = duracion
            )
        )
        entranteActual = false
    }

    private fun fallar(mensaje: String) {
        _state.value = _state.value.copy(error = mensaje)
        limpiar(mantenerError = mensaje)
    }

    private fun limpiar(mantenerError: String? = null) {
        registrarHistorial()
        restaurarMusica()
        sonarTimbre(false)
        appContext?.let { CallNotifications.ocultar(it) }
        runCatching {
            pares.values.forEach { it.close() }
            pares.clear()
            candidatosPendientes.clear()
        }
        ofertaPendiente = null
        ofertaPendienteDe = ""
        esperasReconexion.values.forEach { it.cancel() }
        esperasReconexion.clear()
        conectados.clear()
        restaurarAudio()
        _state.value = State(error = mantenerError)
    }
}
