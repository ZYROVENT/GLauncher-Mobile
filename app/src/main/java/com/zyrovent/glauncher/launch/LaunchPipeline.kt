package com.zyrovent.glauncher.launch

import com.zyrovent.glauncher.data.Account
import com.zyrovent.glauncher.data.GamePaths
import com.zyrovent.glauncher.data.LauncherSettings
import com.zyrovent.glauncher.data.MojangRepository
import com.zyrovent.glauncher.data.RuntimeManager
import com.zyrovent.glauncher.data.VersionSummary
import java.io.File

enum class LaunchStage(val label: String) {
    ACCOUNT("Comprobando perfil"),
    VERSION("Resolviendo versión"),
    FILES("Verificando archivos del juego"),
    DOWNLOAD("Descargando cliente"),
    RUNTIME("Comprobando motor Java"),
    RUNTIME_DOWNLOAD("Descargando motor Java"),
    LAUNCH("Iniciando juego")
}

sealed interface LaunchResult {
    /**
     * Proceso Java arrancado; [process] es null cuando el JVM corre dentro de la
     * propia app (modo Android 10+) y la salida llega por el registro.
     */
    data class Started(val process: Process?) : LaunchResult

    /** No se pudo continuar; [detail] explica qué falta y cómo resolverlo. */
    data class Blocked(val title: String, val detail: String) : LaunchResult
}

/**
 * Orquesta el arranque: perfil -> metadatos -> archivos verificados -> motor Java ->
 * proceso. La descarga, la verificación SHA-1 y el arranque del proceso son reales;
 * que el cliente llegue a dibujar depende del runtime y del port de LWJGL que se
 * importen, y cualquier fallo de esos aparece en el registro.
 */
class LaunchPipeline(
    private val paths: GamePaths,
    private val repository: MojangRepository,
    private val installer: GameInstaller,
    private val runtimeManager: RuntimeManager,
    private val gameProcess: GameProcess,
    private val cacheDir: File
) {

    suspend fun run(
        account: Account?,
        versionId: String,
        settings: LauncherSettings,
        onStage: (LaunchStage) -> Unit,
        onLog: (String) -> Unit,
        onProgress: (Float) -> Unit,
        onStageText: (String) -> Unit = {},
        onRuntimeInstalled: () -> Unit = {}
    ): LaunchResult {
        onStage(LaunchStage.ACCOUNT)
        onLog("GLauncher 1.0 · Minecraft $versionId")
        if (account == null) {
            onLog("No hay ningún perfil seleccionado.")
            return LaunchResult.Blocked(
                "Falta un perfil",
                "Crea un perfil offline en la pestaña Cuentas y vuelve a intentarlo."
            )
        }
        onLog("Perfil: ${account.username} (${account.type.label})")
        onLog("Memoria asignada: ${settings.ramMb} MB · Renderer: ${settings.renderer}")
        onLog("Perfil del dispositivo: ${DeviceTuning.summary(paths.appContext, settings.ramMb)}")
        onLog("Modo de rendimiento: ${settings.performanceMode.uppercase()}" +
            (if (settings.renderScale > 0f) " · resolución ${(settings.renderScale * 100).toInt()}%" else "") +
            (if (settings.fpsLimit > 0) " · máx ${settings.fpsLimit} FPS" else ""))
        onProgress(0.05f)

        onStage(LaunchStage.VERSION)
        val targetVersion = versionId.ifBlank { LauncherSettings.DEFAULT_VERSION }
        val localVersionJson = paths.versionJson(targetVersion)
        val cachedContent = if (localVersionJson.exists() && localVersionJson.length() > 0) {
            runCatching { localVersionJson.readText() }.getOrNull()
        } else null

        val files = try {
            val summary = repository.version(targetVersion)
            repository.files(summary, cachedContent)
        } catch (error: Exception) {
            // Si falla la red pero tenemos el version.json local, podemos intentar construir VersionFiles con él
            if (!cachedContent.isNullOrBlank()) {
                try {
                    val summary = VersionSummary(id = targetVersion, type = "release", releaseTime = "", metadataUrl = "")
                    repository.files(summary, cachedContent)
                } catch (_: Exception) {
                    onLog("No se pudieron leer los metadatos: ${error.message}")
                    return LaunchResult.Blocked(
                        "Sin conexión con Mojang",
                        "No se pudo descargar la información de $versionId. Revisa tu conexión e inténtalo otra vez.\n\n${error.message.orEmpty()}"
                    )
                }
            } else {
                onLog("No se pudieron leer los metadatos: ${error.message}")
                return LaunchResult.Blocked(
                    "Sin conexión con Mojang",
                    "No se pudo descargar la información de $versionId. Revisa tu conexión e inténtalo otra vez.\n\n${error.message.orEmpty()}"
                )
            }
        }
        onLog("Metadatos de ${files.id} listos · client.jar ${formatMb(files.clientSize)}")

        // Minecraft 26.3 cambió GLFW por SDL 3. La app aún no trae el binding
        // nativo `lwjgl-sdl` para Android; sin este aviso el cliente descargaba
        // 650 MB y moría con un UnsatisfiedLinkError críptico.
        if (files.libraries.any { it.path.contains("lwjgl-sdl") }) {
            return LaunchResult.Blocked(
                "Minecraft ${files.id} usa SDL",
                "Desde Minecraft 26.3 el cliente usa SDL en vez de GLFW y este launcher " +
                    "todavía no incluye ese puente nativo para Android.\n\n" +
                    "Usa Minecraft 26.2 o anterior: siguen en GLFW, funcionan con Java 25 " +
                    "y no necesitan SDL."
            )
        }

        onProgress(0.15f)

        onStage(LaunchStage.FILES)
        val installed = try {
            installer.isInstalled(files)
        } catch (error: Exception) {
            onLog("Aviso: no se pudo verificar el jar (${error.message}).")
            false
        }

        if (!installed) {
            onStage(LaunchStage.DOWNLOAD)
            onLog("Faltan archivos del cliente, descargando...")
            try {
                installer.install(
                    files = files,
                    onLog = { line -> onLog("  $line") },
                    onProgress = { fraction -> onProgress(0.15f + fraction * 0.55f) }
                )
            } catch (error: Exception) {
                onLog("Descarga fallida: ${installer.installErrorMessage(error)}")
                return LaunchResult.Blocked("No se pudo descargar", installer.installErrorMessage(error))
            }
        } else {
            onLog("Archivos del juego verificados en disco.")
            // Los assets (sonidos, música, idiomas) se verifican SIEMPRE: el
            // chequeo de "instalado" solo mira el jar y las librerías, así que
            // una descarga interrumpida dejaba las versiones viejas sin audio
            // para siempre.
            onStage(LaunchStage.DOWNLOAD)
            try {
                installer.ensureAssets(files) { line -> onLog("  $line") }
            } catch (error: Exception) {
                onLog("Aviso: no se pudieron completar los assets (${error.message})")
            }
            if (files.metadataJson.isNotBlank()) {
                val vJson = paths.versionJson(files.id)
                if (!vJson.exists() || vJson.length() == 0L) {
                    runCatching { vJson.writeText(files.metadataJson) }
                }
            }
            onProgress(0.70f)
        }

        onStage(LaunchStage.RUNTIME)
        val declarado = RuntimeManager.requiredMajor(files.javaMajor, files.id)
        val major = pickRuntime(declarado, onLog)
        // Mods instalados en la instancia: cambian el metaspace, el consejo de
        // RAM y el recorte de distancia de simulación.
        val mods = countMods(paths.instanceDir(files.id))
        val engineProfile = DeviceTuning.profile(paths.appContext, settings.ramMb, mods)
        onLog("Perfil del motor: ${DeviceTuning.summary(paths.appContext, settings.ramMb, mods)}")
        DeviceTuning.heapAdvice(engineProfile)?.let { advice -> onLog("Aviso: $advice") }
        var runtime = runtimeManager.status(major)
        // Si falta el motor Java que exige esta versión, se descarga solo para
        // que el usuario no tenga que ir manualmente a Ajustes → Motor Java.
        if (!runtime.installed) {
            onStage(LaunchStage.RUNTIME_DOWNLOAD)
            onStageText("Descargando Java $major para Minecraft ${files.id}…")
            var lastPercent = -1
            val downloaded = runtimeManager.ensureInstalled(
                major = major,
                onLog = { line -> onLog("  $line") },
                onProgress = { fraction ->
                    val percent = (fraction * 100f).toInt().coerceIn(0, 100)
                    onProgress(0.70f + fraction * 0.22f)
                    if (percent != lastPercent) {
                        lastPercent = percent
                        onStageText("Descargando Java $major… $percent%")
                    }
                }
            )
            if (downloaded.isFailure) {
                val reason = downloaded.exceptionOrNull()?.message ?: "Error desconocido"
                onLog("No se pudo descargar Java $major: $reason")
                return LaunchResult.Blocked(
                    "No se pudo descargar Java $major",
                    "Minecraft ${files.id} necesita Java $major y la descarga automática falló.\n\n" +
                        "$reason\n\n" +
                        "Revisa tu conexión o instálalo manualmente en Ajustes → Motor Java."
                )
            }
            onRuntimeInstalled()
            runtime = runtimeManager.status(major)
        }
        onProgress(0.92f)
        onLog("Motor Java $major: ${runtime.javaPath} (${runtime.sizeMb} MB)")
        val lwjgl = LwjglCompat.generation(files)
        onLog("Cliente sobre LWJGL $lwjgl · assets ${files.assetIndexId ?: "propios"}")
        val lwjglShim = LwjglCompat.prepare(paths, files, onLog)

        onProgress(0.95f)
        onStage(LaunchStage.LAUNCH)
        // Mundos y ajustes comunes a todas las versiones (los mods NO se tocan:
        // cada instancia conserva los suyos).
        InstanceSharing.sincronizar(
            instancia = paths.instanceDir(files.id),
            gameRoot = paths.gameRoot,
            onLog = { onLog(it) }
        )

        val nativesDir = NativeLibs.prepare(paths, settings.renderer)
        onLog("Natives: ${nativesDir.absolutePath}")
        onLog("Renderer: ${NativeLibs.rendererLibrary(settings.renderer)}")
        val command = JvmCommandBuilder.build(
            account = account,
            settings = settings,
            paths = paths,
            versionId = files.id,
            assetIndex = files.assetIndexId,
            runtimeMajor = major,
            classpath = installer.classpath(files, lwjglShim),
            nativesDir = nativesDir,
            mods = mods,
            mainClass = files.mainClass,
            gameArgs = argumentosDelPerfil(files, account, settings, files.assetIndexId)
        )
        onLog("Classpath: ${installer.classpath(files, lwjglShim).size} ficheros")
        onLog("Orden de arranque:")
        onLog("  " + JvmCommandBuilder.describe(command))

        return try {
            val argv = listOf("java") + command.drop(1)
            val runtimeHome = paths.runtimeDir(major)
            // Se descubren las librerías reales del runtime: cada JRE las coloca
            // en carpetas distintas y no conviene hardcodear lib/jli y demás.
            val runtimeLibs = RuntimeLayout.libDirs(runtimeHome)
            onLog("Librerías del motor: ${RuntimeLayout.describe(runtimeHome)}")

            if (RuntimeLayout.jvm(runtimeHome) == null) {
                LaunchResult.Blocked(
                    "No se pudo iniciar Java",
                    "No se encontró libjvm.so en el motor $major.\n\n" +
                        "Se revisó todo ${runtimeHome.absolutePath}\n" +
                        RuntimeLayout.tree(runtimeHome)
                )
            } else {
                // El puente EGL necesita la Surface ya creada antes de que el JVM
                // inicialice OpenGL, así que se espera (acotado) a que esté lista.
                if (!GameWindow.ready) {
                    onLog("Esperando la ventana del juego...")
                    val limit = System.currentTimeMillis() + 6000
                    while (!GameWindow.ready && System.currentTimeMillis() < limit) {
                        kotlinx.coroutines.delay(50)
                    }
                }
                GameWindow.lastError?.let { message -> onLog(message) }
                onLog(
                    if (GameWindow.ready) "Ventana del juego lista."
                    else "Aviso: sin ventana enlazada; el renderer puede no arrancar."
                )
                // Con poco heap, el cliente pedía distancia 12 y llegaba a 1,6 GB
                // de memoria nativa: se recortan las opciones antes de arrancar.
                GameOptionsTuning.tune(
                    instanceDir = paths.instanceDir(files.id),
                    heapMb = settings.ramMb,
                    tier = engineProfile.tier,
                    mods = mods,
                    performanceMode = settings.performanceMode,
                    fpsLimit = settings.fpsLimit
                ) { line -> onLog(line) }
                val preloadDirs = (listOf(nativesDir, paths.appLibDir) + runtimeLibs)
                    .distinctBy { it.absolutePath }
                val env = gameProcess.environment(major, settings.performanceMode) +
                    mapOf("JAVA_HOME" to runtimeHome.absolutePath)
                // Una línea con lo que de verdad se le pasó a gl4es: si algo no
                // cuadra con lo que dice Ajustes, se ve aquí sin adivinar.
                onLog(
                    "Motor gráfico: " + env.filterKeys {
                        it.startsWith("LIBGL_") || it.startsWith("FORCE_") ||
                            it.startsWith("POJAV_") || it.startsWith("MESA_")
                    }.entries.joinToString(" ") { "${it.key}=${it.value}" }
                )
                // libzip del OpenJDK 25 pide libz.so.1 (Android solo trae
                // libz.so): se empaqueta en assets, se copia a disco y se carga
                // aquí para que el enlazador la resuelva al iniciar la JVM.
                runtimeManager.prepareSupportLibs(onLog).forEach { lib ->
                    runCatching { System.load(lib.absolutePath) }
                        .onSuccess { onLog("Librería de soporte cargada: ${lib.name}") }
                        .onFailure { onLog("No se pudo cargar ${lib.name}: ${it.message}") }
                }
                val started = InProcessLaunch.start(
                    runtimeHome = runtimeHome,
                    libDirs = preloadDirs,
                    workDir = paths.instanceDir(files.id),
                    argv = argv,
                    onLine = { line -> onLog(line) },
                    env = env
                )
                if (!started) {
                    LaunchResult.Blocked(
                        "No se pudo iniciar Java",
                        "El motor $major no arrancó o ya hay un JVM en marcha.\n\n" +
                            runtimeHome.absolutePath
                    )
                } else {
                    onLog("JVM arrancado en el proceso de la app (sin exec, compatible con Android 10+).")
                    onProgress(1f)
                    LaunchResult.Started(null)
                }
            }
        } catch (error: Exception) {
            onLog("No se pudo iniciar el proceso: ${error.message}")
            LaunchResult.Blocked(
                "No se pudo iniciar Java",
                "El runtime se encontró, pero el proceso no arrancó.\n\n${error.message.orEmpty()}\n\n" +
                    "Comprueba que el runtime sea ARM64 y que bin/java tenga permisos de ejecución."
            )
        }
    }

    private fun formatMb(bytes: Long): String = "%.1f MB".format(bytes / (1024.0 * 1024.0))

    /** Jars en `mods/`: cada uno es un mod (o un pack de recursos metido ahí). */
    private fun countMods(instanceDir: File): Int {
        val dir = File(instanceDir, "mods")
        if (!dir.isDirectory) return 0
        return dir.listFiles()?.count { it.isFile && it.name.endsWith(".jar", ignoreCase = true) } ?: 0
    }

    /**
     * Java del motor. Las versiones que declaran 21 (1.20.5 en adelante, 1.21,
     * 26.x) corren igual con 25: el cliente nuevo solo pide 21 como mínimo, y
     * OpenJDK 25 compila mejor ese código (más optimizaciones del JIT) y trae
     * un G1 con menos trabajo por ciclo. Si el 25 no está instalado se usa el
     * que pida la versión, sin obligar a descargar nada para jugar.
     */
    private fun pickRuntime(declarado: Int, onLog: (String) -> Unit): Int {
        if (declarado < 21) return declarado
        val instalados = runtimeManager.installed()
        if (25 in instalados) {
            if (declarado != 25) {
                onLog("Java 25 instalado: se usa para este cliente (declara Java $declarado).")
            }
            return 25
        }
        if (declarado !in instalados && 21 in instalados) {
            onLog("Sin Java 25; se arranca con Java 21 (que es lo que pide el cliente).")
            return 21
        }
        return declarado
    }

    /**
     * Argumentos de juego declarados en el version.json. Los perfiles de loader
     * llevan `minecraftArguments` (formato viejo) o `arguments.game`; los
     * vanilla también, así que se respeta lo que diga el manifest oficial.
     */
    private fun argumentosDelPerfil(
        files: com.zyrovent.glauncher.data.VersionFiles,
        account: Account,
        settings: LauncherSettings,
        assetIndex: String?
    ): List<String> {
        val json = runCatching { org.json.JSONObject(files.metadataJson) }.getOrNull() ?: return emptyList()
        val crudos = mutableListOf<String>()
        val viejos = json.optString("minecraftArguments")
        if (viejos.isNotBlank()) {
            crudos += viejos.split(" ").filter { it.isNotBlank() }
        } else {
            val arr = json.optJSONObject("arguments")?.optJSONArray("game") ?: return emptyList()
            crudos += argumentosDeReglas(arr)
        }
        val reemplazos = mapOf(
            "${'$'}{auth_player_name}" to account.username,
            "${'$'}{version_name}" to files.id,
            "${'$'}{game_directory}" to paths.instanceDir(files.id).absolutePath,
            "${'$'}{assets_root}" to paths.assetsDir.absolutePath,
            "${'$'}{assets_index_name}" to (assetIndex ?: files.id),
            "${'$'}{auth_uuid}" to JvmCommandBuilder.offlineUuid(account.username),
            "${'$'}{auth_access_token}" to "0",
            "${'$'}{auth_session}" to "0",
            "${'$'}{user_type}" to "legacy",
            "${'$'}{version_type}" to "release",
            "${'$'}{user_properties}" to "{}",
            // Offline: no hay clientId ni xuid de sesión. Se resuelven a vacío y
            // el par de argumentos se elimina más abajo.
            "${'$'}{clientid}" to "",
            "${'$'}{auth_xuid}" to ""
        )
        val resueltos = crudos.map { crudo ->
            reemplazos.entries.fold(crudo) { acc, (clave, valor) -> acc.replace(clave, valor) }
        }
        // Un valor vacío o con un placeholder desconocido dejaría colgado su
        // flag ("--clientId --xuid"): se quitan ambos.
        val limpios = mutableListOf<String>()
        for (arg in resueltos) {
            if (arg.isBlank() || arg.contains("${'$'}{")) {
                if (limpios.lastOrNull()?.startsWith("--") == true) limpios.removeAt(limpios.lastIndex)
                continue
            }
            limpios += arg
        }
        return limpios
    }

    /**
     * `arguments.game` mezcla cadenas sueltas con objetos `{rules, value}`. Pasar
     * el objeto tal cual metía el JSON crudo como argumento (rompía 26.3). Aquí
     * se evalúan las reglas como un cliente Linux/ARM64 sin features opcionales.
     */
    private fun argumentosDeReglas(arr: org.json.JSONArray): List<String> {
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            when (val el = arr.opt(i)) {
                is String -> if (el.isNotBlank()) out += el
                is org.json.JSONObject -> {
                    if (!reglasPermiten(el.optJSONArray("rules"))) continue
                    when (val value = el.opt("value")) {
                        is String -> if (value.isNotBlank()) out += value
                        is org.json.JSONArray -> for (j in 0 until value.length()) {
                            value.optString(j).takeIf { it.isNotBlank() }?.let { out += it }
                        }
                    }
                }
            }
        }
        return out
    }

    /** Reglas de Mojang: allow/deny por SO, arquitectura y features. */
    private fun reglasPermiten(rules: org.json.JSONArray?): Boolean {
        if (rules == null) return true
        var permitido = false
        for (i in 0 until rules.length()) {
            val regla = rules.optJSONObject(i) ?: continue
            var coincide = true
            regla.optJSONObject("os")?.let { os ->
                val nombre = os.optString("name")
                if (nombre.isNotBlank() && nombre != "linux" && nombre != "android") coincide = false
                val arch = os.optString("arch")
                if (arch.isNotBlank() && arch != "aarch64" && arch != "arm64") coincide = false
            }
            // Demo, resolución custom y quick play no se activan en el launcher.
            if (regla.has("features")) coincide = false
            if (!coincide) continue
            when (regla.optString("action")) {
                "allow" -> permitido = true
                "deny" -> return false
            }
        }
        return permitido
    }
}
