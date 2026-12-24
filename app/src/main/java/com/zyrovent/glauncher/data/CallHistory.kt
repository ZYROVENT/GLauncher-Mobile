package com.zyrovent.glauncher.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Una llamada del historial del GChat. */
data class EntradaLlamada(
    val peerId: String = "",
    val peerName: String = "",
    /** true si la hicimos nosotros. */
    val saliente: Boolean = true,
    /** true si era entrante y no se llegó a contestar. */
    val perdida: Boolean = false,
    /** Momento en el que se inició, en milisegundos. */
    val inicio: Long = 0L,
    val duracionSeg: Long = 0L
) {
    val conectada: Boolean get() = duracionSeg > 0L || (!perdida && !saliente)
}

/**
 * Historial de llamadas local (últimas 60). Se guarda en disco para que esté
 * disponible sin conexión y no depende del backend.
 */
object CallHistory {

    private const val PREFS = "glauncher_llamadas"
    private const val CLAVE = "historial"

    private var prefs: SharedPreferences? = null
    private val _entradas = MutableStateFlow<List<EntradaLlamada>>(emptyList())
    val entradas: StateFlow<List<EntradaLlamada>> = _entradas.asStateFlow()

    fun attach(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _entradas.value = leer()
    }

    /** Añade una llamada al principio del historial. */
    fun registrar(entrada: EntradaLlamada) {
        val lista = (listOf(entrada) + _entradas.value).take(60)
        _entradas.value = lista
        runCatching { prefs?.edit()?.putString(CLAVE, aJson(lista).toString())?.apply() }
    }

    fun borrar() {
        _entradas.value = emptyList()
        runCatching { prefs?.edit()?.remove(CLAVE)?.apply() }
    }

    private fun aJson(lista: List<EntradaLlamada>) = JSONArray().apply {
        lista.forEach { e ->
            put(
                JSONObject()
                    .put("id", e.peerId)
                    .put("nombre", e.peerName)
                    .put("saliente", e.saliente)
                    .put("perdida", e.perdida)
                    .put("inicio", e.inicio)
                    .put("duracion", e.duracionSeg)
            )
        }
    }

    private fun leer(): List<EntradaLlamada> = runCatching {
        val texto = prefs?.getString(CLAVE, null) ?: return emptyList()
        val array = JSONArray(texto)
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            EntradaLlamada(
                peerId = o.optString("id"),
                peerName = o.optString("nombre"),
                saliente = o.optBoolean("saliente", true),
                perdida = o.optBoolean("perdida", false),
                inicio = o.optLong("inicio"),
                duracionSeg = o.optLong("duracion")
            )
        }
    }.getOrDefault(emptyList())
}
