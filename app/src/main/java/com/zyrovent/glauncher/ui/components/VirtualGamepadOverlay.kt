package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.Screen
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyrovent.glauncher.ui.screens.MusicViewModel
import com.zyrovent.glauncher.data.LauncherSettings
import com.zyrovent.glauncher.data.ShopStore
import com.zyrovent.glauncher.data.StoredShopItem
import com.zyrovent.glauncher.data.VirtualButton
import com.zyrovent.glauncher.data.VirtualButtonCodec
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.text.selection.SelectionContainer
import com.zyrovent.glauncher.launch.GameWindow
import com.zyrovent.glauncher.launch.HardwareInputManager
import com.zyrovent.glauncher.launch.LanHostManager
import com.zyrovent.glauncher.launch.LanHostInfo
import com.zyrovent.glauncher.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun VirtualGamepadOverlay(
    modifier: Modifier = Modifier,
    settings: LauncherSettings = LauncherSettings(),
    musicVm: MusicViewModel? = null,
    onUpdateSettings: (LauncherSettings) -> Unit = {},
    onNavigate: (Screen) -> Unit = {},
    onExitGame: () -> Unit
) {
    var cursorX by remember { mutableStateOf(500f) }
    var cursorY by remember { mutableStateOf(500f) }
    // Última posición tocada: el juego coloca ahí el ratón y recibe el clic.
    var touchCursor by remember { mutableStateOf<Offset?>(null) }
    val tapScope = rememberCoroutineScope()

    // Estados de modales dentro de la partida
    var showMenuModal by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf<String?>(null) } // null = Menú 3 botones, "SETTINGS", "MUSIC"
    var isEditingLayout by remember { mutableStateOf(false) } // Modo acomodador de UI
    // Cada botón es independiente y se puede mover, redimensionar y reasignar.
    var buttons by remember(settings.virtualButtons) {
        // Nunca se queda sin mandos: si no hay layout guardado se usan los
        // botones por defecto en vez de una pantalla vacía.
        mutableStateOf(settings.virtualButtons.ifEmpty { VirtualButton.defaults() })
    }
    var editingButton by remember { mutableStateOf<VirtualButton?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    // Casilla de la barra superior que se está reasignando (0, 1 o 2).
    var topEditSlot by remember { mutableStateOf<Int?>(null) }
    var showPresets by remember { mutableStateOf(false) }
    // Arrastrando un botón en modo edición: se esconde la barra de arriba para
    // ver bien el hueco donde queda.
    var arrastrandoBoton by remember { mutableStateOf(false) }
    var showJoystickSheet by remember { mutableStateOf(false) }
    // Nombre con el que se publica el layout actual en la Tienda.
    var hudName by remember { mutableStateOf("") }
    var hudStatus by remember { mutableStateOf<String?>(null) }
    var gyroOn by remember(settings.gyroEnabled) { mutableStateOf(settings.gyroEnabled) }
    var gyroSens by remember(settings.gyroSensitivity) { mutableFloatStateOf(settings.gyroSensitivity) }
    // Cajas de los botones del mando: el dedo que cae sobre uno es del botón y
    // el que cae en zona libre es de la cámara. Con esto se puede mantener
    // GOLPEAR con un dedo y girar la vista con el otro, o mover el mismo dedo.
    var zonasBotones by remember { mutableStateOf(emptyList<androidx.compose.ui.geometry.Rect>()) }
    val zonasActuales = rememberUpdatedState(zonasBotones)
    var dpadOffset by remember(settings.dpadOffsetX, settings.dpadOffsetY) {
        mutableStateOf(Offset(settings.dpadOffsetX, settings.dpadOffsetY))
    }

    var mouseSensitivity by remember(settings.mouseSensitivity) { mutableFloatStateOf(settings.mouseSensitivity) }
    // Ajustes finos del joystick y de la cámara, editables en partida.
    var joyDeadzone by remember(settings.joyDeadzone) { mutableFloatStateOf(settings.joyDeadzone) }
    var sprintPush by remember(settings.sprintOnFullPush) { mutableStateOf(settings.sprintOnFullPush) }
    var invertY by remember(settings.invertCameraY) { mutableStateOf(settings.invertCameraY) }
    var buttonOpacity by remember(settings.controlsOpacity) { mutableFloatStateOf(settings.controlsOpacity) }
    var controlsScale by remember(settings.controlsScale) { mutableFloatStateOf(settings.controlsScale) }
    var useJoystick by remember(settings.useJoystick) { mutableStateOf(settings.useJoystick) }
    var joystickFloating by remember(settings.joystickFloating) { mutableStateOf(settings.joystickFloating) }
    var joystickSize by remember(settings.joystickSize) { mutableFloatStateOf(settings.joystickSize) }
    var joystickGuides by remember(settings.joystickGuides) { mutableStateOf(settings.joystickGuides) }
    var joystickHaptics by remember(settings.joystickHaptics) { mutableStateOf(settings.joystickHaptics) }
    var currentTab by remember { mutableStateOf(0) }
    // Ocultar controles táctiles si hay hardware externo conectado o si el usuario los oculta
    val hardwareActive by HardwareInputManager.hardwareActive.collectAsState()
    var hideTouchControls by remember { mutableStateOf(false) }
    val touchControlsVisible = !hideTouchControls && !hardwareActive

    // Si el mando físico lleva 25 s sin usarse, los controles táctiles vuelven
    // solos. Antes un roce en un mando o un teclado los ocultaba para siempre y
    // parecía que el gamepad del launcher había desaparecido.
    LaunchedEffect(hardwareActive) {
        while (hardwareActive) {
            delay(4000)
            if (HardwareInputManager.msSinUso() > 25_000L) {
                HardwareInputManager.setHardwareActive(false)
                break
            }
        }
    }

    // Pista en el log si alguien reporta que no ve los controles.
    LaunchedEffect(buttons.size, touchControlsVisible) {
        android.util.Log.i(
            "GLauncher-Controles",
            "Mando: ${buttons.size} botones · visible=$touchControlsVisible · " +
                "táctilOculto=$hideTouchControls · hardware=$hardwareActive · escala=$controlsScale"
        )
    }

    // Servidor / partida en LAN activa
    val activeLanHost by LanHostManager.activeHost.collectAsState()
    var showLanModal by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Mientras se juega se escuchan los anuncios LAN de la red: así el panel
    // puede decir a qué IP y puerto conectarse desde otro celular o desde el PC.
    DisposableEffect(Unit) {
        LanHostManager.empezarDeteccion(context)
        onDispose { LanHostManager.pararDeteccion() }
    }

    // Aviso flotante (estilo iPhone) cuando Minecraft abre un mundo en LAN.
    // Antes se abría el panel entero y tapaba la partida justo al empezar.
    var bannerLan by remember { mutableStateOf<com.zyrovent.glauncher.launch.LanHostInfo?>(null) }
    LaunchedEffect(activeLanHost?.port) {
        val info = activeLanHost
        if (info != null) {
            bannerLan = info
            delay(8000)
            if (bannerLan?.port == info.port) bannerLan = null
        } else {
            bannerLan = null
        }
    }
    val gssTheme = com.zyrovent.glauncher.gss.LocalGssTheme.current
    val effectiveOpacity = gssTheme.camposTexto.opacidad ?: buttonOpacity
    // En tablets el mismo mando queda diminuto: la pantalla es más ancha pero
    // los dedos no, así que todo (botones, joystick y barra) crece un poco
    // según lo ancha que sea la pantalla. En un móvil normal el factor es 1 y
    // nada cambia.
    val anchoPantallaDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val factorTablet = when {
        anchoPantallaDp >= 1280 -> 1.35f
        anchoPantallaDp >= 1024 -> 1.22f
        anchoPantallaDp >= 900 -> 1.12f
        else -> 1f
    }
    val effectiveScale = controlsScale * factorTablet
    // Teclado del sistema para escribir en el chat del juego.
    var showKeyboard by remember { mutableStateOf(false) }

    // El chat del juego pide teclado: se abre el del usuario sin botones de por
    // medio (antes había que pulsar CHAT y luego escribir en un panel enorme).
    DisposableEffect(Unit) {
        TecladoJuego.pedir = { showKeyboard = true }
        HardwareInputManager.alPedirTeclado = { showKeyboard = true }
        onDispose {
            TecladoJuego.pedir = null
            HardwareInputManager.alPedirTeclado = null
        }
    }
    // Atrás (o el gesto del celular) cierra primero lo que esté abierto dentro
    // de la partida: teclado, editor, paneles… Solo cuando no queda nada cae
    // en el aviso de «¿cerrar Minecraft?» de LauncherRoot.
    androidx.activity.compose.BackHandler(
        enabled = showKeyboard || isEditingLayout || editingButton != null ||
            showLanModal || activeModal != null || showMenuModal || showAddSheet ||
            showPresets || showJoystickSheet || topEditSlot != null
    ) {
        when {
            showKeyboard -> showKeyboard = false
            editingButton != null -> editingButton = null
            showAddSheet -> showAddSheet = false
            showPresets -> showPresets = false
            showJoystickSheet -> showJoystickSheet = false
            topEditSlot != null -> topEditSlot = null
            isEditingLayout -> isEditingLayout = false
            showLanModal -> showLanModal = false
            activeModal != null -> activeModal = null
            showMenuModal -> showMenuModal = false
        }
    }

    // Estado real de captura del ratón en el juego: en partida la cámara va
    // relativa y sin puntero en pantalla; en menús e inventarios se dibuja el
    // puntero y un toque lo coloca donde tocas.
    // Zona muerta del sistema: franja del panel de navegación (medida en el
    // dispositivo: 80 px abajo y 32 px en cada lado sobre un panel de
    // 1560x720). Ahí los gestos los come Android, así que si se usan para la
    // cámara el puntero salta solo y parece que el mouse se "pega".
    val densidad = LocalDensity.current
    val insetsNav = WindowInsets.navigationBars
    val zonaInferiorPx = maxOf(
        with(densidad) { insetsNav.getBottom(this).toFloat() },
        with(densidad) { 24.dp.toPx() }
    )
    val zonaLateralPx = maxOf(
        maxOf(
            insetsNav.getLeft(densidad, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat(),
            insetsNav.getRight(densidad, androidx.compose.ui.unit.LayoutDirection.Ltr).toFloat()
        ),
        with(densidad) { 12.dp.toPx() }
    )
    var isGrabbing by remember { mutableStateOf(false) }
    // Lectura del estado de captura sin reiniciar el gesto: antes, al detectar
    // el grab, el pointerInput se recreaba y la cámara se soltaba a medio giro.
    val grabbingState = rememberUpdatedState(isGrabbing)
    LaunchedEffect(Unit) {
        while (true) {
            val grabbing = GameWindow.isGrabbing()
            if (grabbing != isGrabbing) {
                isGrabbing = grabbing
                if (!grabbing) touchCursor = Offset(cursorX, cursorY)
            }
            delay(180)
        }
    }

    // Giroscopio: inclinar el celular mueve la vista igual que arrastrar el
    // dedo, así se puede andar con el joystick y mirar sin tocar la pantalla.
    // Se apaga al entrar al editor de controles para poder colocar botones.
    DisposableEffect(settings.gyroEnabled, settings.gyroSensitivity, settings.invertCameraY, isEditingLayout) {
        val usar = settings.gyroEnabled && !isEditingLayout
        if (usar) {
            com.zyrovent.glauncher.util.Giro.iniciar(
                context,
                settings.gyroSensitivity
            ) { dx, dy ->
                cursorX += dx
                cursorY += dy * (if (settings.invertCameraY) -1f else 1f)
                touchCursor = Offset(cursorX, cursorY)
                GameWindow.sendCursorPos(cursorX, cursorY)
            }
        }
        onDispose { com.zyrovent.glauncher.util.Giro.detener() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Fondo transparente: debajo está la superficie del juego.
            // Un fondo opaco aquí tapaba Minecraft por completo.
            // Un único gesto para todo: antes había un detector de toque y otro
            // de arrastre compitiendo, y el tap se comía el gesto (no se podía
            // girar la cámara mientras se andaba). Ahora se espera el primer
            // movimiento: si pasa del umbral es arrastre (cámara), si no es tap.
            //
            // En partida el ratón está capturado y el puntero NO se teletransporta
            // al punto tocado: ese salto era el que volvía loca la cámara al
            // golpear. En un menú sí se coloca, que es como se navega el juego.
            // Cada dedo es independiente: este gesto atiende SOLO el suyo y no
            // se cancela porque aparezca otro (joystick, un botón, un segundo
            // dedo libre). Ese cancelado era el que en 1.8.9 dejaba la vista
            // clavada mientras se andaba con el mando.
            .pointerInput(mouseSensitivity, settings.invertCameraY) {
                // UN solo bucle, de por vida: el gesto no se cancela nunca.
                // Antes cada dedo abría su turno y, al soltar la cámara o al
                // tocar un botón, el bloque se salía con estado a medias; el
                // siguiente dedo heredaba ese estado (posición e id viejos) y la
                // vista se quedaba clavada. Ahora el dedo de la cámara tiene sus
                // propias variables y se reinician cada vez que se apoya.
                awaitPointerEventScope {
                    var camId: PointerId? = null
                    var last = Offset.Zero
                    var total = Offset.Zero
                    var dragged = false
                    var enZonaMuerta = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val id = camId

                        // Ningún dedo de cámara: se toma el primero que aparezca
                        // SIN consumir. El joystick y los botones consumen el
                        // suyo, así que nunca se confunden con la vista (antes
                        // el mando podía arrebatar el dedo del botón).
                        if (id == null) {
                            val cand = event.changes.firstOrNull { change ->
                                change.pressed && !change.previousPressed && !change.isConsumed &&
                                    zonasActuales.value.none { it.contains(change.position) }
                            } ?: continue
                            camId = cand.id
                            last = cand.position
                            total = Offset.Zero
                            dragged = false
                            // Si el dedo cae en la franja del sistema se deja
                            // pasar el toque pero no se arrastra la cámara.
                            enZonaMuerta = cand.position.y >= size.height - zonaInferiorPx ||
                                cand.position.x <= zonaLateralPx ||
                                cand.position.x >= size.width - zonaLateralPx
                            // Al apoyar el dedo NO se mueve el puntero (ese salto
                            // era el que dejaba el ratón "pegado").
                            touchCursor = Offset(cursorX, cursorY)
                            continue
                        }

                        val change = event.changes.firstOrNull { it.id == id }
                        if (change == null) {
                            camId = null
                            continue
                        }

                        // Dedo levantado: si no arrastró, es un clic.
                        if (!change.pressed) {
                            if (!dragged) {
                                if (!grabbingState.value) {
                                    cursorX = change.position.x
                                    cursorY = change.position.y
                                    touchCursor = Offset(cursorX, cursorY)
                                    GameWindow.sendCursorPos(cursorX, cursorY)
                                }
                                GameWindow.sendMouseButton(GameWindow.MOUSE_BUTTON_LEFT, isDown = true)
                                GameWindow.sendMouseButton(GameWindow.MOUSE_BUTTON_LEFT, isDown = false)
                            }
                            camId = null
                            continue
                        }

                        // Otro control se quedó el dedo: se ignora el evento pero
                        // NO se suelta el dedo, para poder seguir girando cuando
                        // ese botón se levante.
                        if (change.isConsumed) continue

                        val delta = change.position - last
                        last = change.position
                        if (delta == Offset.Zero) continue
                        total += delta
                        if (!dragged && total.getDistance() > viewConfiguration.touchSlop) {
                            dragged = true
                        }
                        if (!dragged || enZonaMuerta) continue

                        change.consume()
                        // Siempre relativo: en partida mueve la cámara y en menús
                        // funciona como un ratón.
                        cursorX += delta.x * mouseSensitivity
                        cursorY += delta.y * mouseSensitivity *
                            (if (settings.invertCameraY) -1f else 1f)
                        // Sin recortar a los bordes: si no, la cámara se quedaba
                        // clavada al llegar al margen.
                        touchCursor = Offset(cursorX, cursorY)
                        GameWindow.sendCursorPos(cursorX, cursorY)
                    }
                }
            }
            // AVISO: aquí vivía la rueda del ratón de dos dedos. Se quitó porque
            // ese gesto consumía TODOS los punteros en cuanto aparecía un segundo
            // dedo libre, y el dedo de la cámara (que sí estaba arrastrando) se
            // quedaba congelado a media partida: era el "cursor se pega".
            // La rueda vuelve con un botón propio cuando toque, no robando dedos.
    ) {
        // Puntero del ratón virtual: flecha blanca tipo escritorio.
        // En partida NO se dibuja (ahí manda la mira del juego) y el movimiento
        // es relativo; en inventarios, menús y GUIs aparece la flecha y el
        // puntero se coloca donde tocas, como un ratón de verdad.
        if (!isGrabbing) {
            // En partida el puntero puede quedar fuera de pantalla (es relativo);
            // al dibujarlo se recorta para que siempre se vea.
            val crudo = touchCursor ?: Offset(cursorX, cursorY)
            Canvas(Modifier.fillMaxSize()) {
                val cursor = Offset(
                    crudo.x.coerceIn(0f, size.width),
                    crudo.y.coerceIn(0f, size.height)
                )
                // Cursor minimalista: una cruz fina con un punto en el centro.
                // Nada de flechas grandes ni aros: tapa menos el inventario y
                // sigue siendo exacto para dar clics en las casillas.
                val arm = 9f
                val gap = 2.5f
                val outline = Color.Black.copy(alpha = 0.45f)
                val brazos = listOf(
                    Offset(cursor.x - arm, cursor.y) to Offset(cursor.x - gap, cursor.y),
                    Offset(cursor.x + gap, cursor.y) to Offset(cursor.x + arm, cursor.y),
                    Offset(cursor.x, cursor.y - arm) to Offset(cursor.x, cursor.y - gap),
                    Offset(cursor.x, cursor.y + gap) to Offset(cursor.x, cursor.y + arm)
                )
                brazos.forEach { (a, b) ->
                    drawLine(outline, a, b, strokeWidth = 3.6f, cap = StrokeCap.Round)
                    drawLine(Color.White, a, b, strokeWidth = 1.3f, cap = StrokeCap.Round)
                }
                drawCircle(outline, radius = 2.6f, center = cursor)
                drawCircle(Color.White, radius = 1.3f, center = cursor)
            }
        }

        // --- Barra Superior (F3, F5, Teclado, Pausa/ESC, Tuerca de Ajustes, Salir) ---
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tres teclas configurables: se tocan para usarlas y se mantienen
            // pulsadas para cambiarles la tecla.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.topKeys.forEachIndexed { indice, tecla ->
                    GamepadKeyButton(
                        text = VirtualButton.keyLabel(tecla),
                        key = tecla,
                        width = 62.dp * factorTablet,
                        height = 36.dp * factorTablet,
                        opacity = buttonOpacity,
                        onLongPress = { topEditSlot = indice }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {

                // Botón indicador de LAN (visible si hay partida LAN o para abrir panel LAN)
                if (activeLanHost != null) {
                    Box(
                        modifier = Modifier
                            .height(36.dp * factorTablet)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF00796B).copy(alpha = 0.9f))
                            .border(1.dp, BedrockGreen, RoundedCornerShape(6.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { showLanModal = true })
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PixelIcon(art = IconWorld, size = 14.dp, tint = BedrockGreen)
                            Text(
                                text = "LAN :${activeLanHost?.port}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Teclado propio: abre el chat del juego y el teclado de la app
                // (el del sistema no manda teclas a Minecraft).
                Box(
                    modifier = Modifier
                        .size(36.dp * factorTablet)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF2B2B2B).copy(alpha = 0.9f))
                        .border(1.dp, BedrockBorderSoft, RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = {
                                GameWindow.sendKey(GameWindow.KEY_T, isDown = true)
                                GameWindow.sendKey(GameWindow.KEY_T, isDown = false)
                                showKeyboard = true
                            })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SvgIcon(R.drawable.ic_keyboard, size = 20.dp, tint = BedrockGold)
                }

                // Botón minimalista: SOLO la tuerca de ajustes limpia
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF2B2B2B).copy(alpha = 0.9f))
                        .border(1.dp, BedrockBorderSoft, RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { showMenuModal = true })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    PixelPng(R.drawable.ico_settings, size = 20.dp, tint = BedrockGold)
                }

            }
        }

        // --- CONTROLES VIRTUALES: cada botón es independiente y editable ---
        if (touchControlsVisible || isEditingLayout) {
            if (useJoystick) {
                // Flotante: la zona de toque es media pantalla abajo a la
                // izquierda, así el pulgar puede apoyar donde le quede cómodo y
                // el círculo nace ahí. Fijo: la cajita de siempre, arrastrable
                // desde el editor de diseño.
                val zonaFlotante = joystickFloating && !isEditingLayout
                var origenZonaJoystick by remember { mutableStateOf(Offset.Zero) }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .onGloballyPositioned { origenZonaJoystick = it.positionInParent() }
                        .then(
                            if (zonaFlotante) {
                                Modifier.fillMaxWidth(0.58f).fillMaxHeight(0.72f)
                            } else {
                                Modifier.offset { IntOffset(dpadOffset.x.toInt(), dpadOffset.y.toInt()) }
                            }
                        )
                        .then(
                            if (isEditingLayout) {
                                Modifier
                                    .border(2.dp, BedrockGold, RoundedCornerShape(8.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            dpadOffset += dragAmount
                                        }
                                    }
                            } else Modifier
                        )
                ) {
                    VirtualJoystick(
                        modifier = if (zonaFlotante) Modifier.fillMaxSize()
                        else Modifier.padding(start = 28.dp, bottom = 28.dp),
                        scale = effectiveScale * joystickSize,
                        opacity = buttonOpacity,
                        // Al acomodar el mando el joystick no debe mover al personaje.
                        editing = isEditingLayout,
                        deadzoneScale = settings.joyDeadzone,
                        sprintEnabled = settings.sprintOnFullPush,
                        floating = zonaFlotante,
                        guides = joystickGuides,
                        haptics = joystickHaptics,
                        origenZona = origenZonaJoystick,
                        onTap = { punto ->
                            // Igual que un clic de la cámara: coloca el puntero
                            // (si no estamos en partida) y hace clic izquierdo.
                            if (!grabbingState.value) {
                                cursorX = punto.x
                                cursorY = punto.y
                                touchCursor = Offset(cursorX, cursorY)
                                GameWindow.sendCursorPos(cursorX, cursorY)
                            }
                            GameWindow.sendMouseButton(GameWindow.MOUSE_BUTTON_LEFT, isDown = true)
                            GameWindow.sendMouseButton(GameWindow.MOUSE_BUTTON_LEFT, isDown = false)
                        }
                    )
                }
            }

            VirtualButtonPad(
                buttons = if (useJoystick) buttons.filter { it.group != "move" } else buttons,
                editing = isEditingLayout,
                scale = effectiveScale,
                globalOpacity = buttonOpacity,
                // Recibe el desplazamiento y suma sobre la posición actual del
                // estado (no sobre la copia capturada por el gesto), así el botón
                // sigue al dedo de verdad al arrastrarlo.
                onMove = { b, dx, dy ->
                    buttons = buttons.map {
                        if (it.id == b.id) {
                            it.copy(
                                x = (it.x + dx).coerceIn(0.02f, 0.98f),
                                y = (it.y + dy).coerceIn(0.03f, 0.97f)
                            )
                        } else {
                            it
                        }
                    }
                },
                onSelect = { editingButton = it },
                // Con golpear o interactuar pulsados, arrastrar ese mismo dedo
                // también gira la cámara: antes se ignoraba en partida (cuando
                // el ratón está capturado) y parecía que el botón la bloqueaba.
                onHoldDrag = { delta ->
                    cursorX += delta.x * mouseSensitivity
                    cursorY += delta.y * mouseSensitivity *
                        (if (settings.invertCameraY) -1f else 1f)
                    touchCursor = Offset(cursorX, cursorY)
                    GameWindow.sendCursorPos(cursorX, cursorY)
                },
                onAreas = { zonasBotones = it },
                onDragging = { arrastrandoBoton = it }
            )
        }

        // Llamada del GChat en curso: barra flotante estilo Discord.
        CallOverlay(compact = true, modifier = Modifier.fillMaxSize())

        // --- BANNER SUPERIOR CUANDO SE ESTÁ EN MODO EDICIÓN DE CONTROLES (ACOMODADOR DE UIS) ---
        if (isEditingLayout) {
            // Dos filas: el título y, debajo, los botones. En una sola fila el
            // banner se salía de la pantalla y el botón de cerrar quedaba fuera.
            AnimatedVisibility(
                visible = !arrastrandoBoton,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xF218181C))
                    .border(1.dp, BedrockGold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelText(
                        text = "MODO EDICIÓN · ARRASTRA PARA MOVER · TOCA PARA EDITAR",
                        color = BedrockGold,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    McButton(
                        text = "✕ CERRAR",
                        onClick = {
                            isEditingLayout = false
                            editingButton = null
                            onUpdateSettings(
                                settings.copy(
                                    virtualButtons = buttons,
                                    dpadOffsetX = dpadOffset.x,
                                    dpadOffsetY = dpadOffset.y
                                )
                            )
                        },
                        tone = McButtonTone.Danger,
                        height = 30.dp
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                McButton(
                    text = "AÑADIR",
                    onClick = { showAddSheet = true },
                    tone = McButtonTone.Primary,
                    height = 32.dp
                )
                McButton(
                    text = "PRESETS",
                    onClick = { showPresets = true },
                    tone = McButtonTone.Ghost,
                    height = 32.dp
                )
                McButton(
                    text = "JOYSTICK",
                    onClick = { showJoystickSheet = true },
                    tone = McButtonTone.Ghost,
                    height = 32.dp
                )
                McButton(
                    text = "REINICIAR",
                    onClick = {
                        dpadOffset = Offset.Zero
                        buttons = VirtualButton.defaults()
                    },
                    tone = McButtonTone.Ghost,
                    height = 32.dp
                )
                McButton(
                    text = "GUARDAR",
                    onClick = {
                        isEditingLayout = false
                        onUpdateSettings(
                            settings.copy(
                                virtualButtons = buttons,
                                dpadOffsetX = dpadOffset.x,
                                dpadOffsetY = dpadOffset.y
                            )
                        )
                    },
                    tone = McButtonTone.Success,
                    height = 32.dp
                )
                }

                // Nombre del HUD. El campo siempre enseña su pista cuando está
                // vacío, para que se sepa dónde escribir antes de publicar.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    McTextField(
                        value = hudName,
                        onValueChange = {
                            hudName = it.take(28)
                            hudStatus = null
                        },
                        placeholder = "NOMBRE DEL HUD · EJ: PVP RÁPIDO",
                        modifier = Modifier.weight(1f),
                        verticalPadding = 10.dp
                    )
                    McButton(
                        text = "PUBLICAR EN LA TIENDA",
                        onClick = {
                            val nombre = hudName.trim().ifBlank {
                                "HUD DE ${buttons.size} BOTONES"
                            }
                            val publicados = ShopStore.load() + StoredShopItem(
                                id = "hud_${System.currentTimeMillis()}",
                                title = nombre,
                                author = "Tú",
                                category = "HUDs",
                                price = 0,
                                description = "${buttons.size} botones · " +
                                    "${buttons.count { it.kind == VirtualButton.KIND_MEDIA }} " +
                                    "de volumen · publicado desde el editor",
                                version = "1.0",
                                primaryColor = Color(0xFF5BC236).toArgb(),
                                secondaryColor = Color(0xFFFFC94D).toArgb(),
                                gssScript = "",
                                hudLayout = VirtualButtonCodec.encode(buttons)
                            )
                            ShopStore.save(publicados)
                            hudStatus = "Publicado en la Tienda: $nombre"
                            hudName = ""
                        },
                        tone = McButtonTone.Success,
                        height = 38.dp
                    )
                }

                hudStatus?.let { texto ->
                    PixelText(
                        text = texto,
                        color = BedrockGold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            }
        }

        // --- MODAL DE MENÚ EN JUEGO (ESTILO POJAV / BEDROCK) ---
        AnimatedVisibility(
            visible = showMenuModal,
            enter = fadeIn(tween(160)) +
                scaleIn(
                    initialScale = 0.94f,
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.97f, animationSpec = tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.85f)
                        )
                    )
                    .pointerInput(Unit) {
                        detectTapGestures { /* Bloquear clics hacia el juego */ }
                    },
                contentAlignment = Alignment.Center
            ) {
                when (activeModal) {
                    null -> PauseMenuHome(
                        version = settings.selectedVersion,
                        cantidadBotones = buttons.size,
                        lanActiva = activeLanHost != null,
                        onHome = {
                            showMenuModal = false
                            onNavigate(Screen.HOME)
                        },
                        onSettings = { activeModal = "SETTINGS" },
                        onLan = {
                            showMenuModal = false
                            showLanModal = true
                        },
                        onMusic = { activeModal = "MUSIC" },
                        onChat = { activeModal = "GCHAT" },
                        onEditControls = {
                            showMenuModal = false
                            isEditingLayout = true
                        },
                        onResume = { showMenuModal = false },
                        onExit = {
                            showMenuModal = false
                            onExitGame()
                        },
                        onClose = { showMenuModal = false }
                    )

                    "SETTINGS" -> {
                        // --- MODAL DEDICADO DE AJUSTES EN PARTIDA (CONTROLES, SENSIBILIDAD, ACCIONES) ---
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .fillMaxHeight(0.88f)
                                .clip(RectangleShape)
                                .background(BedrockPanel)
                                .border(2.dp, BedrockBorder)
                        ) {
                            // Cabecera del Modal de Ajustes
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BedrockBar)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PixelPng(R.drawable.ico_settings, size = 20.dp, tint = BedrockGold)
                                    PixelText(
                                        text = "AJUSTES & CONTROLES VIRTUALES",
                                        color = BedrockText,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }

                                // Botón de volver al menú de pausa
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF333333))
                                        .border(1.dp, BedrockBorder)
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = {
                                                activeModal = null
                                                onUpdateSettings(
                                                    settings.copy(
                                                        useJoystick = useJoystick,
                                                        controlsOpacity = buttonOpacity,
                                                        controlsScale = controlsScale,
                                                        mouseSensitivity = mouseSensitivity,
                                                        joyDeadzone = joyDeadzone,
                                                        sprintOnFullPush = sprintPush,
                                                        invertCameraY = invertY,
                                                        joystickFloating = joystickFloating,
                                                        joystickSize = joystickSize,
                                                        joystickGuides = joystickGuides,
                                                        joystickHaptics = joystickHaptics
                                                    )
                                                )
                                            })
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon(art = IconClose, size = 14.dp, tint = BedrockText)
                                }
                            }

                            // Pestañas (Controles vs Opciones)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BedrockVoid)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                McButton(
                                    text = "MAPEO Y CONTROLES",
                                    onClick = { currentTab = 0 },
                                    tone = if (currentTab == 0) McButtonTone.Success else McButtonTone.Ghost,
                                    height = 36.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                McButton(
                                    text = "SENSIBILIDAD & VISUAL",
                                    onClick = { currentTab = 1 },
                                    tone = if (currentTab == 1) McButtonTone.Success else McButtonTone.Ghost,
                                    height = 36.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Contenido del Modal
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                if (currentTab == 0) {
                                    // --- MAPEO DE CONTROLES VIRTUALES ---
                                    SectionLabel("Tipo de mando")
                                    BedrockOptionRow(
                                        label = "Joystick Analógico",
                                        description = "Cambia entre Joystick libre 360° y cruceta clásica D-Pad",
                                        onClick = { useJoystick = !useJoystick }
                                    ) {
                                        BedrockToggle(checked = useJoystick, onCheckedChange = { useJoystick = it })
                                    }

                                    BedrockOptionRow(
                                        label = "Ocultar Controles Táctiles",
                                        description = "Oculta el joystick y botones táctiles si usas un mando físico, mouse o teclado",
                                        onClick = { hideTouchControls = !hideTouchControls }
                                    ) {
                                        BedrockToggle(checked = !touchControlsVisible, onCheckedChange = { hideTouchControls = it })
                                    }

                                    PixelDivider()
                                    SectionLabel("Controles (cada botón por separado)")

                                    BedrockOptionRow(
                                        label = "Modo Acomodador",
                                        description = "Arrastra cualquier botón para moverlo y tócalo para cambiar su tecla, tamaño o color",
                                        onClick = {
                                            activeModal = null
                                            showMenuModal = false
                                            isEditingLayout = true
                                        }
                                    ) {
                                        McButton(
                                            text = "ABRIR",
                                            onClick = {
                                                activeModal = null
                                                showMenuModal = false
                                                isEditingLayout = true
                                            },
                                            tone = McButtonTone.Success,
                                            height = 34.dp
                                        )
                                    }

                                    buttons.forEach { b ->
                                        BedrockOptionRow(
                                            label = b.label,
                                            description = if (useJoystick && b.group == "move") {
                                                "Oculto mientras uses el joystick"
                                            } else {
                                                "Tecla ${b.code} · ${b.size.toInt()} dp · ${(b.opacity * 100).toInt()}%"
                                            },
                                            onClick = { editingButton = b }
                                        ) {
                                            McButton(
                                                "EDITAR",
                                                onClick = { editingButton = b },
                                                tone = McButtonTone.Primary,
                                                height = 32.dp
                                            )
                                        }
                                    }

                                    McButton(
                                        text = "AÑADIR BOTÓN",
                                        onClick = { showAddSheet = true },
                                        tone = McButtonTone.Success,
                                        height = 38.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    PixelDivider()
                                    SectionLabel("Tamaño y Opacidad")

                                    // Escala Controles
                                    Text(text = "Escala de controles: ${"%.1f".format(controlsScale)}x", color = BedrockTextDim, fontSize = 12.sp)
                                    BedrockSlider(
                                        value = controlsScale,
                                        onValueChange = { controlsScale = it },
                                        onValueChangeFinished = {
                                            onUpdateSettings(settings.copy(controlsScale = controlsScale))
                                        },
                                        valueRange = 0.7f..1.5f
                                    )

                                    // Opacidad de botones
                                    Text(text = "Opacidad de botones: ${(buttonOpacity * 100).toInt()}%", color = BedrockTextDim, fontSize = 12.sp)
                                    BedrockSlider(
                                        value = buttonOpacity,
                                        onValueChange = { buttonOpacity = it },
                                        onValueChangeFinished = {
                                            onUpdateSettings(settings.copy(controlsOpacity = buttonOpacity))
                                        },
                                        valueRange = 0.2f..1.0f
                                    )

                                    PixelDivider()
                                    SectionLabel("Giroscopio")

                                    BedrockOptionRow(
                                        label = "Mirar inclinando el celular",
                                        description = "Gira la vista con el giroscopio mientras andas con el joystick",
                                        onClick = {
                                            gyroOn = !gyroOn
                                            onUpdateSettings(settings.copy(gyroEnabled = gyroOn))
                                        }
                                    ) {
                                        BedrockToggle(
                                            checked = gyroOn,
                                            onCheckedChange = {
                                                gyroOn = it
                                                onUpdateSettings(settings.copy(gyroEnabled = it))
                                            }
                                        )
                                    }

                                    if (gyroOn) {
                                        Text(
                                            text = "Sensibilidad giro: ${"%.2f".format(gyroSens)}x",
                                            color = BedrockTextDim,
                                            fontSize = 12.sp
                                        )
                                        BedrockSlider(
                                            value = gyroSens,
                                            onValueChange = { gyroSens = it },
                                            onValueChangeFinished = {
                                                onUpdateSettings(settings.copy(gyroSensitivity = gyroSens))
                                            },
                                            valueRange = 0.2f..3.0f
                                        )
                                    }

                                    PixelDivider()
                                    SectionLabel("Resumen")

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        KeyMapItem(title = "Botones activos", bind = "${buttons.size}", modifier = Modifier.weight(1f))
                                        KeyMapItem(title = "Movimiento", bind = if (useJoystick) "Joystick" else "Botones W A S D", modifier = Modifier.weight(1f))
                                    }
                                } else {
                                    // --- SENSIBILIDAD & VISUAL ---
                                    SectionLabel("Sensibilidad")

                                    Text(text = "Velocidad de giro: ${"%.2f".format(mouseSensitivity)}x", color = BedrockTextDim, fontSize = 12.sp)
                                    BedrockSlider(
                                        value = mouseSensitivity,
                                        onValueChange = { mouseSensitivity = it },
                                        onValueChangeFinished = {
                                            onUpdateSettings(settings.copy(mouseSensitivity = mouseSensitivity))
                                        },
                                        valueRange = 0.3f..3.0f
                                    )

                                    PixelDivider()
                                    SectionLabel("Joystick")

                                    BedrockOptionRow(
                                        label = "Joystick flotante",
                                        description = "El círculo aparece donde apoyas el dedo y se mueve con él",
                                        onClick = {
                                            joystickFloating = !joystickFloating
                                            onUpdateSettings(
                                                settings.copy(joystickFloating = joystickFloating)
                                            )
                                        }
                                    ) {
                                        BedrockToggle(
                                            checked = joystickFloating,
                                            onCheckedChange = {
                                                joystickFloating = it
                                                onUpdateSettings(settings.copy(joystickFloating = it))
                                            }
                                        )
                                    }

                                    Text(
                                        text = "Tamaño del joystick: ${"%.1f".format(joystickSize)}x",
                                        color = BedrockTextDim,
                                        fontSize = 12.sp
                                    )
                                    BedrockSlider(
                                        value = joystickSize,
                                        onValueChange = { joystickSize = it },
                                        onValueChangeFinished = {
                                            onUpdateSettings(settings.copy(joystickSize = joystickSize))
                                        },
                                        valueRange = 0.6f..1.8f
                                    )

                                    Text(
                                        text = "Zona muerta: ${"%.2f".format(joyDeadzone)}x",
                                        color = BedrockTextDim,
                                        fontSize = 12.sp
                                    )
                                    BedrockSlider(
                                        value = joyDeadzone,
                                        onValueChange = { joyDeadzone = it },
                                        onValueChangeFinished = {
                                            onUpdateSettings(settings.copy(joyDeadzone = joyDeadzone))
                                        },
                                        valueRange = 0.4f..1.6f
                                    )

                                    BedrockOptionRow(
                                        label = "Guías dentro del joystick",
                                        description = "Cruz de dirección y aro de la zona muerta",
                                        onClick = {
                                            joystickGuides = !joystickGuides
                                            onUpdateSettings(
                                                settings.copy(joystickGuides = joystickGuides)
                                            )
                                        }
                                    ) {
                                        BedrockToggle(
                                            checked = joystickGuides,
                                            onCheckedChange = {
                                                joystickGuides = it
                                                onUpdateSettings(settings.copy(joystickGuides = it))
                                            }
                                        )
                                    }

                                    BedrockOptionRow(
                                        label = "Vibración del joystick",
                                        description = "Un toque corto al cambiar de dirección o al correr",
                                        onClick = {
                                            joystickHaptics = !joystickHaptics
                                            onUpdateSettings(
                                                settings.copy(joystickHaptics = joystickHaptics)
                                            )
                                        }
                                    ) {
                                        BedrockToggle(
                                            checked = joystickHaptics,
                                            onCheckedChange = {
                                                joystickHaptics = it
                                                onUpdateSettings(settings.copy(joystickHaptics = it))
                                            }
                                        )
                                    }

                                    BedrockOptionRow(
                                        label = "Correr al empujar a tope",
                                        description = "Mantiene Ctrl al llevar el joystick al máximo hacia adelante",
                                        onClick = {
                                            sprintPush = !sprintPush
                                            onUpdateSettings(settings.copy(sprintOnFullPush = sprintPush))
                                        }
                                    ) {
                                        BedrockToggle(checked = sprintPush, onCheckedChange = { sprintPush = it })
                                    }

                                    BedrockOptionRow(
                                        label = "Invertir cámara vertical",
                                        description = "Arriba mira abajo, como en los juegos de consola",
                                        onClick = {
                                            invertY = !invertY
                                            onUpdateSettings(settings.copy(invertCameraY = invertY))
                                        }
                                    ) {
                                        BedrockToggle(checked = invertY, onCheckedChange = { invertY = it })
                                    }

                                    PixelDivider()
                                    SectionLabel("Acciones rápidas en partida")

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        McButton(
                                            text = "ENVIAR F3 (DEBUG)",
                                            onClick = { GameWindow.sendKey(GameWindow.KEY_F3, isDown = true); GameWindow.sendKey(GameWindow.KEY_F3, isDown = false) },
                                            tone = McButtonTone.Primary,
                                            height = 38.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        McButton(
                                            text = "ENVIAR F5 (CÁMARA)",
                                            onClick = { GameWindow.sendKey(GameWindow.KEY_F5, isDown = true); GameWindow.sendKey(GameWindow.KEY_F5, isDown = false) },
                                            tone = McButtonTone.Primary,
                                            height = 38.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    McButton(
                                        text = "ABRIR CHAT / CONSOLA (T)",
                                        onClick = {
                                            GameWindow.sendKey(GameWindow.KEY_T, isDown = true)
                                            GameWindow.sendKey(GameWindow.KEY_T, isDown = false)
                                            showKeyboard = true
                                        },
                                        tone = McButtonTone.Primary,
                                        height = 38.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(Modifier.weight(1f, fill = false))

                                McButton(
                                    text = "VOLVER",
                                    onClick = {
                                        activeModal = null
                                        onUpdateSettings(
                                            settings.copy(
                                                useJoystick = useJoystick,
                                                controlsOpacity = buttonOpacity,
                                                controlsScale = controlsScale,
                                                mouseSensitivity = mouseSensitivity,
                                                joyDeadzone = joyDeadzone,
                                                sprintOnFullPush = sprintPush,
                                                invertCameraY = invertY
                                            )
                                        )
                                    },
                                    tone = McButtonTone.Success,
                                    height = 42.dp,
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                                )
                            }
                        }
                    }

                    // GChat recortado: hablar con amigos sin salir de la partida.
                    "GCHAT" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GchatMiniPanel(onClose = { activeModal = null })
                        }
                    }

                    "MUSIC" -> {
                        GMusicCompactPanel(
                            musicVm = musicVm,
                            onClose = { activeModal = null }
                        )
                    }
                }
            }
        }

        // --- PANEL DE PARTIDA EN LAN ---
        if (showLanModal) {
            LanPanel(
                activeLanHost = activeLanHost,
                onClose = { showLanModal = false }
            )
        }

        // --- EDITOR DE UN BOTÓN CONCRETO ---
        editingButton?.let { editing ->
            VirtualButtonEditor(
                button = editing,
                onUpdate = { updated ->
                    buttons = buttons.map { if (it.id == updated.id) updated else it }
                    editingButton = updated
                },
                onDuplicate = {
                    val copy = editing.copy(
                        id = "btn_" + System.currentTimeMillis(),
                        label = editing.label.take(4) + "+",
                        x = (editing.x + 0.06f).coerceAtMost(0.95f),
                        y = (editing.y + 0.06f).coerceAtMost(0.95f)
                    )
                    buttons = buttons + copy
                    editingButton = copy
                },
                onDelete = {
                    buttons = buttons.filter { it.id != editing.id }
                    editingButton = null
                    onUpdateSettings(settings.copy(virtualButtons = buttons))
                },
                onClose = {
                    editingButton = null
                    onUpdateSettings(settings.copy(virtualButtons = buttons))
                }
            )
        }

        // --- AÑADIR UN BOTÓN NUEVO ---
        if (showAddSheet) {
            VirtualButtonAddSheet(
                onAdd = { kind, code, label ->
                    val nuevo = VirtualButton(
                        id = "btn_" + System.currentTimeMillis(),
                        label = label.take(5),
                        kind = kind,
                        code = code,
                        x = 0.5f,
                        y = 0.5f
                    )
                    buttons = buttons + nuevo
                    showAddSheet = false
                    editingButton = nuevo
                },
                onClose = {
                    showAddSheet = false
                    onUpdateSettings(settings.copy(virtualButtons = buttons))
                }
            )
        }

        // --- PRESETS DE CONTROLES ---
        if (showPresets) {
            ControlPresetsSheet(
                buttons = buttons,
                onLoad = { loaded -> buttons = loaded },
                onClose = {
                    showPresets = false
                    onUpdateSettings(settings.copy(virtualButtons = buttons))
                }
            )
        }

        // --- PROPIEDADES DEL JOYSTICK ---
        if (showJoystickSheet) {
            val guardar = {
                onUpdateSettings(
                    settings.copy(
                        joystickFloating = joystickFloating,
                        joystickSize = joystickSize,
                        joyDeadzone = joyDeadzone,
                        joystickGuides = joystickGuides,
                        joystickHaptics = joystickHaptics
                    )
                )
            }
            JoystickEditorSheet(
                floating = joystickFloating,
                onFloating = { joystickFloating = it },
                size = joystickSize,
                onSize = { joystickSize = it },
                deadzone = joyDeadzone,
                onDeadzone = { joyDeadzone = it },
                guides = joystickGuides,
                onGuides = { joystickGuides = it },
                haptics = joystickHaptics,
                onHaptics = { joystickHaptics = it },
                onClose = {
                    showJoystickSheet = false
                    guardar()
                }
            )
        }

        // --- TECLADO DEL JUEGO (propio: manda teclas de verdad) ---
        AnimatedVisibility(
            visible = showKeyboard,
            enter = slideInVertically { alto -> alto } + fadeIn(),
            exit = slideOutVertically { alto -> alto } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            GameKeyboard(onClose = { showKeyboard = false })
        }

        // --- REASIGNAR UNA TECLA DE LA BARRA SUPERIOR ---
        topEditSlot?.let { slot ->
            TopKeyPickerSheet(
                actual = settings.topKeys.getOrElse(slot) { 0 },
                onPick = { nueva ->
                    val lista = settings.topKeys.toMutableList()
                    while (lista.size < 3) lista.add(0)
                    lista[slot] = nueva
                    onUpdateSettings(settings.copy(topKeys = lista))
                    topEditSlot = null
                },
                onClose = { topEditSlot = null }
            )
        }

        // --- AVISO DE PARTIDA EN LAN ---
        bannerLan?.let { info ->
            LanBanner(
                info = info,
                visible = true,
                onOpen = {
                    bannerLan = null
                    showLanModal = true
                },
                onClose = { bannerLan = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 46.dp)
            )
        }

    }
}

/**
 * Teclado para escribir en el chat del juego.
 *
 * Escribes el mensaje completo aquí y al tocar ENVIAR se manda letra por letra
 * al chat de Minecraft (`sendChar`) y luego Enter. Antes se mandaba cada letra
 * al instante vaciando el campo en cada pulsación, y eso rompía el teclado del
 * sistema: el campo perdía el texto a medio componer y muchas letras no llegaban
 * al juego.
 */
/** Puente para abrir el teclado del usuario cuando el juego lo pide. */
internal object TecladoJuego {
    var pedir: (() -> Unit)? = null

    /** Las teclas que abren una caja de texto en Minecraft abren el teclado. */
    fun pedirSiEsChat(key: Int) {
        if (key == GameWindow.KEY_T || key == 47) pedir?.invoke()
    }
}

private const val KEY_BACKSPACE = 259

/**
 * Teclado automático de la partida.
 *
 * No dibuja barra ni caja: cuando el juego pide escribir (chat) aparece el
 * teclado del celular y lo que se teclea se manda al juego letra por letra.
 * Así no hay que abrir un panel que tape media pantalla.
 */
@Composable
private fun TecladoAutomatico(onCerrar: () -> Unit) {
    val focus = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    var valor by remember { mutableStateOf(TextFieldValue("")) }
    var anterior by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
        teclado?.show()
    }

    Box(Modifier.size(1.dp)) {
        BasicTextField(
            value = valor,
            onValueChange = { nuevo ->
                val texto = nuevo.text
                when {
                    texto.length > anterior.length ->
                        texto.substring(anterior.length).forEach { c -> GameWindow.sendChar(c) }

                    texto.length < anterior.length -> repeat(anterior.length - texto.length) {
                        GameWindow.sendKey(KEY_BACKSPACE, isDown = true)
                        GameWindow.sendKey(KEY_BACKSPACE, isDown = false)
                    }
                }
                anterior = texto
                valor = nuevo
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = {
                GameWindow.sendKey(KEY_ENTER, isDown = true)
                GameWindow.sendKey(KEY_ENTER, isDown = false)
                onCerrar()
            }),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            modifier = Modifier
                .size(1.dp)
                .focusRequester(focus)
        )
    }
}

/** Selector de tecla para los tres botones de la barra superior. */
@Composable
private fun TopKeyPickerSheet(
    actual: Int,
    onPick: (Int) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .clip(RoundedCornerShape(8.dp))
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, RoundedCornerShape(8.dp))
                .padding(12.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelText(
                text = "TECLA DE LA BARRA",
                color = BedrockText,
                style = MaterialTheme.typography.titleMedium
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(VirtualButton.KEY_CHOICES) { (nombre, codigo) ->
                    McButton(
                        text = nombre,
                        onClick = { onPick(codigo) },
                        tone = if (codigo == actual) McButtonTone.Success else McButtonTone.Ghost,
                        height = 34.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            McButton(
                text = "CANCELAR",
                onClick = onClose,
                tone = McButtonTone.Ghost,
                height = 34.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private const val KEY_ENTER = 257

/**
 * Manda el mensaje al chat del juego letra por letra y luego pulsa Enter.
 * El orden importa: primero los caracteres (así el chat de Minecraft los va
 * metiendo en su caja de texto) y al final Enter para enviarlo.
 */
private fun enviarMensaje(texto: String) {
    if (texto.isEmpty()) return
    texto.forEach { ch -> GameWindow.sendChar(ch) }
    GameWindow.sendKey(KEY_ENTER, isDown = true)
    GameWindow.sendKey(KEY_ENTER, isDown = false)
}

/**
 * Joystick analógico virtual que detecta movimiento 360° y envía W, A, S, D a Minecraft.
 */
@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    scale: Float = 1.0f,
    opacity: Float = 0.6f,
    editing: Boolean = false,
    deadzoneScale: Float = 1.0f,
    sprintEnabled: Boolean = true,
    /** El círculo nace donde apoyas el dedo en vez de estar clavado. */
    floating: Boolean = false,
    /** Dibujar la cruz de guía y el aro de la zona muerta. */
    guides: Boolean = true,
    /** Vibración al cambiar de dirección y al enganchar el sprint. */
    haptics: Boolean = true,
    /** Toque seco dentro de la zona: se reenvía al juego como clic, para que
     * los menús no se queden sin respuesta. Recibe la posición en pantalla. */
    onTap: ((Offset) -> Unit)? = null,
    /** Esquina de la zona dentro de la pantalla (para devolver el toque seco). */
    origenZona: Offset = Offset.Zero
) {
    val density = LocalDensity.current
    val baseSize = (140 * scale).dp
    val thumbSize = (56 * scale).dp
    // Radio útil del pomo: (140 - 56) / 2 dp, convertido a píxeles de verdad.
    // Antes se usaba el número en dp como si fueran px, así que en pantallas de
    // densidad alta el pomo se quedaba clavado cerca del centro y no se podía
    // llegar a correr.
    val maxRadiusPx = with(density) { (42 * scale).dp.toPx() }
    // Zona muerta circular: 7 dp (antes 12 dp por eje, que exigía más de 17 dp
    // en diagonal y por eso se sentía duro para arrancar a andar).
    val deadzonePx = with(density) { (7 * scale * deadzoneScale).dp.toPx() }
    // Para dejar de andar basta con volver al 55 % del umbral: así no se corta
    // el paso al hacer micro-ajustes de dirección.
    val releasePx = deadzonePx * 0.55f
    // Cuánto tiene que pesar un eje para pulsar su tecla, sobre el vector
    // unitario: 0.38 = unos 22° de margen alrededor de cada diagonal, que es lo
    // que se siente natural. Al soltar se pide menos (histéresis) para que no
    // titilen las teclas al pasar rozando una dirección.
    val pressAxis = 0.38f
    val releaseAxis = 0.30f

    var thumbOffset by remember { mutableStateOf(Offset.Zero) }
    var fullPush by remember { mutableStateOf(false) }

    // Rastrear teclas actualmente pulsadas por el joystick para no enviar eventos duplicados
    var isWDown by remember { mutableStateOf(false) }
    var isSDown by remember { mutableStateOf(false) }
    var isADown by remember { mutableStateOf(false) }
    var isDDown by remember { mutableStateOf(false) }
    var isSprintDown by remember { mutableStateOf(false) }

    fun releaseAll() {
        if (isWDown) { isWDown = false; GameWindow.sendKey(GameWindow.KEY_W, isDown = false) }
        if (isSDown) { isSDown = false; GameWindow.sendKey(GameWindow.KEY_S, isDown = false) }
        if (isADown) { isADown = false; GameWindow.sendKey(GameWindow.KEY_A, isDown = false) }
        if (isDDown) { isDDown = false; GameWindow.sendKey(GameWindow.KEY_D, isDown = false) }
        if (isSprintDown) { isSprintDown = false; GameWindow.sendKey(GameWindow.KEY_LEFT_CONTROL, isDown = false) }
    }

    var activo by remember { mutableStateOf(false) }

    // Un toque corto de vibración al cambiar de dirección y uno más largo al
    // enganchar el sprint: sin mirar la pantalla ya sabes si el mando te está
    // leyendo y cuándo vas a correr.
    val vista = LocalView.current
    fun tick(fuerte: Boolean = false) {
        if (!haptics) return
        runCatching {
            vista.performHapticFeedback(
                if (fuerte) android.view.HapticFeedbackConstants.LONG_PRESS
                else android.view.HapticFeedbackConstants.KEYBOARD_TAP
            )
        }
    }

    fun updateKeys(offset: Offset) {
        // Acomodando el mando el joystick solo se mueve de sitio.
        if (editing) return
        val distance = sqrt(offset.x * offset.x + offset.y * offset.y)

        // Activación por distancia total, no por eje.
        if (!activo && distance > deadzonePx) activo = true
        else if (activo && distance < releasePx) activo = false

        // Dirección del vector normalizado: empujar en diagonal activa dos
        // teclas sin pelear con los umbrales.
        val ux = if (distance > 0.001f) offset.x / distance else 0f
        val uy = if (distance > 0.001f) offset.y / distance else 0f
        fun eje(componente: Float, estaba: Boolean): Boolean {
            val umbral = if (estaba) releaseAxis else pressAxis
            return activo && componente > umbral
        }

        val needW = eje(-uy, isWDown)
        val needS = eje(uy, isSDown)
        val needA = eje(-ux, isADown)
        val needD = eje(ux, isDDown)

        // Solo se vibra si el dedo sigue apoyado: al levantar se sueltan todas
        // las teclas de golpe y sonarían cuatro tics seguidos.
        val cambiar = distance > 0f
        var huboCambio = false
        if (needW != isWDown) {
            isWDown = needW
            GameWindow.sendKey(GameWindow.KEY_W, isDown = needW)
            huboCambio = true
        }
        if (needS != isSDown) {
            isSDown = needS
            GameWindow.sendKey(GameWindow.KEY_S, isDown = needS)
            huboCambio = true
        }
        if (needA != isADown) {
            isADown = needA
            GameWindow.sendKey(GameWindow.KEY_A, isDown = needA)
            huboCambio = true
        }
        if (needD != isDDown) {
            isDDown = needD
            GameWindow.sendKey(GameWindow.KEY_D, isDown = needD)
            huboCambio = true
        }

        // Correr: empujar el pomo hacia adelante mantiene Ctrl. Se engancha al
        // 90 % del recorrido y se suelta por debajo del 78 %: así al aflojar un
        // poco para girar no se corta el sprint (antes titilaba y el personaje
        // arrancaba y paraba como a tirones).
        val umbralSprint = if (isSprintDown) maxRadiusPx * 0.78f else maxRadiusPx * 0.9f
        val needSprint = sprintEnabled && needW && distance >= umbralSprint
        if (needSprint != isSprintDown) {
            isSprintDown = needSprint
            GameWindow.sendKey(GameWindow.KEY_LEFT_CONTROL, isDown = needSprint)
            if (needSprint) {
                tick(fuerte = true)
                return
            }
        }
        if (huboCambio && cambiar) tick()
    }

    // Si se abre el editor o el overlay se va, hay que soltar lo que quedó pulsado
    // o el personaje sigue caminando solo.
    LaunchedEffect(editing) {
        if (editing) {
            thumbOffset = Offset.Zero
            fullPush = false
            activo = false
            releaseAll()
        }
    }
    DisposableEffect(Unit) { onDispose { releaseAll() } }

    // Centro de la base en píxeles. En modo flotante lo pone el dedo al apoyar
    // (y sigue si el jugador arrastra desde el borde); al soltar se borra y el
    // círculo vuelve a su sitio de descanso. En modo fijo es el centro de la caja.
    var basePx by remember { mutableStateOf<Offset?>(null) }
    var apoyado by remember { mutableStateOf(false) }
    var arrastrando by remember { mutableStateOf(false) }
    // El gesto vive para siempre (sus keys no cambian), así que hay que leer el
    // origen y el callback actualizados: si no, se quedaba con los del primer
    // frame —origen (0,0)— y el toque devuelto al juego salía desfasado.
    val origenActual by rememberUpdatedState(origenZona)
    val onTapActual by rememberUpdatedState(onTap)
    val baseRadiusPx = with(density) { (baseSize.value / 2f).dp.toPx() }
    val thumbRadiusPx = with(density) { (thumbSize.value / 2f).dp.toPx() }
    val margenPx = with(density) { 18.dp.toPx() }

    Box(
        // IMPORTANTE: los paréntesis del if son obligatorios. Sin ellos Kotlin
        // pega el .pointerInput() solo a la rama del else y en modo flotante el
        // joystick se dibuja pero no recibe ni un toque.
        modifier = (if (floating) modifier.fillMaxSize() else modifier.size(baseSize))
            // Gesto propio (no detectDragGestures) porque hace falta
            // **consumir el dedo desde el primer instante**: así el gesto de
            // cámara del overlay sabe que ese dedo es del joystick y no lo
            // confunde con un segundo dedo de scroll.
            .pointerInput(editing, floating, maxRadiusPx, deadzonePx, sprintEnabled) {
                if (editing) return@pointerInput
                awaitEachGesture {
                    // Solo se queda con dedos libres: el que ya es de un botón
                    // (o de la cámara) tiene dueño y no se toca, así pulsar
                    // GOLPEAR con el pulgar no arranca a andar sin querer.
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()

                    // En flotante la base ya NO sigue al dedo en horizontal:
                    // se queda pegada a la izquierda y solo sube/baja. Antes se
                    // iba a la X del dedo y tapaba los botones del menú de
                    // pausa de Minecraft, que caen en el centro.
                    val center = if (floating) {
                        Offset(
                            baseRadiusPx + margenPx,
                            down.position.y.coerceIn(baseRadiusPx + margenPx, size.height - baseRadiusPx - margenPx)
                        )
                    } else {
                        Offset(size.width / 2f, size.height / 2f)
                    }
                    basePx = center
                    apoyado = true
                    arrastrando = false

                    // El empuje se mide desde DONDE APOYASTE EL DEDO, no desde el
                    // aro dibujado: si el aro se recorta contra el borde, un
                    // toque seco salía como un empuje enorme y el personaje
                    // andaba solo (y los menús parecían no responder).
                    val origenInput = if (floating) down.position else center

                    fun aplicar(offset: Offset) {
                        val dist = sqrt(offset.x * offset.x + offset.y * offset.y)
                        val clamped = if (dist > maxRadiusPx) {
                            Offset(offset.x / dist * maxRadiusPx, offset.y / dist * maxRadiusPx)
                        } else offset
                        thumbOffset = clamped
                        updateKeys(clamped)
                        fullPush = isSprintDown
                    }

                    var change = down
                    while (change.pressed) {
                        val event = awaitPointerEvent()
                        change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val recorrido = change.position - origenInput
                        if (abs(recorrido.x) > maxRadiusPx * 0.10f || abs(recorrido.y) > deadzonePx) arrastrando = true
                        if (change.position != change.previousPosition) {
                            aplicar(recorrido)
                        }
                        // El joystick se queda SOLO con su dedo: si consumiera
                        // todos, el segundo dedo (el de la cámara) llegaría
                        // consumido y no se podría girar la vista al andar.
                        change.consume()
                    }

                    val fueArrastre = arrastrando
                    thumbOffset = Offset.Zero
                    fullPush = false
                    apoyado = false
                    basePx = null
                    arrastrando = false
                    updateKeys(Offset.Zero)

                    // Fue un toque, no un empuje: se lo devolvemos al juego para
                    // poder pulsar los botones de los menús que caen en la zona.
                    if (!fueArrastre) onTapActual?.invoke(origenActual + down.position)
                }
            }
    ) {
        // Círculo pixel-art del joystick (el PNG de 16x16 del launcher).
        val baseIcon = ImageBitmap.imageResource(R.drawable.ico_joystick)
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Donde se dibuja la base: bajo el dedo si está apoyado, en su sitio
            // de descanso (esquina inferior izquierda) si no.
            val centro = basePx ?: if (floating) {
                Offset(baseRadiusPx + margenPx, h - baseRadiusPx - margenPx)
            } else {
                Offset(w / 2f, h / 2f)
            }
            // El aro se ve SIEMPRE, pero apagado cuando el mando está en
            // reposo: así sabes dónde apoyar el pulgar sin que tape el juego.
            // Con el dedo encima se ilumina y aparecen las guías.
            val activoAhora = editing || !floating || apoyado
            val alfaBase = if (activoAhora) opacity * 0.7f else opacity * 0.28f
            drawCircle(Color.Black.copy(alpha = alfaBase * 0.8f), baseRadiusPx, centro)
            drawImage(
                image = baseIcon,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(baseIcon.width, baseIcon.height),
                dstOffset = IntOffset(
                    (centro.x - baseRadiusPx).roundToInt(),
                    (centro.y - baseRadiusPx).roundToInt()
                ),
                dstSize = IntSize(
                    (baseRadiusPx * 2f).roundToInt(),
                    (baseRadiusPx * 2f).roundToInt()
                ),
                alpha = if (activoAhora) 0.85f else 0.4f,
                filterQuality = FilterQuality.None
            )
            drawCircle(
                Color.White.copy(alpha = if (activoAhora) 0.25f else 0.12f),
                baseRadiusPx,
                centro,
                style = Stroke(width = 3f)
            )
            if (activoAhora) {
                // Cruz de guía y marca de la zona muerta.
                if (guides) drawLine(
                    Color.White.copy(alpha = 0.12f),
                    Offset(centro.x - maxRadiusPx, centro.y),
                    Offset(centro.x + maxRadiusPx, centro.y)
                )
                if (guides) drawLine(
                    Color.White.copy(alpha = 0.12f),
                    Offset(centro.x, centro.y - maxRadiusPx),
                    Offset(centro.x, centro.y + maxRadiusPx)
                )
                if (guides) drawCircle(
                    Color.White.copy(alpha = 0.16f),
                    deadzonePx,
                    centro,
                    style = Stroke(width = 2f)
                )
                // Aro dorado cuando el empuje ya engancha el sprint.
                if (fullPush) {
                    drawCircle(
                        BedrockGold.copy(alpha = 0.55f),
                        baseRadiusPx - 2f,
                        centro,
                        style = Stroke(width = 4f)
                    )
                }
            }
            // Pomo: apagado en reposo, lleno al apoyar. Se mueve él solo; la
            // base se queda clavada donde nació, así el pulgar nunca arrastra
            // el círculo entero.
            val pomo = centro + thumbOffset
            drawCircle(
                Color.White.copy(
                    alpha = if (activoAhora) (opacity + 0.2f).coerceAtMost(0.9f) else opacity * 0.45f
                ),
                thumbRadiusPx,
                pomo
            )
            drawCircle(
                BedrockGold.copy(alpha = if (activoAhora) 0.8f else 0.35f),
                thumbRadiusPx,
                pomo,
                style = Stroke(width = 3f)
            )
        }
    }
}

@Composable
private fun KeyMapItem(
    title: String,
    bind: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(BedrockRow)
            .border(1.dp, BedrockBorderSoft)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = BedrockTextDim, fontSize = 10.sp)
            Text(text = bind, color = BedrockHighlight, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}

@Composable
private fun GamepadKeyButton(
    text: String,
    key: Int,
    modifier: Modifier = Modifier,
    width: Dp = 50.dp,
    height: Dp = 50.dp,
    accentColor: Color? = null,
    opacity: Float = 0.6f,
    /** Pulsación larga: se usa para reasignar la tecla de esta casilla. */
    onLongPress: (() -> Unit)? = null
) {
    var isPressed by remember { mutableStateOf(false) }

    val bg = when {
        isPressed -> (accentColor ?: Color.White).copy(alpha = (opacity + 0.25f).coerceAtMost(1f))
        accentColor != null -> accentColor.copy(alpha = opacity)
        else -> Color.Black.copy(alpha = opacity)
    }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
            .pointerInput(key, onLongPress) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    GameWindow.sendKey(key, isDown = true)
                    TecladoJuego.pedirSiEsChat(key)

                    var cambio = down
                    val inicio = System.currentTimeMillis()
                    var larga = false
                    while (cambio.pressed) {
                        val evento = awaitPointerEvent()
                        cambio = evento.changes.firstOrNull { it.id == down.id } ?: break
                        cambio.consume()
                        if (onLongPress != null && !larga &&
                            System.currentTimeMillis() - inicio > 550
                        ) {
                            larga = true
                        }
                    }

                    isPressed = false
                    GameWindow.sendKey(key, isDown = false)
                    if (larga) onLongPress?.invoke()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun GamepadMouseButton(
    text: String,
    button: Int,
    modifier: Modifier = Modifier,
    size: Dp = 50.dp,
    color: Color = Color.Black,
    opacity: Float = 0.6f
) {
    var isPressed by remember { mutableStateOf(false) }

    val bg = if (isPressed) color.copy(alpha = (opacity + 0.3f).coerceAtMost(1f)) else color.copy(alpha = opacity)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            .pointerInput(button) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    GameWindow.sendMouseButton(button, isDown = true)

                    var change = down
                    while (change.pressed) {
                        val event = awaitPointerEvent()
                        change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                    }

                    isPressed = false
                    GameWindow.sendMouseButton(button, isDown = false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

/** 65 -> "1:05". Para los tiempos del reproductor compacto. */
private fun segundosTexto(segundos: Int): String {
    val s = segundos.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}


/** Reproductor GMusic compacto dentro de la partida. */
@Composable
private fun GMusicCompactPanel(musicVm: MusicViewModel?, onClose: () -> Unit) {
                        // --- REPRODUCTOR GMUSIC EN JUEGO (COMPACTO) ---
                        Column(
                            modifier = Modifier
                                .widthIn(max = 540.dp)
                                .fillMaxWidth(0.78f)
                                .fillMaxHeight(0.86f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xF518181C))
                                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(18.dp))
                        ) {
                            // Cabecera con icono redondeado y estado.
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(BedrockGold.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIcon(art = IconNote, size = 16.dp, tint = BedrockGold)
                                    }
                                    Column {
                                        PixelText(
                                            text = "GMUSIC",
                                            color = BedrockText,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "REPRODUCTOR EN JUEGO",
                                            color = BedrockTextDim,
                                            fontSize = 9.sp
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .pointerInput(Unit) {
                                            detectTapGestures(onTap = { onClose() })
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIcon(art = IconClose, size = 11.dp, tint = BedrockText)
                                }
                            }

                            if (musicVm != null) {
                                val estado by musicVm.state.collectAsState()
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val currentTrack = estado.current

                                    if (currentTrack != null) {
                                        // Tarjeta "ahora suena".
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.05f))
                                                .border(
                                                    1.dp,
                                                    BedrockGreen.copy(alpha = 0.40f),
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            RemoteIcon(
                                                url = currentTrack.thumbnail,
                                                size = 58.dp,
                                                fallback = IconNote,
                                                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                            )
                                            Column(
                                                Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = currentTrack.title,
                                                    color = BedrockText,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (estado.buffering) "cargando…"
                                                    else (estado.status.ifBlank { currentTrack.uploader }),
                                                    color = if (estado.buffering) BedrockGold else BedrockTextDim,
                                                    fontSize = 10.sp,
                                                    maxLines = 1
                                                )

                                                // Progreso: barra fina + tiempos, sin ocupar alto.
                                                if (estado.duration > 0) {
                                                    val fraccion = (estado.position.toFloat() /
                                                        estado.duration.toFloat()).coerceIn(0f, 1f)
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(4.dp)
                                                            .clip(RoundedCornerShape(50))
                                                            .background(Color.White.copy(alpha = 0.12f))
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(fraccion)
                                                                .fillMaxHeight()
                                                                .background(BedrockGreen)
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            text = segundosTexto(estado.position),
                                                            color = BedrockTextDim,
                                                            fontSize = 9.sp
                                                        )
                                                        Text(
                                                            text = segundosTexto(estado.duration),
                                                            color = BedrockTextDim,
                                                            fontSize = 9.sp
                                                        )
                                                    }
                                                }
                                            }

                                            // Repetir la canción cuando termine (queda
                                            // encendido hasta volver a tocarlo).
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (estado.repeatOne) BedrockGreen.copy(alpha = 0.9f)
                                                            else Color.White.copy(alpha = 0.08f)
                                                        )
                                                        .clickable { musicVm.toggleRepeat() },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "1×",
                                                        color = if (estado.repeatOne) Color(0xFF10240C) else BedrockTextDim,
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                                Text(
                                                    text = if (estado.repeatOne) "repitiendo" else "repetir",
                                                    color = if (estado.repeatOne) BedrockGreen else BedrockTextDim,
                                                    fontSize = 8.sp
                                                )
                                            }

                                            // Play/pausa redondo, como un widget.
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(CircleShape)
                                                    .background(BedrockGreen)
                                                    .clickable {
                                                        if (estado.paused) musicVm.resume() else musicVm.pause()
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                PixelIcon(
                                                    art = if (estado.paused) IconPlay else IconPause,
                                                    size = 18.dp,
                                                    tint = Color(0xFF10240C)
                                                )
                                            }
                                        }

                                        // Volumen + detener en una sola línea.
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            PixelIcon(art = IconNote, size = 12.dp, tint = BedrockTextDim)
                                            Box(Modifier.weight(1f)) {
                                                BedrockSlider(
                                                    value = estado.volume,
                                                    onValueChange = { musicVm.setVolume(it) },
                                                    onValueChangeFinished = {},
                                                    valueRange = 0f..1f
                                                )
                                            }
                                            McButton(
                                                text = "",
                                                onClick = musicVm::stop,
                                                icon = IconClose,
                                                tone = McButtonTone.Danger,
                                                height = 32.dp,
                                                modifier = Modifier.width(40.dp)
                                            )
                                        }
                                    }

                                    // Búsqueda
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        McTextField(
                                            value = estado.query,
                                            onValueChange = musicVm::onQuery,
                                            placeholder = "Buscar canción o artista...",
                                            modifier = Modifier.weight(1f)
                                        )
                                        McButton(
                                            text = "",
                                            onClick = musicVm::search,
                                            png = R.drawable.ico_search,
                                            tone = McButtonTone.Success,
                                            height = 38.dp,
                                            modifier = Modifier.width(46.dp)
                                        )
                                    }

                                    if (estado.loading) {
                                        Box(
                                            Modifier.fillMaxWidth().weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            PixelText(text = "Buscando en YouTube...", color = BedrockGold)
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxWidth().weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            itemsIndexed(estado.results, key = { _, t -> t.id }) { index, track ->
                                                val isPlaying = estado.current?.id == track.id &&
                                                    estado.audioActive
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isPlaying) BedrockGreen.copy(alpha = 0.16f)
                                                            else Color.White.copy(alpha = 0.04f)
                                                        )
                                                        .clickable { musicVm.play(track) }
                                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                                ) {
                                                    Text(
                                                        text = "${index + 1}",
                                                        color = if (isPlaying) BedrockGreen else BedrockTextDim,
                                                        fontSize = 10.sp
                                                    )
                                                    RemoteIcon(
                                                        url = track.thumbnail,
                                                        size = 32.dp,
                                                        fallback = IconNote,
                                                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                                    )
                                                    Column(Modifier.weight(1f)) {
                                                        Text(
                                                            text = track.title,
                                                            color = BedrockText,
                                                            fontSize = 12.sp,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = "${track.uploader} · ${track.durationLabel}",
                                                            color = BedrockTextDim,
                                                            fontSize = 9.sp,
                                                            maxLines = 1
                                                        )
                                                    }
                                                    McButton(
                                                        text = "",
                                                        onClick = { musicVm.play(track) },
                                                        icon = IconPlay,
                                                        tone = if (isPlaying) McButtonTone.Success
                                                        else McButtonTone.Primary,
                                                        height = 30.dp,
                                                        modifier = Modifier.width(42.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    PixelText(text = "GMusic no está listo.", color = BedrockTextDim)
                                }
                            }
                        }
}

/** Panel de la partida en LAN: invitación, IP y amigos lejos. */
@Composable
private fun LanPanel(
    activeLanHost: LanHostInfo?,
    onClose: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
            // Entrada suave del panel (Material You: aparece creciendo un poco).
            val dentro = remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { dentro.value = true }
            val escalaPanel by androidx.compose.animation.core.animateFloatAsState(
                if (dentro.value) 1f else 0.94f,
                androidx.compose.animation.core.tween(190),
                label = "escalaLan"
            )
            val alfaPanel by androidx.compose.animation.core.animateFloatAsState(
                if (dentro.value) 1f else 0f,
                androidx.compose.animation.core.tween(190),
                label = "alfaLan"
            )
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .pointerInput(Unit) { detectTapGestures { } },
                contentAlignment = Alignment.Center
            ) {
                var manualPort by remember { mutableStateOf(activeLanHost?.port?.toString() ?: "25565") }
                var customMotd by remember { mutableStateOf(activeLanHost?.motd ?: "Mundo GLauncher LAN") }
                val currentIp = remember { LanHostManager.getLocalIpAddress(context) ?: "192.168.1.X" }
                var ipPublica by remember { mutableStateOf<String?>(null) }
                var buscandoIp by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                // Compartir por WhatsApp/Discord/lo que sea sin salir del juego.
                val compartir: (String) -> Unit = { texto ->
                    runCatching {
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, texto)
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(
                            android.content.Intent.createChooser(intent, "Invitar a jugar")
                        )
                    }
                }

                suspend fun pedirIpPublica(): String? =
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching {
                            val conexion = java.net.URL("https://api.ipify.org")
                                .openConnection() as java.net.HttpURLConnection
                            conexion.connectTimeout = 5000
                            conexion.readTimeout = 5000
                            conexion.inputStream.bufferedReader().readText().trim()
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                    }

                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(0.94f)
                        // Nunca más alto que la pantalla: así el cuerpo hace
                        // scroll y el botón de cerrar siempre se alcanza.
                        .heightIn(max = maxHeight * 0.94f)
                        .graphicsLayer {
                            scaleX = escalaPanel
                            scaleY = escalaPanel
                            alpha = alfaPanel
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xF518181C))
                        .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(20.dp))
                ) {
                    // Cabecera
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(BedrockGreen.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon(art = IconWorld, size = 17.dp, tint = BedrockGreen)
                            }
                            Column {
                                PixelText(
                                    text = "PARTIDA EN LAN",
                                    color = BedrockText,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Minecraft · GLauncher",
                                    color = BedrockTextDim,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeLanHost != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(BedrockGreen.copy(alpha = 0.16f))
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "TRANSMITIENDO",
                                        color = BedrockGreen,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .pointerInput(Unit) {
                                        detectTapGestures(onTap = { onClose() })
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIcon(art = IconClose, size = 11.dp, tint = BedrockText)
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeLanHost != null) {
                            // ── Túnel WebSocket integrado (GLauncher Relay en Render.com) ──────────
                            val tunnelCode    by com.zyrovent.glauncher.launch.LanTunnelClient.roomCode.collectAsState()
                            val tunnelJoinAddr by com.zyrovent.glauncher.launch.LanTunnelClient.localJoinAddress.collectAsState()
                            val tunnelStatus  by com.zyrovent.glauncher.launch.LanTunnelClient.status.collectAsState()

                            // Modo seleccionado por el usuario: HOST o JOIN
                            val relayModePrefs = remember { context.getSharedPreferences("glauncher_relay_mode", android.content.Context.MODE_PRIVATE) }
                            var isHostMode by remember { mutableStateOf(relayModePrefs.getBoolean("host_mode", true)) }
                            var joinCode by remember { mutableStateOf("") }

                            val isTunnelActive = tunnelCode != null || tunnelJoinAddr != null

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(
                                        1.dp,
                                        if (isTunnelActive) BedrockGold.copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.12f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "🌐  AMIGOS LEJANOS (RELAY ONLINE)",
                                    color = BedrockGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                // Selector HOST / UNIRME
                                if (!isTunnelActive) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        McButton(
                                            text = "SOY ANFITRIÓN",
                                            onClick = {
                                                isHostMode = true
                                                relayModePrefs.edit().putBoolean("host_mode", true).apply()
                                            },
                                            tone = if (isHostMode) McButtonTone.Success else McButtonTone.Ghost,
                                            height = 32.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        McButton(
                                            text = "UNIRME",
                                            onClick = {
                                                isHostMode = false
                                                relayModePrefs.edit().putBoolean("host_mode", false).apply()
                                            },
                                            tone = if (!isHostMode) McButtonTone.Primary else McButtonTone.Ghost,
                                            height = 32.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Campo de código (sólo en modo JOIN)
                                if (!isHostMode && !isTunnelActive) {
                                    McTextField(
                                        value = joinCode,
                                        onValueChange = { joinCode = it.uppercase().take(6) },
                                        placeholder = "Código de sala (6 letras)",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Estado del túnel
                                if (tunnelStatus.isNotBlank()) {
                                    SelectionContainer {
                                        Text(
                                            text = tunnelStatus,
                                            color = if (isTunnelActive) BedrockGreen else BedrockTextDim,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Código de sala grande (modo host activo)
                                if (tunnelCode != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(BedrockGold.copy(alpha = 0.12f))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("CÓDIGO DE SALA", color = BedrockTextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        SelectionContainer {
                                            Text(
                                                text = tunnelCode!!,
                                                color = BedrockGold,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 28.sp
                                            )
                                        }
                                        Text("Dáselo a tus amigos para que se unan.", color = BedrockTextDim, fontSize = 10.sp)
                                    }
                                }

                                // Dirección local para JOIN activo
                                if (tunnelJoinAddr != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(BedrockGreen.copy(alpha = 0.1f))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("ENTRA EN MINECRAFT A", color = BedrockTextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        SelectionContainer {
                                            Text(
                                                text = tunnelJoinAddr!!,
                                                color = BedrockGreen,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 20.sp
                                            )
                                        }
                                    }
                                }

                                // Botones de acción
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    McButton(
                                        text = when {
                                            isTunnelActive -> "CERRAR SALA"
                                            isHostMode     -> "ABRIR SALA ONLINE"
                                            else           -> "UNIRME A SALA"
                                        },
                                        onClick = {
                                            if (isTunnelActive) {
                                                com.zyrovent.glauncher.launch.LanTunnelClient.stopTunnel()
                                            } else if (isHostMode) {
                                                com.zyrovent.glauncher.launch.LanTunnelClient.startHost(
                                                    relayBaseUrl = com.zyrovent.glauncher.launch.LanTunnelClient.DEFAULT_RELAY,
                                                    localMinecraftPort = activeLanHost.port
                                                )
                                            } else {
                                                if (joinCode.length == 6) {
                                                    com.zyrovent.glauncher.launch.LanTunnelClient.startJoin(
                                                        relayBaseUrl = com.zyrovent.glauncher.launch.LanTunnelClient.DEFAULT_RELAY,
                                                        code = joinCode
                                                    )
                                                }
                                            }
                                        },
                                        tone = if (isTunnelActive) McButtonTone.Danger else McButtonTone.Success,
                                        height = 36.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (tunnelCode != null) {
                                        McButton(
                                            text = "COMPARTIR",
                                            onClick = {
                                                compartir("¡Únete a mi mundo de Minecraft en GLauncher!\nCódigo de sala: ${tunnelCode}\nDescarga GLauncher: https://github.com/zyrovent/glauncher-mobile")
                                            },
                                            tone = McButtonTone.Primary,
                                            height = 36.dp
                                        )
                                    }
                                }
                            }

                            // Dirección grande, como el número de un aviso del sistema.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .border(1.dp, BedrockGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "DIRECCIÓN PARA TUS AMIGOS",
                                    color = BedrockTextDim,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                SelectionContainer {
                                    Text(
                                        text = "${activeLanHost?.ip}:${activeLanHost?.port}",
                                        color = BedrockHighlight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 21.sp
                                    )
                                }
                                Text(
                                    text = "Misma Wi-Fi: les aparece sola en Multijugador.",
                                    color = BedrockTextDim,
                                    fontSize = 10.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                McButton(
                                    text = "COPIAR",
                                    onClick = {
                                        val clipboard = context.getSystemService(
                                            android.content.Context.CLIPBOARD_SERVICE
                                        ) as? android.content.ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            android.content.ClipData.newPlainText(
                                                "Minecraft LAN",
                                                "${activeLanHost?.ip}:${activeLanHost?.port}"
                                            )
                                        )
                                    },
                                    icon = IconCheck,
                                    tone = McButtonTone.Success,
                                    height = 38.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                McButton(
                                    text = "COMPARTIR",
                                    onClick = {
                                        compartir(
                                            "¡Entra a mi mundo de Minecraft! " +
                                                "${activeLanHost?.ip}:${activeLanHost?.port}"
                                        )
                                    },
                                    tone = McButtonTone.Primary,
                                    height = 38.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Text(
                                text = "Abre tu mundo con «Abrir en LAN» dentro de Minecraft y " +
                                    "GLauncher lo detecta solo. O empieza la transmisión a mano:",
                                color = BedrockTextDim,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Tu IP en esta red: $currentIp",
                                color = BedrockHighlight,
                                fontSize = 11.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(Modifier.weight(1f)) {
                                    McTextField(
                                        value = manualPort,
                                        onValueChange = {
                                            manualPort = it.filter { ch -> ch.isDigit() }.take(5)
                                        },
                                        placeholder = "PUERTO (25565)",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box(Modifier.weight(1.4f)) {
                                    McTextField(
                                        value = customMotd,
                                        onValueChange = { customMotd = it },
                                        placeholder = "NOMBRE DEL MUNDO",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            McButton(
                                text = "EMPEZAR A TRANSMITIR EN LA RED",
                                onClick = {
                                    val p = manualPort.toIntOrNull() ?: 25565
                                    LanHostManager.startLanBroadcast(
                                        context,
                                        p,
                                        customMotd.ifBlank { "Partida LAN GLauncher" }
                                    )
                                },
                                tone = McButtonTone.Success,
                                height = 38.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        PixelDivider()

                        // --- Partidas que ya hay en la red (otros celulares o PC) ---
                        // El móvil también escucha: así se puede decir a qué
                        // dirección conectarse, no solo anunciar la propia.
                        val enLaRed by LanHostManager.descubiertos.collectAsState()
                        val otras = enLaRed.filter { it.port != activeLanHost?.port || it.ip != activeLanHost?.ip }
                        if (otras.isNotEmpty()) {
                            PixelDivider()
                            Text(
                                text = "PARTIDAS EN TU RED",
                                color = BedrockText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            otras.forEach { servidor ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = servidor.motd.take(38),
                                            color = BedrockText,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${servidor.ip}:${servidor.port}",
                                            color = BedrockHighlight,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    McButton(
                                        text = "COPIAR",
                                        onClick = {
                                            val portapapeles = context.getSystemService(
                                                android.content.Context.CLIPBOARD_SERVICE
                                            ) as? android.content.ClipboardManager
                                            portapapeles?.setPrimaryClip(
                                                android.content.ClipData.newPlainText(
                                                    "servidor",
                                                    "${servidor.ip}:${servidor.port}"
                                                )
                                            )
                                        },
                                        tone = McButtonTone.Ghost,
                                        height = 32.dp
                                    )
                                }
                            }
                            Text(
                                text = "En el PC: Multijugador → Agregar servidor → pega esa dirección.",
                                color = BedrockTextDim,
                                fontSize = 10.sp
                            )
                        }

                        PixelDivider()

                        // Amigos que no están en casa.
                        Text(
                            text = "JUGAR CON AMIGOS LEJOS",
                            color = BedrockText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fuera de tu Wi-Fi nadie te ve solo. Necesitas tu IP pública " +
                                "y abrir el puerto ${activeLanHost?.port ?: manualPort.ifBlank { "25565" }} " +
                                "en el router. Con datos móviles no funciona: tiene que ser cable o " +
                                "Wi-Fi con la misma red que el router.",
                            color = BedrockTextDim,
                            fontSize = 10.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ipPublica == null) {
                                McButton(
                                    text = if (buscandoIp) "BUSCANDO..." else "VER MI IP PÚBLICA",
                                    onClick = {
                                        if (!buscandoIp) {
                                            buscandoIp = true
                                            scope.launch {
                                                ipPublica = pedirIpPublica()
                                                buscandoIp = false
                                            }
                                        }
                                    },
                                    tone = McButtonTone.Primary,
                                    height = 36.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                SelectionContainer(Modifier.weight(1f)) {
                                    Column {
                                        Text(
                                            text = "IP PÚBLICA",
                                            color = BedrockTextDim,
                                            fontSize = 9.sp
                                        )
                                        Text(
                                            text = ipPublica ?: "",
                                            color = BedrockHighlight,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                McButton(
                                    text = "COMPARTIR",
                                    onClick = {
                                        compartir(
                                            "Mi mundo de Minecraft: " +
                                                "${ipPublica ?: "IP"}:${activeLanHost?.port ?: manualPort}"
                                        )
                                    },
                                    tone = McButtonTone.Success,
                                    height = 36.dp
                                )
                            }
                        }

                        if (activeLanHost != null) {
                            McButton(
                                text = "DETENER TRANSMISIÓN",
                                onClick = {
                                    LanHostManager.stopLan()
                                    onClose()
                                },
                                tone = McButtonTone.Danger,
                                height = 34.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        McButton(
                            text = "CERRAR",
                            onClick = { onClose() },
                            tone = McButtonTone.Ghost,
                            height = 34.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
}