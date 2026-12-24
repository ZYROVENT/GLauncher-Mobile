package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.audio.CallManager
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRed
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.WindowShape
import kotlinx.coroutines.delay
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.zyrovent.glauncher.data.AuthApi
import com.zyrovent.glauncher.data.ChatUser
import com.zyrovent.glauncher.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Segundos transcurridos desde que empezó la llamada. */
@Composable
private fun cronometro(desde: Long): String {
    if (desde <= 0L) return "00:00"
    var ahora by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(desde) {
        while (true) {
            ahora = System.currentTimeMillis()
            delay(1000)
        }
    }
    val total = ((ahora - desde) / 1000L).coerceAtLeast(0)
    return "%02d:%02d".format(total / 60, total % 60)
}

/** Texto bajo el nombre del amigo según el momento de la llamada. */
@Composable
private fun estadoTexto(estado: CallManager.State, compacto: Boolean): Pair<String, Color> {
    return when (estado.phase) {
        CallManager.Phase.DIALLING -> "Llamando…" to BedrockTextDim
        CallManager.Phase.RINGING -> "Te está llamando…" to BedrockText
        CallManager.Phase.CONNECTING -> "Conectando…" to BedrockTextDim
        CallManager.Phase.CONNECTED -> {
            val tiempo = cronometro(estado.since)
            if (compacto) "En llamada · $tiempo" to BedrockGreen
            else "Conectado · $tiempo" to BedrockGreen
        }
        else -> "" to BedrockTextDim
    }
}

/**
 * Llamada de voz del GChat estilo Discord.
 *
 * - [compact] = true dibuja la cápsula flotante del juego: se puede arrastrar a
 *   cualquier parte de la pantalla y recuerda la posición.
 * - [compact] = false dibuja la pantalla completa del launcher, con avatar,
 *   nombre, tiempo y los botones redondos de silencio / altavoz / colgar (o
 *   aceptar / rechazar si la llamada es entrante).
 */
@Composable
fun CallOverlay(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val estado by CallManager.state.collectAsState()
    if (estado.phase == CallManager.Phase.IDLE) return

    // Aceptar necesita micrófono: se pide al toque y, si lo dan, se acepta.
    val contexto = LocalContext.current
    val pedirMicro = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido -> if (concedido) CallManager.aceptar() }

    fun aceptarConPermiso() {
        val permiso = ContextCompat.checkSelfPermission(
            contexto,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (permiso) CallManager.aceptar() else pedirMicro.launch(Manifest.permission.RECORD_AUDIO)
    }

    val (texto, colorTexto) = estadoTexto(estado, compact)
    // Selector para convertir la llamada en grupal.
    var mostrarSelector by remember { mutableStateOf(false) }

    if (compact) {
        // --- Cápsula flotante dentro del juego, arrastrable (como Discord) ---
        var tamano by remember { mutableStateOf(IntSize.Zero) }
        var desplazamiento by remember { mutableStateOf(Offset.Zero) }
        // Al soltarla pegada a un borde se queda como bolita con el avatar.
        var minimizada by remember { mutableStateOf(false) }
        val densidad = LocalDensity.current
        val margen = with(densidad) { 12.dp.toPx() }
        val separacionArriba = with(densidad) { 54.dp.toPx() }

        BoxWithConstraints(modifier.fillMaxSize()) {
            val limiteX = ((constraints.maxWidth - tamano.width) / 2f - margen).coerceAtLeast(0f)
            val limiteY = ((constraints.maxHeight - tamano.height) / 2f - separacionArriba - margen)
                .coerceAtLeast(0f)
            val xSeguro = desplazamiento.x.coerceIn(-limiteX, limiteX)

            val arrastre = Modifier.pointerInput(limiteX, limiteY) {
                detectDragGestures(
                    onDragEnd = {
                        if (limiteX > 0f && kotlin.math.abs(desplazamiento.x) >= limiteX - 2f) {
                            minimizada = true
                        }
                    }
                ) { cambio, delta ->
                    cambio.consume()
                    desplazamiento = Offset(
                        (desplazamiento.x + delta.x).coerceIn(-limiteX, limiteX),
                        (desplazamiento.y + delta.y).coerceIn(-limiteY, limiteY)
                    )
                }
            }

            if (minimizada) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(xSeguro.roundToInt(), (separacionArriba + desplazamiento.y).roundToInt()) }
                        .onSizeChanged { tamano = it }
                        .then(arrastre)
                        .androidxClickable {
                            minimizada = false
                            desplazamiento = Offset(0f, desplazamiento.y)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AvatarLlamada(
                        nombre = estado.peerName,
                        tamano = 46,
                        conectado = estado.phase == CallManager.Phase.CONNECTED
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(xSeguro.roundToInt(), (separacionArriba + desplazamiento.y).roundToInt()) }
                        .onSizeChanged { tamano = it }
                        .then(arrastre)
                        .clip(WindowShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(BedrockPanel.copy(alpha = 0.98f), BedrockRow.copy(alpha = 0.98f))
                            )
                        )
                        .border(
                            1.dp,
                            if (estado.phase == CallManager.Phase.CONNECTED) BedrockGreen else BedrockBorder,
                            WindowShape
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // Asa para indicar que se puede arrastrar.
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(start = 2.dp)
                    ) {
                        repeat(3) {
                            Box(
                                Modifier
                                    .size(width = 9.dp, height = 2.dp)
                                    .background(BedrockTextDim.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    }
                    AvatarLlamada(estado.peerName, 28, conectado = estado.phase == CallManager.Phase.CONNECTED)
                    Column(Modifier.widthIn(max = 132.dp)) {
                        PixelText(
                            text = estado.peerName.ifBlank { "Llamada" },
                            color = BedrockText,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        PixelText(
                            text = texto,
                            color = colorTexto,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )
                    }
                    if (estado.phase == CallManager.Phase.RINGING) {
                        Miniboton(IconCheck, BedrockGreen) { aceptarConPermiso() }
                        Miniboton(IconClose, BedrockRed) { CallManager.rechazar() }
                    } else {
                        Miniboton(if (estado.muted) IconStop else IconMic, if (estado.muted) BedrockRed else BedrockRow) {
                            CallManager.alternarSilencio()
                        }
                        Miniboton(IconSpeaker, if (estado.speaker) BedrockRow else BedrockGreen) {
                            CallManager.alternarAltavoz()
                        }
                        Miniboton(IconPhone, BedrockRed) { CallManager.colgar() }
                    }
                }
            }
        }
        return
    }

    // --- Pantalla completa de llamada dentro del launcher ---
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(BedrockPanel.copy(alpha = 0.99f), BedrockVoid.copy(alpha = 0.99f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth(0.92f)
                .clip(WindowShape)
                .background(BedrockVoid.copy(alpha = 0.55f))
                .border(
                    1.dp,
                    if (estado.phase == CallManager.Phase.CONNECTED) BedrockGreen.copy(alpha = 0.6f) else BedrockBorder,
                    WindowShape
                )
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pequeña etiqueta superior, como el "VOZ CONECTADA" de Discord.
            PixelText(
                text = when (estado.phase) {
                    CallManager.Phase.CONNECTED -> "VOZ CONECTADA"
                    CallManager.Phase.RINGING -> "LLAMADA ENTRANTE"
                    else -> "LLAMANDO"
                },
                color = if (estado.phase == CallManager.Phase.CONNECTED) BedrockGreen else BedrockTextDim,
                style = MaterialTheme.typography.labelSmall
            )

            Spacer(Modifier.height(2.dp))
            AvatarConPulso(
                nombre = estado.peerName,
                tamano = 92,
                conectado = estado.phase == CallManager.Phase.CONNECTED
            )
            Spacer(Modifier.height(2.dp))

            PixelText(
                text = estado.peerName.ifBlank { "Llamada de voz" },
                color = BedrockText,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
            PixelText(
                text = texto,
                color = colorTexto,
                style = MaterialTheme.typography.bodyMedium
            )
            if (estado.participants.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    estado.participants.take(4).forEach { id ->
                        AvatarLlamada(estado.names[id] ?: "Amigo", 26, conectado = true)
                    }
                    if (estado.participants.size > 4) {
                        PixelText(
                            text = "+${estado.participants.size - 4}",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                PixelText(
                    text = "${estado.participants.size} EN LA LLAMADA",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            if (estado.phase == CallManager.Phase.CONNECTED) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(BedrockRow)
                        .border(1.dp, BedrockBorder, RoundedCornerShape(9.dp))
                        .clickable { mostrarSelector = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIcon(art = IconHead, size = 13.dp, tint = BedrockGreen)
                    PixelText(
                        text = "AÑADIR AMIGO",
                        color = BedrockGreen,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            estado.error?.let { error ->
                PixelText(
                    text = error,
                    color = BedrockRed,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }

            Spacer(Modifier.height(10.dp))
            if (estado.phase == CallManager.Phase.RINGING) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    BotonRedondo(IconClose, BedrockRed, "RECHAZAR") { CallManager.rechazar() }
                    BotonRedondo(IconCheck, BedrockGreen, "ACEPTAR") { aceptarConPermiso() }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BotonRedondo(
                        if (estado.muted) IconStop else IconMic,
                        if (estado.muted) BedrockRed else BedrockRow,
                        if (estado.muted) "SILENCIADO" else "SILENCIO"
                    ) { CallManager.alternarSilencio() }
                    BotonRedondo(IconSpeaker, if (estado.speaker) BedrockRow else BedrockGreen, "ALTAVOZ") {
                        CallManager.alternarAltavoz()
                    }
                    BotonRedondo(IconPhone, BedrockRed, "COLGAR") { CallManager.colgar() }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (mostrarSelector && estado.phase != CallManager.Phase.IDLE) {
        SelectorAmigos(estado) { mostrarSelector = false }
    }
}

/** Lista de amigos para añadirlos a la llamada en curso (grupo en malla). */
@Composable
private fun SelectorAmigos(estado: CallManager.State, alCerrar: () -> Unit) {
    val contexto = LocalContext.current
    var amigos by remember { mutableStateOf<List<ChatUser>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var intento by remember { mutableStateOf(0) }

    LaunchedEffect(intento) {
        cargando = true
        error = null
        val token = SessionStore(contexto.applicationContext).token.orEmpty()
        if (token.isBlank()) {
            error = "Inicia sesión para ver a tus amigos."
        } else {
            runCatching { withContext(Dispatchers.IO) { AuthApi.friends(token) } }
                .onSuccess { amigos = it.friends.filter { amigo -> amigo.id.isNotBlank() } }
                .onFailure { error = "No se pudo cargar la lista de amigos." }
        }
        cargando = false
    }

    val disponibles = amigos.filter { amigo ->
        estado.participants.none { it == amigo.id }
    }

    Dialog(onDismissRequest = alCerrar) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth(0.94f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(1.dp, BedrockBorder, WindowShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelText(
                    text = "AÑADIR A LA LLAMADA",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(BedrockRow)
                        .clickable(onClick = alCerrar),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 11.dp, tint = BedrockTextDim)
                }
            }

            when {
                cargando -> PixelText("Cargando amigos…", color = BedrockTextDim)
                error != null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelText(
                        text = error.orEmpty(),
                        color = BedrockRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                    PixelText(
                        text = "REINTENTAR",
                        color = BedrockGreen,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(BedrockRow)
                            .clickable { intento++ }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                disponibles.isEmpty() -> PixelText(
                    if (amigos.isEmpty()) "Todavía no tienes amigos agregados."
                    else "No hay amigos disponibles: ya están todos en la llamada.",
                    color = BedrockTextDim
                )
                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    disponibles.forEach { amigo ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(BedrockVoid.copy(alpha = 0.5f))
                                .clickable {
                                    CallManager.anadirAmigo(amigo.id, amigo.username)
                                    alCerrar()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarLlamada(amigo.username, 28)
                            PixelText(
                                text = amigo.username,
                                color = BedrockText,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            PixelText(
                text = "TOCA FUERA PARA CERRAR",
                color = BedrockTextDim,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

/** Avatar con un halo que late mientras se llama o suena el teléfono. */
@Composable
private fun AvatarConPulso(nombre: String, tamano: Int, conectado: Boolean) {
    val transicion = rememberInfiniteTransition(label = "pulso-llamada")
    val latido by transicion.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "escala-halo"
    )
    Box(contentAlignment = Alignment.Center) {
        if (!conectado) {
            Box(
                Modifier
                    .size(tamano.dp)
                    .graphicsLayer {
                        scaleX = latido
                        scaleY = latido
                        alpha = 0.35f
                    }
                    .clip(CircleShape)
                    .border(2.dp, BedrockGreen, CircleShape)
            )
        }
        AvatarLlamada(nombre, tamano, conectado)
    }
}

@Composable
private fun AvatarLlamada(nombre: String, tamano: Int, conectado: Boolean = false) {
    Box(
        modifier = Modifier
            .size(tamano.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(BedrockRow, BedrockRow.copy(alpha = 0.55f))
                )
            )
            .border(
                if (conectado) 3.dp else 2.dp,
                if (conectado) BedrockGreen else BedrockBorder,
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        PixelText(
            text = nombre.firstOrNull()?.uppercase() ?: "?",
            color = BedrockText,
            style = if (tamano > 60) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
private fun BotonRedondo(
    icono: com.zyrovent.glauncher.ui.components.PixelArt,
    color: Color,
    etiqueta: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, BedrockBorder, CircleShape)
                .androidxClickable(onClick),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(art = icono, size = 24.dp, tint = BedrockText)
        }
        Spacer(Modifier.height(5.dp))
        PixelText(
            text = etiqueta,
            color = BedrockTextDim,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun Miniboton(
    icono: com.zyrovent.glauncher.ui.components.PixelArt,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, BedrockBorder, CircleShape)
            .androidxClickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(art = icono, size = 13.dp, tint = BedrockText)
    }
}

/** Atajo para no repetir el clickable con ripple en cada botón. */
private fun Modifier.androidxClickable(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))
