package com.zyrovent.glauncher.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Estilos visuales del launcher (no confundir con los temas .GSS de la tienda,
 * que solo retocan colores por encima).
 */
enum class LauncherStyle(val label: String, val description: String) {
    BEDROCK(
        label = "Minecraft Bedrock",
        description = "Grises planos, bordes rectos y verde de confirmación"
    ),
    MATERIAL_YOU(
        label = "Material You 3",
        description = "Lavanda suave, esquinas redondeadas y tipografía limpia"
    )
}

/** Colores y radio base de un estilo. */
data class LauncherPalette(
    val voidBg: Color,
    val panel: Color,
    val bar: Color,
    val row: Color,
    val border: Color,
    val borderSoft: Color,
    val highlight: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    val gold: Color,
    val red: Color,
    val corner: Dp
)

private val BedrockPalette = LauncherPalette(
    voidBg = Color(0xFF0B0B0B),
    panel = Color(0xFF1C1C1C),
    bar = Color(0xFF343434),
    row = Color(0xFF262626),
    border = Color(0xFF555555),
    borderSoft = Color(0xFF3B3B3B),
    highlight = Color(0xFFE9E9E9),
    text = Color(0xFFF2F2F2),
    textDim = Color(0xFF9B9B9B),
    accent = Color(0xFF57A64A),
    gold = Color(0xFFE8C069),
    red = Color(0xFFD6504E),
    corner = 2.dp
)

/** Paleta oscura de Material You 3 (la de referencia, sin color dinámico). */
private val MaterialYouPalette = LauncherPalette(
    voidBg = Color(0xFF131218),
    panel = Color(0xFF1D1B24),
    bar = Color(0xFF26232F),
    row = Color(0xFF2C2937),
    border = Color(0xFF4A4558),
    borderSoft = Color(0xFF373341),
    highlight = Color(0xFFCFBCFF),
    text = Color(0xFFE7E1E9),
    textDim = Color(0xFFA9A2B8),
    accent = Color(0xFFCFBCFF),
    gold = Color(0xFFF5BF6B),
    red = Color(0xFFF2B8B5),
    corner = 14.dp
)

val LauncherStyle.palette: LauncherPalette
    get() = when (this) {
        LauncherStyle.BEDROCK -> BedrockPalette
        LauncherStyle.MATERIAL_YOU -> MaterialYouPalette
    }

/**
 * Estilo activo. Es estado de Compose, así que todos los colores de abajo se
 * repintan solos cuando el jugador cambia de tema en Ajustes.
 */
object LauncherStyleState {

    private const val PREFS = "glauncher_ui"
    private const val KEY_STYLE = "style"
    private const val KEY_ACCENT = "accent"

    var style by mutableStateOf(LauncherStyle.BEDROCK)
        private set

    /** Color de acento elegido por el jugador; null = el del tema. */
    var accentOverride by mutableStateOf<Color?>(null)
        private set

    val palette: LauncherPalette
        get() = accentOverride?.let { acento ->
            // El acento tiñe botones, marcos, brillos y textos destacados.
            style.palette.copy(accent = acento, highlight = acento)
        } ?: style.palette

    /** Lee el estilo y el acento guardados. Se llama al arrancar la app. */
    fun restore(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, 0)
        val saved = prefs.getString(KEY_STYLE, null)
        style = LauncherStyle.entries.firstOrNull { it.name == saved } ?: LauncherStyle.BEDROCK
        val acento = prefs.getLong(KEY_ACCENT, 0L)
        accentOverride = if (acento == 0L) null else Color(acento.toInt())
    }

    fun apply(context: Context, newStyle: LauncherStyle) {
        style = newStyle
        context.getSharedPreferences(PREFS, 0).edit().putString(KEY_STYLE, newStyle.name).apply()
    }

    /** Cambia (o quita, con null) el color de acento de toda la app. */
    fun applyAccent(context: Context, color: Color?) {
        accentOverride = color
        context.getSharedPreferences(PREFS, 0)
            .edit()
            // Se guarda en ARGB normal, igual que en los ajustes del launcher.
            .putLong(KEY_ACCENT, color?.toArgb()?.toLong() ?: 0L)
            .apply()
    }
}

// ---- Paleta activa ----
// Son getters: cada lectura dentro de un @Composable queda ligada al estado del
// tema, así el cambio se ve al instante en todas las pantallas.
val BedrockVoid: Color get() = LauncherStyleState.palette.voidBg
val BedrockPanel: Color get() = LauncherStyleState.palette.panel
val BedrockBar: Color get() = LauncherStyleState.palette.bar
val BedrockRow: Color get() = LauncherStyleState.palette.row
val BedrockBorder: Color get() = LauncherStyleState.palette.border
val BedrockBorderSoft: Color get() = LauncherStyleState.palette.borderSoft
val BedrockHighlight: Color get() = LauncherStyleState.palette.highlight
val BedrockText: Color get() = LauncherStyleState.palette.text
val BedrockTextDim: Color get() = LauncherStyleState.palette.textDim
val BedrockGreen: Color get() = LauncherStyleState.palette.accent
val BedrockGold: Color get() = LauncherStyleState.palette.gold
val BedrockRed: Color get() = LauncherStyleState.palette.red

// Nombres anteriores reutilizados para que el resto del código siga compilando
// con la misma paleta.
val BgDeep: Color get() = BedrockVoid
val BgPanel: Color get() = BedrockPanel
val BgPanelLight: Color get() = BedrockBar
val NeonPurple: Color get() = BedrockHighlight
val NeonPurpleSoft: Color get() = BedrockText
val PurpleShadow: Color get() = BedrockBorder
val GrassGreen: Color get() = BedrockGreen
val TextPrimary: Color get() = BedrockText
val TextMuted: Color get() = BedrockTextDim
val DangerRed: Color get() = BedrockRed
val Gold: Color get() = BedrockGold
