package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zyrovent.glauncher.launch.GameWindow

/**
 * Teclado propio de la partida, pegado al borde de abajo.
 *
 * El teclado del sistema no sirve para Minecraft: manda texto por el IME, no
 * teclas, así que no se puede abrir el inventario, usar Tab en un comando, F3
 * ni las flechas. Este teclado va por dentro de la app y manda lo mismo que un
 * teclado físico:
 *
 *  - letras y símbolos → caracteres al juego (chat, carteles, comandos);
 *  - ESC, TAB, ENTER, SUPR, flechas, MAYÚS, CTRL y F1–F12 → teclas de verdad.
 *
 * Es compacto a propósito: cuatro filas bajas y una de atajos desplazable, para
 * que no se coma media pantalla mientras se juega. MAYÚS y CTRL se quedan
 * «pegados» al tocarlos y se sueltan solos con la siguiente tecla.
 */
@Composable
fun GameKeyboard(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tablet = LocalConfiguration.current.screenWidthDp >= 900
    val alto: Dp = if (tablet) 40.dp else 33.dp
    val altoAtajos: Dp = if (tablet) 32.dp else 26.dp
    val letra: TextUnit = if (tablet) 14.sp else 12.sp
    val hueco = if (tablet) 5.dp else 3.dp

    var mayus by remember { mutableStateOf(false) }
    var ctrl by remember { mutableStateOf(false) }
    var simbolos by remember { mutableStateOf(false) }

    fun tecla(codigo: Int) {
        GameWindow.sendKey(codigo, isDown = true)
        GameWindow.sendKey(codigo, isDown = false)
    }

    fun escribir(texto: String) {
        texto.forEach { c -> GameWindow.sendChar(if (mayus) c.uppercaseChar() else c) }
        if (mayus) mayus = false
    }

    /**
     * Un dígito del teclado. Jugando (ratón capturado y sin ninguna caja
     * abierta) cambia de hueco de la barra rápida, como la fila de números de
     * un teclado físico; con el chat o un cartel abierto se escribe el número.
     */
    fun digito(d: Char) {
        if (GameWindow.isGrabbing()) tecla('0'.code + d.digitToInt())
        else GameWindow.sendChar(d)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            // Hoja Material You: superficie alta y esquinas de arriba
            // redondeadas, en vez de un rectángulo negro pegado al borde.
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
            .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(hueco)
    ) {
        // ---- Atajos: F1–F12, flechas, ESC, TAB… (se desliza) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(hueco)
        ) {
            Tecla("✕", altoAtajos, letra, activa = true, modifier = Modifier.width(42.dp)) { onClose() }
            Tecla("ESC", altoAtajos, letra, modifier = Modifier.width(46.dp)) { tecla(GameWindow.KEY_ESCAPE) }
            Tecla("TAB", altoAtajos, letra, modifier = Modifier.width(46.dp)) { tecla(258) }
            Tecla("↑", altoAtajos, letra, modifier = Modifier.width(34.dp)) { tecla(265) }
            Tecla("↓", altoAtajos, letra, modifier = Modifier.width(34.dp)) { tecla(264) }
            Tecla("←", altoAtajos, letra, modifier = Modifier.width(34.dp)) { tecla(263) }
            Tecla("→", altoAtajos, letra, modifier = Modifier.width(34.dp)) { tecla(262) }
            Tecla("SUPR", altoAtajos, letra, modifier = Modifier.width(48.dp)) { tecla(261) }
            Tecla("INICIO", altoAtajos, letra, modifier = Modifier.width(54.dp)) { tecla(268) }
            Tecla("FIN", altoAtajos, letra, modifier = Modifier.width(40.dp)) { tecla(269) }
            for (n in 1..12) {
                Tecla("F$n", altoAtajos, letra, modifier = Modifier.width(36.dp)) { tecla(289 + n) }
            }
        }

        // ---- Teclado de números/símbolos (se cambia con 123, como en GBoard) ----
        if (simbolos) {
            // Cada dígito va separado: antes estaban todos pegados en una sola
            // tecla («1234567890») que los escribía de golpe.
            listOf("1 2 3 4 5 6 7 8 9 0", "@ # \$ % & - + ( ) /", "* \" ' : ; ! ? , .").forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                    fila.split(" ").forEach { c ->
                        Tecla(c, alto, letra, Modifier.weight(1f)) {
                            if (c.length == 1 && c[0].isDigit()) digito(c[0])
                            else escribir(c)
                        }
                    }
                }
            }
            // Fila con ABC para volver a las letras y un solo borrar.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                Tecla("ABC", alto, letra, activa = true, modifier = Modifier.width(if (tablet) 70.dp else 56.dp)) {
                    simbolos = false
                }
                Tecla("ESPACIO", alto, letra, Modifier.weight(1f)) { escribir(" ") }
                Tecla("DEL", alto, letra, modifier = Modifier.width(if (tablet) 70.dp else 56.dp)) { tecla(259) }
                Tecla("ENTER", alto, letra, modifier = Modifier.width(if (tablet) 84.dp else 68.dp)) { tecla(257) }
            }
        } else {
            // ---- Letras: fila 1 ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                Tecla("123", alto, letra, modifier = Modifier.width(if (tablet) 58.dp else 46.dp)) {
                    simbolos = true
                }
                // Ojo: la letra que se manda va en minúscula; en pantalla se pinta
                // en mayúscula. Si se manda la mayúscula, todo sale gritando.
                "qwertyuiop".forEach { c ->
                    Tecla(c.uppercase(), alto, letra, Modifier.weight(1f)) { escribir(c.toString()) }
                }
            }

            // ---- Fila 2 ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                Tecla("MAYÚS", alto, letra, activa = mayus, modifier = Modifier.width(if (tablet) 74.dp else 60.dp)) {
                    mayus = !mayus
                }
                "asdfghjkl".forEach { c ->
                    Tecla(c.uppercase(), alto, letra, Modifier.weight(1f)) { escribir(c.toString()) }
                }
                Tecla("ENTER", alto, letra, modifier = Modifier.width(if (tablet) 84.dp else 68.dp)) { tecla(257) }
            }

            // ---- Fila 3 ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                Tecla("CTRL", alto, letra, activa = ctrl, modifier = Modifier.width(if (tablet) 64.dp else 52.dp)) {
                    ctrl = !ctrl
                    GameWindow.sendKey(GameWindow.KEY_LEFT_CONTROL, isDown = ctrl)
                }
                "zxcvbnm".forEach { c ->
                    Tecla(c.uppercase(), alto, letra, Modifier.weight(1f)) { escribir(c.toString()) }
                }
                Tecla(",", alto, letra, Modifier.weight(0.9f)) { escribir(",") }
                Tecla(".", alto, letra, Modifier.weight(0.9f)) { escribir(".") }
                Tecla("DEL", alto, letra, Modifier.weight(1.1f)) { tecla(259) }
            }
        }

        // ---- Fila 4: espacio ancho y Enter ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
            Tecla("ESPACIO", alto, letra, Modifier.weight(6f)) { escribir(" ") }
            Tecla("/", alto, letra, Modifier.weight(1.2f)) {
                // Jugando: se abre el chat (T) y se escribe la barra, porque la
                // tecla 47 a secas no siempre abre el chat de comandos. Con el
                // chat ya abierto solo se escribe la barra.
                if (GameWindow.isGrabbing()) {
                    tecla(GameWindow.KEY_T)
                    GameWindow.sendChar('/')
                } else {
                    escribir("/")
                }
            }
            Tecla("ENTER", alto, letra, Modifier.weight(2f)) { tecla(257) }
        }
    }
}

/**
 * Una tecla: se hunde y se ilumina al tocarla, para que se note que el juego la
 * recibió (con el pulgar es fácil dudar).
 */
@Composable
private fun Tecla(
    texto: String,
    alto: Dp,
    tamanoLetra: TextUnit,
    modifier: Modifier = Modifier,
    activa: Boolean = false,
    onPress: () -> Unit
) {
    val interaccion = remember { MutableInteractionSource() }
    val pulsada by interaccion.collectIsPressedAsState()
    // Rebote corto y color animado: es lo que hace que una tecla se sienta
    // «de verdad» al tocarla.
    val escala by animateFloatAsState(
        targetValue = if (pulsada) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 900f),
        label = "teclaEscala"
    )
    val fondo by animateColorAsState(
        targetValue = when {
            pulsada -> MaterialTheme.colorScheme.primary
            activa -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = tween(120),
        label = "teclaFondo"
    )
    val tinta by animateColorAsState(
        targetValue = if (pulsada) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(120),
        label = "teclaTinta"
    )

    Box(
        modifier = modifier
            .height(alto)
            .scale(escala)
            .clip(RoundedCornerShape(11.dp))
            .background(fondo)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                RoundedCornerShape(11.dp)
            )
            .clickable(interactionSource = interaccion, indication = null, onClick = onPress),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = tinta,
            fontSize = tamanoLetra,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
