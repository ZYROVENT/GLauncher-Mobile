package com.zyrovent.glauncher.data

import com.zyrovent.glauncher.LauncherApp
import org.json.JSONArray
import org.json.JSONObject

/** Creación publicada por el usuario desde la Tienda. */
data class StoredShopItem(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val price: Int,
    val description: String,
    val version: String,
    val primaryColor: Int,
    val secondaryColor: Int,
    val gssScript: String,
    /** Layout de controles (HUD) codificado con [VirtualButtonCodec]. */
    val hudLayout: String = ""
)

/**
 * Guarda en SharedPreferences las creaciones que el jugador publica en la
 * Tienda, para que no desaparezcan al cerrar el launcher.
 */
object ShopStore {

    private const val PREFS = "glauncher_shop"
    private const val KEY = "items"

    private fun prefs() = LauncherApp.instance.getSharedPreferences(PREFS, 0)

    fun load(): List<StoredShopItem> {
        val raw = prefs().getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        StoredShopItem(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            author = o.optString("author"),
                            category = o.optString("category", "Temas .GSS"),
                            price = o.optInt("price"),
                            description = o.optString("description"),
                            version = o.optString("version", "1.0"),
                            primaryColor = o.optInt("primary", 0xFF5BC236.toInt()),
                            secondaryColor = o.optInt("secondary", 0xFF7FE05A.toInt()),
                            gssScript = o.optString("gss"),
                            hudLayout = o.optString("hud")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(items: List<StoredShopItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("author", item.author)
                    .put("category", item.category)
                    .put("price", item.price)
                    .put("description", item.description)
                    .put("version", item.version)
                    .put("primary", item.primaryColor)
                    .put("secondary", item.secondaryColor)
                    .put("gss", item.gssScript)
                    .put("hud", item.hudLayout)
            )
        }
        prefs().edit().putString(KEY, array.toString()).apply()
    }
}
