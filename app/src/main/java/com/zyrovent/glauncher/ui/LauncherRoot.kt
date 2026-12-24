package com.zyrovent.glauncher.ui

import androidx.core.content.ContextCompat
import androidx.compose.runtime.DisposableEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyrovent.glauncher.LauncherViewModel
import com.zyrovent.glauncher.Notice
import com.zyrovent.glauncher.Screen
import com.zyrovent.glauncher.UiState
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.FloatingNavRail
import com.zyrovent.glauncher.ui.components.GameSurface
import com.zyrovent.glauncher.ui.components.GLauncherWallpaper
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.MusicMiniPlayer
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.UnifiedTopBar
import com.zyrovent.glauncher.ui.screens.AccountsScreen
import com.zyrovent.glauncher.ui.screens.HomeScreen
import com.zyrovent.glauncher.ui.screens.HomeUpperMenu
import com.zyrovent.glauncher.ui.screens.NotificationsModal
import com.zyrovent.glauncher.ui.screens.ProfileModal
import com.zyrovent.glauncher.ui.screens.UpdateModal
import com.zyrovent.glauncher.ui.screens.LogsOverlay
import com.zyrovent.glauncher.ui.screens.ModsScreen
import com.zyrovent.glauncher.ui.screens.MusicAudioEngine
import com.zyrovent.glauncher.ui.screens.MusicScreen
import com.zyrovent.glauncher.ui.screens.MusicViewModel
import com.zyrovent.glauncher.ui.screens.SettingsScreen
import com.zyrovent.glauncher.ui.screens.VersionsScreen
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BgDeep
import com.zyrovent.glauncher.audio.CallManager
import com.zyrovent.glauncher.data.SessionStore
import com.zyrovent.glauncher.ui.components.CallOverlay

@Composable
fun LauncherRoot(vm: LauncherViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val logs by vm.logs.collectAsState()
    // Versión instalada del launcher (la que se muestra en el menú y el pie).
    val context = LocalContext.current
    val launcherVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.1"
    }
    // Vive aquí para que el audio siga sonando al cambiar de pantalla.
    val musicVm: MusicViewModel = viewModel()

    // Color de acento: se aplica al instante y queda guardado en el tema.
    LaunchedEffect(state.settings.accentColor) {
        val guardado = state.settings.accentColor
        com.zyrovent.glauncher.ui.theme.LauncherStyleState.applyAccent(
            context,
            if (guardado == 0L) null else androidx.compose.ui.graphics.Color(guardado.toInt())
        )
    }

    BackHandler(enabled = state.screen != Screen.HOME && !state.gameRunning) {
        vm.navigate(Screen.HOME)
    }

    // La flecha de atrás del celular (o el gesto) cerraba Minecraft de golpe,
    // sin avisar y perdiendo lo que no se hubiera guardado. Ahora pregunta.
    var confirmarCierre by remember { mutableStateOf(false) }
    BackHandler(enabled = state.gameRunning) { confirmarCierre = true }

    if (confirmarCierre) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmarCierre = false },
            containerColor = com.zyrovent.glauncher.ui.theme.BedrockPanel,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            title = {
                com.zyrovent.glauncher.ui.components.PixelText(
                    text = "¿CERRAR MINECRAFT?",
                    color = com.zyrovent.glauncher.ui.theme.BedrockText,
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium
                )
            },
            text = {
                com.zyrovent.glauncher.ui.components.PixelText(
                    text = "Se cerrará la partida y perderás lo que no hayas guardado. " +
                        "Si solo quieres salir un momento, usa VOLVER: Minecraft sigue abierto.",
                    color = com.zyrovent.glauncher.ui.theme.BedrockTextDim,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                com.zyrovent.glauncher.ui.components.McButton(
                    text = "CERRAR",
                    onClick = {
                        confirmarCierre = false
                        vm.closeGame()
                    },
                    tone = com.zyrovent.glauncher.ui.components.McButtonTone.Danger,
                    height = 38.dp
                )
            },
            dismissButton = {
                com.zyrovent.glauncher.ui.components.McButton(
                    text = "SEGUIR JUGANDO",
                    onClick = { confirmarCierre = false },
                    tone = com.zyrovent.glauncher.ui.components.McButtonTone.Ghost,
                    height = 38.dp
                )
            }
        )
    }

    // Aviso de «Minecraft sigue abierto»: se publica al salir del launcher y se
    // quita al volver o cuando la partida se cierra.
    val cicloVida = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(cicloVida, context) {
        val observador = androidx.lifecycle.LifecycleEventObserver { _, evento ->
            when (evento) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP ->
                    if (vm.state.value.gameRunning) {
                        com.zyrovent.glauncher.util.GameReturnNotifier.show(context)
                    }
                androidx.lifecycle.Lifecycle.Event.ON_START ->
                    com.zyrovent.glauncher.util.GameReturnNotifier.hide(context)
                else -> Unit
            }
        }
        cicloVida.lifecycle.addObserver(observador)
        onDispose { cicloVida.lifecycle.removeObserver(observador) }
    }
    LaunchedEffect(state.gameRunning) {
        if (!state.gameRunning) com.zyrovent.glauncher.util.GameReturnNotifier.hide(context)
    }
    // Macros de los botones físicos de volumen. Solo actúan en partida; fuera
    // de ella el volumen funciona normal.
    LaunchedEffect(
        state.settings.volUpKey,
        state.settings.volDownKey,
        state.settings.macros,
        state.settings.macroVolUpId,
        state.settings.macroVolDownId
    ) {
        val ajustes = state.settings
        com.zyrovent.glauncher.launch.HardwareInputManager.volUpMacro = ajustes.volUpKey
        com.zyrovent.glauncher.launch.HardwareInputManager.volDownMacro = ajustes.volDownKey
        com.zyrovent.glauncher.launch.HardwareInputManager.macroVolUp =
            ajustes.macros.firstOrNull { it.id == ajustes.macroVolUpId && it.pasos.isNotEmpty() }
        com.zyrovent.glauncher.launch.HardwareInputManager.macroVolDown =
            ajustes.macros.firstOrNull { it.id == ajustes.macroVolDownId && it.pasos.isNotEmpty() }
    }
    // Toque en la notificación: volver a la partida que sigue corriendo.
    val pedidosJuego by com.zyrovent.glauncher.util.GameReturnNotifier.requests.collectAsState()
    LaunchedEffect(pedidosJuego, state.gameRunning) {
        if (pedidosJuego > 0 && state.gameRunning && state.screen != Screen.GAME) {
            vm.navigate(Screen.GAME)
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showUpdate by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showTutorial by remember { mutableStateOf(false) }

    LauncherScaffold(
        state = state,
        logs = logs,
        vm = vm,
        musicVm = musicVm,
        launcherVersion = launcherVersion,
        showMenu = showMenu,
        onShowMenuChange = { showMenu = it },
        showNotifications = showNotifications,
        onShowNotificationsChange = { showNotifications = it },
        showUpdate = showUpdate,
        onShowUpdateChange = { showUpdate = it },
        showProfile = showProfile,
        onShowProfileChange = { showProfile = it },
        showTutorial = showTutorial || !state.settings.onboardingDone,
        onShowTutorialChange = { visible ->
            showTutorial = visible
            if (!visible && !state.settings.onboardingDone) vm.setOnboardingDone(true)
        }
    )
}

@Composable
private fun LauncherScaffold(
    state: UiState,
    logs: List<String>,
    vm: LauncherViewModel,
    musicVm: MusicViewModel,
    launcherVersion: String,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    showNotifications: Boolean,
    onShowNotificationsChange: (Boolean) -> Unit,
    showUpdate: Boolean,
    onShowUpdateChange: (Boolean) -> Unit,
    showProfile: Boolean,
    onShowProfileChange: (Boolean) -> Unit,
    showTutorial: Boolean,
    onShowTutorialChange: (Boolean) -> Unit
) {
    // Llamadas del GChat: se prepara el motor cuando hay sesión iniciada.
    val contextoApp = LocalContext.current
    val almacenSesion = remember { SessionStore(contextoApp.applicationContext) }
    val sesionLlamadas by almacenSesion.session.collectAsState()
    LaunchedEffect(sesionLlamadas) {
        val token = almacenSesion.token
        if (!token.isNullOrBlank()) {
            CallManager.attach(contextoApp, token)
            // Mantiene el sondeo vivo en segundo plano.
            com.zyrovent.glauncher.audio.CallSignalService.arrancar(contextoApp)
        } else {
            CallManager.detach()
            com.zyrovent.glauncher.audio.CallSignalService.parar(contextoApp)
        }
    }

    // Permiso de notificaciones (Android 13+): sin él no se avisa de la llamada
    // cuando el launcher está en segundo plano.
    val pedirNotificaciones = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(sesionLlamadas) {
        if (sesionLlamadas != null &&
            android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                contextoApp,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }


    Box(
        Modifier
            .fillMaxSize()
            // En la pantalla de partida el fondo va transparente: la capa del
            // juego vive JUSTO DEBAJO de esta vista, así que un fondo opaco
            // aquí taparía Minecraft (antes pasaba al revés y el juego tapaba
            // el mando). En el resto de pantallas sí pinta el fondo normal.
            .background(
                if (state.screen == Screen.GAME && !state.testWindow) Color.Transparent
                else BgDeep
            )
    ) {
        // Superficie del juego: se monta en cuanto arranca la partida para que
        // el puente EGL tenga una ANativeWindow antes de que JLI_Launch
        // inicialice OpenGL. Sin esto el JVM arrancaba sin ventana.
        // En el modo de prueba NO se monta: sin partida detrás la textura solo
        // es un rectángulo negro que tapaba el mando entero.
        if ((state.launching || state.gameRunning) && !state.testWindow) {
            GameSurface(
                performanceMode = state.settings.performanceMode,
                renderScaleOverride = state.settings.renderScale
            )
        }

        // Controles virtuales y capa interactiva durante la partida. Solo en la
        // pantalla de partida: si el jugador se va a Inicio la partida sigue
        // viva detrás y esto no debe tapar el launcher.
        if (state.gameRunning && state.screen == Screen.GAME) {
            com.zyrovent.glauncher.ui.components.VirtualGamepadOverlay(
                modifier = Modifier.fillMaxSize(),
                settings = state.settings,
                musicVm = musicVm,
                onUpdateSettings = vm::updateSettings,
                // Ir a Inicio ya NO cierra la partida: solo cambia de pantalla.
                onNavigate = { screen -> vm.navigate(screen) },
                onExitGame = { vm.closeGame() }
            )
        }

        // Motor de audio de GMusic: WebView invisible, no tapa la interfaz.
        // En partida va en capa software para no pelearse con la GPU del juego.
        MusicAudioEngine(vm = musicVm, gameActive = state.gameRunning)

        if (state.screen != Screen.GAME) {
            Box(Modifier.fillMaxSize()) {
                GLauncherWallpaper(
                    index = state.settings.wallpaper,
                    customPath = state.settings.wallpaperPath
                )

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        UnifiedTopBar(
                            state = state,
                            launcherVersion = launcherVersion,
                            onMenu = { onShowMenuChange(true) },
                            onNotifications = { onShowNotificationsChange(true) },
                            onAccount = { onShowProfileChange(true) },
                            modifier = Modifier
                                .padding(
                                    top = 4.dp,
                                    start = huecoBarraLateral() + 4.dp,
                                    end = if (esTablet()) 14.dp else 10.dp
                                )
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .imePadding()
                ) { innerPadding ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(start = huecoBarraLateral())
                            .imePadding()
                    ) {
                        AnimatedContent(
                            targetState = state.screen,
                            transitionSpec = {
                                (fadeIn(tween(240)) +
                                    scaleIn(initialScale = 0.97f, animationSpec = tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith
                                    (fadeOut(tween(150)) + scaleOut(targetScale = 0.985f, animationSpec = tween(150)))
                            },
                            label = "screenTransition"
                        ) { screen ->
                            when (screen) {
                            // La pantalla de partida no dibuja el launcher: la
                            // cubre el overlay de controles.
                            Screen.GAME -> Unit

                            Screen.HOME -> HomeScreen(
                                state = state,
                                launcherVersion = launcherVersion,
                                onPlay = { vm.launch() },
                                onResumeGame = vm::openGame,
                                onStop = { vm.closeGame() },
                                onPickVersion = { vm.navigate(Screen.VERSIONS) },
                                onSelectVersion = vm::selectVersion,
                                onOpenAccounts = { vm.navigate(Screen.ACCOUNTS) },
                                onOpenLogs = vm::openLogs,
                                onOpenSettings = { vm.navigate(Screen.SETTINGS) },
                                onNavigate = vm::navigate,
                                onMarkEventsRead = vm::markEventsRead,
                                onClearEvents = vm::clearEvents
                            )

                            Screen.VERSIONS -> VersionsScreen(
                                state = state,
                                onRefresh = vm::refreshVersions,
                                onSelect = vm::selectVersion,
                                onInstallFabric = vm::installFabric,
                                onSelectLoader = vm::selectLoader,
                                onInstallLoader = vm::installLoader
                            )

                            Screen.ACCOUNTS -> AccountsScreen(
                                state = state,
                                onAdd = vm::addAccount,
                                onSelect = vm::selectAccount,
                                onRemove = vm::removeAccount,
                                onOpenShop = { vm.navigate(Screen.SHOP) }
                            )

                            Screen.MUSIC -> MusicScreen(vm = musicVm)

                            Screen.SHOP -> com.zyrovent.glauncher.ui.screens.ShopScreen(
                                state = state,
                                // Los HUD se aplican al mando virtual y se guardan
                                // como cualquier otro cambio de ajustes.
                                onApplyHud = { botones ->
                                    vm.updateSettings(state.settings.copy(virtualButtons = botones))
                                },
                                onOpenAccounts = { vm.navigate(Screen.ACCOUNTS) }
                            )

                            Screen.MODS -> ModsScreen()

                            Screen.SETTINGS -> SettingsScreen(
                                state = state,
                                onWallpaper = vm::setWallpaper,
                                onWallpaperFile = vm::setWallpaperFromUri,
                                onClearWallpaper = vm::clearWallpaper,
                                onAccent = vm::setAccent,
                                onRam = vm::setRam,
                                onRenderer = vm::setRenderer,
                                onPerformanceMode = vm::setPerformanceMode,
                                onRenderScale = vm::setRenderScale,
                                onFpsLimit = vm::setFpsLimit,
                                onSounds = vm::setSounds,
                                onJvmArgs = vm::setCustomJvmArgs,
                                onOpenLogs = vm::openLogs,
                                onImportRuntime = vm::importRuntime,
                                onRemoveRuntime = vm::removeRuntime,
                                onDownloadRuntime = vm::downloadRuntime,
                                onTestRuntime = vm::testRuntime,
                                onTestGameWindow = vm::testGameWindow,
                                onTestJre = vm::testJreConsole,
                                onUseJoystick = vm::setUseJoystick,
                                onControlsOpacity = vm::setControlsOpacity,
                                onControlsScale = vm::setControlsScale,
                                onMouseSensitivity = vm::setMouseSensitivity,
                                onGyroEnabled = vm::setGyroEnabled,
                                onGyroSensitivity = vm::setGyroSensitivity,
                                onVolumeMacro = { slot, tecla ->
                                    vm.updateSettings(
                                        state.settings.copy(
                                            volUpKey = if (slot == 0) tecla else state.settings.volUpKey,
                                            volDownKey = if (slot == 1) tecla else state.settings.volDownKey,
                                            // Usar la tecla suelta quita la macro compuesta.
                                            macroVolUpId = if (slot == 0) "" else state.settings.macroVolUpId,
                                            macroVolDownId = if (slot == 1) "" else state.settings.macroVolDownId
                                        )
                                    )
                                },
                                onMacroSave = { macro ->
                                    val actuales = state.settings.macros
                                    val nuevas = if (actuales.any { it.id == macro.id }) {
                                        actuales.map { if (it.id == macro.id) macro else it }
                                    } else {
                                        actuales + macro
                                    }
                                    vm.updateSettings(state.settings.copy(macros = nuevas))
                                },
                                onMacroDelete = { id ->
                                    vm.updateSettings(
                                        state.settings.copy(
                                            macros = state.settings.macros.filterNot { it.id == id },
                                            macroVolUpId = if (state.settings.macroVolUpId == id) "" else state.settings.macroVolUpId,
                                            macroVolDownId = if (state.settings.macroVolDownId == id) "" else state.settings.macroVolDownId
                                        )
                                    )
                                },
                                onMacroAssign = { slot, id ->
                                    vm.updateSettings(
                                        state.settings.copy(
                                            macroVolUpId = if (slot == 0) id else state.settings.macroVolUpId,
                                            macroVolDownId = if (slot == 1) id else state.settings.macroVolDownId
                                        )
                                    )
                                },
                                onShowTutorial = { onShowTutorialChange(true) }
                            )
                            }
                        }
                    }
                }
            }
        }

        if (state.screen != Screen.GAME && !state.launching) {
            val railAlpha by animateFloatAsState(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260),
                label = "railAlpha"
            )
            FloatingNavRail(
                current = state.screen,
                onSelect = vm::navigate,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = if (esTablet()) 14.dp else 10.dp)
                    .graphicsLayer { alpha = railAlpha }
            )
        }

        HomeUpperMenu(
            visible = showMenu,
            state = state,
            launcherVersion = launcherVersion,
            onClose = { onShowMenuChange(false) },
            onNavigate = { screen ->
                onShowMenuChange(false)
                vm.navigate(screen)
            },
            onUpdate = {
                onShowMenuChange(false)
                onShowUpdateChange(true)
            },
            onProfile = {
                onShowMenuChange(false)
                onShowProfileChange(true)
            },
            onNotifications = {
                onShowMenuChange(false)
                onShowNotificationsChange(true)
            },
            onPlay = {
                onShowMenuChange(false)
                vm.launch()
            }
        )

        UpdateModal(
            visible = showUpdate,
            state = state,
            launcherVersion = launcherVersion,
            onClose = { onShowUpdateChange(false) }
        )

        NotificationsModal(
            visible = showNotifications,
            events = state.events,
            remote = state.remoteNotifications,
            onClose = { onShowNotificationsChange(false) },
            onClear = vm::clearEvents
        )

        ProfileModal(
            visible = showProfile,
            account = state.selectedAccount,
            selectedVersion = state.settings.selectedVersion,
            onClose = { onShowProfileChange(false) },
            onOpenAccounts = {
                onShowProfileChange(false)
                vm.navigate(Screen.ACCOUNTS)
            },
            onOpenShop = {
                onShowProfileChange(false)
                vm.navigate(Screen.SHOP)
            }
        )



        // Mini reproductor eliminado a petición: ahora la música se gestiona directamente desde la notificación o la pestaña GMusic.

        if (state.showLogs) {
            if (state.jreConsole) {
                LogsOverlay(
                    logs = logs,
                    onClose = vm::closeLogs,
                    onClear = vm::clearLogs,
                    title = "Consola JRE",
                    subtitle = "Prueba de la máquina virtual",
                    tag = "JVM",
                    emptyText = "Arrancando la máquina virtual…"
                )
            } else {
                LogsOverlay(logs = logs, onClose = vm::closeLogs, onClear = vm::clearLogs)
            }
        }

        // Notificación emergente toast generada por GSS notify("...")
        val gssNotification = com.zyrovent.glauncher.gss.GssEngine.latestNotification
        if (gssNotification != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 46.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.9f))
                        .border(1.dp, com.zyrovent.glauncher.ui.theme.BedrockGreen)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    PixelText(
                        text = gssNotification,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Llamada de GChat por encima de todo el launcher: si va antes, el
        // contenido de la pantalla la tapa (por eso no se veía al recibir).
        if (state.screen != Screen.GAME) {
            CallOverlay()
        }

        state.notice?.let { notice ->
            NoticeDialog(notice = notice, onDismiss = vm::dismissNotice)
        }

        com.zyrovent.glauncher.ui.screens.OnboardingOverlay(
            visible = showTutorial && state.screen != Screen.GAME && !state.launching,
            hasAccount = state.selectedAccount != null,
            onDismiss = { onShowTutorialChange(false) },
            onNavigate = vm::navigate
        )
    }
}

@Composable
private fun NoticeDialog(notice: Notice, onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        BedrockWindow(
            title = notice.title,
            subtitle = "GLauncher",
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            PixelText(
                text = notice.detail,
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                McButton(
                    text = "ENTENDIDO",
                    onClick = onDismiss,
                    height = 32.dp
                )
            }
        }
    }
}
