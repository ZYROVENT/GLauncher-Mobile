package com.zyrovent.glauncher.data

import com.zyrovent.glauncher.BuildConfig
import java.io.IOException

/**
 * Subida directa de banners al bucket público `banners` de Supabase.
 *
 * El endpoint del backend (`/api/user/update_profile` con `banner_file`) está
 * devolviendo 500, así que la app sube la imagen con la clave anon, que el
 * bucket ya permite, y guarda la URL pública en el banner de la cuenta local.
 * El bucket es público: la URL resultante se puede abrir desde cualquier PC.
 */
object SupabaseStorage {

    private fun base(): String = BuildConfig.SUPABASE_URL.trimEnd('/')

    val configured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON.isNotBlank()

    /** Sube un JPEG y devuelve su URL pública. */
    fun uploadBanner(jpeg: ByteArray, path: String, contentType: String = "image/jpeg"): String {
        if (!configured) throw IOException("Supabase no está configurado.")
        val safePath = path.trim().trimStart('/').ifBlank {
            throw IOException("Nombre de archivo vacío.")
        }
        val url = "${base()}/storage/v1/object/banners/$safePath"
        val connection = Tls.open(url, timeoutMs = 60_000)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_ANON)
            connection.setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON}")
            connection.setRequestProperty("Content-Type", contentType)
            connection.setRequestProperty("x-upsert", "true")
            connection.setFixedLengthStreamingMode(jpeg.size)
            connection.outputStream.use { it.write(jpeg) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = runCatching {
                    connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                throw IOException(
                    when (code) {
                        401, 403 -> "Sin permiso para subir el banner."
                        413 -> "La imagen es demasiado grande."
                        else -> "No se pudo subir el banner (HTTP $code). ${detail.take(140)}"
                    }
                )
            }
            // El bucket es público: esta es la URL que entiende el resto de la app.
            return "${base()}/storage/v1/object/public/banners/$safePath"
        } finally {
            connection.disconnect()
        }
    }
}
