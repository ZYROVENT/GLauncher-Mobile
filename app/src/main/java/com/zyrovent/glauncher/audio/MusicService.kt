package com.zyrovent.glauncher.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.zyrovent.glauncher.MainActivity
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lo que la WebView de GMusic cuenta de sí misma: `playing`, `buffering`,
 * `paused`, `ended`, `blocked` o `error`. Lo escribe el puente JavaScript
 * ([GMusicWebBridge]) y lo lee el ViewModel para pintar el estado real.
 */
object GMusicEngine {

    private val _state = MutableStateFlow("")
    val state: StateFlow<String> = _state.asStateFlow()

    private val _duration = MutableStateFlow(0)
    val duration: StateFlow<Int> = _duration.asStateFlow()

    private val _position = MutableStateFlow(0)
    val position: StateFlow<Int> = _position.asStateFlow()

    fun report(value: String) {
        _state.value = value
    }

    fun reportDuration(durSec: Int) {
        if (durSec > 0) _duration.value = durSec
    }

    fun reportPosition(posSec: Int) {
        _position.value = posSec
    }
}

/**
 * Puente entre la notificación (o los auriculares) y la WebView que suena.
 *
 * La WebView vive en la Activity, pero cuando el launcher queda en segundo plano
 * el servicio sigue en primer plano: ahí es donde [MusicService] necesita poder
 * mandarle pausa o play sin conocer Compose.
 */
object MusicPlaybackBridge {

    /** `play`, `pause` o `stop`; lo pone el motor de audio al montarse. */
    @Volatile
    var onCommand: ((String) -> Unit)? = null

    /** Salto pedido desde la barra de la notificación (segundos). */
    @Volatile
    var onSeek: ((Int) -> Unit)? = null

    /** Volumen actual (0..1), compartido con el reproductor. */
    @Volatile
    var volume: Float = 1f
}

/**
 * Servicio en primer plano que mantiene vivo el proceso mientras GMusic suena.
 *
 * Sin él, Android puede matar el launcher al salir y la WebView se lleva la
 * música. También publica la notificación con carátula y controles, para que se
 * pueda pausar o parar desde fuera sin volver al launcher.
 */
class MusicService : Service() {

    companion object {
        private const val CHANNEL_ID = "gmusic_playback"
        private const val NOTIFICATION_ID = 4210

        const val ACTION_SHOW = "com.zyrovent.glauncher.music.SHOW"
        const val ACTION_CMD_PLAY = "com.zyrovent.glauncher.music.CMD_PLAY"
        const val ACTION_CMD_PAUSE = "com.zyrovent.glauncher.music.CMD_PAUSE"
        const val ACTION_CMD_STOP = "com.zyrovent.glauncher.music.CMD_STOP"
        const val ACTION_CMD_NEXT = "com.zyrovent.glauncher.music.CMD_NEXT"
        const val ACTION_CMD_PREV = "com.zyrovent.glauncher.music.CMD_PREV"
        const val ACTION_CMD_REWIND = "com.zyrovent.glauncher.music.CMD_REWIND"
        const val ACTION_CMD_FORWARD = "com.zyrovent.glauncher.music.CMD_FORWARD"
        const val ACTION_CMD_SEEK = "com.zyrovent.glauncher.music.CMD_SEEK"
        private const val EXTRA_SEEK = "seek_ms"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_SUBTITLE = "subtitle"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_THUMBNAIL = "thumbnail"
        private const val EXTRA_DURATION = "duration"

        /** Muestra o actualiza la notificación con la pista actual. */
        fun show(
            context: Context,
            title: String,
            subtitle: String,
            playing: Boolean,
            thumbnailUrl: String? = null,
            durationSeconds: Int = 0
        ) {
            val intent = Intent(context, MusicService::class.java)
                .setAction(ACTION_SHOW)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_SUBTITLE, subtitle)
                .putExtra(EXTRA_PLAYING, playing)
                .putExtra(EXTRA_THUMBNAIL, thumbnailUrl)
                .putExtra(EXTRA_DURATION, durationSeconds)
            startForeground(context, intent)
        }

        /**
         * Baja la notificación y libera el primer plano. Se usa `stopService` y
         * no un `startForegroundService`: Android 8+ mata la app si se arranca
         * en primer plano y el servicio no llama a `startForeground` en 5 s.
         */
        fun hide(context: Context) {
            runCatching { context.stopService(Intent(context, MusicService::class.java)) }
        }

        private fun startForeground(context: Context, intent: Intent) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    private var session: MediaSession? = null
    private var title: String = "GMusic"
    private var subtitle: String = ""
    private var playing: Boolean = true
    private var currentThumbnailUrl: String? = null
    private var thumbnailBitmap: Bitmap? = null
    private var durationSeconds: Int = 0

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var durationAnunciada: Int = 0

    /** Refresca la posición de la sesión para que la barra de la notificación
     *  avance sincronizada con la canción (y se pueda arrastrar). */
    private val latido = object : Runnable {
        override fun run() {
            if (session == null) return
            val engineDuration = GMusicEngine.duration.value
            if (engineDuration > 0) durationAnunciada = engineDuration
            updateSessionState()
            handler.postDelayed(this, 500)
        }
    }

    private fun lanzarComando(cmd: String) {
        when (cmd) {
            "play" -> playing = true
            "pause" -> playing = false
            "stop" -> playing = false
        }
        MusicPlaybackBridge.onCommand?.invoke(cmd)
        refrescarNotificacion()
    }

    private fun refrescarNotificacion() {
        updateSessionState()
        runCatching {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSession(this, "GMusic").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = lanzarComando("play")
                override fun onPause() = lanzarComando("pause")
                override fun onStop() = lanzarComando("stop")
                override fun onSkipToNext() = lanzarComando("next")
                override fun onSkipToPrevious() = lanzarComando("previous")
                override fun onRewind() = lanzarComando("rewind")
                override fun onFastForward() = lanzarComando("forward")

                override fun onSeekTo(pos: Long) {
                    val seg = (pos / 1000L).toInt().coerceAtLeast(0)
                    MusicPlaybackBridge.onSeek?.invoke(seg)
                    refrescarNotificacion()
                }
            })
            isActive = true
        }
        handler.postDelayed(latido, 1000)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CMD_PLAY -> lanzarComando("play")
            ACTION_CMD_PAUSE -> lanzarComando("pause")
            ACTION_CMD_STOP -> lanzarComando("stop")
            ACTION_CMD_NEXT -> lanzarComando("next")
            ACTION_CMD_PREV -> lanzarComando("previous")
            ACTION_CMD_REWIND -> lanzarComando("rewind")
            ACTION_CMD_FORWARD -> lanzarComando("forward")
            ACTION_CMD_SEEK -> MusicPlaybackBridge.onSeek?.invoke(
                ((intent.getLongExtra(EXTRA_SEEK, 0L)) / 1000L).toInt().coerceAtLeast(0)
            )
        }

        intent?.getStringExtra(EXTRA_TITLE)?.let { title = it }
        intent?.getStringExtra(EXTRA_SUBTITLE)?.let { subtitle = it }
        if (intent?.hasExtra(EXTRA_PLAYING) == true) {
            playing = intent.getBooleanExtra(EXTRA_PLAYING, true)
        }
        if (intent?.hasExtra(EXTRA_DURATION) == true) {
            val d = intent.getIntExtra(EXTRA_DURATION, 0)
            if (d > 0) durationAnunciada = d
        }

        val newThumb = intent?.getStringExtra(EXTRA_THUMBNAIL)
        if (newThumb != null && newThumb != currentThumbnailUrl) {
            currentThumbnailUrl = newThumb
            fetchThumbnail(newThumb)
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        updateLocksAndAudioFocus(playing)
        updateSessionState()
        return START_NOT_STICKY
    }

    private fun updateLocksAndAudioFocus(isPlaying: Boolean) {
        if (isPlaying) {
            // WakeLock parcial: mantiene la CPU activa con la pantalla apagada
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GLauncher:GMusicWakeLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                runCatching { wakeLock?.acquire(10 * 60 * 60 * 1000L) }
            }

            // WifiLock: evita que Android corte el Wi-Fi al apagar la pantalla
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(mode, "GLauncher:GMusicWifiLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (wifiLock?.isHeld == false) {
                runCatching { wifiLock?.acquire() }
            }

            // El foco de audio lo pide el propio reproductor (WebView o
            // ExoPlayer). Si el servicio también lo pidiera, Android se lo
            // quitaría al reproductor al ser la petición más nueva y la música
            // se pausaría sola a los pocos segundos.
        } else {
            releaseLocksAndAudioFocus()
        }
    }

    private fun releaseLocksAndAudioFocus() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun fetchThumbnail(url: String) {
        Thread {
            try {
                val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                conn.doInput = true
                conn.connect()
                val stream = conn.inputStream
                val bitmap = BitmapFactory.decodeStream(stream)
                stream.close()
                if (bitmap != null) {
                    thumbnailBitmap = bitmap
                    updateSessionState()
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(NOTIFICATION_ID, buildNotification())
                }
            } catch (e: Exception) {
                // Ignore failure for cover
            }
        }.start()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseLocksAndAudioFocus()
        stopForeground(true)
        session?.isActive = false
        session?.release()
        session = null
        thumbnailBitmap = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateSessionState() {
        val current = session ?: return
        val estado = when {
            !playing -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_PLAYING
        }
        val posSeg = GMusic.posicionSeg()
        current.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_REWIND or
                        PlaybackState.ACTION_FAST_FORWARD
                )
                .setState(estado, posSeg * 1000L, if (playing) 1f else 0f)
                .build()
        )
        val metaBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
        val dur = if (durationAnunciada > 0) durationAnunciada else durationSeconds
        if (dur > 0) {
            metaBuilder.putLong(MediaMetadata.METADATA_KEY_DURATION, dur * 1000L)
        }
        thumbnailBitmap?.let { bmp ->
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
            metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
        }
        current.setMetadata(metaBuilder.build())
    }

    private fun pendingIntent(action: String): PendingIntent {
        val intent = Intent(this, MusicService::class.java).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getService(this, action.hashCode(), intent, flags)
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        // Iconos propios para cada acción (antes se repetían las flechas).
        val prevAction = Notification.Action.Builder(
            R.drawable.ic_skip_previous,
            "Anterior",
            pendingIntent(ACTION_CMD_PREV)
        ).build()

        val toggleAction = Notification.Action.Builder(
            if (playing) R.drawable.ic_pause else R.drawable.ic_play,
            if (playing) "Pausa" else "Reproducir",
            pendingIntent(if (playing) ACTION_CMD_PAUSE else ACTION_CMD_PLAY)
        ).build()

        val rewindAction = Notification.Action.Builder(
            R.drawable.ic_rewind_10,
            "Retroceder 10 s",
            pendingIntent(ACTION_CMD_REWIND)
        ).build()

        val forwardAction = Notification.Action.Builder(
            R.drawable.ic_forward_10,
            "Avanzar 10 s",
            pendingIntent(ACTION_CMD_FORWARD)
        ).build()

        val nextAction = Notification.Action.Builder(
            R.drawable.ic_skip_next,
            "Siguiente",
            pendingIntent(ACTION_CMD_NEXT)
        ).build()

        val stopAction = Notification.Action.Builder(
            R.drawable.ic_stop,
            "Detener",
            pendingIntent(ACTION_CMD_STOP)
        ).build()

        // Modo sin desplegar (compacto): muestra toggle y parar (o prev/toggle/next según Android)
        // Pedido por el usuario:
        // "su modo sin desplegar con 2 botones de parar y pausar" -> toggle (0) y stop (1)
        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(session?.sessionToken)
            .setShowActionsInCompactView(0, 1)

        val accent = runCatching {
            if (LauncherStyleState.style == LauncherStyle.MATERIAL_YOU) {
                android.graphics.Color.parseColor("#CFBCFF")
            } else {
                android.graphics.Color.parseColor("#57A64A")
            }
        }.getOrDefault(android.graphics.Color.WHITE)

        builder
            .setContentTitle(title)
            .setContentText(subtitle.ifBlank { "GMusic" })
            .setSmallIcon(R.drawable.ic_music)
            .setContentIntent(openApp)
            .setOngoing(playing)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setColor(accent)
            .setStyle(mediaStyle)
            // Botón 0: Play/Pausa
            .addAction(toggleAction)
            // Botón 1: Detener
            .addAction(stopAction)
            // Botón 2: Anterior (visible al desplegar)
            .addAction(prevAction)
            // Botón 3: Siguiente (visible al desplegar)
            .addAction(nextAction)
            // Botón 4 y 5: saltos de 10 s
            .addAction(rewindAction)
            .addAction(forwardAction)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }

        thumbnailBitmap?.let { bmp ->
            builder.setLargeIcon(bmp)
        }

        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GMusic",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Controles del reproductor mientras suena en segundo plano"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }
}
