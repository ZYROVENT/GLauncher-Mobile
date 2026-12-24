package com.zyrovent.glauncher.audio

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.zyrovent.glauncher.MainActivity

/**
 * Recoge los botones ACEPTAR / RECHAZAR de la notificación de llamada.
 *
 * Aceptar necesita micrófono: si el permiso no está dado, se abre la app para
 * pedirlo en vez de aceptar una llamada sin voz.
 */
class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val accion = intent.action ?: return
        Log.i("GLauncher-Llamadas", "Acción de notificación: $accion")

        when (accion) {
            CallNotifications.ACCION_ACEPTAR -> {
                val tieneMicro = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

                if (tieneMicro) {
                    CallManager.aceptar()
                }
                // En ambos casos se trae la app delante: para ver la llamada o
                // para conceder el micrófono.
                runCatching {
                    context.startActivity(
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                }
            }

            CallNotifications.ACCION_RECHAZAR -> CallManager.rechazar()
        }

        CallNotifications.ocultar(context)
    }
}
