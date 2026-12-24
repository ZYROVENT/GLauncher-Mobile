package com.zyrovent.glauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Prepara una imagen elegida en la galería para usarla como banner: la gira si
 * viene con orientación EXIF, la recorta al formato panorámico y la comprime en
 * JPEG para que la subida sea rápida con datos móviles.
 */
object BannerImage {

    /** Ancho máximo del banner subido (el alto se recorta a 3:1). */
    private const val MAX_WIDTH = 1600
    private const val TARGET_RATIO = 3f
    private const val JPEG_QUALITY = 82

    fun compress(context: Context, uri: Uri): ByteArray {
        val original = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: throw IOException("No se pudo leer la imagen.")

        val width = original.width
        val height = original.height
        if (width <= 0 || height <= 0) throw IOException("La imagen está vacía.")

        // Recorte central al formato de banner (3:1) y escalado si es enorme.
        val targetHeight = (width / TARGET_RATIO).toInt().coerceAtLeast(1)
        val cropHeight = minOf(height, targetHeight)
        val top = ((height - cropHeight) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(original, 0, top, width, cropHeight)
        if (cropped !== original) original.recycle()

        val scale = if (cropped.width > MAX_WIDTH) MAX_WIDTH.toFloat() / cropped.width else 1f
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                cropped,
                (cropped.width * scale).toInt().coerceAtLeast(1),
                (cropped.height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== cropped) cropped.recycle() }
        } else {
            cropped
        }

        return ByteArrayOutputStream().use { output ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            scaled.recycle()
            output.toByteArray()
        }
    }
}
