package com.zyrovent.glauncher.launch

import com.zyrovent.glauncher.data.GamePaths
import com.zyrovent.glauncher.data.LoaderKind
import org.json.JSONObject
import java.io.File

/**
 * Instala Forge y NeoForge ejecutando su instalador oficial con la misma JRE
 * que usa el juego.
 *
 * Estos loaders no publican un `version.json` listo: el instalador descarga las
 * librerías y aplica los parches (binpatches) sobre el cliente. Por eso hay que
 * pasarle la estructura de un launcher de escritorio:
 *
 *   raíz/launcher_profiles.json
 *   raíz/versions/<mc>/<mc>.json + <mc>.jar
 *   raíz/libraries/
 *
 * Se usa la propia carpeta del juego como raíz, así las librerías que descarga
 * el instalador caen directamente en `libraries/` y no hay que copiarlas.
 */
class LoaderInstaller(private val paths: GamePaths) {

    /**
     * Devuelve el id de la versión creada (por ejemplo `1.21.1-forge-52.0.5`).
     * Es bloqueante: llamar desde IO.
     */
    fun install(
        kind: LoaderKind,
        gameVersion: String,
        loaderVersion: String,
        installerJar: File,
        javaMajor: Int,
        onLog: (String) -> Unit
    ): Result<String> = runCatching {
        val root = paths.gameRoot
        root.mkdirs()
        prepararRaiz(root, gameVersion, onLog)

        val java = paths.runtimeJava(javaMajor)
        if (!java.exists()) {
            error("Falta la JRE $javaMajor; instálala en Ajustes → Java")
        }

        // Instaladores viejos (1.7.10–1.12.2) no aceptan --installClient: su
        // install_profile.json ya trae el version.json y el universal.jar, así
        // que se instala a mano y no hay que lanzar nada.
        instalarPerfilViejo(root, installerJar, onLog)?.let { id ->
            onLog("Perfil ${kind.label} $loaderVersion instalado como $id.")
            moverAInstancia(root, id, gameVersion, onLog)
            // El splash de FML usa FBO/estencil y con gl4es mata el JVM (SEGV
            // justo después de "Found 0 mods"). Se apaga en la instancia.
            val config = paths.instanceDir(id).resolve("config").apply { mkdirs() }
            config.resolve("splash.properties").writeText(
                "# GLauncher: pantalla de carga de FML desactivada (gl4es)\n" +
                    "enabled=false\n"
            )
            return@runCatching id
        }

        // El instalador de Forge no pide interacción con --installClient.
        val comando = listOf(
            java.absolutePath,
            "-Djava.awt.headless=true",
            "-jar",
            installerJar.absolutePath,
            "--installClient",
            root.absolutePath
        )
        onLog("Ejecutando el instalador de ${kind.label} $loaderVersion…")
        val builder = ProcessBuilder(comando)
            .directory(root)
            .redirectErrorStream(true)
        // En Android el binario del JVM no se puede ejecutar sin
        // LD_LIBRARY_PATH (bionic ignora el RPATH): sin esto el instalador
        // moría con "Cannot run program ... error=13, Permission denied".
        builder.environment().putAll(GameProcess(paths).environment(javaMajor))
        val proceso = builder.start()
        proceso.inputStream.bufferedReader().forEachLine { linea ->
            val limpia = linea.trim()
            if (limpia.isNotEmpty()) onLog("  $limpia")
        }
        val codigo = proceso.waitFor()
        if (codigo != 0) error("El instalador terminó con código $codigo")

        val id = buscarVersionInstalada(root, gameVersion, kind)
            ?: error("El instalador no dejó ningún version.json")
        moverAInstancia(root, id, gameVersion, onLog)
        id
    }

    /**
     * Instaladores antiguos (spec 0, sin procesadores): el `install_profile.json`
     * lleva dentro el `version.json` completo y el jar universal. Se escribe el
     * perfil y se saca el jar a `libraries/`, que es justo lo que hacen los
     * launchers de escritorio. Devuelve el id creado, o null si el instalador es
     * moderno y hay que ejecutarlo.
     */
    private fun instalarPerfilViejo(root: File, installerJar: File, onLog: (String) -> Unit): String? {
        if (!installerJar.exists()) return null
        return runCatching {
            java.util.zip.ZipFile(installerJar).use { zip ->
                val entrada = zip.getEntry("install_profile.json") ?: return null
                val perfil = JSONObject(zip.getInputStream(entrada).reader().readText())
                val procesadores = perfil.optJSONArray("processors")?.length() ?: 0
                if (procesadores > 0) return null
                val info = perfil.optJSONObject("versionInfo") ?: return null
                val instalar = perfil.optJSONObject("install")
                val id = info.optString("id").ifBlank { instalar?.optString("target").orEmpty() }
                if (id.isBlank()) return null

                val destino = root.resolve("versions").resolve(id).apply { mkdirs() }
                destino.resolve("$id.json").writeText(info.toString())
                onLog("Perfil de versión escrito: $id")

                val interno = instalar?.optString("filePath").orEmpty()
                val coord = instalar?.optString("path").orEmpty()
                if (interno.isNotEmpty() && coord.contains(':')) {
                    val (grupo, artefacto, version) = coord.split(":").let {
                        Triple(it[0], it[1], it[2])
                    }
                    val carpeta = root.resolve("libraries")
                        .resolve(grupo.replace('.', '/'))
                        .resolve(artefacto)
                        .resolve(version)
                        .apply { mkdirs() }
                    val jarInside = zip.getEntry(interno)
                        ?: zip.entries().toList().firstOrNull { it.name.endsWith(interno) }
                    if (jarInside != null) {
                        val bytes = zip.getInputStream(jarInside).use { it.readBytes() }
                        // Los launchers buscan el artefacto sin clasificador; se
                        // escriben los dos nombres por si acaso.
                        listOf("$artefacto-$version.jar", "$artefacto-$version-universal.jar")
                            .forEach { nombre -> carpeta.resolve(nombre).writeBytes(bytes) }
                        onLog("Librería del loader lista: $artefacto-$version.jar")
                    }
                }
                id
            }
        }.getOrNull()
    }

    private fun prepararRaiz(root: File, gameVersion: String, onLog: (String) -> Unit) {
        val perfiles = root.resolve("launcher_profiles.json")
        if (!perfiles.exists()) {
            perfiles.writeText(
                JSONObject()
                    .put("profiles", JSONObject())
                    .put("settings", JSONObject())
                    .put("version", 3)
                    .toString()
            )
        }

        val destino = root.resolve("versions").resolve(gameVersion)
        destino.mkdirs()
        val jar = paths.clientJar(gameVersion)
        if (!jar.exists()) error("Primero descarga el cliente de $gameVersion con JUGAR")
        val copiaJar = destino.resolve("$gameVersion.jar")
        if (!copiaJar.exists() || copiaJar.length() != jar.length()) {
            onLog("Preparando $gameVersion para el instalador…")
            jar.copyTo(copiaJar, overwrite = true)
        }
        val json = paths.versionJson(gameVersion)
        if (json.exists()) {
            val copiaJson = destino.resolve("$gameVersion.json")
            if (!copiaJson.exists()) json.copyTo(copiaJson, overwrite = true)
        }
    }

    /** El instalador crea `versions/<id>/<id>.json`; el id es el del loader. */
    private fun buscarVersionInstalada(root: File, gameVersion: String, kind: LoaderKind): String? {
        val versiones = root.resolve("versions").listFiles() ?: return null
        val pista = when (kind) {
            LoaderKind.FORGE -> "forge"
            LoaderKind.NEOFORGE -> "neoforge"
            else -> return null
        }
        return versiones
            .filter { it.isDirectory && it.name != gameVersion }
            .firstOrNull { it.name.contains(pista, ignoreCase = true) && it.resolve("${it.name}.json").exists() }
            ?.name
    }

    /** Pasa el resultado a la carpeta de instancias que usa el launcher. */
    private fun moverAInstancia(
        root: File,
        id: String,
        gameVersion: String,
        onLog: (String) -> Unit
    ) {
        val original = root.resolve("versions").resolve(id)
        val destino = paths.instanceDir(id)
        destino.mkdirs()

        original.resolve("$id.json").copyTo(destino.resolve("version.json"), overwrite = true)
        val jar = original.resolve("$id.jar")
        when {
            jar.exists() -> jar.copyTo(paths.clientJar(id), overwrite = true)
            // Forge 1.8.9 no deja jar parcheado: el cliente es el de siempre y
            // launchwrapper aplica los parches al arrancar. Sin este jar el
            // classpath se queda sin net.minecraft.client.Minecraft
            // (ClassNotFoundException al iniciar).
            paths.clientJar(gameVersion).exists() ->
                paths.clientJar(gameVersion).copyTo(paths.clientJar(id), overwrite = true)
            else -> onLog("Aviso: no hay cliente base de $gameVersion para la instancia $id")
        }
        onLog("Instancia $id lista.")
    }
}
