package com.zyrovent.glauncher.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.SparseArray
import android.util.SparseIntArray
import com.zyrovent.glauncher.R

/**
 * Efectos cortos de la interfaz.
 *
 * Antes cada toque creaba un `MediaPlayer`: reservaba un decodificador nuevo,
 * bloqueaba el hilo de UI un instante y liberaba el anterior a mano. Eso se
 * notaba como micro-tirones al escribir rápido o al pulsar varios botones
 * seguidos. Ahora los sonidos se cargan una sola vez en un [SoundPool], se
 * reproducen con volumen propio (los mp3 originales venían a volúmenes muy
 * distintos: `hammer` y `error` tapaban al resto) y pueden solaparse.
 */
object Sfx {

    private var pool: SoundPool? = null
    private val ids = SparseIntArray()          // resId -> soundId del pool
    private val cargando = SparseIntArray()     // resId -> soundId en carga
    private val pendientes = SparseArray<Long>() // resId -> momento del play
    private val ultimo = SparseArray<Long>()    // resId -> último play (anti-metralleta)

    /** Volumen general de los efectos (0..1). */
    @Volatile
    var volume: Float = 0.9f
        set(value) { field = value.coerceIn(0f, 1f) }

    private fun ensure(): SoundPool? {
        pool?.let { return it }
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = SoundPool.Builder()
            .setAudioAttributes(attrs)
            .setMaxStreams(6)
            .build()
        created.setOnLoadCompleteListener { _, sampleId, status ->
            if (status != 0) return@setOnLoadCompleteListener
            // Mueve el id de "cargando" a "listo" y, si alguien lo pidió antes
            // de que terminara de decodificar, suena en ese momento.
            val res = resIdPara(sampleId)
            if (res != 0) {
                cargando.delete(res)
                ids.put(res, sampleId)
                pendientes.get(res, 0L).takeIf { it > 0L }?.let {
                    pendientes.delete(res)
                    disparar(res)
                }
            }
        }
        pool = created
        return created
    }

    private fun resIdPara(sampleId: Int): Int {
        for (i in 0 until cargando.size()) {
            if (cargando.valueAt(i) == sampleId) return cargando.keyAt(i)
        }
        for (i in 0 until ids.size()) {
            if (ids.valueAt(i) == sampleId) return ids.keyAt(i)
        }
        return 0
    }

    /** Deja los efectos listos de antemano (los más usados). */
    fun preload(context: Context) {
        DEFAULT_SOUNDS.forEach { cargar(context, it) }
    }

    private fun cargar(context: Context, resId: Int) {
        val p = ensure() ?: return
        if (ids.get(resId, 0) != 0 || cargando.get(resId, 0) != 0) return
        val sample = runCatching { p.load(context.applicationContext, resId, 1) }.getOrDefault(0)
        if (sample != 0) cargando.put(resId, sample)
    }

    fun play(context: Context, resId: Int) = play(context, resId, rate = 1f)

    /**
     * Reproduce un efecto. [rate] permite variar el tono (0.5 = más grave,
     * 2 = más agudo) para que los toques repetidos no suenen idénticos.
     */
    fun play(context: Context, resId: Int, rate: Float) {
        val ahora = android.os.SystemClock.elapsedRealtime()
        val antes = ultimo.get(resId, 0L)
        // Menos de 40 ms entre el mismo sonido es un rebote de dedo.
        if (ahora - antes < MIN_GAP_MS) return
        ultimo.put(resId, ahora)

        cargar(context, resId)
        if (ids.get(resId, 0) == 0) {
            pendientes.put(resId, ahora)
            return
        }
        disparar(resId, rate)
    }

    private fun disparar(resId: Int, rate: Float = 1f) {
        val p = pool ?: return
        val sample = ids.get(resId, 0)
        if (sample == 0) return
        val gain = volume * ganancia(resId)
        runCatching {
            p.play(
                sample,
                gain,
                gain,
                1,
                0,
                rate.coerceIn(0.5f, 2.0f)
            )
        }
    }

    /** Los mp3 venían con niveles muy dispares; esto los empareja. */
    private fun ganancia(resId: Int): Float = when (resId) {
        R.raw.tap -> 0.55f
        R.raw.toggle -> 0.6f
        R.raw.back -> 0.55f
        R.raw.open -> 0.6f
        R.raw.coin -> 0.6f
        R.raw.success -> 0.7f
        R.raw.accept -> 0.7f
        R.raw.negative -> 0.7f
        R.raw.error -> 0.75f
        R.raw.idiot -> 0.7f
        R.raw.hammer -> 0.7f
        R.raw.rocket -> 0.7f
        else -> 0.65f
    }

    private const val MIN_GAP_MS = 40L

    private val DEFAULT_SOUNDS = intArrayOf(
        R.raw.tap,
        R.raw.toggle,
        R.raw.back,
        R.raw.open,
        R.raw.success,
        R.raw.error
    )
}
