package com.zyrovent.glauncher

import android.app.Application
import android.util.Log

class LauncherApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Los efectos se decodifican una vez, al arrancar, para que el primer
        // toque no tenga que cargar nada (y no se note el retraso).
        runCatching { com.zyrovent.glauncher.util.Sfx.preload(this) }
        // Tema del launcher elegido por el jugador (Bedrock o Material You 3).
        runCatching { com.zyrovent.glauncher.ui.theme.LauncherStyleState.restore(this) }
        // Hay que hacerlo antes de lanzar ningún proceso Java: Android 12+ exige
        // la etiqueta en el byte superior de los punteros y OpenJDK aborta con
        // "Pointer tag ... was truncated" (SIGABRT 134) en cuanto corre la GC.
        runCatching {
            System.loadLibrary("glauncher")
            val disabled = disablePointerTagging()
            Log.i(TAG, "Tagging de punteros desactivado: $disabled")
        }.onFailure {
            Log.e(TAG, "No se pudo cargar la librería nativa", it)
        }

        // Sin esto, un fallo de Java en la app (o en el hilo del juego) se
        // pierde: Android solo lo apunta si hay un manejador que lo escriba.
        installCrashHandler()
        extractBundledComponents()
    }

    /**
     * Guarda cualquier excepción no atrapada en un archivo antes de que el
     * proceso se caiga. El JVM de Minecraft corre DENTRO de este proceso, así
     * que un fallo suyo también pasa por aquí (los fallos nativos, no: esos los
     * cubre la bandera de InProcessLaunch).
     */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val logs = filesDir.resolve("logs").apply { mkdirs() }
                val target = logs.resolve("crash.txt")
                target.appendText(
                    buildString {
                        append("=== ").append(java.text.SimpleDateFormat(
                            "yyyy-MM-dd HH:mm:ss", java.util.Locale.US
                        ).format(java.util.Date())).append(" ===\n")
                        append("Hilo: ").append(thread.name).append('\n')
                        append(android.util.Log.getStackTraceString(error)).append('\n')
                    }
                )
                Log.e(TAG, "Fallo no atrapado en ${thread.name}; guardado en ${target.absolutePath}", error)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun extractBundledComponents() {
        // El stub de LWJGL es el puente GLFW; cacio-androidnw aporta
        // net.java.openjdk.cacio.ctc.ExternalMouseReader, que el stub referencia
        // al arrancar las versiones antiguas (sin él: NoClassDefFoundError → SIGSEGV).
        val components = listOf(
            "lwjgl-glfw-stub.jar",
            "caciocavallo/cacio-androidnw-1.10-SNAPSHOT.jar"
        )
        components.forEach { relative ->
            runCatching {
                val componentsDir = filesDir.resolve("components")
                val target = componentsDir.resolve(relative.substringAfterLast('/'))
                target.parentFile?.mkdirs()
                assets.open("components/$relative").use { input ->
                    if (!target.exists() || target.length() != input.available().toLong()) {
                        target.outputStream().use { output -> input.copyTo(output) }
                        Log.i(TAG, "Componente extraído: ${target.name} (${target.length()} bytes)")
                    }
                }
            }.onFailure {
                Log.e(TAG, "Error al extraer el componente $relative", it)
            }
        }
    }

    private external fun disablePointerTagging(): Boolean

    companion object {
        private const val TAG = "GLauncher"

        /** Contexto global para los almacenes que no reciben uno (playlists, etc.). */
        lateinit var instance: LauncherApp
            private set
    }
}
