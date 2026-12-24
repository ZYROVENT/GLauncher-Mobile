package com.zyrovent.glauncher.ui.components

import android.content.Context
import android.graphics.SurfaceTexture
import android.util.Log
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.zyrovent.glauncher.launch.GameWindow
import com.zyrovent.glauncher.launch.RenderTuning
import kotlin.math.roundToInt

/**
 * Superficie donde se renderiza el cliente.
 *
 * IMPORTANTE: la textura NO vive dentro del árbol de Compose. Cuando un
 * `AndroidView` se monta dentro de Compose, Android lo dibuja SIEMPRE por
 * encima de todo el contenido Compose de esa misma vista (es un hijo real del
 * AndroidComposeView, y los hijos se pintan después del canvas de Compose).
 * En pantalla completa eso dejaba la partida —o un rectángulo negro en el modo
 * de prueba— tapando el gamepad virtual entero: "los controles no aparecen".
 *
 * Por eso MainActivity monta una capa justo debajo del ComposeView y aquí solo
 * metemos y sacamos el TextureView de esa capa. Así el juego queda abajo y los
 * controles, el HUD y los menús se dibujan encima.
 *
 * Se usa TextureView y no SurfaceView a propósito: el búfer se puede reducir
 * (RenderTuning) y se comporta como una vista normal, sin agujeros en la ventana.
 */
object GameSurfaceLayer {

    /** Contenedor que MainActivity coloca debajo del ComposeView. */
    var contenedor: ViewGroup? = null
        set(value) {
            field = value
            if (value == null) quitar()
        }

    private var vista: TextureView? = null

    /** Coloca la interfaz de Compose por encima de la textura (la llama MainActivity). */
    var alMontar: (() -> Unit)? = null

    /** Mete la textura en la capa (idempotente). */
    fun mostrar(
        context: Context,
        performanceMode: String = com.zyrovent.glauncher.data.LauncherSettings.MODE_AUTO,
        renderScaleOverride: Float = 0f
    ) {
        val capa = contenedor ?: run {
            Log.w("GLauncher", "Capa de juego no disponible: la textura no se puede montar")
            return
        }
        if (vista?.parent === capa) return
        quitar()
        val textura = crearTextura(context, performanceMode, renderScaleOverride)
        runCatching {
            capa.addView(
                textura,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }.onFailure {
            Log.w("GLauncher", "No se pudo montar la capa del juego: ${it.message}")
            return
        }
        vista = textura
        // El mando, el HUD y los menús van SIEMPRE encima de la partida.
        runCatching { alMontar?.invoke() }
    }

    /** Saca la textura de la capa (la partida decide si se suelta la Surface). */
    fun quitar() {
        val textura = vista ?: return
        vista = null
        runCatching { (textura.parent as? ViewGroup)?.removeView(textura) }
    }
}

/** Monta la superficie del juego mientras la partida (o su prueba) está viva. */
@Composable
fun GameSurface(
    performanceMode: String = com.zyrovent.glauncher.data.LauncherSettings.MODE_AUTO,
    renderScaleOverride: Float = 0f
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        GameSurfaceLayer.mostrar(context, performanceMode, renderScaleOverride)
        onDispose { GameSurfaceLayer.quitar() }
    }
}

/**
 * Crea el TextureView y lo enlaza con el puente EGL (gl4es/GLFW).
 */
private fun crearTextura(
    context: Context,
    performanceMode: String,
    renderScaleOverride: Float
): TextureView {
    // La Surface propia se conserva viva mientras la textura exista.
    var surface: android.view.Surface? = null
    // Escala de render del equipo: se recalcula al conocer el tamaño real
    // del panel (en pantallas pequeñas hay un mínimo por legibilidad).
    var scale = RenderTuning.scale(
        context = context,
        performanceMode = performanceMode,
        overrideScale = renderScaleOverride
    )

    fun bufferSize(width: Int, height: Int): Pair<Int, Int> =
        (width * scale).roundToInt().coerceAtLeast(2) to
            (height * scale).roundToInt().coerceAtLeast(2)

    return TextureView(context).apply {
        // La partida no debe apagar la pantalla.
        keepScreenOn = true
        // El juego pinta opaco: si el compositor sabe que la capa no
        // tiene transparencia se ahorra mezclar 1,1 M de píxeles por
        // fotograma. Es gratis y en esta GPU se nota.
        isOpaque = true
        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(
                texture: SurfaceTexture,
                width: Int,
                height: Int
            ) {
                // Al volver de segundo plano la textura se recrea con la
                // partida ya en marcha. Ahí NO se puede reducir el búfer:
                // el juego sigue con su tamaño anterior y acababa pintando
                // solo una esquina, con blanco alrededor. En ese caso se
                // usa el tamaño real y se le manda al juego.
                val reenganche = GameWindow.ready &&
                    com.zyrovent.glauncher.launch.InProcessLaunch.running
                releaseSurface(surface)
                // Sin esto el búfer de la SurfaceTexture nace en 1x1 y el
                // juego dibuja fuera de la pantalla: se ve todo negro.
                // Al reducirlo se renderiza menos píxeles y la GPU lo
                // estira a pantalla completa (ver RenderTuning).
                scale = if (reenganche) 1f else RenderTuning.scale(
                    context = context,
                    width = width,
                    height = height,
                    performanceMode = performanceMode,
                    overrideScale = renderScaleOverride
                )
                // La partida sigue con el tamaño con el que arrancó: se
                // reengancha con ESE búfer, no con el de la vista, o
                // acaba pintando nada más una esquina con blanco alrededor.
                val (bufferW, bufferH) =
                    if (reenganche && GameWindow.bufferWidth > 0 && GameWindow.bufferHeight > 0)
                        GameWindow.bufferWidth to GameWindow.bufferHeight
                    else bufferSize(width, height)
                GameWindow.setRenderScale(scale)
                runCatching { texture.setDefaultBufferSize(bufferW, bufferH) }
                Log.i(
                    "GLauncher",
                    RenderTuning.describe(scale, width, height)
                )
                surface = android.view.Surface(texture).also {
                    GameWindow.attach(it, bufferW, bufferH)
                }
            }

            override fun onSurfaceTextureSizeChanged(
                texture: SurfaceTexture,
                width: Int,
                height: Int
            ) {
                scale = RenderTuning.scale(
                    context = context,
                    width = width,
                    height = height,
                    performanceMode = performanceMode,
                    overrideScale = renderScaleOverride
                )
                val (bufferW, bufferH) = bufferSize(width, height)
                GameWindow.setRenderScale(scale)
                runCatching { texture.setDefaultBufferSize(bufferW, bufferH) }
                // Notificar el cambio de resolución al puente EGL / GLFW
                GameWindow.setSize(bufferW, bufferH)
                if (!GameWindow.ready) {
                    releaseSurface(surface)
                    surface = android.view.Surface(texture).also {
                        GameWindow.attach(it, bufferW, bufferH)
                    }
                }
            }

            override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                // Solo desvincular si la instancia no sigue en marcha
                if (!com.zyrovent.glauncher.launch.InProcessLaunch.running) {
                    GameWindow.detach()
                    releaseSurface(surface)
                    surface = null
                    return true
                }
                // Mantener la textura viva durante transiciones de pantalla
                return false
            }

            override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
        }
    }
}

private fun releaseSurface(surface: android.view.Surface?) {
    runCatching { surface?.release() }
}
