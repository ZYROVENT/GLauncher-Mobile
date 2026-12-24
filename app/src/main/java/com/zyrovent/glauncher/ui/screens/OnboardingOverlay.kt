package com.zyrovent.glauncher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.Screen
import com.zyrovent.glauncher.ui.components.BedrockProgress
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.IconBlock
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconGear
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconHome
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McPanel
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelArt
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGold
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState

private data class TutorialStep(
    val badge: String,
    val title: String,
    val body: String,
    val tip: String,
    val icon: PixelArt,
    val actionLabel: String? = null,
    val actionScreen: Screen? = null
)

private val TUTORIAL_STEPS = listOf(
    TutorialStep(
        badge = "BIENVENIDO",
        title = "Tu Minecraft Java en el móvil",
        body = "GLauncher ejecuta Minecraft Java nativo en Android con soporte para mods (Fabric, Forge, NeoForge), música de fondo en GMusic y mundos LAN con amigos.",
        tip = "Puedes cambiar entre estilo Minecraft Bedrock y Material You 3 en Ajustes → General.",
        icon = IconHome
    ),
    TutorialStep(
        badge = "PASO 1 · PERFIL",
        title = "Crea tu perfil de jugador",
        body = "Antes de entrar a jugar necesitas al menos una cuenta offline (o tu cuenta GLauncher) para guardar tu nombre, skin y progreso.",
        tip = "Toca el botón de abajo para ir directo a Cuentas si aún no tienes perfil.",
        icon = IconHead,
        actionLabel = "IR A CUENTAS",
        actionScreen = Screen.ACCOUNTS
    ),
    TutorialStep(
        badge = "PASO 2 · VERSIÓN Y JAVA",
        title = "Elige versión y juega sin rodeos",
        body = "Selecciona Vanilla, Fabric, Forge o NeoForge en la pestaña Versiones. GLauncher descarga automáticamente el Java (8, 17, 21 o 25) que corresponda a tu versión.",
        tip = "Las versiones de 1.7.10 a 1.16.5 van con Java 8; de 1.17 a 1.20.4 con Java 17; y 1.20.5+ con Java 21/25.",
        icon = IconBlock,
        actionLabel = "VER VERSIONES",
        actionScreen = Screen.VERSIONS
    ),
    TutorialStep(
        badge = "PASO 3 · RENDIMIENTO",
        title = "Saca el máximo de FPS",
        body = "En Ajustes → Vídeo tienes modos AUTO, TURBO FPS, EXTREMO y CALIDAD que optimizan la resolución interna, las opciones gráficas y los argumentos de la JVM.",
        tip = "En teléfonos con 3–4 GB de RAM te recomendamos TURBO FPS y limitar a 45–60 FPS para evitar calentamiento.",
        icon = IconGear,
        actionLabel = "ABRIR AJUSTES",
        actionScreen = Screen.SETTINGS
    ),
    TutorialStep(
        badge = "PASO 4 · ¡A JUGAR!",
        title = "Controles, música y amigos",
        body = "Dentro de la partida puedes editar los botones del mando, usar el menú de pausa rápido, poner música en GMusic o abrir una sala online LAN sin abrir puertos.",
        tip = "Puedes volver a abrir este tutorial cuando quieras desde Ajustes → General.",
        icon = IconPlay
    )
)

/**
 * Tutorial interactivo de bienvenida que se muestra la primera vez que se abre
 * el launcher (y se puede volver a abrir desde Ajustes).
 */
@Composable
fun OnboardingOverlay(
    visible: Boolean,
    hasAccount: Boolean,
    onDismiss: () -> Unit,
    onNavigate: (Screen) -> Unit
) {
    var stepIndex by remember(visible) { mutableStateOf(0) }
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.95f, animationSpec = tween(260, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(180))
    ) {
        val step = TUTORIAL_STEPS[stepIndex]
        val isLast = stepIndex == TUTORIAL_STEPS.lastIndex
        val progress = (stepIndex + 1).toFloat() / TUTORIAL_STEPS.size.toFloat()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.78f))
                .pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = Alignment.Center
        ) {
            BedrockWindow(
                title = "Guía rápida de inicio",
                subtitle = "Paso ${stepIndex + 1} de ${TUTORIAL_STEPS.size}",
                icon = step.icon,
                trailing = {
                    McTag(step.badge, if (isLast) BedrockGreen else BedrockGold)
                },
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(0.92f)
            ) {
                BedrockProgress(progress = progress, modifier = Modifier.fillMaxWidth(), height = 10.dp)

                AnimatedContent(
                    targetState = stepIndex,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        (fadeIn(tween(200)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) {
                            if (forward) it / 8 else -it / 8
                        }) togetherWith (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) {
                            if (forward) -it / 10 else it / 10
                        })
                    },
                    label = "tutorialStep"
                ) { idx ->
                    val current = TUTORIAL_STEPS[idx]
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(if (material) CircleShape else ChipShape)
                                    .background(BedrockGreen.copy(alpha = 0.16f))
                                    .border(
                                        1.dp,
                                        BedrockGreen.copy(alpha = 0.5f),
                                        if (material) CircleShape else ChipShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon(
                                    art = current.icon,
                                    size = 20.dp,
                                    tint = BedrockHighlight,
                                    accent = BedrockGreen
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                PixelText(
                                    text = current.title,
                                    color = BedrockText,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2
                                )
                                if (idx == 1) {
                                    PixelText(
                                        text = if (hasAccount) "Ya tienes un perfil listo ✓" else "Aún no tienes perfil creado",
                                        color = if (hasAccount) BedrockGreen else BedrockGold,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        PixelText(
                            text = current.body,
                            color = BedrockText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 5
                        )

                        McPanel(
                            padding = androidx.compose.foundation.layout.PaddingValues(10.dp),
                            borderColor = BedrockBorderSoft
                        ) {
                            PixelText(
                                text = "CONSEJO: ${current.tip}",
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3
                            )
                        }
                    }
                }

                // Indicadores de puntos + navegación
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TUTORIAL_STEPS.indices.forEach { i ->
                        val active = i == stepIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(width = if (active) 18.dp else 7.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(if (active) BedrockGreen else BedrockBorderSoft)
                                .clickable { stepIndex = i }
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    McButton(
                        text = if (stepIndex == 0) "SALTAR" else "ATRÁS",
                        onClick = {
                            if (stepIndex == 0) onDismiss() else stepIndex--
                        },
                        tone = McButtonTone.Ghost,
                        height = 36.dp
                    )
                    if (step.actionLabel != null && step.actionScreen != null) {
                        McButton(
                            text = step.actionLabel,
                            onClick = {
                                onDismiss()
                                onNavigate(step.actionScreen)
                            },
                            tone = McButtonTone.Primary,
                            height = 36.dp,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    McButton(
                        text = if (isLast) "EMPEZAR" else "SIGUIENTE",
                        onClick = {
                            if (isLast) onDismiss() else stepIndex++
                        },
                        icon = if (isLast) IconCheck else null,
                        tone = McButtonTone.Success,
                        height = 36.dp,
                        modifier = Modifier.width(126.dp)
                    )
                }
            }
        }
    }
}
