package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.min

/**
 * Icono pixel-art 16×16 estilo Minecraft (con sombreado por capas).
 *
 *  '#' luz / cara principal · 'x' tono medio (78%) · '+' sombra (50%)
 *  '-' detalle tenue (30%) · 'a' acento (oro / esmeralda) · '.' vacío
 */
data class PixelArt(val rows: List<String>)

/** Tipo de micro-animación según la personalidad del icono. */
enum class IconMotionKind { FLOAT, SPIN, SWAY, BOUNCE, PULSE }

/**
 * Animación ligera acelerada por GPU (RenderThread) compartida por TODOS los
 * iconos del launcher: `PixelIcon` (pixel-art y Material You), `SvgIcon` y
 * `PixelPng`.
 */
fun Modifier.iconMotion(
    seed: Int,
    kind: IconMotionKind = IconMotionKind.FLOAT,
    animate: Boolean = true
): Modifier = composed {
    if (!animate) return@composed this
    val phase = remember(seed) { (seed and 0x7FFF) % 1000 / 1000f }
    val transition = rememberInfiniteTransition(label = "iconMotion")
    val bobPx = with(LocalDensity.current) { 1.15.dp.toPx() }

    when (kind) {
        IconMotionKind.SPIN -> {
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 10000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "iconSpin"
            )
            this.graphicsLayer { rotationZ = angle }
        }
        IconMotionKind.SWAY -> {
            val sway by transition.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 1900 + (phase * 400).toInt(),
                        delayMillis = (phase * 300).toInt(),
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "iconSway"
            )
            this.graphicsLayer {
                rotationZ = sway * 6.5f
                translationY = -bobPx * 0.45f * kotlin.math.abs(sway)
            }
        }
        IconMotionKind.BOUNCE -> {
            val wave by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 1150 + (phase * 250).toInt(),
                        delayMillis = (phase * 220).toInt(),
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "iconBounce"
            )
            this.graphicsLayer {
                translationY = -bobPx * 1.35f * wave
                rotationZ = (wave - 0.5f) * 7f
                val s = 1f + 0.06f * wave
                scaleX = s
                scaleY = s
            }
        }
        IconMotionKind.PULSE -> {
            val wave by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 1400 + (phase * 350).toInt(),
                        delayMillis = (phase * 300).toInt(),
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "iconPulse"
            )
            this.graphicsLayer {
                val s = 0.94f + 0.13f * wave
                scaleX = s
                scaleY = s
                alpha = 0.86f + 0.14f * wave
            }
        }
        IconMotionKind.FLOAT -> {
            val wave by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 1750 + (phase * 550).toInt(),
                        delayMillis = (phase * 420).toInt(),
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "iconFloat"
            )
            this.graphicsLayer {
                translationY = -bobPx * wave
                val s = 1f + 0.045f * wave
                scaleX = s
                scaleY = s
            }
        }
    }
}

private fun motionKindFor(art: PixelArt): IconMotionKind = when (art) {
    IconGear -> IconMotionKind.SPIN
    IconBell, IconPhone, IconTrash -> IconMotionKind.SWAY
    IconNote, IconGamepad, IconCart -> IconMotionKind.BOUNCE
    IconStar, IconCheck, IconClock -> IconMotionKind.PULSE
    else -> IconMotionKind.FLOAT
}

@Composable
fun PixelIcon(
    art: PixelArt,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    tint: Color = Color.White,
    accent: Color? = null,
    animate: Boolean = true
) {
    val kind = remember(art) { motionKindFor(art) }
    val motion = modifier
        .size(size)
        .iconMotion(seed = art.rows.hashCode(), kind = kind, animate = animate)

    // En Material You 3 el icono se cambia por su versión minimalista (vector)
    // pero conserva la MISMA animación suave.
    val clean = if (com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    ) cleanIconFor(art) else null
    if (clean != null) {
        Icon(
            painter = painterResource(clean),
            contentDescription = null,
            tint = tint,
            modifier = motion
        )
        return
    }

    Canvas(motion) {
        val rows = art.rows.size
        val cols = art.rows.maxOfOrNull { it.length } ?: 0
        if (rows == 0 || cols == 0) return@Canvas

        val cell = floor(min(this.size.width / cols, this.size.height / rows)).coerceAtLeast(1f)
        val originX = (this.size.width - cell * cols) / 2f
        val originY = (this.size.height - cell * rows) / 2f

        for (y in art.rows.indices) {
            val row = art.rows[y]
            for (x in 0 until cols) {
                val char = row.getOrElse(x) { '.' }
                val color = when (char) {
                    '#' -> tint
                    'x' -> tint.copy(alpha = 0.78f)
                    '+' -> tint.copy(alpha = 0.50f)
                    '-' -> tint.copy(alpha = 0.28f)
                    'a' -> accent ?: Color(0xFFE8C069)
                    else -> null
                } ?: continue
                drawRect(
                    color = color,
                    topLeft = Offset(originX + x * cell, originY + y * cell),
                    size = Size(cell, cell)
                )
            }
        }
    }
}

// =========================================================================
// Catálogo 16×16 estilo Minecraft (todos estrictamente 16 filas × 16 cols)
// =========================================================================

/** Casa / Inicio 16×16 (techo a dos aguas + puerta de madera) */
val IconHome = PixelArt(
    listOf(
        ".......##.......",
        "......#xx#......",
        ".....#xxxx#.....",
        "....#xxaaax#....",
        "...#xxxxaxxx#...",
        "..#xxxxxxxxxx#..",
        ".#xx++++++++xx#.",
        "##x##########x##",
        "..#x+......+x#..",
        "..#x+.aaaa.+x#..",
        "..#x+.a++a.+x#..",
        "..#x+.a++a.+x#..",
        "..#x+.a++a.+x#..",
        "..#x+.a++a.+x#..",
        "..#xx.a++a.xx#..",
        "..############.."
    )
)

/** Lista / Registro / Versiones 16×16 */
val IconList = PixelArt(
    listOf(
        "................",
        ".##..##########.",
        ".+x..x+++++++++.",
        "................",
        ".##..##########.",
        ".+x..x+++++++++.",
        "................",
        ".##..##########.",
        ".+x..x+++++++++.",
        "................",
        ".##..##########.",
        ".+x..x+++++++++.",
        "................",
        ".##..#######....",
        ".+x..x++++++....",
        "................"
    )
)

/** Perfil / Cabeza cuadrada de Steve 16×16 */
val IconHead = PixelArt(
    listOf(
        "................",
        "..############..",
        "..#xxxxxxxxxx#..",
        "..#x++++++++x#..",
        "..#x+######+x#..",
        "..#x########x#..",
        "..#x##+##+##x#..",
        "..#x#..##..#x#..",
        "..#x#aa##aa#x#..",
        "..#x########x#..",
        "..#x###xx###x#..",
        "..#x##++++##x#..",
        "..#x###xx###x#..",
        "..#xxxxxxxxxx#..",
        "..############..",
        "................"
    )
)

/** Chat / Burbuja pixelada 16×16 */
val IconChat = PixelArt(
    listOf(
        "................",
        ".##############.",
        "#xxxxxxxxxxxxxx#",
        "#x+..........+x#",
        "#x+.a..a..a..+x#",
        "#x+.a..a..a..+x#",
        "#x+..........+x#",
        "#x+..xxxxxx..+x#",
        "#x+..........+x#",
        "#xxxxxxxxxxxxxx#",
        ".####+xxxxxxxx#.",
        "...#x+..######..",
        "..#x+...#.......",
        "..##...#........",
        "..#.............",
        "................"
    )
)

/** Enviar / Flecha 16×16 */
val IconSend = PixelArt(
    listOf(
        "................",
        ".##.............",
        ".####...........",
        ".#xx###.........",
        ".#xxxx###.......",
        ".#xxxxxx###.....",
        ".#xxxxxxxx###...",
        ".#++++++++++###.",
        ".#xxxxxxxxx+###.",
        ".#xxxxxx+###....",
        ".#xxxx+###......",
        ".#xx+###........",
        ".#+###..........",
        ".##.............",
        "................",
        "................"
    )
)

/** Nota musical / GMusic 16×16 */
val IconNote = PixelArt(
    listOf(
        "................",
        ".......########.",
        ".......#aaaaaa#.",
        ".......#xxxxxx#.",
        ".......#x+...#x.",
        ".......#x+...#x.",
        ".......#x+...#x.",
        ".......#x+...#x.",
        "....####x+...#x.",
        "...#xxxxx+.####.",
        "..#x####x+#xxxx#",
        "..#x####x+#x###x",
        "..#x++++x+#x+++x",
        "...######..####.",
        "................",
        "................"
    )
)

/** Teléfono / Llamada 16×16 */
val IconPhone = PixelArt(
    listOf(
        "................",
        "....########....",
        "...#xxxxxxxx#...",
        "...#x+....+x#...",
        "...#x+.aa.+x#...",
        "...#x+....+x#...",
        "...#x+----+x#...",
        "...#x+----+x#...",
        "...#x+----+x#...",
        "...#x+----+x#...",
        "...#x+----+x#...",
        "...#x+....+x#...",
        "...#x+.++.+x#...",
        "...#xxxxxxxx#...",
        "....########....",
        "................"
    )
)

/** Micrófono 16×16 */
val IconMic = PixelArt(
    listOf(
        "................",
        "......####......",
        ".....#xxxx#.....",
        ".....#x++x#.....",
        ".....#x++x#.....",
        ".....#x++x#.....",
        "...#.#xxxx#.#...",
        "...#..####..#...",
        "...#x......x#...",
        "....#xxxxxx#....",
        ".....######.....",
        ".......##.......",
        ".......##.......",
        "....########....",
        "....++++++++....",
        "................"
    )
)

/** Altavoz 16×16 */
val IconSpeaker = PixelArt(
    listOf(
        "................",
        ".......##.......",
        "......#x#..a....",
        ".....#xx#...a...",
        "..####xx#.#..a..",
        "..#xxxxx#..#.a..",
        "..#x+++x#..#.a..",
        "..#x+++x#..#.a..",
        "..#x+++x#..#.a..",
        "..#x+++x#..#.a..",
        "..#xxxxx#..#.a..",
        "..####xx#.#..a..",
        ".....#xx#...a...",
        "......#x#..a....",
        ".......##.......",
        "................"
    )
)

/** Bloque isométrico estilo Minecraft (Mods / Addons) 16×16 */
val IconBlock = PixelArt(
    listOf(
        ".......##.......",
        ".....##xx##.....",
        "...##xxxxxx##...",
        ".##xxxx##xxxx##.",
        "#xxxxxxxxxxxxxx#",
        "#+++########+++#",
        "#x+++a#xx#a+++#x",
        "#x++++#xx#++++#x",
        "#x+###+xx+###+#x",
        "#x+xxx+xx+xxx+#x",
        "#x+xxx+xx+xxx+#x",
        ".#+xxx+xx+xxx+#.",
        "...#+x+xx+x+#...",
        ".....#+xx+#.....",
        ".......##.......",
        "................"
    )
)

/** Engranaje / Ajustes 16×16 (simétrico, 8 dientes nítidos) */
val IconGear = PixelArt(
    listOf(
        "......####......",
        "......#xx#......",
        "..##.######.##..",
        ".#xx##xxxx##xx#.",
        "..##x#+..+#x##..",
        "..#x#+.##.+#x#..",
        "###x#.#..#.#x###",
        "#xxx#.#..#.#xxx#",
        "#xxx#.#..#.#xxx#",
        "###x#.#..#.#x###",
        "..#x#+.##.+#x#..",
        "..##x#+..+#x##..",
        ".#xx##xxxx##xx#.",
        "..##.######.##..",
        "......#xx#......",
        "......####......"
    )
)

/** Reproducir / Play 16×16 */
val IconPlay = PixelArt(
    listOf(
        "................",
        "..##............",
        "..###...........",
        "..#xx##.........",
        "..#xxxx##.......",
        "..#xxxxxx##.....",
        "..#xxxxxxxx##...",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#++++++++##...",
        "..#++++++##.....",
        "..#++++##.......",
        "..#++##.........",
        "..###...........",
        "..##............",
        "................"
    )
)

/** Pausa 16×16 */
val IconPause = PixelArt(
    listOf(
        "................",
        "..####....####..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#xx#....#xx#..",
        "..#++#....#++#..",
        "..####....####..",
        "................",
        "................"
    )
)

/** Stop 16×16 */
val IconStop = PixelArt(
    listOf(
        "................",
        "................",
        "..############..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#xxxxxxxxxx#..",
        "..#++++++++++#..",
        "..#++++++++++#..",
        "..############..",
        "................",
        "................",
        "................"
    )
)

/** Descargar 16×16 */
val IconDownload = PixelArt(
    listOf(
        "................",
        "......####......",
        "......#xx#......",
        "......#xx#......",
        "......#xx#......",
        "......#xx#......",
        "...####xx####...",
        "...#xxxxxxxx#...",
        "....#xxxxxx#....",
        ".....#xxxx#.....",
        "......#xx#......",
        ".......##.......",
        ".#............#.",
        ".##############.",
        ".#++++++++++++#.",
        "................"
    )
)

/** Flecha atrás 16×16 */
val IconBack = PixelArt(
    listOf(
        "................",
        ".......##.......",
        "......#x#.......",
        ".....#xx#.......",
        "....#xxx#.......",
        "...#xxxx#.......",
        "..#xxxxx#######.",
        ".#xxxxxxxxxxxx#.",
        ".#++++++++++++#.",
        "..#+++++#######.",
        "...#++++#.......",
        "....#+++#.......",
        ".....#++#.......",
        "......#+#.......",
        ".......##.......",
        "................"
    )
)

/** Lupa / Buscar 16×16 */
val IconSearch = PixelArt(
    listOf(
        "................",
        "...######.......",
        "..#xxxxxx#......",
        ".#x+----+x#.....",
        ".#x-....-x#.....",
        ".#x-....-x#.....",
        ".#x-....-x#.....",
        ".#x+----+x#.....",
        "..#xxxxxx##.....",
        "...######.##....",
        ".........#xx#...",
        "..........#xx#..",
        "...........#xx#.",
        "............#x#.",
        ".............##.",
        "................"
    )
)

/** Estrella / Favorito 16×16 (dorada con acento 'a') */
val IconStar = PixelArt(
    listOf(
        "................",
        ".......##.......",
        "......#aa#......",
        "......#aa#......",
        ".######aa######.",
        ".#aaaaaaaaaaaa#.",
        "..#aaa#aa#aaa#..",
        "...#aaaaaaaa#...",
        "....#aa##aa#....",
        "...#aaa++aaa#...",
        "...#aa+##+aa#...",
        "..#aa+....+aa#..",
        "..#a+......+a#..",
        "..##........##..",
        "................",
        "................"
    )
)

/** Carpeta 16×16 */
val IconFolder = PixelArt(
    listOf(
        "................",
        ".######.........",
        "#xxxxxx#........",
        "#xxxxxxx#######.",
        "#xxxxxxxxxxxxxx#",
        "################",
        "#x++++++++++++x#",
        "#x+..........+x#",
        "#x+..........+x#",
        "#x+..........+x#",
        "#x+..........+x#",
        "#x+..........+x#",
        "#x++++++++++++x#",
        "#xxxxxxxxxxxxxx#",
        ".##############.",
        "................"
    )
)

/** Cerrar / X 16×16 */
val IconClose = PixelArt(
    listOf(
        "................",
        ".##..........##.",
        ".#x#........#x#.",
        "..#x#......#x#..",
        "...#x#....#x#...",
        "....#x#..#x#....",
        ".....#x##x#.....",
        "......#xx#......",
        "......#xx#......",
        ".....#x##x#.....",
        "....#x#..#x#....",
        "...#x#....#x#...",
        "..#x#......#x#..",
        ".#x#........#x#.",
        ".##..........##.",
        "................"
    )
)

/** Check / Confirmar 16×16 */
val IconCheck = PixelArt(
    listOf(
        "................",
        "................",
        ".............##.",
        "............#x#.",
        "...........#xx#.",
        "..........#xx#..",
        ".........#xx#...",
        ".##.....#xx#....",
        ".#x#...#xx#.....",
        "..#x#.#xx#......",
        "...#x#xx#.......",
        "....#xx#........",
        ".....##.........",
        "................",
        "................",
        "................"
    )
)

/** Campana / Notificaciones 16×16 */
val IconBell = PixelArt(
    listOf(
        "................",
        ".......##.......",
        "......#aa#......",
        "....##aaaa##....",
        "...#aa####aa#...",
        "...#a#xxxx#a#...",
        "...#axxxxxxa#...",
        "...#axxxxxxa#...",
        "..#aaxxxxxxaa#..",
        "..#aaaaaaaaaa#..",
        ".#xxxxxxxxxxxx#.",
        ".##############.",
        ".....#++++#.....",
        "......#aa#......",
        ".......##.......",
        "................"
    )
)

/** Volumen 16×16 */
val IconVolume = PixelArt(
    listOf(
        "................",
        "......##........",
        ".....#x#...#....",
        "....#xx#....#...",
        ".####xx#.#..#...",
        ".#xxxxx#..#..#..",
        ".#x+++x#..#..#..",
        ".#x+++x#..#..#..",
        ".#x+++x#..#..#..",
        ".#xxxxx#..#..#..",
        ".####xx#.#..#...",
        "....#xx#....#...",
        ".....#x#...#....",
        "......##........",
        "................",
        "................"
    )
)

/** Cola de reproducción 16×16 */
val IconPlaylistQueue = PixelArt(
    listOf(
        "................",
        ".##########..##.",
        ".++++++++++..#a.",
        ".............#a.",
        ".##########..#a.",
        ".++++++++++..#a.",
        ".............#a.",
        ".#######...###a.",
        ".+++++++..#aaaa.",
        "..........#aaaa.",
        ".#####.....####.",
        ".+++++..........",
        "................",
        "................",
        "................",
        "................"
    )
)

/** Flecha izquierda 16×16 */
val IconArrowLeft = PixelArt(
    listOf(
        "................",
        ".........##.....",
        "........#x#.....",
        ".......#xx#.....",
        "......#xxx#.....",
        ".....#xxxx#.....",
        "....#xxxxx#.....",
        "...#xxxxxx#.....",
        "...#++++++#.....",
        "....#+++++#.....",
        ".....#++++#.....",
        "......#+++#.....",
        ".......#++#.....",
        "........#+#.....",
        ".........##.....",
        "................"
    )
)

/** Flecha derecha 16×16 */
val IconArrowRight = PixelArt(
    listOf(
        "................",
        ".....##.........",
        ".....#x#........",
        ".....#xx#.......",
        ".....#xxx#......",
        ".....#xxxx#.....",
        ".....#xxxxx#....",
        ".....#xxxxxx#...",
        ".....#++++++#...",
        ".....#+++++#....",
        ".....#++++#.....",
        ".....#+++#......",
        ".....#++#.......",
        ".....#+#........",
        ".....##.........",
        "................"
    )
)

/** Tienda / Carrito 16×16 */
val IconCart = PixelArt(
    listOf(
        "................",
        "##..............",
        ".#x#############",
        "..#x+........+x#",
        "..#x+.xxxxxx.+x#",
        "...#x+......+x#.",
        "...#xxxxxxxxxx#.",
        "....##########..",
        "....##......##..",
        "................",
        "...###....###...",
        "...#a#....#a#...",
        "...###....###...",
        "................",
        "................",
        "................"
    )
)

/** Pincel / Estilos GSS 16×16 */
val IconBrush = PixelArt(
    listOf(
        "................",
        "............###.",
        "...........#xx#.",
        "..........#xx#..",
        ".........#xx#...",
        "........#xx#....",
        ".......#xx#.....",
        "......#xx#......",
        ".....#aa#.......",
        "....#aa#........",
        "...#aaa#........",
        "..#aaaa#........",
        ".#aaa#..........",
        ".####...........",
        "................",
        "................"
    )
)

/** Mando / Controles virtuales 16×16 */
val IconGamepad = PixelArt(
    listOf(
        "................",
        "................",
        "..############..",
        ".#xxxxxxxxxxxx#.",
        "#x+.##.xx.a..+x#",
        "#x+####xx..a.+x#",
        "#x+.##.xx.a..+x#",
        "#x+..........+x#",
        "#x++########++x#",
        "#xx#........#xx#",
        "#x#..........#x#",
        "#x#..........#x#",
        ".##..........##.",
        "................",
        "................",
        "................"
    )
)

/** Taza Java 16×16 (vapor animado en acento) */
val IconJava = PixelArt(
    listOf(
        ".....a...a......",
        "....a...a.......",
        ".....a...a......",
        "................",
        "..##########....",
        "..#xxxxxxxx###..",
        "..#x++++++x#.#..",
        "..#x++++++x#.#..",
        "..#x++++++x###..",
        "..#xxxxxxxx#....",
        "...#xxxxxx#.....",
        "....######......",
        "................",
        ".##############.",
        ".#++++++++++++#.",
        "................"
    )
)

/** Mundo / Bloque de césped de Minecraft 16×16 */
val IconWorld = PixelArt(
    listOf(
        "................",
        ".##############.",
        "#aaaaaaaaaaaaaa#",
        "#aaaaaaaaaaaaaa#",
        "#aa#aaa#aaaa#aa#",
        "#a#xx#a#xxxx#xa#",
        "#xxxxxxxxxxxxxx#",
        "#x++x+xxxx+x++x#",
        "#xxxxxxxx+xxxxx#",
        "#xx+xxxx+xxxx+x#",
        "#xxx+xxxxxx+xxx#",
        "#x+xxxx+xxxxxx+#",
        "#xx++xxxxxx+xxx#",
        "#++++++++++++++#",
        ".##############.",
        "................"
    )
)

/** Papelera 16×16 */
val IconTrash = PixelArt(
    listOf(
        "................",
        ".....######.....",
        ".....#++++#.....",
        "..############..",
        "..#xxxxxxxxxx#..",
        "...##########...",
        "...#x+x++x+x#...",
        "...#x+x++x+x#...",
        "...#x+x++x+x#...",
        "...#x+x++x+x#...",
        "...#x+x++x+x#...",
        "...#x+x++x+x#...",
        "...#xxxxxxxx#...",
        "....########....",
        "................",
        "................"
    )
)

/** Menú hamburguesa 16×16 */
val IconMenu = PixelArt(
    listOf(
        "................",
        "................",
        ".##############.",
        ".#++++++++++++#.",
        "................",
        "................",
        ".##############.",
        ".#++++++++++++#.",
        "................",
        "................",
        ".##############.",
        ".#++++++++++++#.",
        "................",
        "................",
        "................",
        "................"
    )
)

/** GIF / Fotograma animado 16×16 */
val IconGif = PixelArt(
    listOf(
        "................",
        ".##############.",
        "#x#..........#x#",
        "#x#..##......#x#",
        "#x#..###.....#x#",
        "#x#..#aa##...#x#",
        "#x#..#aaaa#..#x#",
        "#x#..#aaaa#..#x#",
        "#x#..#aa##...#x#",
        "#x#..###.....#x#",
        "#x#..##......#x#",
        "#x#..........#x#",
        ".##############.",
        "................",
        "................",
        "................"
    )
)

/** Responder mensaje 16×16 */
val IconReply = PixelArt(
    listOf(
        "................",
        "......##........",
        ".....#x#........",
        "....#xx#........",
        "...#xxx#........",
        "..#xxxx########.",
        ".#xxxxxxxxxxxxx#",
        ".#+++++++++++++#",
        "..#++++#......##",
        "...#+++#......#.",
        "....#++#........",
        ".....#+#........",
        "......##........",
        "................",
        "................",
        "................"
    )
)

/** Almacenamiento / Disco 16×16 */
val IconDisk = PixelArt(
    listOf(
        "................",
        ".##############.",
        ".#xxxxxxxxxxxx#.",
        ".#x##########x#.",
        ".#x#++a++a++#x#.",
        ".#x##########x#.",
        ".#xxxxxxxxxxxx#.",
        ".#x##########x#.",
        ".#x#++a++a++#x#.",
        ".#x##########x#.",
        ".#xxxxxxxxxxxx#.",
        ".#x+########+x#.",
        ".#x#++++++++#x#.",
        ".##############.",
        "................",
        "................"
    )
)

/** Reloj 16×16 */
val IconClock = PixelArt(
    listOf(
        "................",
        "....########....",
        "..##xxxxxxxx##..",
        ".#xx+------+xx#.",
        ".#x+-..##..-+x#.",
        "#x+-...##...-+x#",
        "#x+-...##...-+x#",
        "#x+-...######+x#",
        "#x+-...+++++-+x#",
        "#x+-........-+x#",
        ".#x+-......-+x#.",
        ".#xx+------+xx#.",
        "..##xxxxxxxx##..",
        "....########....",
        "................",
        "................"
    )
)
