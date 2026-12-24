package com.zyrovent.glauncher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Mod loaders que el launcher puede instalar encima de una versión de Minecraft. */
enum class LoaderKind(val label: String, val disponible: Boolean = true) {
    VANILLA("Vanilla"),
    FABRIC("Fabric"),
    FORGE("Forge"),
    NEOFORGE("NeoForge")
}

/**
 * Cliente de los metadatos de Fabric. Su perfil es un `version.json` completo
 * que se puede mezclar con el de Mojang, así que no hace falta ejecutar el
 * instalador oficial.
 */
class LoaderRepository(private val downloader: Downloader = Downloader()) {

    /** Versiones del loader de Fabric para [gameVersion], la más nueva primero. */
    suspend fun fabricLoaders(gameVersion: String): List<String> = withContext(Dispatchers.IO) {
        val raw = downloader.fetchText("$FABRIC_META/versions/loader/$gameVersion")
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val version = array.optJSONObject(i)?.optJSONObject("loader")?.optString("version")
                if (!version.isNullOrBlank()) add(version)
            }
        }
    }

    /** Versiones de Minecraft que ese loader tiene publicadas. */
    suspend fun supportedGameVersions(kind: LoaderKind): Set<String> = withContext(Dispatchers.IO) {
        when (kind) {
            LoaderKind.VANILLA -> emptySet()
            LoaderKind.FABRIC -> {
                val array = JSONArray(downloader.fetchText("$FABRIC_META/versions/game"))
                buildSet {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        item.optString("version").takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            LoaderKind.FORGE -> forgeMinecraftVersions(
                downloader.fetchText("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")
            )
            LoaderKind.NEOFORGE -> neoForgeMinecraftVersions(
                downloader.fetchText("https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml")
            )
        }
    }

    /** "1.21.1-52.0.5" -> "1.21.1" (los antiguos llevan la versión al principio). */
    private fun forgeMinecraftVersions(xml: String): Set<String> {
        val regex = Regex("<version>([^<]+)</version>")
        return buildSet {
            regex.findAll(xml).forEach { match ->
                val candidate = match.groupValues[1].substringBefore('-')
                if (Regex("^1[.]\\d+([.]\\d+)?$").matches(candidate)) add(candidate)
            }
        }
    }

    /** "21.1.80" -> "1.21.1"; "20.4.237" -> "1.20.4". */
    private fun neoForgeMinecraftVersions(xml: String): Set<String> {
        val regex = Regex("<version>([^<]+)</version>")
        return buildSet {
            regex.findAll(xml).forEach { match ->
                val parts = match.groupValues[1].split(".")
                if (parts.size < 2) return@forEach
                val major = parts[0].toIntOrNull() ?: return@forEach
                val minor = parts[1]
                add(if (major == 20) "1.20.$minor" else "1.$major.$minor")
            }
        }
    }

    /** Todas las versiones del loader para [gameVersion], la más nueva primero. */
    suspend fun loaderVersions(kind: LoaderKind, gameVersion: String): List<String> =
        withContext(Dispatchers.IO) {
            // El maven de Forge tarda en contestar y el modal se quedaba con el
            // botón bloqueado. Se guarda en memoria: la segunda vez es al instante.
            cache["${kind.name}/$gameVersion"]?.let { return@withContext it }
            when (kind) {
                LoaderKind.VANILLA -> emptyList()
                LoaderKind.FABRIC -> fabricLoaders(gameVersion)
                LoaderKind.FORGE -> {
                    val lista = Regex("<version>([^<]+)</version>")
                        .findAll(downloader.fetchText(FORGE_MAVEN + "maven-metadata.xml"))
                        .map { it.groupValues[1] }
                        .filter { it.startsWith("$gameVersion-") }
                        .map { it.substringAfter("$gameVersion-") }
                        .toList()
                        .reversed()
                    // Si el maven no da nada se usa el manifest oficial de
                    // promociones (latest/recommended) que publica Forge.
                    lista.ifEmpty { forgePromociones(gameVersion) }
                }
                LoaderKind.NEOFORGE -> {
                    val prefijo = neoforgePrefix(gameVersion) ?: return@withContext emptyList()
                    Regex("<version>([^<]+)</version>")
                        .findAll(downloader.fetchText(NEOFORGE_MAVEN + "maven-metadata.xml"))
                        .map { it.groupValues[1] }
                        .filter { it.startsWith(prefijo) }
                        .toList()
                        .reversed()
                }
            }.also { cache["${kind.name}/$gameVersion"] = it }
        }

    /** Manifest oficial de Forge: latest/recommended por versión de Minecraft. */
    private suspend fun forgePromociones(gameVersion: String): List<String> = runCatching {
        val json = JSONObject(
            downloader.fetchText("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")
        )
        val promos = json.optJSONObject("promos") ?: return@runCatching emptyList()
        listOf(
            promos.optString("$gameVersion-latest"),
            promos.optString("$gameVersion-recommended")
        ).filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())

    /** Última versión del loader compatible con [gameVersion]. */
    suspend fun latestLoaderVersion(kind: LoaderKind, gameVersion: String): String? =
        withContext(Dispatchers.IO) {
            when (kind) {
                LoaderKind.VANILLA -> null
                LoaderKind.FABRIC -> fabricLoaders(gameVersion).firstOrNull()
                LoaderKind.FORGE -> {
                    val xml = runCatching { downloader.fetchText(FORGE_MAVEN + "maven-metadata.xml") }
                        .getOrDefault("")
                    Regex("<version>([^<]+)</version>")
                        .findAll(xml)
                        .map { it.groupValues[1] }
                        .filter { it.startsWith("$gameVersion-") }
                        .lastOrNull()
                        ?.substringAfter("$gameVersion-")
                        ?: forgePromociones(gameVersion).firstOrNull()
                }
                LoaderKind.NEOFORGE -> {
                    val xml = downloader.fetchText(NEOFORGE_MAVEN + "maven-metadata.xml")
                    val prefijo = neoforgePrefix(gameVersion) ?: return@withContext null
                    Regex("<version>([^<]+)</version>")
                        .findAll(xml)
                        .map { it.groupValues[1] }
                        .filter { it.startsWith(prefijo) }
                        .lastOrNull()
                }
            }
        }

    /** URL del instalador oficial del loader. */
    fun installerUrl(kind: LoaderKind, gameVersion: String, loaderVersion: String): String = when (kind) {
        LoaderKind.FORGE ->
            FORGE_MAVEN + "$gameVersion-$loaderVersion/forge-$gameVersion-$loaderVersion-installer.jar"
        LoaderKind.NEOFORGE ->
            NEOFORGE_MAVEN + "$loaderVersion/neoforge-$loaderVersion-installer.jar"
        else -> error("Ese loader no usa instalador")
    }

    /** 1.21.1 -> "21.1."; 1.20.4 -> "20.4." (numeración propia de NeoForge). */
    private fun neoforgePrefix(gameVersion: String): String? {
        val parts = gameVersion.removePrefix("1.").split(".")
        if (parts.size < 2) return null
        return "${parts[0]}.${parts[1]}."
    }

    suspend fun fabricProfileJson(gameVersion: String, loaderVersion: String): String =
        withContext(Dispatchers.IO) {
            downloader.fetchText("$FABRIC_META/versions/loader/$gameVersion/$loaderVersion/profile/json")
        }

    /**
     * Mezcla el perfil del loader con el `version.json` de Mojang: mantiene
     * cliente, assets y librerías de Mojang, añade las del loader y su clase
     * principal. El resultado lo entiende el instalador de siempre.
     */
    fun merge(vanillaJson: String, profileJson: String, id: String): String {
        val base = JSONObject(vanillaJson)
        val profile = JSONObject(profileJson)
        base.put("id", id)
        profile.optString("mainClass").takeIf { it.isNotBlank() }?.let { base.put("mainClass", it) }

        val libraries = base.optJSONArray("libraries") ?: JSONArray()
        val already = mutableSetOf<String>()
        for (i in 0 until libraries.length()) {
            libraries.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { already += it }
        }

        val extra = profile.optJSONArray("libraries") ?: JSONArray()
        for (i in 0 until extra.length()) {
            val library = extra.optJSONObject(i) ?: continue
            val name = library.optString("name")
            if (name.isBlank() || !already.add(name)) continue
            val path = mavenPath(name) ?: continue
            val repo = library.optString("url").ifBlank { FABRIC_MAVEN }
            val artifact = JSONObject()
                .put("path", path)
                .put("url", repo.trimEnd('/') + "/" + path)
            libraries.put(
                JSONObject()
                    .put("name", name)
                    .put("downloads", JSONObject().put("artifact", artifact))
            )
        }
        base.put("libraries", libraries)
        return base.toString()
    }

    /** "net.fabricmc:fabric-loader:0.16.9" -> "net/fabricmc/fabric-loader/0.16.9/fabric-loader-0.16.9.jar" */
    private fun mavenPath(coordinates: String): String? {
        val parts = coordinates.split(":")
        if (parts.size < 3) return null
        val group = parts[0].replace('.', '/')
        val artifact = parts[1]
        val version = parts[2]
        val classifier = parts.getOrNull(3)
        val file = if (classifier.isNullOrBlank()) {
            "$artifact-$version.jar"
        } else {
            "$artifact-$version-$classifier.jar"
        }
        return "$group/$artifact/$version/$file"
    }

    private companion object {
        /** Versiones de loader ya consultadas: evita esperar al maven cada vez. */
        val cache = mutableMapOf<String, List<String>>()

        const val FABRIC_META = "https://meta.fabricmc.net/v2"
        const val FABRIC_MAVEN = "https://maven.fabricmc.net/"
        const val FORGE_MAVEN = "https://maven.minecraftforge.net/net/minecraftforge/forge/"
        const val NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge/"
    }
}
