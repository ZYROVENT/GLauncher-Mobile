package com.zyrovent.glauncher.data

import org.json.JSONObject

/**
 * Cartero de las llamadas: por aquí pasan las ofertas, respuestas y candidatos
 * ICE entre dos amigos. El audio no toca el servidor, va P2P con WebRTC.
 *
 * El backend tiene dos endpoints (`/api/calls/signal` y `/api/calls/pending`)
 * con cola de un minuto por usuario y aviso por Pusher cuando está activo.
 */
object CallSignaling {

    private const val BASE = "https://glauncher-api.onrender.com"

    /** Tipos de mensaje que entiende la otra punta. */
    enum class Kind(val valor: String) {
        OFFER("offer"),
        ANSWER("answer"),
        ICE("ice"),
        HANGUP("hangup")
    }

    data class Signal(
        val id: String,
        val from: String,
        val username: String,
        val kind: String,
        val payload: String?,
        val at: Long
    )

    /** Manda una señal a un amigo. Bloqueante: llamar desde IO. */
    fun send(token: String, to: String, kind: Kind, payload: String? = null) {
        val cuerpo = JSONObject()
            .put("to", to)
            .put("type", kind.valor)
            .put("payload", payload)
            .toString()
        Tls.postJson("$BASE/api/calls/signal", cuerpo, token = token)
    }

    /** Recoge y vacía las señales pendientes del usuario. Bloqueante. */
    fun pending(token: String): List<Signal> {
        val root = JSONObject(Tls.read("$BASE/api/calls/pending", token = token))
        val array = root.optJSONArray("signals") ?: return emptyList()
        val lista = ArrayList<Signal>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            lista.add(
                Signal(
                    id = item.optString("id"),
                    from = item.optString("from"),
                    username = item.optString("username"),
                    kind = item.optString("type"),
                    payload = if (item.isNull("payload")) null else item.optString("payload"),
                    at = item.optLong("at")
                )
            )
        }
        return lista
    }
}
