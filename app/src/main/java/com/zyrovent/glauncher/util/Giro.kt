package com.zyrovent.glauncher.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs

/**
 * Giroscopio para mirar alrededor moviendo el celular, como en las consolas.
 *
 * Se usa el **giroscopio** (velocidad angular), no la orientación absoluta: así
 * el movimiento es proporcional a lo rápido que giras el teléfono, igual que
 * mover el ratón, y no se queda pegado ni se va solo cuando lo apoyas. Si el
 * equipo no trae giroscopio se cae al vector de rotación de siempre.
 *
 * Los ejes se reasignan según la rotación de la pantalla: en horizontal "mirar
 * a los lados" es girar alrededor de un eje del celular y en vertical alrededor
 * de otro. Esa era la razón de que en partida el giro fuera para donde no era.
 */
object Giro {

    /** Píxeles de puntero por grado girado con sensibilidad 1x. */
    private const val PX_POR_GRADO = 3.4f

    /** Por debajo de esto no se mueve nada: quita el temblor del pulso. */
    private const val ZONA_MUERTA_GRADOS = 0.010f

    /** Suavizado: cuánto pesa cada lectura nueva (0..1). */
    private const val SUAVIZADO = 0.45f

    private var manager: SensorManager? = null
    private var listener: SensorEventListener? = null
    private var sensibilidad = 1f
    private var rotacion = Surface.ROTATION_0

    // Estado del camino por velocidad angular.
    private var ultimoTs = 0L
    private var suaveX = 0f
    private var suaveY = 0f

    // Estado del respaldo por vector de rotación.
    private var anterior: FloatArray? = null
    private var calentamiento = 0

    fun disponible(context: Context): Boolean = sensorGiro(context) != null || sensorRotacion(context) != null

    private fun sensorGiro(context: Context): Sensor? {
        val m = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        return m.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED)
            ?: m.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }

    private fun sensorRotacion(context: Context): Sensor? {
        val m = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        return m.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: m.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }

    /**
     * Enciende el sensor. Devuelve false si el celular no trae giroscopio.
     * [onMover] recibe el desplazamiento del puntero en píxeles.
     */
    fun iniciar(
        context: Context,
        sensibilidad: Float,
        onMover: (dx: Float, dy: Float) -> Unit
    ): Boolean {
        detener()
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return false
        val sensor = sensorGiro(context) ?: sensorRotacion(context) ?: return false
        val esGiro = sensor.type == Sensor.TYPE_GYROSCOPE ||
            sensor.type == Sensor.TYPE_GYROSCOPE_UNCALIBRATED
        this.sensibilidad = sensibilidad.coerceIn(0.2f, 3f)
        this.manager = manager
        rotacion = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        anterior = null
        ultimoTs = 0L
        suaveX = 0f
        suaveY = 0f
        calentamiento = 4

        val nuevo = object : SensorEventListener {
            private val matriz = FloatArray(9)
            private val orientacion = FloatArray(3)

            override fun onSensorChanged(event: SensorEvent) {
                if (esGiro) porVelocidad(event, onMover) else porOrientacion(event, onMover)
            }

            /** Camino bueno: velocidad angular en rad/s, sin deriva. */
            private fun porVelocidad(event: SensorEvent, mover: (Float, Float) -> Unit) {
                val v = event.values
                if (v.size < 3) return
                val ts = event.timestamp
                val previo = ultimoTs
                ultimoTs = ts
                if (previo == 0L) return
                // Tiempo real entre muestras (el sensor no siempre va a 50 Hz).
                val dt = ((ts - previo) / 1_000_000_000.0).toFloat().coerceIn(0.004f, 0.05f)

                // rad/s -> grados girados en este intervalo.
                val gx = Math.toDegrees((v[0] * dt).toDouble()).toFloat()
                val gy = Math.toDegrees((v[1] * dt).toDouble()).toFloat()

                // Según cómo esté girada la pantalla, "mirar a los lados" y
                // "mirar arriba/abajo" son ejes distintos del celular.
                val horizontal: Float
                val vertical: Float
                when (rotacion) {
                    Surface.ROTATION_90 -> { horizontal = gx; vertical = gy }
                    Surface.ROTATION_270 -> { horizontal = -gx; vertical = -gy }
                    Surface.ROTATION_180 -> { horizontal = -gy; vertical = gx }
                    else -> { horizontal = gy; vertical = gx }
                }

                suaveX += (horizontal - suaveX) * SUAVIZADO
                suaveY += (vertical - suaveY) * SUAVIZADO
                if (calentamiento > 0) {
                    calentamiento--
                    return
                }

                var dx = -suaveX
                var dy = -suaveY
                if (abs(dx) < ZONA_MUERTA_GRADOS) dx = 0f
                if (abs(dy) < ZONA_MUERTA_GRADOS) dy = 0f
                if (dx == 0f && dy == 0f) return

                mover(dx * PX_POR_GRADO * sensibilidad, dy * PX_POR_GRADO * sensibilidad)
            }

            /** Respaldo para equipos sin giroscopio: diferencia de orientación. */
            private fun porOrientacion(event: SensorEvent, mover: (Float, Float) -> Unit) {
                val valores = event.values
                if (valores.size < 3) return
                SensorManager.getRotationMatrixFromVector(matriz, valores)
                SensorManager.getOrientation(matriz, orientacion)
                val actual = floatArrayOf(orientacion[0], orientacion[1], orientacion[2])
                val previo = anterior
                anterior = actual
                if (previo == null) return
                if (calentamiento > 0) {
                    calentamiento--
                    return
                }
                val giroHorizontal = grados(actual[0] - previo[0])
                val cabeceo = grados(actual[1] - previo[1])
                if (abs(giroHorizontal) > 25f || abs(cabeceo) > 25f) return
                if (giroHorizontal == 0f && cabeceo == 0f) return
                mover(
                    -giroHorizontal * PX_POR_GRADO * 2f * sensibilidad,
                    -cabeceo * PX_POR_GRADO * 2f * sensibilidad
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // SENSOR_DELAY_GAME llega con el ritmo justo para mover la cámara; con
        // más frecuencia se sumaban lecturas repetidas y el giro temblaba.
        manager.registerListener(nuevo, sensor, SensorManager.SENSOR_DELAY_GAME)
        this.listener = nuevo
        return true
    }

    /** La pantalla puede girar con la partida abierta: hay que refrescar los ejes. */
    fun refrescarRotacion(context: Context) {
        rotacion = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }

    fun detener() {
        listener?.let { manager?.unregisterListener(it) }
        listener = null
        manager = null
        anterior = null
        ultimoTs = 0L
        calentamiento = 0
    }

    /** Diferencia angular en grados, normalizada a -180..180. */
    private fun grados(radianes: Float): Float {
        var valor = Math.toDegrees(radianes.toDouble()).toFloat()
        while (valor > 180f) valor -= 360f
        while (valor < -180f) valor += 360f
        return valor
    }
}
