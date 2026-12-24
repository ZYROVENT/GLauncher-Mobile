package com.zyrovent.glauncher.launch

import com.zyrovent.glauncher.data.Macro
import com.zyrovent.glauncher.data.MacroStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ejecuta las macros paso a paso.
 *
 * Antes cada botón de volumen mandaba una sola tecla. Ahora una macro es una
 * secuencia: pulsar T, esperar, hacer clic con el botón izquierdo, girar la
 * rueda… Los pasos se mandan al juego con el mismo orden y los mismos tiempos
 * que si se hicieran a mano, porque Minecraft los lee entre fotogramas.
 *
 * Un solo hilo para todas: si se lanzan dos macros a la vez, la segunda corta
 * la primera (si no, las teclas se quedaban pulsadas al salir una a medias).
 */
object MacroRunner {

    private var scope: CoroutineScope? = null
    private var trabajo: Job? = null

    @Volatile
    var ejecutando: String? = null
        private set

    fun ejecutar(macro: Macro) {
        if (macro.pasos.isEmpty() || !GameWindow.ready) return
        trabajo?.cancel()
        val nuevo = CoroutineScope(Dispatchers.IO)
        scope?.cancel()
        scope = nuevo
        ejecutando = macro.nombre
        trabajo = nuevo.launch {
            try {
                for (paso in macro.pasos) ejecutarPaso(paso)
            } finally {
                ejecutando = null
            }
        }
    }

    /** Atajo: una tecla suelta como macro de un paso. */
    fun tecla(codigo: Int) {
        ejecutar(Macro("tecla", "tecla", listOf(MacroStep(MacroStep.TIPO_TECLA, codigo, 60))))
    }

    fun detener() {
        trabajo?.cancel()
        trabajo = null
        ejecutando = null
    }

    private suspend fun ejecutarPaso(paso: MacroStep) {
        val espera = paso.ms.coerceIn(0, 10_000).toLong()
        when (paso.tipo) {
            // La tecla se pulsa y se suelta: un toque normal.
            MacroStep.TIPO_TECLA -> {
                GameWindow.sendKey(paso.valor, isDown = true)
                delay(45)
                GameWindow.sendKey(paso.valor, isDown = false)
                if (espera > 45) delay(espera - 45)
            }

            // Se mantiene mientras dure la espera (andar, minar, agacharse…).
            MacroStep.TIPO_MANTENER -> {
                GameWindow.sendKey(paso.valor, isDown = true)
                delay(espera.coerceAtLeast(50))
                GameWindow.sendKey(paso.valor, isDown = false)
            }

            MacroStep.TIPO_RATON -> {
                GameWindow.sendMouseButton(paso.valor, isDown = true)
                delay(45)
                GameWindow.sendMouseButton(paso.valor, isDown = false)
                if (espera > 45) delay(espera - 45)
            }

            // La rueda se manda como desplazamiento; en Minecraft cambia el
            // ítem de la hotbar.
            MacroStep.TIPO_RUEDA -> {
                val pasos = if (paso.valor >= 0) 1 else -1
                GameWindow.sendScroll(0.0, pasos.toDouble())
                delay(espera.coerceAtLeast(30))
            }

            MacroStep.TIPO_ESPERA -> delay(espera.coerceAtLeast(10))

            else -> delay(espera)
        }
    }
}
