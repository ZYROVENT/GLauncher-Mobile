package com.zyrovent.glauncher.launch

import android.content.Context
import android.os.Build
import java.io.File
import java.io.RandomAccessFile

/**
 * Selecciona el wrapper OpenGL que toca para la GPU del dispositivo.
 *
 * gl4es traduce OpenGL fijo (1.2/1.4 de escritorio, el que usa Minecraft con
 * LWJGL 2) a OpenGL ES. No es una adaptación libre: cada GPU tiene sus
 * manías y a lo largo de las pruebas en los equipos de la mesa salieron tres
 * perfiles distintos:
 *
 *  - **default**: perfil de escritorio con bits de profundidad concretos, el
 *    que funciona en Adreno y Mali (A53, portable).
 *  - **powervr**: la Adreno 506 del portátil rechazaba `RGBA8` en some FBOs y
 *    el mundo salía **negro con una esfera de neón**; aquí se pide
 *    `RGBA4/RGB5_A1` y se apagan los FBOs con MSAA, que es lo que arrancó
 *    ese equipo (registro: `Device identified: Adreno (TM) 506`).
 *  - **mali**: perfil conservador para los Mali-T (V83A) y los Mali-G de los
 *    gama media, con `RGB565` y sin `GL_ARB_texture_float`.
 */
object GpuProfiles {

    private const val PREFS = "glauncher_gpu"
    private const val KEY = "profile"

    /** Perfil forzado desde Ajustes; vacío = automático. */
    fun forced(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "") ?: ""

    fun setForced(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, value).apply()
    }

    /** Nombre de perfil y motivo, para el registro. */
    fun resolve(context: Context): Pair<String, String> {
        val forced = forced(context)
        if (forced.isNotBlank()) return forced to "forzado en Ajustes"

        val renderer = rendererName()
        val gpu = (Build.HARDWARE.orEmpty() + " " + Build.BOARD.orEmpty() + " " + socModel()).lowercase()

        val rule = when {
            renderer.contains("adreno", true) && renderer.contains("5", true) ->
                "powervr" to "Adreno 5xx detectada"

            renderer.contains("powervr", true) || renderer.contains("sgx", true) ->
                "powervr" to "GPU PowerVR"

            renderer.contains("mali", true) ||
                renderer.contains("immortalis", true) ||
                gpu.contains("kirin") ||
                gpu.contains("exynos") ||
                gpu.contains("mt67") || gpu.contains("mt68") || gpu.contains("mt69") ||
                gpu.contains("helio") || gpu.contains("dimensity") ||
                gpu.contains("unisoc") || gpu.contains("sprd") ->
                "mali" to "GPU Mali / Immortalis / MediaTek / Exynos"

            renderer.contains("adreno", true) ->
                "adreno" to "GPU Adreno"

            else -> "default" to "perfil genérico"
        }
        return rule
    }

    /**
     * `Build.SOC_MODEL` existe desde Android 12 (API 31). Acceder al campo
     * directamente desde una app con minSdk 24 lanza `NoSuchFieldError` en
     * Android 11 y anteriores (aquí pasaba en un STK-LX3 con Android 10 justo
     * antes de arrancar el JVM). Se consulta por reflexión y solo si la API
     * declara el campo.
     */
    private fun socModel(): String {
        if (Build.VERSION.SDK_INT < 31) return ""
        return runCatching {
            Build::class.java.getField("SOC_MODEL").get(null) as? String
        }.getOrNull().orEmpty()
    }

    /**
     * Renderizador real de OpenGL ES reportado por el sistema (EGL_VENDOR /
     * EGL_RENDERER). Se lee por `dumpsys` porque `GLES20.glGetString` exige un
     * contexto creado.
     */
    private fun rendererName(): String = runCatching {
        val process = ProcessBuilder("dumpsys", "SurfaceFlinger")
            .redirectErrorStream(true)
            .start()
        val text = process.inputStream.bufferedReader().use { it.readText() }
        process.waitFor()
        listOf("GL_RENDERER", "GL_RENDERER=").firstNotNullOfOrNull { key ->
            text.lineSequence()
                .firstOrNull { it.contains(key, ignoreCase = true) }
                ?.substringAfter("=")
                ?.trim()
        } ?: ""
    }.getOrDefault("")

    /** Cabecera ELF de un .so: `EI_CLASS` (2 = 64 bits) y `e_machine` (0xB7 = aarch64). */
    fun elfInfo(file: File): String = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val ident = ByteArray(16)
            raf.readFully(ident)
            if (String(ident, 0, 4) != "ELF") return "no es ELF"
            raf.seek(18)
            val machine = ByteArray(2)
            raf.readFully(machine)
            val arch = (machine[0].toInt() and 0xFF) or ((machine[1].toInt() and 0xFF) shl 8)
            if (arch == 0xB7) "aarch64" else "otra arquitectura (0x${arch.toString(16)})"
        }
    }.getOrDefault(" ilegible")
}