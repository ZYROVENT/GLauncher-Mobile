package com.zyrovent.glauncher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.gss.GssEngine
import com.zyrovent.glauncher.gss.LocalGssTheme

@Composable
fun GLauncherTheme(content: @Composable () -> Unit) {
    val gss = GssEngine.currentTheme
    val palette = LauncherStyleState.palette

    val cardBg = gss.card.fondo ?: palette.panel
    val barBg = gss.navbar.fondo ?: palette.bar
    val btnBg = gss.button.fondo ?: palette.accent
    val primaryText = gss.button.letra ?: palette.text
    val borderColor = gss.card.borde ?: palette.border

    // Material You: en Android 12+ los acentos salen del fondo de pantalla del
    // celular. El resto de colores sigue siendo del launcher (fondo, tarjetas,
    // textos), que si no el estilo se comía la interfaz entera.
    val delSistema = if (
        android.os.Build.VERSION.SDK_INT >= 31 &&
        LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    ) {
        runCatching {
            androidx.compose.material3.dynamicDarkColorScheme(
                androidx.compose.ui.platform.LocalContext.current
            )
        }.getOrNull()
    } else {
        null
    }

    val dynamicColors = delSistema?.copy(
        background = palette.voidBg,
        onBackground = primaryText,
        surface = cardBg,
        onSurface = primaryText,
        surfaceVariant = barBg,
        onSurfaceVariant = palette.textDim,
        outline = borderColor,
        error = palette.red
    ) ?: darkColorScheme(
        primary = btnBg,
        onPrimary = palette.voidBg,
        secondary = gss.navbarBtnActive.letra ?: palette.accent,
        onSecondary = palette.voidBg,
        background = palette.voidBg,
        onBackground = primaryText,
        surface = cardBg,
        onSurface = primaryText,
        surfaceVariant = barBg,
        onSurfaceVariant = palette.textDim,
        outline = borderColor,
        error = palette.red
    )

    // Bedrock usa esquinas casi rectas; Material You 3, bien redondeadas.
    val radius = if (LauncherStyleState.style == LauncherStyle.MATERIAL_YOU) palette.corner else gss.button.redondeado ?: palette.corner
    val dynamicShapes = Shapes(
        extraSmall = RoundedCornerShape((radius / 2).coerceAtLeast(1.dp)),
        small = RoundedCornerShape(radius),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape(radius * 1.5f),
        extraLarge = RoundedCornerShape(radius * 2f)
    )

    CompositionLocalProvider(LocalGssTheme provides gss) {
        MaterialTheme(
            colorScheme = dynamicColors,
            typography = GLauncherTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
