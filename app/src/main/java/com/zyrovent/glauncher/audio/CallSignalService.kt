package com.zyrovent.glauncher.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.zyrovent.glauncher.R

/**
 * Servicio ligero que mantiene vivo el sondeo de llamadas mientras GLauncher
 * está en segundo plano: sin él Android congela el proceso y la llamada entrante
 * no llega. La notificación es de baja prioridad y no molesta.
 */
class CallSignalService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(ID, notificacion())
        return START_NOT_STICKY
    }

    private fun notificacion(): Notification {
        val gestor = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            gestor.createNotificationChannel(
                NotificationChannel(
                    CANAL,
                    "GChat en espera",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene las llamadas del GChat activas en segundo plano"
                    setShowBadge(false)
                }
            )
        }
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("GChat en espera")
            .setContentText("Puedes recibir llamadas de tus amigos")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CANAL = "gchat_segundo_plano"
        private const val ID = 4712

        fun arrancar(contexto: Context) {
            runCatching {
                val intent = Intent(contexto, CallSignalService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    contexto.startForegroundService(intent)
                } else {
                    contexto.startService(intent)
                }
            }
        }

        fun parar(contexto: Context) {
            runCatching { contexto.stopService(Intent(contexto, CallSignalService::class.java)) }
        }
    }
}
