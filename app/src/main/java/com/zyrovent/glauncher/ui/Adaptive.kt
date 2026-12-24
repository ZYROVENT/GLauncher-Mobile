package com.zyrovent.glauncher.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Medidas adaptativas del launcher.
 *
 * A partir de 900 dp de ancho se considera tablet (o Chromebook, o una ventana
 * grande en multiventana): la barra lateral, los huecos y el panel de novedades
 * crecen para que no quede todo diminuto en una pantalla grande. Un móvil en
 * horizontal ronda los 700–850 dp, así que sigue viendo el diseño de siempre.
 *
 * `screenWidthDp` se actualiza al girar y al redimensionar la ventana, así que
 * no hace falta reiniciar la app para que la interfaz se adapte.
 */
@Composable
fun esTablet(): Boolean = LocalConfiguration.current.screenWidthDp >= 900

/** Tamaño de cada botón de la barra lateral. */
@Composable
fun tamanoBotonBarra(): Dp = if (esTablet()) 50.dp else 40.dp

/** Hueco izquierdo que necesita la barra lateral para no tapar el contenido. */
@Composable
fun huecoBarraLateral(): Dp = if (esTablet()) 74.dp else 58.dp

/** Ancho del panel de novedades de Inicio. */
@Composable
fun anchoPanelNovedades(): Dp {
    val ancho = LocalConfiguration.current.screenWidthDp
    return when {
        ancho >= 1280 -> 360.dp
        ancho >= 900 -> 320.dp
        else -> 238.dp
    }
}

/** Ancho máximo del contenido en tabletas: evita paneles y líneas kilométricas. */
val AnchoContenidoTablet: Dp = 1240.dp
