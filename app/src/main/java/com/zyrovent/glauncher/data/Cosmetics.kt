package com.zyrovent.glauncher.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** Cosmético del catálogo de GLauncher (burbuja, etiqueta o insignia). */
data class CosmeticItem(
    val itemId: String,
    val name: String,
    val type: String,
    val price: Int = 0,
    val icon: String = "",
    val description: String = "",
    val cssCode: String = ""
) {
    /**
     * Primer color `#RRGGBB` de su CSS, en ARGB para Compose. El catálogo del
     * servidor guarda el estilo completo; aquí solo se usa el color principal.
     */
    val colorArgb: Int?
        get() = Regex("#([0-9a-fA-F]{6})")
            .find(cssCode)
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull(16)
            ?.let { (0xFF000000L or it).toInt() }

    /** Nombre legible del tipo, igual que la etiqueta de la tienda de PC. */
    val typeLabel: String
        get() = when (type) {
            "banner" -> "Banner"
            "bubble" -> "Burbuja"
            "nametag" -> "Etiqueta"
            "badge" -> "Insignia"
            "skin" -> "Skin"
            "sticker" -> "Sticker"
            else -> type.replaceFirstChar { it.uppercase() }
        }

    companion object {
        /** Tipos del catálogo en el orden en que se muestran en la tienda. */
        val TYPE_ORDER = listOf("banner", "bubble", "nametag", "badge", "skin")
    }
}

/**
 * Cliente de cosméticos de `glauncher-api`: catálogo de la tienda e inventario
 * del jugador. El perfil (`/api/user_info`) ya trae `equipped_cosmetics`, así
 * que el GChat puede pintar la burbuja equipada sin pedir nada más.
 */
object CosmeticsApi {

    private const val BASE = "https://glauncher-api.onrender.com"

    /** Catálogo activo de la tienda. */
    fun catalog(token: String): List<CosmeticItem> =
        parseItems(JSONArray(Tls.read("$BASE/api/shop/cosmetics", token = token)))

    /** Inventario del jugador y qué tiene equipado por tipo. */
    fun mine(token: String): Pair<List<CosmeticItem>, Map<String, String>> {
        val root = JSONObject(Tls.read("$BASE/api/cosmetics/me", token = token))
        val items = parseItems(root.optJSONArray("items") ?: JSONArray())
        val equipped = HashMap<String, String>()
        val map = root.optJSONObject("equipped")
        if (map != null) {
            val keys = map.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = map.optString(key)
                if (value.isNotBlank()) equipped[key] = value
            }
        }
        return items to equipped
    }

    /** Compra un cosmético del catálogo con los GCoins de la cuenta. */
    fun purchase(token: String, itemId: String): String {
        val body = JSONObject().put("item_id", itemId)
        val response = JSONObject(
            Tls.postJson("$BASE/api/shop/purchase", body.toString(), token = token)
        )
        if (!response.optBoolean("success", false)) {
            throw IOException(response.optString("message", "No se pudo completar la compra."))
        }
        return response.optString("message").ifBlank { "Compra completada." }
    }

    /** Equipa un cosmético; [itemId] nulo lo quita. */
    fun equip(token: String, type: String, itemId: String?): String {
        val body = JSONObject()
            .put("type", type)
            .put("item_id", itemId ?: JSONObject.NULL)
        val response = runCatching {
            JSONObject(Tls.postJson("$BASE/api/cosmetics/equip", body.toString(), token = token))
        }.getOrNull()
        return response?.optString("message").orEmpty().ifBlank {
            if (itemId == null) "Cosmético quitado." else "Cosmético equipado."
        }
    }

    private fun parseItems(array: JSONArray): List<CosmeticItem> {
        val items = ArrayList<CosmeticItem>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.textOrNull("item_id") ?: continue
            items.add(
                CosmeticItem(
                    itemId = id,
                    name = item.textOr("name", id),
                    type = item.textOr("type", "bubble"),
                    price = item.optInt("price"),
                    icon = item.textOr("icon", ""),
                    description = item.textOr("description", ""),
                    cssCode = item.textOr("css_code", "")
                )
            )
        }
        return items
    }
}
