package com.zyrovent.glauncher.launch

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor de periféricos de hardware (Mando / Gamepad, Teclado físico, Ratón / Mouse).
 * Detecta actividad de hardware y notifica para poder ocultar automáticamente
 * los botones táctiles que tapen la pantalla.
 */
object HardwareInputManager {

    /** Indica si hay un mando físico (gamepad/joystick), teclado o mouse físico enviando actividad */
    private val _hardwareActive = MutableStateFlow(false)
    val hardwareActive: StateFlow<Boolean> = _hardwareActive.asStateFlow()

    /** Momento del último evento de un mando/teclado físico. */
    private var ultimoEventoMs = 0L

    /**
     * Macros de los botones físicos de volumen (VOL+ / VOL-) del celular.
     * 0 = comportamiento normal (subir o bajar el volumen). Cualquier otro
     * valor es la tecla GLFW que se manda al juego mientras esté en marcha.
     */
    @Volatile var volUpMacro: Int = 0
    @Volatile var volDownMacro: Int = 0

    /** Macros completas de VOL+ / VOL-; si existen mandan sobre [volUpMacro]. */
    @Volatile var macroVolUp: com.zyrovent.glauncher.data.Macro? = null
    @Volatile var macroVolDown: com.zyrovent.glauncher.data.Macro? = null

    /** Se avisa a la interfaz cuando el juego pide escribir (chat). */
    @Volatile var alPedirTeclado: (() -> Unit)? = null

    fun setHardwareActive(active: Boolean) {
        _hardwareActive.value = active
    }

    /**
     * Milisegundos desde la última tecla o eje del mando. Sirve para devolver
     * los controles táctiles cuando alguien conectó un mando, lo probó y siguió
     * jugando con el dedo: antes se quedaban escondidos para siempre y parecía
     * que el gamepad había desaparecido.
     */
    fun msSinUso(): Long =
        if (ultimoEventoMs == 0L) Long.MAX_VALUE else System.currentTimeMillis() - ultimoEventoMs

    /** Mapeo de KeyEvent de Android a teclas GLFW */
    fun mapAndroidKeyToGlfw(keyCode: Int): Int? {
        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> GameWindow.KEY_SPACE
            KeyEvent.KEYCODE_A -> GameWindow.KEY_A
            KeyEvent.KEYCODE_D -> GameWindow.KEY_D
            KeyEvent.KEYCODE_E -> GameWindow.KEY_E
            KeyEvent.KEYCODE_Q -> GameWindow.KEY_Q
            KeyEvent.KEYCODE_S -> GameWindow.KEY_S
            KeyEvent.KEYCODE_T -> GameWindow.KEY_T
            KeyEvent.KEYCODE_W -> GameWindow.KEY_W
            KeyEvent.KEYCODE_ESCAPE -> GameWindow.KEY_ESCAPE
            KeyEvent.KEYCODE_F3 -> GameWindow.KEY_F3
            KeyEvent.KEYCODE_F5 -> GameWindow.KEY_F5
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> GameWindow.KEY_LEFT_SHIFT
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> GameWindow.KEY_LEFT_CONTROL

            // Mapeo básico de botones de Mando (Gamepad)
            KeyEvent.KEYCODE_BUTTON_A -> GameWindow.KEY_SPACE // Salto
            KeyEvent.KEYCODE_BUTTON_B -> GameWindow.KEY_LEFT_SHIFT // Agacharse
            KeyEvent.KEYCODE_BUTTON_X -> GameWindow.KEY_E // Inventario
            KeyEvent.KEYCODE_BUTTON_Y -> GameWindow.KEY_Q // Tirar ítem
            KeyEvent.KEYCODE_BUTTON_L1 -> GameWindow.MOUSE_BUTTON_RIGHT // Secundario / Usar
            KeyEvent.KEYCODE_BUTTON_R1 -> GameWindow.MOUSE_BUTTON_LEFT // Primario / Atacar
            KeyEvent.KEYCODE_BUTTON_START -> GameWindow.KEY_ESCAPE // Pausa
            KeyEvent.KEYCODE_BUTTON_SELECT -> GameWindow.KEY_F3 // Debug

            // Cruceta D-Pad del mando
            KeyEvent.KEYCODE_DPAD_UP -> GameWindow.KEY_W
            KeyEvent.KEYCODE_DPAD_DOWN -> GameWindow.KEY_S
            KeyEvent.KEYCODE_DPAD_LEFT -> GameWindow.KEY_A
            KeyEvent.KEYCODE_DPAD_RIGHT -> GameWindow.KEY_D

            else -> null
        }
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        // Teclado virtual (el del sistema o un IME): sus teclas las escribe el
        // campo de texto de la app. Antes se reenviaban al juego y además
        // contaban como "mando conectado", así que escribir en el chat movía
        // al personaje y escondía los controles táctiles.
        val delTecladoVirtual = event.deviceId < 0 ||
            (event.flags and KeyEvent.FLAG_SOFT_KEYBOARD) != 0
        if (delTecladoVirtual) return false

        // Las teclas de volumen del propio celular NUNCA cuentan como mando
        // físico: antes, al pulsar VOL, el launcher se pasaba a "modo mando" y
        // escondía los controles táctiles.
        val deVolumen = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (deVolumen) {
            val esSubir = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            val macroCompuesta = if (esSubir) macroVolUp else macroVolDown
            val macro = if (esSubir) volUpMacro else volDownMacro
            // Fuera de la partida (o sin macro) el volumen funciona normal.
            if (!GameWindow.ready) return false
            if (macroCompuesta != null) {
                if (event.action == KeyEvent.ACTION_DOWN) MacroRunner.ejecutar(macroCompuesta)
                return true
            }
            if (macro == 0) return false
            GameWindow.sendKey(macro, event.action == KeyEvent.ACTION_DOWN)
            return true
        }

        val source = event.source
        val isGamepad = (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isKeyboard = (source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        // deviceId 0 es el teclado propio del teléfono: sus teclas (volumen,
        // atrás, brillo...) no son un mando conectado, y un teclado virtual
        // llega con deviceId negativo.
        val externo = event.deviceId > 0

        if ((isGamepad || isKeyboard) && externo) {
            _hardwareActive.value = true
            ultimoEventoMs = System.currentTimeMillis()
        }

        val glfwKey = mapAndroidKeyToGlfw(event.keyCode) ?: return false
        val isDown = event.action == KeyEvent.ACTION_DOWN

        // La T abre el chat del juego: si la pulsa el teclado físico, también
        // se abre el teclado del usuario.
        if (isDown && glfwKey == GameWindow.KEY_T) alPedirTeclado?.invoke()

        // Si es un botón mapeado al ratón (ej: L1 / R1)
        if (event.keyCode == KeyEvent.KEYCODE_BUTTON_L1 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R1) {
            val mouseBtn = if (event.keyCode == KeyEvent.KEYCODE_BUTTON_R1) GameWindow.MOUSE_BUTTON_LEFT else GameWindow.MOUSE_BUTTON_RIGHT
            GameWindow.sendMouseButton(mouseBtn, isDown)
            return true
        }

        GameWindow.sendKey(glfwKey, isDown)
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val source = event.source
        val isGamepadOrJoy = (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val isMouse = (source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE

        if (isGamepadOrJoy || isMouse) {
            _hardwareActive.value = true
            ultimoEventoMs = System.currentTimeMillis()
        }

        // Manejo de ejes del joystick analógico físico
        if (isGamepadOrJoy && event.action == MotionEvent.ACTION_MOVE) {
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val y = event.getAxisValue(MotionEvent.AXIS_Y)
            val deadzone = 0.25f

            // W / S
            if (y < -deadzone) {
                GameWindow.sendKey(GameWindow.KEY_W, true)
                GameWindow.sendKey(GameWindow.KEY_S, false)
            } else if (y > deadzone) {
                GameWindow.sendKey(GameWindow.KEY_S, true)
                GameWindow.sendKey(GameWindow.KEY_W, false)
            } else {
                GameWindow.sendKey(GameWindow.KEY_W, false)
                GameWindow.sendKey(GameWindow.KEY_S, false)
            }

            // A / D
            if (x < -deadzone) {
                GameWindow.sendKey(GameWindow.KEY_A, true)
                GameWindow.sendKey(GameWindow.KEY_D, false)
            } else if (x > deadzone) {
                GameWindow.sendKey(GameWindow.KEY_D, true)
                GameWindow.sendKey(GameWindow.KEY_A, false)
            } else {
                GameWindow.sendKey(GameWindow.KEY_A, false)
                GameWindow.sendKey(GameWindow.KEY_D, false)
            }
            return true
        }

        return false
    }
}
