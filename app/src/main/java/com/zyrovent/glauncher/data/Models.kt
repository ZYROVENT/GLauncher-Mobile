package com.zyrovent.glauncher.data

/** Tipo de perfil con el que se juega. Solo el modo offline funciona sin backend propio. */
enum class AccountType(val label: String) {
    OFFLINE("Offline"),
    MICROSOFT("Microsoft")
}

/**
 * Un perfil de jugador. En modo offline el nombre es lo único que el juego necesita
 * para el argumento --username; el UUID se deriva del nombre.
 */
data class Account(
    val username: String,
    val type: AccountType = AccountType.OFFLINE
)

/** Una versión publicada en el manifest oficial de Mojang. */
data class VersionSummary(
    val id: String,
    val type: String,
    val releaseTime: String,
    val metadataUrl: String
) {
    val isSnapshot: Boolean get() = type != "release"
    val displayType: String get() = when (type) {
        "release" -> "Release"
        "snapshot" -> "Snapshot"
        else -> type.replaceFirstChar { it.uppercase() }
    }
}

data class VersionManifest(
    val latestRelease: String,
    val latestSnapshot: String,
    val versions: List<VersionSummary>
)

/** Archivo de librería de Maven que necesita el cliente. */
data class LibraryArtifact(
    val path: String,
    val url: String,
    val sha1: String,
    val size: Long
)

/** Archivos que necesita el cliente de una versión concreta. */
data class VersionFiles(
    val id: String,
    val clientUrl: String,
    val clientSha1: String,
    val clientSize: Long,
    val assetIndexId: String?,
    val assetIndexUrl: String? = null,
    val assetIndexSha1: String? = null,
    val metadataUrl: String,
    val metadataJson: String = "",
    val libraries: List<LibraryArtifact> = emptyList(),
    /** Versión mayor de Java que pide esta versión de Minecraft (8, 17, 21...). */
    val javaMajor: Int? = null,
    /** Clase principal del cliente (Fabric y otros loaders la cambian). */
    val mainClass: String = ""
)

/**
 * Un aviso del launcher (arranque, instalación, error…). Por ahora se genera en
 * local a partir de los avisos reales del ViewModel; cuando entre Supabase será
 * la misma forma la que venga de la tabla `notifications`.
 */
data class LauncherEvent(
    val id: Long,
    val title: String,
    val detail: String,
    val time: Long = System.currentTimeMillis(),
    val read: Boolean = false
)

/** Ajustes persistidos del launcher. */
data class LauncherSettings(
    val selectedVersion: String = DEFAULT_VERSION,
    // 1024 es el valor que el equipo de prueba sostiene sin que Android mate
    // el proceso; el tope real se ajusta en MemoryBudget según la RAM del cel.
    val ramMb: Int = 1024,
    val renderer: String = RENDERERS.first(),
    /** Modo de rendimiento: auto, turbo, ultra o quality. */
    val performanceMode: String = MODE_AUTO,
    /** Escala manual de resolución (0f = automática según el modo; 0.50..1.00 = fija). */
    val renderScale: Float = 0f,
    /** Límite de FPS en options.txt (0 = automático según el modo; 260 = sin límite). */
    val fpsLimit: Int = 0,
    val sounds: Boolean = true,
    val wallpaper: Int = 2,
    /** Fondo propio elegido por el usuario (ruta en los archivos de la app). */
    val wallpaperPath: String = "",
    /** Color de acento personalizado en ARGB; 0 = el del tema. */
    val accentColor: Long = 0L,
    val customJvmArgs: String = "",
    val useJoystick: Boolean = true,
    val controlsOpacity: Float = 0.6f,
    val controlsScale: Float = 1.0f,
    val mouseSensitivity: Float = 1.0f,
    // Mirar moviendo el celular con el giroscopio, además del dedo.
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Float = 1.0f,
    // Radio de la zona muerta del joystick (1.0 = la de siempre). Pequeño en
    // pantallas de 5" ayuda a no arrancar a andar con un roce.
    val joyDeadzone: Float = 1.0f,
    // Correr al empujar el joystick a tope (mantiene Ctrl). Se puede apagar si
    // prefieres esprintar con doble toque.
    val sprintOnFullPush: Boolean = true,
    // Invertir el eje vertical de la cámara (como en algunos juegos de consola).
    val invertCameraY: Boolean = false,
    // Joystick flotante: el círculo aparece donde apoyas el dedo (en la esquina
    // inferior izquierda) en vez de estar clavado en un sitio fijo. Es lo que
    // pide la mayoría para caminar cómodo con el pulgar.
    val joystickFloating: Boolean = true,
    // Tamaño del joystick, multiplicado por la escala general de controles.
    val joystickSize: Float = 1.0f,
    // Cruz de guía y aro de la zona muerta dentro del joystick.
    val joystickGuides: Boolean = true,
    // Vibración corta al cambiar de dirección o enganchar el sprint.
    val joystickHaptics: Boolean = true,
    // Controles virtuales: cada botón es independiente y editable.
    val virtualButtons: List<VirtualButton> = VirtualButton.defaults(),
    val dpadOffsetX: Float = 0f,
    val dpadOffsetY: Float = 0f,
    val actionsOffsetX: Float = 0f,
    val actionsOffsetY: Float = 0f,
    // Macros de los botones físicos de volumen: qué tecla manda cada uno al
    // juego. 0 = comportamiento normal (subir/bajar el volumen del celular).
    // Se conserva por compatibilidad; las macros nuevas van abajo y mandan.
    val volUpKey: Int = 0,
    val volDownKey: Int = 0,
    /** Macros creadas por el usuario (secuencias de teclas/ratón). */
    val macros: List<Macro> = emptyList(),
    /** Macro que se lanza con VOL+ / VOL- (vacío = la tecla simple de arriba). */
    val macroVolUpId: String = "",
    val macroVolDownId: String = "",
    // Teclas de la barra superior durante la partida (3 huecos).
    val topKeys: List<Int> = listOf(292, 294, 256),
    /** Si el usuario ya completó o saltó el tutorial de bienvenida. */
    val onboardingDone: Boolean = false
) {
    companion object {
        /** Última versión estable de Minecraft Java (manifiesto de Mojang). */
        const val DEFAULT_VERSION = "26.3"
        val RENDERERS = listOf("GL4ES", "Zinc", "VirGL")
        const val MODE_AUTO = "auto"
        const val MODE_TURBO = "turbo"
        const val MODE_ULTRA = "ultra"
        const val MODE_QUALITY = "quality"
        val PERFORMANCE_MODES = listOf(MODE_AUTO, MODE_TURBO, MODE_ULTRA, MODE_QUALITY)
        val RENDER_SCALES = listOf(0f, 0.50f, 0.60f, 0.70f, 0.85f, 1.0f)
        val FPS_LIMITS = listOf(0, 30, 45, 60, 90, 260)
        const val MIN_RAM = 512
        const val MAX_RAM = 6144
        const val RAM_STEP = 512
    }
}

/**
 * Un botón del mando virtual. La posición se guarda normalizada (0..1) para que
 * el mismo layout sirva en cualquier resolución y en vertical u horizontal.
 */
data class VirtualButton(
    val id: String,
    val label: String,
    val kind: String = KIND_KEY,
    val code: Int,
    val x: Float,
    val y: Float,
    val size: Float = 54f,
    val opacity: Float = 0.85f,
    val color: Long = 0xFF2B2B2B,
    /** Los botones del grupo "move" se ocultan cuando se usa el joystick. */
    val group: String = "",
    /** Forma del botón: cuadrada, redonda o píldora. */
    val shape: String = SHAPE_SQUARE,
    /** Tamaño de la letra en sp. */
    val fontSize: Float = 13f,
    /** Borde visible alrededor del botón. */
    val outline: Boolean = true,
    /** Vibración corta al pulsarlo. */
    val vibrate: Boolean = false,
    /** Giro en grados, para botones inclinados. */
    val rotation: Float = 0f
) {
    companion object {
        const val KIND_KEY = "key"
        const val KIND_MOUSE = "mouse"
        /** Teclas del sistema: suben y bajan el volumen del celular. */
        const val KIND_MEDIA = "media"

        const val SHAPE_SQUARE = "square"
        const val SHAPE_ROUND = "round"
        const val SHAPE_PILL = "pill"

        const val GROUP_NONE = ""
        const val GROUP_MOVE = "move"
        const val GROUP_ACTION = "action"

        const val MEDIA_VOL_UP = 24
        const val MEDIA_VOL_DOWN = 25

        fun defaults(): List<VirtualButton> = buildList {
            // Movimiento, a la izquierda y a la altura del pulgar.
            add(VirtualButton("w", "W", KIND_KEY, 87, 0.105f, 0.62f, 52f, 0.85f, 0xFF2B2B2BL, GROUP_MOVE))
            add(VirtualButton("a", "A", KIND_KEY, 65, 0.060f, 0.78f, 52f, 0.85f, 0xFF2B2B2BL, GROUP_MOVE))
            add(VirtualButton("s", "S", KIND_KEY, 83, 0.105f, 0.92f, 52f, 0.85f, 0xFF2B2B2BL, GROUP_MOVE))
            add(VirtualButton("d", "D", KIND_KEY, 68, 0.150f, 0.78f, 52f, 0.85f, 0xFF2B2B2BL, GROUP_MOVE))
            add(
                VirtualButton(
                    "shift", "SHIFT", KIND_KEY, 340, 0.200f, 0.62f, 46f, 0.75f,
                    0xFF3E3E3EL, GROUP_MOVE, fontSize = 9f
                )
            )
            // Acciones, a la derecha.
            add(VirtualButton("jump", "JUMP", KIND_KEY, 32, 0.860f, 0.58f, 58f, 0.85f, 0xFF43A047L))
            add(VirtualButton("pri", "CLIC", KIND_MOUSE, 0, 0.880f, 0.82f, 58f, 0.85f, 0xFFE53935L))
            add(VirtualButton("sec", "DER", KIND_MOUSE, 1, 0.955f, 0.68f, 52f, 0.85f, 0xFF1E88E5L))
            add(VirtualButton("inv", "INV", KIND_KEY, 69, 0.795f, 0.84f, 52f, 0.85f, 0xFF2B2B2BL))
            // Números 1 a 9 en una fila cómoda arriba, para elegir el ítem de
            // la hotbar sin apartar los pulgares del mando.
            for (n in 1..9) {
                add(
                    VirtualButton(
                        "num$n", "$n", KIND_KEY, 47 + n,
                        0.315f + (n - 1) * 0.0435f, 0.150f,
                        44f, 0.85f, 0xFF37474FL, fontSize = 15f
                    )
                )
            }
        }

        /** Nombre corto de una tecla, para pintarla en un botón. */
        fun keyLabel(code: Int): String =
            KEY_CHOICES.firstOrNull { it.second == code }?.first ?: code.toString()

        /** Clic de rueda (botón central del ratón). */
        const val MOUSE_MIDDLE = 2
        /** Códigos propios de la rueda: no son botones del ratón. */
        const val MOUSE_SCROLL_UP = 3
        const val MOUSE_SCROLL_DOWN = 4

        /**
         * Teclas disponibles, con los códigos de GLFW que espera el juego.
         * Están todas las que se usan en Minecraft: letras, números, funciones,
         * flechas, modificadores y signos de puntuación.
         */
        val KEY_CHOICES: List<Pair<String, Int>> = listOf(
            "ESPACIO" to 32,
            "ENTER" to 257,
            "TAB" to 258,
            "BACKSPACE" to 259,
            "ESC" to 256,
            "SHIFT" to 340,
            "CTRL" to 341,
            "ALT" to 342,
            "SUPR" to 261,
            "INSERT" to 260,
            "INICIO" to 268,
            "FIN" to 269,
            "REPAG" to 266,
            "AVPAG" to 267,
            "IZQ" to 263,
            "DER" to 262,
            "ARRIBA" to 265,
            "ABAJO" to 264,
            "BLOQ MAYUS" to 280,
            "-" to 45,
            "=" to 61,
            "[" to 91,
            "]" to 93,
            "\\" to 92,
            ";" to 59,
            "'" to 39,
            "`" to 96,
            "," to 44,
            "." to 46,
            "/" to 47
        ) + (0..25).map { i ->
            ('A' + i).toString() to ('A'.code + i)
        } + (0..9).map { i ->
            ("0" + i).toString() to ('0'.code + i)
        } + (1..12).map { i ->
            "F$i" to (289 + i)
        }

        val MOUSE_CHOICES: List<Pair<String, Int>> = listOf(
            "CLIC IZQ" to 0,
            "CLIC DER" to 1,
            "CLIC CENTRAL" to MOUSE_MIDDLE,
            "RUEDA ARRIBA" to MOUSE_SCROLL_UP,
            "RUEDA ABAJO" to MOUSE_SCROLL_DOWN
        )

        /**
         * Controles del sistema que no van al juego: suben y bajan el volumen
         * del teléfono desde la propia partida, sin salir a los botones físicos.
         */
        val MEDIA_CHOICES: List<Pair<String, Int>> = listOf(
            "VOL+" to MEDIA_VOL_UP,
            "VOL-" to MEDIA_VOL_DOWN
        )
    }
}

/**
 * Un paso de una macro: una tecla, un clic de ratón, un giro de rueda o una
 * espera. Las macros se lanzan con los botones de volumen del celular y sirven
 * para hacer en un toque lo que en Minecraft pide varios (poner un bloque y
 * pulsar la hotbar, abrir el inventario y ordenar, etc.).
 */
data class MacroStep(
    val tipo: String = TIPO_TECLA,
    /** Código de la tecla (GLFW) o del botón del ratón según [tipo]. */
    val valor: Int = 0,
    /** Milisegundos: duración de la pulsación o de la espera. */
    val ms: Int = 120
) {
    companion object {
        const val TIPO_TECLA = "tecla"
        const val TIPO_MANTENER = "mantener"
        const val TIPO_RATON = "raton"
        const val TIPO_RUEDA = "rueda"
        const val TIPO_ESPERA = "espera"

        val TIPOS = listOf(TIPO_TECLA, TIPO_MANTENER, TIPO_RATON, TIPO_RUEDA, TIPO_ESPERA)
    }

    /** Texto corto que se pinta en el editor, tipo «TECLA T · 120 ms». */
    val descripcion: String
        get() = when (tipo) {
            TIPO_ESPERA -> "ESPERAR ${ms} ms"
            TIPO_RATON -> "CLIC ${VirtualButton.MOUSE_CHOICES.firstOrNull { it.second == valor }?.first ?: valor}"
            TIPO_RUEDA -> if (valor >= 0) "RUEDA ARRIBA" else "RUEDA ABAJO"
            TIPO_MANTENER -> "MANTENER ${VirtualButton.keyLabel(valor)} · $ms ms"
            else -> "TECLA ${VirtualButton.keyLabel(valor)}"
        }
}

/** Secuencia de pasos que se ejecuta de golpe desde un botón de volumen. */
data class Macro(
    val id: String,
    val nombre: String,
    val pasos: List<MacroStep> = emptyList()
) {
    companion object {
        fun nueva(nombre: String): Macro =
            Macro("mk_" + System.currentTimeMillis(), nombre.ifBlank { "Macro" })
    }
}

/** Guarda y recupera macros en preferencias (JSON dentro de un string). */
object MacroCodec {

    fun encode(macros: List<Macro>): String {
        val array = org.json.JSONArray()
        macros.forEach { macro ->
            val pasos = org.json.JSONArray()
            macro.pasos.forEach { paso ->
                pasos.put(
                    org.json.JSONObject()
                        .put("t", paso.tipo)
                        .put("v", paso.valor)
                        .put("ms", paso.ms)
                )
            }
            array.put(
                org.json.JSONObject()
                    .put("id", macro.id)
                    .put("nombre", macro.nombre)
                    .put("pasos", pasos)
            )
        }
        return array.toString()
    }

    fun decode(texto: String?): List<Macro> {
        if (texto.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = org.json.JSONArray(texto)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val id = obj.optString("id").ifBlank { return@mapNotNull null }
                val pasos = obj.optJSONArray("pasos") ?: org.json.JSONArray()
                Macro(
                    id = id,
                    nombre = obj.optString("nombre", "Macro"),
                    pasos = (0 until pasos.length()).mapNotNull { j ->
                        val p = pasos.optJSONObject(j) ?: return@mapNotNull null
                        MacroStep(
                            tipo = p.optString("t", MacroStep.TIPO_TECLA),
                            valor = p.optInt("v", 0),
                            ms = p.optInt("ms", 120)
                        )
                    }
                )
            }
        }.getOrDefault(emptyList())
    }
}
