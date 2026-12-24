package com.zyrovent.glauncher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.R

/**
 * Renderizador de Iconos Vectoriales Nativos SVG (16x16 dp).
 * Rápido, ultra nítido, sin blur y con soporte de tintado en tiempo real.
 */
@Composable
fun SvgIcon(
    @DrawableRes resId: Int,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    tint: Color = Color.White,
    animate: Boolean = true
) {
    val kind = when (resId) {
        R.drawable.ic_gear, R.drawable.ic_gear_16, R.drawable.ic_settings -> IconMotionKind.SPIN
        R.drawable.ic_bell -> IconMotionKind.SWAY
        R.drawable.ic_music, R.drawable.ic_note, R.drawable.ic_note_16, R.drawable.ic_gamepad, R.drawable.ic_gamepad_16 -> IconMotionKind.BOUNCE
        R.drawable.ic_star, R.drawable.ic_star_16, R.drawable.ic_check, R.drawable.ic_check_16, R.drawable.ic_clock -> IconMotionKind.PULSE
        else -> IconMotionKind.FLOAT
    }
    Image(
        painter = painterResource(id = resId),
        contentDescription = null,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier
            .size(size)
            .iconMotion(seed = resId, kind = kind, animate = animate)
    )
}

/**
 * Icono PNG pixel-art (los de 16x16 del launcher), dibujado SIN suavizado
 * para que se vea nítido como en Minecraft al escalarlo, con animación ligera.
 */
@Composable
fun PixelPng(
    @DrawableRes resId: Int,
    size: Dp = 16.dp,
    tint: Color? = null,
    alpha: Float = 1f,
    animate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val bmp = ImageBitmap.imageResource(resId)
    val kind = when (resId) {
        R.drawable.ico_settings -> IconMotionKind.SPIN
        R.drawable.ico_bell -> IconMotionKind.SWAY
        R.drawable.ico_music, R.drawable.ico_joystick -> IconMotionKind.BOUNCE
        else -> IconMotionKind.FLOAT
    }
    Canvas(
        modifier
            .size(size)
            .iconMotion(seed = resId, kind = kind, animate = animate)
    ) {
        drawImage(
            image = bmp,
            dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
            alpha = alpha,
            colorFilter = tint?.let { ColorFilter.tint(it) },
            filterQuality = FilterQuality.None
        )
    }
}

// ==========================================
// Identificadores de recursos SVG 16x16
// ==========================================
val SvgHome = R.drawable.ic_home_16
val SvgList = R.drawable.ic_list_16
val SvgNote = R.drawable.ic_note_16
val SvgCart = R.drawable.ic_cart_16
val SvgBlock = R.drawable.ic_block_16
val SvgGear = R.drawable.ic_gear_16
val SvgHead = R.drawable.ic_head_16
val SvgChat = R.drawable.ic_chat_16
val SvgSend = R.drawable.ic_send_16
val SvgGif = R.drawable.ic_gif_16
val SvgSearch = R.drawable.ic_search_16
val SvgClose = R.drawable.ic_close_16
val SvgCheck = R.drawable.ic_check_16
val SvgStar = R.drawable.ic_star_16
val SvgBrush = R.drawable.ic_brush_16
val SvgGamepad = R.drawable.ic_gamepad_16
val SvgPlay = R.drawable.ic_play
val SvgPause = R.drawable.ic_pause
val SvgStop = R.drawable.ic_stop
val SvgSkipNext = R.drawable.ic_skip_next
val SvgSkipPrev = R.drawable.ic_skip_previous
