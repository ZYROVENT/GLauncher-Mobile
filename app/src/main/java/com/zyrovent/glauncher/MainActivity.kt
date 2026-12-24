package com.zyrovent.glauncher

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import com.zyrovent.glauncher.launch.HardwareInputManager
import com.zyrovent.glauncher.ui.components.GameSurfaceLayer
import com.zyrovent.glauncher.ui.theme.GLauncherTheme
import com.zyrovent.glauncher.ui.LauncherRoot

/** Pantalla completa sin bordes: el contenido llega hasta debajo de las barras
 *  del sistema y las insets se aplican en Compose, no en la ventana. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Contenido a pantalla completa: las barras no empujan la interfaz.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // Las barras se vuelven transparentes para que el fondo llegue al borde.
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)

        // Modo inmersivo suave: se ocultan las barras y aparecen al deslizar.
        hideSystemBars()

        // Dos capas reales, no Compose una encima de otra:
        //  0) capa del juego (TextureView) — DEBAJO de todo.
        //  1) ComposeView con el launcher, el mando virtual y los menús.
        // Si la textura viviera dentro de Compose, Android la dibujaría por
        // encima del gamepad y en pantalla completa se vería todo negro.
        val raiz = FrameLayout(this)
        val capaJuego = FrameLayout(this).apply {
            isFocusable = false
            isClickable = false
        }
        raiz.addView(
            capaJuego,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        // La WebView de GMusic tampoco puede vivir dentro de Compose: cuando el
        // compositor monta una vista real (AndroidView) encima, el dibujado de
        // toda la interfaz se rompe en este equipo y la pantalla de juego queda
        // negra. Se monta aquí, en su propia capa de 2x2 px, y el audio suena
        // igual porque solo importa que esté viva en la ventana.
        val capaMusica = FrameLayout(this).apply {
            isFocusable = false
            isClickable = false
        }
        runCatching {
            capaMusica.addView(
                com.zyrovent.glauncher.audio.GMusicWeb.crear(this),
                FrameLayout.LayoutParams(2, 2)
            )
        }
        raiz.addView(capaMusica, FrameLayout.LayoutParams(2, 2))

        val contenido = ComposeView(this).apply {
            // Transparente: por los huecos de la interfaz se ve la partida.
            setBackgroundColor(Color.TRANSPARENT)
            setContent {
                GLauncherTheme {
                    LauncherRoot()
                }
            }
        }
        raiz.addView(
            contenido,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        GameSurfaceLayer.contenedor = capaJuego
        // Al montar la textura el Compose se sube al frente: así el gamepad
        // nunca se queda debajo de la partida.
        GameSurfaceLayer.alMontar = { contenido.bringToFront() }
        setContentView(raiz)

        atenderIntent(intent)
        pedirPermisoNotificaciones()
    }

    override fun onResume() {
        super.onResume()
        // Con la UI delante no hace falta notificar las llamadas entrantes.
        com.zyrovent.glauncher.audio.CallManager.marcarVisible(true)
    }

    override fun onDestroy() {
        super.onDestroy()
        // La capa deja de existir con la actividad: la textura no debe quedar
        // apuntando a una vista muerta.
        GameSurfaceLayer.contenedor = null
        GameSurfaceLayer.alMontar = null
    }

    override fun onPause() {
        super.onPause()
        // En segundo plano una llamada entrante sale como notificación.
        com.zyrovent.glauncher.audio.CallManager.marcarVisible(false)
        // Evita que Android congele la WebView de GMusic al apagar la pantalla.
        com.zyrovent.glauncher.audio.GMusicWeb.mantenerActiva()
    }

    override fun onStop() {
        super.onStop()
        // Al minimizar, la WebView sigue sonando: se le devuelven los timers y
        // se le recuerda que el usuario la dejó en reproducción.
        com.zyrovent.glauncher.audio.GMusicWeb.mantenerActiva()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        atenderIntent(intent)
    }

    /** La notificación «Minecraft sigue abierto» llega con un extra: se le dice
     *  al launcher que se ponga en la pantalla de la partida. */
    private fun atenderIntent(intent: android.content.Intent?) {
        if (intent?.getBooleanExtra(com.zyrovent.glauncher.util.GameReturnNotifier.EXTRA_OPEN_GAME, false) != true) return
        intent.removeExtra(com.zyrovent.glauncher.util.GameReturnNotifier.EXTRA_OPEN_GAME)
        com.zyrovent.glauncher.util.GameReturnNotifier.requestOpenGame()
    }

    /** Desde Android 13 las notificaciones necesitan permiso explícito. */
    private fun pedirPermisoNotificaciones() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val permiso = android.Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permiso) == android.content.pm.PackageManager.PERMISSION_GRANTED) return
        requestPermissions(arrayOf(permiso), 91)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (HardwareInputManager.onKeyEvent(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (HardwareInputManager.onGenericMotionEvent(ev)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    private fun hideSystemBars() {
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
