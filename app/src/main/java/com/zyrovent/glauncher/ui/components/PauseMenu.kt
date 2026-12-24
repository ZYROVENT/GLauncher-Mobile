package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGold
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState
import kotlinx.coroutines.delay

/**
 * Una acción del menú de pausa: icono, título corto y una pista de qué hace.
 */
private data class AccionPausa(
    val titulo: String,
    val pista: String,
    val icono: Int,
    val acento: Color,
    val onClick: () -> Unit
)

/**
 * Pantalla principal del menú de pausa.
 *
 * Antes era una lista vertical de botones de 40 dp que no cabía en pantallas
 * bajas. Ahora son tarjetas en dos columnas: la partida sigue viéndose detrás,
 * cada acción se entiende de un vistazo y todo entra con un pequeño escalonado
 * en vez de aparecer de golpe.
 */
@Composable
fun PauseMenuHome(
    version: String,
    cantidadBotones: Int,
    lanActiva: Boolean,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    onLan: () -> Unit,
    onMusic: () -> Unit,
    onChat: () -> Unit,
    onEditControls: () -> Unit,
    onResume: () -> Unit,
    onExit: () -> Unit,
    onClose: () -> Unit
) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    // En Material la ventana es bien redondeada; en Bedrock se queda casi recta.
    val formaVentana = RoundedCornerShape(if (material) 28.dp else 4.dp)
    val formaTarjeta = RoundedCornerShape(if (material) 18.dp else 3.dp)

    // Sin `remember`: los acentos dependen del estilo activo, y así cambian al
    // instante si el jugador pasa de Bedrock a Material You.
    val acciones = run {
        listOf(
            AccionPausa("INICIO", "Volver al launcher", R.drawable.ic_home, BedrockGreen, onHome),
            AccionPausa("AJUSTES", "Controles y sensibilidad", R.drawable.ic_gear, BedrockHighlight, onSettings),
            AccionPausa(
                if (lanActiva) "LAN ACTIVA" else "LAN",
                if (lanActiva) "Compartiendo partida" else "Jugar con amigos",
                R.drawable.ic_world,
                BedrockGold,
                onLan
            ),
            AccionPausa("GMUSIC", "Reproductor en partida", R.drawable.ic_music, BedrockGreen, onMusic),
            AccionPausa("GCHAT", "Hablar sin salir", R.drawable.ic_chat, BedrockHighlight, onChat),
            AccionPausa("CONTROLES", "Mover y redimensionar", R.drawable.ic_list, BedrockGold, onEditControls)
        )
    }

    Column(
        modifier = Modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth(0.92f)
            .fillMaxHeight(0.9f)
            .clip(formaVentana)
            .background(
                Brush.verticalGradient(
                    0f to BedrockPanel.copy(alpha = 0.98f),
                    1f to BedrockVoid.copy(alpha = 0.98f)
                )
            )
            .border(
                width = 1.dp,
                color = if (material) BedrockGreen.copy(alpha = 0.35f) else BedrockBorderSoft,
                shape = formaVentana
            )
    ) {
        // ---- Cabecera ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(if (material) 14.dp else 3.dp))
                    .background(BedrockGreen.copy(alpha = 0.16f))
                    .border(
                        1.dp,
                        BedrockGreen.copy(alpha = 0.35f),
                        RoundedCornerShape(if (material) 14.dp else 3.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_pause),
                    contentDescription = null,
                    tint = BedrockGreen,
                    modifier = Modifier
                        .size(22.dp)
                        .iconMotion(seed = R.drawable.ic_pause, kind = IconMotionKind.PULSE)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                PixelText(
                    text = "PAUSA",
                    color = BedrockText,
                    style = MaterialTheme.typography.headlineSmall
                )
                PixelText(
                    text = "Minecraft $version · $cantidadBotones botones",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            BotonCerrar(onClose)
        }

        // ---- Acciones en dos columnas ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            acciones.chunked(2).forEachIndexed { fila, par ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    par.forEachIndexed { columna, accion ->
                        TarjetaAccion(
                            accion = accion,
                            index = fila * 2 + columna,
                            forma = formaTarjeta,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (par.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // ---- Pie fijo: siempre a la vista, sin hacer scroll ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(1.dp)
                .background(BedrockBorderSoft.copy(alpha = 0.6f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            McButton(
                text = "VOLVER",
                onClick = onResume,
                tone = McButtonTone.Ghost,
                height = 46.dp,
                modifier = Modifier.weight(1f)
            )
            McButton(
                text = "SALIR",
                onClick = onExit,
                icon = IconClose,
                tone = McButtonTone.Danger,
                height = 46.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BotonCerrar(onClose: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f),
        label = "closeScale"
    )
    Box(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .clip(RoundedCornerShape(50))
            .background(if (pressed) BedrockRow else Color.Transparent)
            .border(1.dp, BedrockBorderSoft, RoundedCornerShape(50))
            .clickable(interactionSource = interaction, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = "Cerrar menú",
            tint = BedrockTextDim,
            modifier = Modifier
                .size(16.dp)
                .iconMotion(seed = R.drawable.ic_close, kind = IconMotionKind.FLOAT)
        )
    }
}

/**
 * Tarjeta de acción: se encoge un pelín al pulsarla y aparece escalonada según
 * su posición, para que el grid se monte en cascada al abrir el menú.
 */
@Composable
private fun TarjetaAccion(
    accion: AccionPausa,
    index: Int,
    forma: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    var lista by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(35L * index)
        lista = true
    }
    val entrada by animateFloatAsState(
        targetValue = if (lista) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "tileIn"
    )

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 800f),
        label = "tileScale"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = entrada
                translationY = (1f - entrada) * 16f
                scaleX = escala
                scaleY = escala
            }
            .clip(forma)
            .background(if (pressed) accion.acento.copy(alpha = 0.14f) else BedrockRow.copy(alpha = 0.85f))
            .border(
                1.dp,
                if (pressed) accion.acento.copy(alpha = 0.5f) else BedrockBorderSoft.copy(alpha = 0.75f),
                forma
            )
            .clickable(interactionSource = interaction, indication = null, onClick = accion.onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accion.acento.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(accion.icono),
                    contentDescription = null,
                    tint = accion.acento,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        PixelText(
            text = accion.titulo,
            color = BedrockText,
            style = MaterialTheme.typography.labelLarge
        )
        PixelText(
            text = accion.pista,
            color = BedrockTextDim,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}
