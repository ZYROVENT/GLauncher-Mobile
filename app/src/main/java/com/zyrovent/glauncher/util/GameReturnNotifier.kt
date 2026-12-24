package com.zyrovent.glauncher.util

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
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Aviso de «Minecraft sigue abierto». Si el jugador se sale del launcher (la
 * flechita de atrás, el botón de inicio o cambiando a otra app) y la partida
 * sigue viva, queda una notificación en la barra: al tocarla se vuelve directo
 * al juego en vez de tener que buscar la app y acordarse de dónde estaba.
 */
object GameReturnNotifier {

    /** Extra que manda la notificación para que el launcher abra la partida. */
    const val EXTRA_OPEN_GAME = "abrir_juego"

    private const val CHANNEL_ID = "glauncher_juego"
    private const val NOTIFICATION_ID = 4701

    /** Cada toque en la notificación suma uno: el launcher escucha y navega. */
    val requests = MutableStateFlow(0)

    fun requestOpenGame() {
        requests.value = requests.value + 1
    }

    fun show(context: Context) {
        runCatching {
            crearCanal(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_OPEN_GAME, true)
            }
            val abrir = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            )
            val notificacion = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_gamepad)
                .setContentTitle("Minecraft sigue abierto")
                .setContentText("Toca para volver a la partida")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(abrir)
                .addAction(0, "VOLVER AL JUEGO", abrir)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notificacion)
        }
    }

    fun hide(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val canal = NotificationChannel(
            CHANNEL_ID,
            "Partida en curso",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Aviso para volver a Minecraft cuando sales del launcher"
            setShowBadge(false)
        }
        manager.createNotificationChannel(canal)
    }
}
