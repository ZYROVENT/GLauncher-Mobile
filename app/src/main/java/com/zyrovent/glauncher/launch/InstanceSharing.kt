package com.zyrovent.glauncher.launch

import java.io.File

/**
 * Mundos y ajustes compartidos entre todas las versiones instaladas.
 *
 * Cada instancia tiene su propia carpeta (para que los mods no se mezclen),
 * pero `saves/` y los ajustes del jugador son los mismos en todas: lo que
 * juegas en 1.8.9 Forge aparece también en 1.8.9 vanilla, en Fabric, etc.
 *
 * La sincronización es por archivos: al arrancar se traen los mundos que
 * falten en la instancia y se devuelven a la carpeta común los que se crearon
 * en ella. Nada de tocar `mods/`.
 */
object InstanceSharing {

    /** Archivos sueltos de configuración que comparten todas las versiones. */
    private val ARCHIVOS = listOf("options.txt", "servers.dat")

    private const val CARPETA_COMUN = "compartido"

    fun carpetaComun(gameRoot: File): File = gameRoot.resolve(CARPETA_COMUN)

    fun sincronizar(
        instancia: File,
        gameRoot: File,
        onLog: (String) -> Unit = {}
    ) {
        val comun = carpetaComun(gameRoot)
        instancia.mkdirs()
        comun.mkdirs()

        // Ajustes: gana siempre el archivo más reciente (el de la última versión
        // que jugaste).
        for (nombre in ARCHIVOS) {
            val propio = instancia.resolve(nombre)
            val compartido = comun.resolve(nombre)
            runCatching {
                when {
                    propio.exists() && (!compartido.exists() ||
                        propio.lastModified() > compartido.lastModified()) ->
                        propio.copyTo(compartido, overwrite = true)

                    compartido.exists() && (!propio.exists() ||
                        compartido.lastModified() > propio.lastModified()) ->
                        compartido.copyTo(propio, overwrite = true)

                    else -> Unit
                }
            }.onFailure { onLog("No se pudo sincronizar $nombre: ${it.message}") }
        }

        // Mundos: se copian los que falten en cada lado.
        val propios = instancia.resolve("saves").apply { mkdirs() }
        val compartidos = comun.resolve("saves").apply { mkdirs() }
        val enComun = compartidos.listFiles()?.filter { it.isDirectory }?.associateBy { it.name } ?: emptyMap()
        val enInstancia = propios.listFiles()?.filter { it.isDirectory }?.associateBy { it.name } ?: emptyMap()

        (enComun.keys - enInstancia.keys).forEach { nombre ->
            runCatching {
                enComun.getValue(nombre).copyRecursively(propios.resolve(nombre), overwrite = true)
                onLog("Mundo compartido cargado: $nombre")
            }.onFailure { onLog("No se pudo traer el mundo $nombre: ${it.message}") }
        }
        (enInstancia.keys - enComun.keys).forEach { nombre ->
            runCatching {
                enInstancia.getValue(nombre).copyRecursively(compartidos.resolve(nombre), overwrite = true)
                onLog("Mundo nuevo añadido a la carpeta común: $nombre")
            }.onFailure { onLog("No se pudo guardar el mundo $nombre: ${it.message}") }
        }
    }
}
