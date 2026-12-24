package com.zyrovent.glauncher.launch

import android.util.Log
import com.zyrovent.glauncher.data.GamePaths
import com.zyrovent.glauncher.data.LauncherSettings
import java.io.File

/** Arranca el proceso Java del cliente y prepara el entorno que necesita un JVM en
 *  Android: HOME, TMPDIR, directorio de trabajo de la instancia y, sobre todo,
 *  LD_LIBRARY_PATH (bionic ignora el RPATH del binario, así que las librerías del
 *  runtime se declaran aquí). */
class GameProcess(
    private val paths: GamePaths,
    /** libtagoff.so: se precarga en el JVM para apagar el tagging de punteros. */
    val preloadLib: String? = null
) {

    /** Variables de entorno comunes para la prueba del motor y el juego. */
    fun environment(
        major: Int,
        performanceMode: String = LauncherSettings.MODE_AUTO
    ): Map<String, String> {
        // Las carpetas salen del runtime instalado (las que de verdad tienen .so).
        val runtimeLibs = RuntimeLayout.libDirs(paths.runtimeDir(major))
            .map { it.absolutePath }

        val inherited = System.getenv("LD_LIBRARY_PATH")
        val appLibs = listOf(paths.appLibDir.absolutePath)
        val libraryPath = (appLibs + runtimeLibs + listOfNotNull(inherited)).joinToString(":")

        val preload = preloadLib?.takeIf { File(it).exists() }
        val inheritedPreload = System.getenv("LD_PRELOAD")
        val preloadPath = listOfNotNull(preload, inheritedPreload?.takeIf { it.isNotBlank() })
            .joinToString(":")

        // OJO: aquí había banderas de gl4es (LIBGL_SHRINK / LIBGL_BATCH) por
        // perfil de GPU. Se quitaron porque LIBGL_SHRINK hace que gl4es
        // reescale texturas grandes y su ruta de conversión de píxeles peta con
        // un puntero nulo al recargar los recursos del mundo: SIGSEGV en
        // libgl4es_114.so justo en «Reloading ResourceManager: Default».
        // El rendimiento se baja, aparte, reduciendo la resolución de render.
        val (gpuProfile, _) = GpuProfiles.resolve(paths.appContext)
        Log.i("GLauncher", "Perfil GPU detectado: $gpuProfile")

        return buildMap {
            put("LD_LIBRARY_PATH", libraryPath)
            if (preloadPath.isNotEmpty()) put("LD_PRELOAD", preloadPath)
            put("HOME", paths.gameRoot.absolutePath)
            put("TMPDIR", paths.gameRoot.resolve("tmp").apply { mkdirs() }.absolutePath)
            put("LIBGL_ES", "2")
            put("LIBGL_UPLOAD", "1")
            // gl4es: el upload inmediato evita reenviar buffers cada frame y el
            // "nobanner" quita el volcado de información en cada arranque.
            put("LIBGL_NOBANNER", "1")
            // Aritmética rápida en los shaders que gl4es genera al convertir el
            // pipeline fijo: en la Mali-G51 el cálculo de luz por vértice es de
            // lo más caro del fotograma y con esto baja bastante. Solo cambia
            // la precisión (imperceptible en una pantalla de 6"), no el resultado.
            put("LIBGL_FASTMATH", "1")
            // OJO: aquí estaban LIBGL_SKIPTEXCOPIES, LIBGL_FBONOALPHA,
            // LIBGL_NOERROR, LIBGL_NOTEST, LIBGL_SILENTSTUB y LIBGL_NOHIGHP.
            // Con ellas el cliente arrancaba, sonaba y no dibujaba NADA (pantalla
            // negra con los controles encima): el búfer de gl4es no llegaba a la
            // Textura. Se retiran todas y de una en una se volverán a probar.
            put("MESA_GL_VERSION_OVERRIDE", "4.0")
            // El puente EGL de Pojav lee estas variables: sin POJAV_RENDERER coge
            // la rama GL4ES y con POJAV_NATIVEDIR localiza sus .so.
            put("POJAV_RENDERER", "opengles")
            put("POJAV_NATIVEDIR", paths.appLibDir.absolutePath)
            put("FORCE_VSYNC", "false")

            // Ajustes seguros específicos por perfil de GPU (sin banderas que rompen TextureView)
            when (gpuProfile) {
                "mali" -> {
                    put("LIBGL_VBO", "1")
                    put("LIBGL_NOINTOVLHACK", "1")
                    put(
                        "LIBGL_MIPMAP",
                        if (performanceMode == LauncherSettings.MODE_ULTRA || performanceMode == LauncherSettings.MODE_TURBO) "0" else "1"
                    )
                }
                "powervr" -> {
                    put("LIBGL_NPOT", "1")
                    put("LIBGL_AVOID16BITS", "0")
                }
                "adreno" -> {
                    put("LIBGL_ES", "3")
                    put("LIBGL_VBO", "1")
                }
            }
        }
    }

    fun start(command: List<String>, instanceDir: File, major: Int): Process {
        require(command.isNotEmpty()) { "La orden de arranque está vacía" }
        instanceDir.mkdirs()
        val builder = ProcessBuilder(command)
            .directory(instanceDir)
            .redirectErrorStream(true)

        environment(major).forEach { (key, value) -> builder.environment()[key] = value }
        return builder.start()
    }
}
