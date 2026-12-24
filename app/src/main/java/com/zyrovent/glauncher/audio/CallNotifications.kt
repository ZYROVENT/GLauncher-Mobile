package com.zyrovent.glauncher.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zyrovent.glauncher.MainActivity
import com.zyrovent.glauncher.R

/**
 * Notificación de llamada entrante para cuando GLauncher está en segundo plano.
 * Sale como llamada (pantalla completa si el sistema lo permite) y, al tocarla,
 * abre el launcher con la pantalla de llamada.
 */
object CallNotifications {

    private const val CANAL = "llamadas_gchat"
    private const val ID = 4711

    /** Acciones que se pueden pulsar desde la notificación. */
    const val ACCION_ACEPTAR = "com.zyrovent.glauncher.llamada.ACEPTAR"
    const val ACCION_RECHAZAR = "com.zyrovent.glauncher.llamada.RECHAZAR"

    /** PendingIntent de una acción de la notificación. */
    fun accion(contexto: Context, accion: String): PendingIntent = PendingIntent.getBroadcast(
        contexto,
        accion.hashCode(),
        Intent(contexto, CallActionReceiver::class.java).setAction(accion),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun mostrar(contexto: Context, nombre: String) {
        runCatching {
            val gestor = contexto.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                gestor.createNotificationChannel(
                    NotificationChannel(
                        CANAL,
                        "Llamadas del GChat",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Llamadas de voz entrantes del GChat"
                        enableVibration(true)
                        setSound(null, null)
                    }
                )
            }
            val abrir = PendingIntent.getActivity(
                contexto,
                0,
                Intent(contexto, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notificacion = NotificationCompat.Builder(contexto, CANAL)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Llamada de ${nombre.ifBlank { "un amigo" }}")
                .setContentText("Te está llamando por GChat")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(abrir)
                .setFullScreenIntent(abrir, true)
                // Responder sin salir de lo que estés haciendo.
                .addAction(R.drawable.ic_play, "ACEPTAR", accion(contexto, ACCION_ACEPTAR))
                .addAction(R.drawable.ic_stop, "RECHAZAR", accion(contexto, ACCION_RECHAZAR))
                // Si se descarta la notificación, se rechaza la llamada.
                .setDeleteIntent(accion(contexto, ACCION_RECHAZAR))
                .build()
            NotificationManagerCompat.from(contexto).notify(ID, notificacion)
        }
    }

    fun ocultar(contexto: Context) {
        runCatching { NotificationManagerCompat.from(contexto).cancel(ID) }
    }
}
