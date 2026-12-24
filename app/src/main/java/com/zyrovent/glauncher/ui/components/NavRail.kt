package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.Screen
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState
import com.zyrovent.glauncher.ui.theme.WindowShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import androidx.compose.ui.draw.clip

/** Cada entrada usa el icono PNG pixel-art del launcher si existe; si no,
 * cae al dibujo a mano de siempre. */
private data class NavDestination(
    val screen: Screen,
    val art: PixelArt? = null,
    val png: Int? = null,
    @DrawableRes val vector: Int? = null
)

private val destinations = listOf(
    NavDestination(Screen.HOME, png = R.drawable.ico_home, vector = R.drawable.ic_home),
    NavDestination(Screen.VERSIONS, art = IconList, vector = R.drawable.ic_list),
    NavDestination(Screen.ACCOUNTS, png = R.drawable.ico_account, vector = R.drawable.ic_user),
    NavDestination(Screen.MUSIC, png = R.drawable.ico_music, vector = R.drawable.ic_music),
    NavDestination(Screen.SHOP, art = IconCart, vector = R.drawable.ic_cart),
    NavDestination(Screen.MODS, png = R.drawable.ico_mods, vector = R.drawable.ic_block),
    NavDestination(Screen.SETTINGS, png = R.drawable.ico_settings, vector = R.drawable.ic_gear)
)

private const val ITEM_GAP = 2

/**
 * Barra lateral flotante con la estética de Bedrock: marco claro, ranuras
 * cuadradas, un realce verde en la opción activa y iconos pixel-art dibujados a mano.
 */
@Composable
fun FloatingNavRail(
    current: Screen,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val gss = com.zyrovent.glauncher.gss.LocalGssTheme.current
    val navStyle = gss.navbar
    val navBtnStyle = gss.navbarBtn
    val navActiveStyle = gss.navbarBtnActive

    // En tabletas la barra crece con la pantalla; en móvil queda igual que antes.
    val itemSize = com.zyrovent.glauncher.ui.tamanoBotonBarra()
    val iconSize = if (com.zyrovent.glauncher.ui.esTablet()) 26.dp else 20.dp
    val gap = ITEM_GAP.dp

    val index = destinations.indexOfFirst { it.screen == current }.coerceAtLeast(0)
    val offset by animateDpAsState(
        targetValue = (itemSize + gap) * index,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "navIndicator"
    )

    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    val railBg = navStyle.fondo ?: if (material) BedrockPanel.copy(alpha = 0.92f) else BedrockBar.copy(alpha = 0.95f)
    val railBorder = navStyle.borde ?: if (material) BedrockBorderSoft.copy(alpha = 0.5f) else BedrockBorder
    val activeBorder = navActiveStyle.borde ?: BedrockGreen
    val activeBg = navActiveStyle.fondo ?: if (material) BedrockGreen.copy(alpha = 0.22f) else BedrockVoid
    val itemShape = if (material) CircleShape else ControlShape

    Box(
        modifier = modifier
            .clip(WindowShape)
            .then(
                if (material) {
                    Modifier
                        .background(railBg)
                        .border(1.dp, railBorder, WindowShape)
                        .padding(4.dp)
                } else {
                    Modifier
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(2.dp, railBorder, WindowShape)
                        .padding(2.dp)
                        .background(railBg)
                        .padding(2.dp)
                }
            )
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(y = offset)
                .size(itemSize)
                .clip(itemShape)
                .background(activeBg)
                .border(1.dp, if (material) activeBorder.copy(alpha = 0.65f) else activeBorder, itemShape)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            destinations.forEach { destination ->
                val selected = destination.screen == current
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.90f else 1f,
                    animationSpec = tween(110),
                    label = "navPress"
                )
                Box(
                    modifier = Modifier
                        .size(itemSize)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(itemShape)
                        .background(
                            if (selected && !material) BedrockVoid.copy(alpha = 0.35f)
                            else Color.Transparent
                        )
                        .then(
                            if (material) Modifier
                            else Modifier.border(
                                1.dp,
                                if (selected) railBorder else BedrockBorderSoft.copy(alpha = 0.35f),
                                itemShape
                            )
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSelect(destination.screen) },
                    contentAlignment = Alignment.Center
                ) {
                    val tinte = if (selected) (navActiveStyle.letra ?: BedrockHighlight) else (navBtnStyle.letra ?: BedrockTextDim)
                    val clean = if (material) destination.vector else null
                    val motionKind = when (destination.screen) {
                        Screen.SETTINGS -> IconMotionKind.SPIN
                        Screen.MUSIC -> IconMotionKind.BOUNCE
                        else -> IconMotionKind.FLOAT
                    }
                    if (clean != null) {
                        androidx.compose.material3.Icon(
                            painter = androidx.compose.ui.res.painterResource(clean),
                            contentDescription = null,
                            tint = tinte,
                            modifier = Modifier
                                .size(iconSize)
                                .iconMotion(seed = clean, kind = motionKind)
                        )
                    } else if (destination.png != null) {
                        PixelPng(destination.png, size = iconSize, tint = tinte)
                    } else {
                        PixelIcon(
                            art = destination.art ?: IconHome,
                            size = iconSize,
                            tint = tinte,
                            accent = BedrockGreen
                        )
                    }
                }
            }
        }
    }
}
