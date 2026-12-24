package com.zyrovent.glauncher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Formas del estilo activo. En Bedrock el radio es 0 (todo recto, como los
 * ajustes del juego); en Material You 3 las ventanas y modales se redondean.
 */
val WindowShape: RoundedCornerShape
    get() = RoundedCornerShape(LauncherStyleState.palette.corner)

/** Botones, campos de texto y filas. */
val ControlShape: RoundedCornerShape
    get() = RoundedCornerShape(LauncherStyleState.palette.corner * 0.65f)

/** Etiquetas y chips. */
val ChipShape: RoundedCornerShape
    get() = RoundedCornerShape(LauncherStyleState.palette.corner * 0.55f)
