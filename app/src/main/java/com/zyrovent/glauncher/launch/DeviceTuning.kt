package com.zyrovent.glauncher.launch

import android.content.Context
import com.zyrovent.glauncher.data.MemoryBudget
import com.zyrovent.glauncher.data.LauncherSettings

/**
 * Ajustes de la máquina virtual calculados desde el hardware real.
 *
 * Los argumentos por defecto de HotSpot no están pensados para un celular: abre
 * varios hilos de JIT y de GC aunque solo haya núcleos lentos, y deja el recolector
 * ocupando CPU que Minecraft necesita para renderizar. Aquí se limita todo eso
 * según los núcleos, la RAM y cuántos mods carga la instancia.
 *
 * Regla de oro: solo se usan banderas que existen en Java 8 **y** en 17/21/25,
 * porque una bandera desconocida aborta el arranque de la VM entera. Las que
 * solo valen en las versiones nuevas se filtran por [javaMajor].
 */
object DeviceTuning {

    enum class Tier { LOW, MID, HIGH }

    data class Profile(
        val cores: Int,
        val totalRamMb: Int,
        val heapMb: Int,
        val tier: Tier,
        val gcThreads: Int,
        val mods: Int
    ) {
        val lowEnd: Boolean get() = tier == Tier.LOW
        val highEnd: Boolean get() = tier == Tier.HIGH
        val modded: Boolean get() = mods > 0
    }

    /** Un mod pesado tipo Fabric con 75 mods ronda los 2500 MB de heap. */
    fun profile(context: Context, heapMb: Int = 0, mods: Int = 0): Profile {
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val totalRam = MemoryBudget.totalMb(context)
        val heap = if (heapMb > 0) heapMb else MemoryBudget.safeMaxMb(context)
        // La GPU no se puede medir sin crear un contexto, así que el corte se hace
        // con núcleos + RAM: los Kirin 710 / Snapdragon 6xx tienen 8 núcleos pero
        // son gama baja real para Java + OpenGL traducido.
        val tier = when {
            totalRam >= 6144 && cores >= 8 -> Tier.HIGH
            totalRam >= 4096 && cores >= 6 -> Tier.MID
            cores >= 8 && totalRam >= 3584 -> Tier.MID
            else -> Tier.LOW
        }
        // Mitad de los núcleos: deja CPU libre para el hilo de render y el de audio.
        val gcThreads = (cores / 2).coerceIn(2, 4)
        return Profile(cores, totalRam, heap, tier, gcThreads, mods)
    }

    /**
     * Bandera de la VM para Minecraft. Se añaden después de `-Xmx`, antes de los
     * argumentos personalizados del usuario, para que él pueda sobrescribirlas.
     */
    fun recommendedArgs(
        context: Context,
        ramMb: Int,
        javaMajor: Int = 17,
        mods: Int = 0,
        performanceMode: String = LauncherSettings.MODE_AUTO
    ): List<String> {
        val profile = profile(context, ramMb, mods)
        val args = mutableListOf<String>()

        // Heap inicial bajo: reservar todo de golpe dispara el asesino de Android.
        args += "-Xms${(ramMb / 4).coerceIn(128, 384)}M"
        // La pila por hilo se pide explícita y corta: Minecraft con mods abre
        // decenas de hilos y con la pila por defecto (1 MB) cada uno cuesta 1 MB
        // de RAM nativa que no sale del heap.
        args += "-Xss1m"
        // Metaspace: cada mod registra cientos de clases. Sin tope, en un celular
        // se come la memoria nativa y el sistema mata el proceso.
        args += "-XX:MaxMetaspaceSize=${metaspaceMb(profile)}m"
        // El código compilado de Minecraft no necesita la caché enorme por defecto.
        val codeCacheMb = when (performanceMode) {
            LauncherSettings.MODE_ULTRA -> 48
            LauncherSettings.MODE_TURBO -> 64
            LauncherSettings.MODE_QUALITY -> 128
            else -> if (profile.lowEnd) 64 else 96
        }
        args += "-XX:ReservedCodeCacheSize=${codeCacheMb}m"
        // Sin AWT: el cliente no lo necesita y ahorra hilos.
        args += "-Djava.awt.headless=true"
        // Los contadores de rendimiento de HotSpot escriben en memoria compartida
        // cada poco; en Android eso es E/S y bloqueos de GC gratuitos.
        args += "-XX:+PerfDisableSharedMem"
        // Evita que Minecraft o mods disparen System.gc() en mitad de la partida
        // provocando congelamientos de 0.5-2 segundos.
        args += "-XX:+DisableExplicitGC"
        // Necesario para los ajustes avanzados de G1/JIT en Java 8, 17, 21 y 25.
        args += "-XX:+UnlockExperimentalVMOptions"
        // Optimiza concatenaciones de texto (chat, NBT, logs).
        args += "-XX:+OptimizeStringConcat"
        // Libera referencias blandas más rápido para mantener el heap ligero en móvil.
        val softRefMs = when (performanceMode) {
            LauncherSettings.MODE_ULTRA -> 25
            LauncherSettings.MODE_TURBO -> 50
            LauncherSettings.MODE_QUALITY -> 200
            else -> if (profile.lowEnd) 50 else 100
        }
        args += "-XX:SoftRefLRUPolicyMSPerMB=$softRefMs"
        // Si el juego se queda sin heap, mejor que termine con un código claro
        // que quedarse congelado en un bucle de recolección.
        args += "-XX:+ExitOnOutOfMemoryError"
        // LWJGL: sin comprobaciones por llamada sale un poco más barato el render;
        // el stub de GLFW de Android ya ignora los errores recuperables.
        args += "-Dorg.lwjgl.util.NoChecks=true"
        args += "-Dorg.lwjgl.util.Debug=false"
        // Java 24+ (JEP 471 / JEP 472): LWJGL sigue tocando memoria con
        // sun.misc.Unsafe y carga sus .so por la vía «restringida». Sin esto el
        // motor suelta avisos en cada arranque y pierde tiempo en cada llamada
        // nativa; con las banderas va limpio. Solo existen desde el 24.
        if (javaMajor >= 24) {
            args += "--sun-misc-unsafe-memory-access=allow"
            args += "--enable-native-access=ALL-UNNAMED"
        }

        val regionMb = if (ramMb >= 4096) 8 else 4
        val concThreads = (profile.gcThreads / 2).coerceAtLeast(1)

        fun addG1MobileFlags(
            pauseMs: Int,
            newMin: Int,
            newMax: Int,
            ihop: Int,
            dedupStrings: Boolean
        ) {
            args += "-XX:+UseG1GC"
            args += "-XX:+ParallelRefProcEnabled"
            args += "-XX:MaxGCPauseMillis=$pauseMs"
            args += "-XX:G1HeapRegionSize=${regionMb}m"
            args += "-XX:G1NewSizePercent=$newMin"
            args += "-XX:G1MaxNewSizePercent=$newMax"
            args += "-XX:G1ReservePercent=15"
            args += "-XX:G1HeapWastePercent=5"
            args += "-XX:G1MixedGCCountTarget=4"
            args += "-XX:InitiatingHeapOccupancyPercent=$ihop"
            args += "-XX:SurvivorRatio=32"
            args += "-XX:MaxTenuringThreshold=1"
            args += "-XX:ParallelGCThreads=${profile.gcThreads}"
            args += "-XX:ConcGCThreads=$concThreads"
            // Deduplicación de strings: solo compatible con G1GC (ahorra heap con mods).
            if (dedupStrings) args += "-XX:+UseStringDeduplication"
        }

        when {
            // Modo EXTREMO: SerialGC + compilador C1 (arranque rápido, mínimos picos de CPU/RAM).
            performanceMode == LauncherSettings.MODE_ULTRA -> {
                args += "-XX:+UseSerialGC"
                // C1-only: CICompilerCount=1 es seguro únicamente con TieredStopAtLevel=1.
                args += "-XX:TieredStopAtLevel=1"
                args += "-XX:CICompilerCount=1"
            }
            // Modo TURBO: GC móvil tipo Aikar con pausas ultra cortas + C2 completo para máximos FPS.
            performanceMode == LauncherSettings.MODE_TURBO -> {
                if (profile.lowEnd || ramMb < 1536) {
                    args += "-XX:+UseSerialGC"
                } else {
                    addG1MobileFlags(
                        pauseMs = 25,
                        newMin = 25,
                        newMax = 35,
                        ihop = 20,
                        dedupStrings = profile.modded || ramMb >= 2048
                    )
                }
                args += "-XX:CICompilerCount=2"
            }
            // Modo CALIDAD: prioriza estabilidad de frametime y JIT C2 sin recortes.
            performanceMode == LauncherSettings.MODE_QUALITY && profile.totalRamMb >= 3072 -> {
                addG1MobileFlags(
                    pauseMs = 35,
                    newMin = 30,
                    newMax = 40,
                    ihop = 15,
                    dedupStrings = profile.modded
                )
            }
            // Gama baja (AUTO): SerialGC gasta menos CPU y menos memoria que G1.
            profile.lowEnd -> {
                args += "-XX:+UseSerialGC"
                args += "-XX:CICompilerCount=2"
            }
            // Gama media (AUTO): G1 móvil afinado para evitar tirones de chunks.
            profile.tier == Tier.MID -> {
                addG1MobileFlags(
                    pauseMs = 40,
                    newMin = 25,
                    newMax = 35,
                    ihop = 20,
                    dedupStrings = profile.modded
                )
                args += "-XX:CICompilerCount=2"
            }
            // Gama alta (AUTO): G1 móvil con todos los núcleos JIT disponibles.
            else -> {
                addG1MobileFlags(
                    pauseMs = 30,
                    newMin = 30,
                    newMax = 40,
                    ihop = 15,
                    dedupStrings = profile.modded
                )
            }
        }

        // Java 17+ reserva más memoria para los cargadores de clases modulares:
        // en gama baja se recorta el espacio de clases cargadas en CDS para que
        // el arranque no intente mapear un archivo que no existe en Android.
        if (javaMajor >= 17 && profile.lowEnd) {
            args += "-Xshare:auto"
        }
        return args
    }

    private fun metaspaceMb(profile: Profile): Int = when {
        profile.mods >= 60 -> 1024
        profile.mods >= 30 -> 768
        profile.mods >= 10 -> 512
        profile.lowEnd -> 192
        else -> 256
    }

    /** Resumen legible para el registro de arranque. */
    fun summary(context: Context, ramMb: Int, mods: Int = 0): String {
        val profile = profile(context, ramMb, mods)
        val gama = when (profile.tier) {
            Tier.LOW -> "gama baja"
            Tier.MID -> "gama media"
            Tier.HIGH -> "gama alta"
        }
        val gc = when (profile.tier) {
            Tier.LOW -> "SerialGC"
            else -> "G1 (${profile.gcThreads} hilos)"
        }
        val modsTexto = if (profile.mods > 0) " · ${profile.mods} mods" else ""
        return "${profile.cores} núcleos · ${profile.totalRamMb} MB RAM · $gama · " +
            "heap ${profile.heapMb} MB · $gc$modsTexto"
    }

    /** Consejo de RAM para el aviso previo al arranque con mods. */
    fun heapAdvice(profile: Profile): String? = when {
        profile.mods >= 40 && profile.heapMb < 2048 ->
            "Con ${profile.mods} mods hacen falta 2048 MB o más de heap; con " +
                "${profile.heapMb} MB puede quedarse sin memoria al cargar el mundo."
        profile.mods >= 15 && profile.heapMb < 1536 ->
            "Con ${profile.mods} mods conviene subir la RAM a 1536 MB o más."
        else -> null
    }

    /** Máximo de heap que el launcher deja pedir cuando hay mods cargados. */
    fun maxRamFor(context: Context, mods: Int): Int =
        if (mods >= 40) LauncherSettings.MAX_RAM else MemoryBudget.safeMaxMb(context)
}
