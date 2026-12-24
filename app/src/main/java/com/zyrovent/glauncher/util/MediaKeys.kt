package com.zyrovent.glauncher.util

import android.content.Context
import android.media.AudioManager
import com.zyrovent.glauncher.LauncherApp

/**
 * Botones de volumen dentro de la partida.
 *
 * Las teclas VOL± no las entiende GLFW (el juego no las recibe por el puente de
 * teclado), así que en vez de mandarlas al juego se ajusta el volumen multimedia
 * del teléfono con [AudioManager]. El icono del sistema aparece solo, igual que
 * con los botones físicos, y funciona con Minecraft abierto.
 */
object MediaKeys {

    fun esMedia(code: Int): Boolean =
        code == com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_UP ||
            code == com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_DOWN

    fun nombre(code: Int): String = when (code) {
        com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_UP -> "VOLUMEN +"
        com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_DOWN -> "VOLUMEN -"
        else -> "SISTEMA $code"
    }

    /** Sube o baja un paso de volumen multimedia. Devuelve si se pudo. */
    fun pulsar(code: Int): Boolean {
        val context: Context = runCatching { LauncherApp.instance }.getOrNull() ?: return false
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val direccion = when (code) {
            com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_UP -> AudioManager.ADJUST_RAISE
            com.zyrovent.glauncher.data.VirtualButton.MEDIA_VOL_DOWN -> AudioManager.ADJUST_LOWER
            else -> return false
        }
        return runCatching {
            audio.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direccion,
                AudioManager.FLAG_SHOW_UI or AudioManager.FLAG_PLAY_SOUND
            )
            true
        }.getOrDefault(false)
    }
}
