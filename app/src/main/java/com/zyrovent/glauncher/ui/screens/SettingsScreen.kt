package com.zyrovent.glauncher.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.UiState
import com.zyrovent.glauncher.data.GamePaths
import com.zyrovent.glauncher.data.LauncherSettings
import com.zyrovent.glauncher.data.MemoryBudget
import com.zyrovent.glauncher.data.RuntimeManager
import com.zyrovent.glauncher.data.StorageKind
import com.zyrovent.glauncher.data.StorageReport
import com.zyrovent.glauncher.data.StorageUsage
import com.zyrovent.glauncher.ui.components.BedrockAnimatedSwitch
import com.zyrovent.glauncher.ui.components.BedrockOptionRow
import com.zyrovent.glauncher.ui.components.BedrockSelector
import com.zyrovent.glauncher.ui.components.BedrockSlider
import com.zyrovent.glauncher.ui.components.BedrockTab
import com.zyrovent.glauncher.ui.components.BedrockToggle
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconDisk
import com.zyrovent.glauncher.ui.components.IconDownload
import com.zyrovent.glauncher.ui.components.IconFolder
import com.zyrovent.glauncher.ui.components.IconGear
import com.zyrovent.glauncher.ui.components.IconJava
import com.zyrovent.glauncher.ui.components.IconList
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.IconStar
import com.zyrovent.glauncher.ui.components.IconTrash
import com.zyrovent.glauncher.ui.components.IconWorld
import com.zyrovent.glauncher.ui.components.InfoRow
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McPanel
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.McTextField
import com.zyrovent.glauncher.ui.components.PixelArt
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.SectionLabel
import com.zyrovent.glauncher.ui.components.wallpaperRes
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.Gold
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState
import com.zyrovent.glauncher.ui.theme.palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class SettingsCategory(val label: String) {
    GENERAL("General"),
    CONTROLS("Controles"),
    VIDEO("Vídeo"),
    JAVA("Java"),
    STORAGE("Almacenamiento"),
    ABOUT("Acerca de")
}

@Composable
fun SettingsScreen(
    state: UiState,
    onWallpaper: (Int) -> Unit,
    onWallpaperFile: (android.net.Uri) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    /** Color de acento en ARGB; 0 = el del tema. */
    onAccent: (Long) -> Unit = {},
    onRam: (Int) -> Unit,
    onRenderer: (String) -> Unit,
    onPerformanceMode: (String) -> Unit = {},
    onRenderScale: (Float) -> Unit = {},
    onFpsLimit: (Int) -> Unit = {},
    onSounds: (Boolean) -> Unit,
    onJvmArgs: (String) -> Unit,
    onOpenLogs: () -> Unit,
    onImportRuntime: (Uri, Int) -> Unit,
    onRemoveRuntime: (Int) -> Unit,
    onDownloadRuntime: (String, Int) -> Unit,
    onTestRuntime: (Int) -> Unit,
    onTestGameWindow: () -> Unit = {},
    onTestJre: () -> Unit = {},
    onUseJoystick: (Boolean) -> Unit = {},
    onControlsOpacity: (Float) -> Unit = {},
    onControlsScale: (Float) -> Unit = {},
    onMouseSensitivity: (Float) -> Unit = {},
    onGyroEnabled: (Boolean) -> Unit = {},
    onGyroSensitivity: (Float) -> Unit = {},
    /** (hueco, tecla): 0 = VOL+, 1 = VOL-. 0 como tecla = volumen normal. */
    onVolumeMacro: (Int, Int) -> Unit = { _, _ -> },
    onMacroSave: (com.zyrovent.glauncher.data.Macro) -> Unit = {},
    onMacroDelete: (String) -> Unit = {},
    /** (hueco, idMacro): asigna una macro a VOL+ (0) o VOL- (1). */
    onMacroAssign: (Int, String) -> Unit = { _, _ -> },
    onShowTutorial: () -> Unit = {}
) {
    val context = LocalContext.current
    val paths = remember { GamePaths(context) }
    var ram by remember(state.settings.ramMb) { mutableFloatStateOf(state.settings.ramMb.toFloat()) }
    var runtimeUrl by remember { mutableStateOf("") }
    var targetMajor by remember { mutableStateOf(17) }
    var category by remember { mutableStateOf(SettingsCategory.GENERAL) }

    val jrePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportRuntime(uri, targetMajor)
    }

    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ---- Menú de categorías, como la columna izquierda de Bedrock ----
        Column(Modifier.fillMaxHeight().weight(0.32f)) {
            BedrockWindow(
                title = "Ajustes",
                subtitle = "GLauncher ${com.zyrovent.glauncher.BuildConfig.VERSION_NAME}",
                icon = IconGear,
                modifier = Modifier.fillMaxWidth().weight(1f),
                fillHeight = true,
                contentModifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                SettingsCategory.entries.forEach { entry ->
                    BedrockTab(
                        text = entry.label,
                        selected = category == entry,
                        onClick = { category = entry },
                        icon = when (entry) {
                            SettingsCategory.GENERAL -> IconGear
                            SettingsCategory.CONTROLS -> IconPlay
                            SettingsCategory.VIDEO -> IconStar
                            SettingsCategory.JAVA -> IconJava
                            SettingsCategory.STORAGE -> IconFolder
                            SettingsCategory.ABOUT -> IconList
                        },
                        badge = when (entry) {
                            SettingsCategory.VIDEO -> when (state.settings.performanceMode) {
                                LauncherSettings.MODE_TURBO -> "TURBO"
                                LauncherSettings.MODE_ULTRA -> "MAX"
                                LauncherSettings.MODE_QUALITY -> "HD"
                                else -> "AUTO"
                            }
                            SettingsCategory.JAVA -> if (state.installedRuntimes.isEmpty()) "AUTO"
                                else state.installedRuntimes.sorted().joinToString("·")
                            else -> null
                        }
                    )
                }
                PixelDivider()
                SectionLabel("Estado del motor")
                InfoRow(
                    "Runtime",
                    if (state.runtimeInstalled) {
                        state.installedRuntimes.joinToString(" · ")
                    } else {
                        "No instalado"
                    },
                    if (state.runtimeInstalled) BedrockGreen else BedrockTextDim
                )
                McButton(
                    text = "VER REGISTRO",
                    onClick = onOpenLogs,
                    icon = IconList,
                    tone = McButtonTone.Ghost,
                    modifier = Modifier.fillMaxWidth(),
                    height = 32.dp
                )
            }
        }

        // ---- Contenido de la categoría seleccionada ----
        Column(Modifier.fillMaxHeight().weight(0.68f)) {
            BedrockWindow(
                title = category.label,
                subtitle = "Toca las filas para cambiar cada opción",
                icon = when (category) {
                    SettingsCategory.GENERAL -> IconGear
                    SettingsCategory.CONTROLS -> IconPlay
                    SettingsCategory.VIDEO -> IconStar
                    SettingsCategory.JAVA -> IconJava
                    SettingsCategory.STORAGE -> IconFolder
                    SettingsCategory.ABOUT -> IconList
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
                fillHeight = true,
                contentModifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = category,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                            androidx.compose.animation.slideInVertically(
                                androidx.compose.animation.core.tween(220)
                            ) { it / 18 }) togetherWith
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
                    },
                    label = "settingsCategory"
                ) { activeCategory ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeCategory) {
                            SettingsCategory.GENERAL -> GeneralSettings(
                                state = state,
                                onWallpaper = onWallpaper,
                                onWallpaperFile = onWallpaperFile,
                                onClearWallpaper = onClearWallpaper,
                                onAccent = onAccent,
                                onSounds = onSounds,
                                onJvmArgs = onJvmArgs,
                                onShowTutorial = onShowTutorial
                            )

                            SettingsCategory.CONTROLS -> ControlsSettings(
                                state = state,
                                onUseJoystick = onUseJoystick,
                                onControlsOpacity = onControlsOpacity,
                                onControlsScale = onControlsScale,
                                onMouseSensitivity = onMouseSensitivity,
                                onGyroEnabled = onGyroEnabled,
                                onGyroSensitivity = onGyroSensitivity,
                                onVolumeMacro = onVolumeMacro,
                                onMacroSave = onMacroSave,
                                onMacroDelete = onMacroDelete,
                                onMacroAssign = onMacroAssign,
                                onTestGameWindow = onTestGameWindow
                            )

                            SettingsCategory.VIDEO -> VideoSettings(
                                state = state,
                                ram = ram,
                                onRamChange = { ram = it },
                                onRamCommit = { onRam(ram.toInt()) },
                                onRenderer = onRenderer,
                                onPerformanceMode = onPerformanceMode,
                                onRenderScale = onRenderScale,
                                onFpsLimit = onFpsLimit,
                                onTestJre = onTestJre
                            )

                            SettingsCategory.JAVA -> JavaSettings(
                                state = state,
                                runtimeUrl = runtimeUrl,
                                onRuntimeUrl = { runtimeUrl = it },
                                targetMajor = targetMajor,
                                onTargetMajor = { targetMajor = it },
                                onDownload = { url, major -> onDownloadRuntime(url, major) },
                                onPickFile = { jrePicker.launch("*/*") },
                                onTest = onTestRuntime,
                                onRemove = onRemoveRuntime
                            )

                            SettingsCategory.STORAGE -> StorageSettings(
                                paths = paths,
                                onOpenLogs = onOpenLogs
                            )

                            SettingsCategory.ABOUT -> AboutSettings(onShowTutorial = onShowTutorial)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlsSettings(
    state: UiState,
    onUseJoystick: (Boolean) -> Unit,
    onControlsOpacity: (Float) -> Unit,
    onControlsScale: (Float) -> Unit,
    onMouseSensitivity: (Float) -> Unit,
    onGyroEnabled: (Boolean) -> Unit,
    onGyroSensitivity: (Float) -> Unit,
    onVolumeMacro: (Int, Int) -> Unit,
    onMacroSave: (com.zyrovent.glauncher.data.Macro) -> Unit = {},
    onMacroDelete: (String) -> Unit = {},
    onMacroAssign: (Int, String) -> Unit = { _, _ -> },
    onTestGameWindow: () -> Unit
) {
    // Hueco del macro que se está configurando (null = ninguno).
    var macroSlot by remember { mutableStateOf<Int?>(null) }
    var macroEditando by remember { mutableStateOf<com.zyrovent.glauncher.data.Macro?>(null) }
    SectionLabel("Modo de Movimiento")
    BedrockOptionRow(
        label = "Usar Joystick analógico",
        description = "Reemplaza la cruceta D-Pad rígida por un joystick flotante 360°",
        onClick = { onUseJoystick(!state.settings.useJoystick) }
    ) {
        BedrockAnimatedSwitch(
            checked = state.settings.useJoystick,
            onCheckedChange = onUseJoystick
        )
    }

    PixelDivider()
    SectionLabel("Tamaño y Opacidad")

    var scale by remember(state.settings.controlsScale) { mutableFloatStateOf(state.settings.controlsScale) }
    BedrockOptionRow(
        label = "Escala de los controles",
        description = "Ajusta el tamaño general de los botones en pantalla (${"%.1f".format(scale)}x)"
    ) {
        BedrockSlider(
            value = scale,
            onValueChange = { scale = it },
            onValueChangeFinished = { onControlsScale(scale) },
            valueRange = 0.7f..1.5f,
            modifier = Modifier.width(150.dp)
        )
    }

    var opacity by remember(state.settings.controlsOpacity) { mutableFloatStateOf(state.settings.controlsOpacity) }
    BedrockOptionRow(
        label = "Opacidad de botones",
        description = "Transparencia del gamepad en partida (${(opacity * 100).toInt()}%)"
    ) {
        BedrockSlider(
            value = opacity,
            onValueChange = { opacity = it },
            onValueChangeFinished = { onControlsOpacity(opacity) },
            valueRange = 0.2f..1.0f,
            modifier = Modifier.width(150.dp)
        )
    }

    var sensitivity by remember(state.settings.mouseSensitivity) { mutableFloatStateOf(state.settings.mouseSensitivity) }
    BedrockOptionRow(
        label = "Sensibilidad de cámara",
        description = "Velocidad de giro al arrastrar la pantalla (${"%.2f".format(sensitivity)}x)"
    ) {
        BedrockSlider(
            value = sensitivity,
            onValueChange = { sensitivity = it },
            onValueChangeFinished = { onMouseSensitivity(sensitivity) },
            valueRange = 0.3f..3.0f,
            modifier = Modifier.width(150.dp)
        )
    }

    var gyroSens by remember(state.settings.gyroSensitivity) {
        mutableFloatStateOf(state.settings.gyroSensitivity)
    }
    BedrockOptionRow(
        label = "Giroscopio",
        description = "Mira alrededor inclinando el celular, sin tocar la pantalla",
        onClick = { onGyroEnabled(!state.settings.gyroEnabled) }
    ) {
        BedrockAnimatedSwitch(
            checked = state.settings.gyroEnabled,
            onCheckedChange = onGyroEnabled
        )
    }

    if (state.settings.gyroEnabled) {
        BedrockOptionRow(
            label = "Sensibilidad del giroscopio",
            description = "Giro más rápido con el celular (${"%.2f".format(gyroSens)}x)"
        ) {
            BedrockSlider(
                value = gyroSens,
                onValueChange = { gyroSens = it },
                onValueChangeFinished = { onGyroSensitivity(gyroSens) },
                valueRange = 0.2f..3.0f,
                modifier = Modifier.width(150.dp)
            )
        }
    }

    PixelDivider()
    SectionLabel("Macros de volumen")

    // VOL+ / VOL-: cada botón puede lanzar una macro entera o una tecla suelta.
    listOf(0, 1).forEach { slot ->
        val macroId = if (slot == 0) state.settings.macroVolUpId else state.settings.macroVolDownId
        val macro = state.settings.macros.firstOrNull { it.id == macroId }
        val teclaSuelta = if (slot == 0) state.settings.volUpKey else state.settings.volDownKey
        BedrockOptionRow(
            label = if (slot == 0) "Botón VOL+" else "Botón VOL-",
            description = when {
                macro != null -> "Macro \"${macro.nombre}\" (${macro.pasos.size} pasos)"
                teclaSuelta != 0 -> "Manda ${com.zyrovent.glauncher.data.VirtualButton.keyLabel(teclaSuelta)} al juego"
                else -> if (slot == 0) "Sube el volumen (normal)" else "Baja el volumen (normal)"
            }
        ) {
            McButton(
                text = macro?.nombre ?: if (teclaSuelta == 0) "VOL"
                else com.zyrovent.glauncher.data.VirtualButton.keyLabel(teclaSuelta),
                onClick = { macroSlot = slot },
                tone = McButtonTone.Primary,
                height = 36.dp
            )
        }
    }

    macroSlot?.let { slot ->
        val actualKey = if (slot == 0) state.settings.volUpKey else state.settings.volDownKey
        val actualMacro = if (slot == 0) state.settings.macroVolUpId else state.settings.macroVolDownId
        Column(
            Modifier
                .fillMaxWidth()
                .background(com.zyrovent.glauncher.ui.theme.BedrockPanel)
                .border(1.dp, BedrockBorder)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelText(
                text = "QUÉ HACE ${if (slot == 0) "VOL+" else "VOL-"}",
                color = BedrockText,
                style = MaterialTheme.typography.titleSmall
            )
            // Macro asignada, si hay alguna.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                McButton(
                    text = "VOLUMEN",
                    onClick = { onVolumeMacro(slot, 0); onMacroAssign(slot, ""); macroSlot = null },
                    tone = if (actualKey == 0 && actualMacro.isEmpty()) McButtonTone.Success else McButtonTone.Ghost,
                    height = 32.dp
                )
                state.settings.macros.forEach { macro ->
                    McButton(
                        text = macro.nombre,
                        onClick = { onMacroAssign(slot, macro.id); macroSlot = null },
                        tone = if (macro.id == actualMacro) McButtonTone.Success else McButtonTone.Ghost,
                        height = 32.dp
                    )
                }
            }
            McButton(
                text = "CERRAR",
                onClick = { macroSlot = null },
                tone = McButtonTone.Ghost,
                height = 32.dp
            )
        }
    }

    // ---- Lista de macros ----
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelText(
            text = "MIS MACROS (${state.settings.macros.size})",
            color = BedrockTextDim,
            style = MaterialTheme.typography.labelMedium
        )
        Spacer(Modifier.weight(1f))
        McButton(
            text = "+ NUEVA MACRO",
            onClick = {
                macroEditando = com.zyrovent.glauncher.data.Macro.nueva("Macro ${state.settings.macros.size + 1}")
            },
            tone = McButtonTone.Success,
            height = 32.dp
        )
    }

    // Plantillas rápidas para crear macros útiles de Minecraft con 1 toque
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelText("PLANTILLAS:", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
        val presets = listOf(
            "Sprint+Salto" to listOf(
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_MANTENER, 87, 350),
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_TECLA, 32, 120)
            ),
            "Soltar Stack" to listOf(
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_MANTENER, 341, 200),
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_TECLA, 81, 100)
            ),
            "F3+A Chunks" to listOf(
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_MANTENER, 292, 200),
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_TECLA, 65, 100)
            ),
            "F3+B Hitbox" to listOf(
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_MANTENER, 292, 200),
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_TECLA, 66, 100)
            ),
            "Vista F5" to listOf(
                com.zyrovent.glauncher.data.MacroStep(com.zyrovent.glauncher.data.MacroStep.TIPO_TECLA, 294, 100)
            )
        )
        presets.forEach { (nombrePreset, pasosPreset) ->
            McButton(
                text = "+ $nombrePreset",
                onClick = {
                    val nueva = com.zyrovent.glauncher.data.Macro.nueva(nombrePreset).copy(pasos = pasosPreset)
                    onMacroSave(nueva)
                },
                tone = McButtonTone.Ghost,
                height = 28.dp
            )
        }
    }

    if (state.settings.macros.isEmpty()) {
        Text(
            "Crea una macro con varias teclas, clics y esperas o usa una plantilla rápida.",
            color = BedrockTextDim,
            fontSize = 11.sp
        )
    }
    state.settings.macros.forEach { macro ->
        val totalMs = macro.pasos.sumOf { it.ms }
        val resumenPasos = if (macro.pasos.isEmpty()) "Vacía · todavía sin pasos"
        else "${macro.pasos.size} pasos (${totalMs} ms) · " +
            macro.pasos.take(3).joinToString(" · ") { it.descripcion } +
            if (macro.pasos.size > 3) " …" else ""
        BedrockOptionRow(
            label = macro.nombre,
            description = resumenPasos
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                McButton(
                    text = "EDITAR",
                    onClick = { macroEditando = macro },
                    tone = McButtonTone.Primary,
                    height = 32.dp
                )
                McButton(
                    text = "COPIAR",
                    onClick = {
                        val copia = com.zyrovent.glauncher.data.Macro.nueva("${macro.nombre} (copia)")
                            .copy(pasos = macro.pasos)
                        onMacroSave(copia)
                    },
                    tone = McButtonTone.Ghost,
                    height = 32.dp
                )
                McButton(
                    text = "BORRAR",
                    onClick = { onMacroDelete(macro.id) },
                    tone = McButtonTone.Danger,
                    height = 32.dp
                )
            }
        }
    }

    macroEditando?.let { macro ->
        com.zyrovent.glauncher.ui.components.MacroEditor(
            inicial = macro,
            onSave = onMacroSave,
            onClose = { macroEditando = null }
        )
    }

    PixelDivider()
    SectionLabel("Probar configuración")
    BedrockOptionRow(
        label = "Probar controles en vivo",
        description = "Abre la ventana de juego para probar el joystick y los botones"
    ) {
        McButton(
            text = "PROBAR",
            onClick = onTestGameWindow,
            tone = McButtonTone.Success,
            height = 36.dp
        )
    }
}

@Composable
private fun GeneralSettings(
    state: UiState,
    onWallpaper: (Int) -> Unit,
    onSounds: (Boolean) -> Unit,
    onJvmArgs: (String) -> Unit,
    onWallpaperFile: (android.net.Uri) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onAccent: (Long) -> Unit = {},
    onShowTutorial: () -> Unit = {}
) {
    val context = LocalContext.current
    // Selector de documentos: permite elegir fotos, GIF, WebP animado o videos .mp4.
    val elegirFondo = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onWallpaperFile(uri) }

    SectionLabel("Tema del launcher")
    LauncherStyle.entries.forEach { estilo ->
        val selected = LauncherStyleState.style == estilo
        BedrockOptionRow(
            label = estilo.label,
            description = estilo.description,
            onClick = { LauncherStyleState.apply(context, estilo) }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(estilo.palette.voidBg, estilo.palette.panel, estilo.palette.accent).forEach { color ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(color)
                            .border(1.dp, BedrockBorderSoft)
                    )
                }
                Spacer(Modifier.width(6.dp))
                if (selected) {
                    PixelIcon(art = IconCheck, size = 14.dp, tint = BedrockGreen)
                } else {
                    Spacer(Modifier.width(14.dp))
                }
            }
        }
    }

    PixelDivider()
    SectionLabel("Fondo de pantalla")
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        (1..5).forEach { index ->
            val selected = state.settings.wallpaper == index
            Image(
                painter = painterResource(wallpaperRes(index)),
                contentDescription = "Fondo $index",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 84.dp, height = 48.dp)
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) BedrockGreen else BedrockBorderSoft
                    )
                    .clickable { onWallpaper(index) }
            )
        }
    }

    // ---- Fondo propio: foto, GIF, WebP animado o video .mp4 ----
    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            McButton(
                text = "ELEGIR FOTO / GIF / MP4",
                onClick = { elegirFondo.launch(arrayOf("image/*", "video/mp4", "video/webm", "video/*")) },
                tone = McButtonTone.Primary,
                height = 36.dp
            )
            if (state.settings.wallpaperPath.isNotBlank()) {
                val archivo = remember(state.settings.wallpaperPath) {
                    java.io.File(state.settings.wallpaperPath)
                }
                val pesoMb = remember(archivo.path, archivo.length()) {
                    if (archivo.exists()) "%.1f MB".format(archivo.length() / (1024f * 1024f)) else ""
                }
                val etiqueta = when {
                    state.settings.wallpaperPath.endsWith(".mp4", true) ||
                        state.settings.wallpaperPath.endsWith(".webm", true) ||
                        state.settings.wallpaperPath.endsWith(".mkv", true) ||
                        state.settings.wallpaperPath.endsWith(".mov", true) -> "VIDEO $pesoMb".trim()
                    state.settings.wallpaperPath.endsWith(".gif", true) ||
                        state.settings.wallpaperPath.endsWith(".webp", true) -> "ANIMADO $pesoMb".trim()
                    else -> "IMAGEN $pesoMb".trim()
                }
                McTag(etiqueta, BedrockGreen)
                McButton(
                    text = "QUITAR",
                    onClick = onClearWallpaper,
                    tone = McButtonTone.Danger,
                    height = 36.dp
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Puedes usar cualquier foto, GIF, WebP animado o video .mp4. Los videos se reproducen en bucle, sin sonido, y se pausan solos al jugar.",
            color = BedrockTextDim,
            fontSize = 11.sp
        )
    }

    PixelDivider()
    SectionLabel("Color de acento")
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 0 = el color del tema activo.
        FichaAcento(
            color = LauncherStyleState.style.palette.accent,
            seleccionado = state.settings.accentColor == 0L,
            onClick = { onAccent(0L) }
        )
        ACENTOS.forEach { argb ->
            FichaAcento(
                color = androidx.compose.ui.graphics.Color(argb.toInt()),
                seleccionado = state.settings.accentColor == argb,
                onClick = { onAccent(argb) }
            )
        }
    }

    BedrockOptionRow(
        label = "Efectos de sonido",
        description = "Sonidos de los assets en botones y errores"
    ) {
        BedrockAnimatedSwitch(checked = state.settings.sounds, onCheckedChange = onSounds)
    }

    BedrockOptionRow(
        label = "Guía rápida de inicio",
        description = "Vuelve a ver el tutorial inicial paso a paso"
    ) {
        McButton(
            text = "VER GUÍA",
            onClick = onShowTutorial,
            tone = McButtonTone.Primary,
            height = 32.dp
        )
    }

    SectionLabel("Argumentos JVM extra")
    McTextField(
        value = state.settings.customJvmArgs,
        onValueChange = onJvmArgs,
        placeholder = "-XX:+UseSerialGC ..."
    )
}

@Composable
private fun VideoSettings(
    state: UiState,
    ram: Float,
    onRamChange: (Float) -> Unit,
    onRamCommit: () -> Unit,
    onRenderer: (String) -> Unit,
    onPerformanceMode: (String) -> Unit,
    onRenderScale: (Float) -> Unit,
    onFpsLimit: (Int) -> Unit,
    onTestJre: () -> Unit
) {
    val renderers = LauncherSettings.RENDERERS
    val appContext = LocalContext.current
    val index = renderers.indexOf(state.settings.renderer).coerceAtLeast(0)
    // Tope real del equipo: pedir más de lo que la RAM sostiene hacía que
    // Android cerrara Minecraft por falta de memoria.
    val totalRamMb = remember { MemoryBudget.totalMb(appContext) }
    val (gpuName, gpuLabel) = remember { com.zyrovent.glauncher.launch.GpuProfiles.resolve(appContext) }
    val maxRam = remember { MemoryBudget.safeMaxMb(appContext) }

    // Resumen del equipo para ayudar al usuario a elegir sin adivinar.
    McPanel(
        padding = androidx.compose.foundation.layout.PaddingValues(10.dp),
        borderColor = BedrockGreen.copy(alpha = 0.45f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelText("TU EQUIPO", color = BedrockGreen, style = MaterialTheme.typography.labelSmall)
            McTag("%.1f GB RAM".format(totalRamMb / 1024f), BedrockGreen)
            McTag(gpuName.uppercase(), Gold)
        }
        Spacer(Modifier.height(2.dp))
        PixelText(
            text = gpuLabel.ifBlank {
                if (totalRamMb <= 4200) "Recomendado: TURBO FPS o EXTREMO para menos tirones."
                else "Recomendado: AUTO o CALIDAD según la versión de Minecraft."
            },
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
    }
    val activeMode = state.settings.performanceMode
    val modeDesc = when (activeMode) {
        LauncherSettings.MODE_ULTRA -> "JVM: SerialGC + TieredStopAtLevel=1 (C1) + SoftRef 25ms + CodeCache 48m. Juego: 50%, chunks 2, mipmaps 0."
        LauncherSettings.MODE_TURBO -> "JVM: G1 tipo Aikar móvil (pausa 25ms, ParallelRefProc, DisableExplicitGC, Dedup) o SerialGC en <1.5GB. Juego: 65%, chunks 4."
        LauncherSettings.MODE_QUALITY -> "JVM: G1 completo (pausa 35ms, JIT C2 sin recortes, CodeCache 128m, SoftRef 200ms). Juego: 100% nativo."
        else -> "JVM y gráficos ajustados automáticamente según núcleos y RAM real del dispositivo."
    }
    val jvmPreview = remember(activeMode, ram.toInt()) {
        com.zyrovent.glauncher.launch.DeviceTuning.recommendedArgs(
            context = appContext,
            ramMb = ram.toInt(),
            javaMajor = 17,
            mods = 0,
            performanceMode = activeMode
        ).joinToString(" ")
    }

    SectionLabel("Modo de rendimiento")
    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                LauncherSettings.MODE_AUTO to "AUTO",
                LauncherSettings.MODE_TURBO to "TURBO FPS",
                LauncherSettings.MODE_ULTRA to "EXTREMO",
                LauncherSettings.MODE_QUALITY to "CALIDAD"
            ).forEach { (id, label) ->
                val selected = activeMode == id
                McButton(
                    text = label,
                    onClick = { onPerformanceMode(id) },
                    tone = when {
                        selected && id == LauncherSettings.MODE_ULTRA -> McButtonTone.Danger
                        selected && id == LauncherSettings.MODE_TURBO -> McButtonTone.Success
                        selected -> McButtonTone.Primary
                        else -> McButtonTone.Ghost
                    },
                    height = 32.dp
                )
            }
        }
        PixelText(
            text = modeDesc,
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.1f),
                    androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
                )
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                PixelText(
                    text = "ARGUMENTOS JVM ACTIVOS",
                    color = BedrockGreen,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = jvmPreview,
                    color = BedrockTextDim,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
        }
        PixelText(
            text = "Se aplica al iniciar la partida.",
            color = BedrockGreen,
            style = MaterialTheme.typography.labelSmall
        )
    }

    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Resolución de render", Modifier.weight(1f))
            McTag(
                if (state.settings.renderScale <= 0f) "AUTO"
                else "${(state.settings.renderScale * 100).toInt()}%",
                BedrockGreen
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LauncherSettings.RENDER_SCALES.forEach { scale ->
                val label = if (scale <= 0f) "AUTO" else "${(scale * 100).toInt()}%"
                val selected = kotlin.math.abs(state.settings.renderScale - scale) < 0.01f
                McButton(
                    text = label,
                    onClick = { onRenderScale(scale) },
                    tone = if (selected) McButtonTone.Success else McButtonTone.Ghost,
                    height = 30.dp
                )
            }
        }
        PixelText(
            text = "Bajar la resolución interna reduce el trabajo de la GPU y da la mayor subida de FPS en pantallas HD/FullHD.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
    }

    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Tope de FPS", Modifier.weight(1f))
            McTag(
                when (state.settings.fpsLimit) {
                    0 -> "AUTO"
                    260 -> "MAX"
                    else -> "${state.settings.fpsLimit} FPS"
                },
                BedrockGreen
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LauncherSettings.FPS_LIMITS.forEach { fps ->
                val label = when (fps) {
                    0 -> "AUTO"
                    260 -> "MAX"
                    else -> "$fps"
                }
                val selected = state.settings.fpsLimit == fps
                McButton(
                    text = label,
                    onClick = { onFpsLimit(fps) },
                    tone = if (selected) McButtonTone.Primary else McButtonTone.Ghost,
                    height = 30.dp
                )
            }
        }
        PixelText(
            text = "Limitar a 30 o 45 FPS evita que el teléfono se caliente y pierda rendimiento tras varios minutos.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
    }

    BedrockOptionRow(
        label = "Renderer",
        description = "Cambia la salida gráfica del cliente"
    ) {
        BedrockSelector(
            value = state.settings.renderer,
            onPrevious = { onRenderer(renderers[(index - 1 + renderers.size) % renderers.size]) },
            onNext = { onRenderer(renderers[(index + 1) % renderers.size]) }
        )
    }

    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Memoria asignada", Modifier.weight(1f))
            McTag("${ram.toInt()} MB", BedrockGreen)
        }
        BedrockSlider(
            value = ram,
            onValueChange = onRamChange,
            onValueChangeFinished = onRamCommit,
            valueRange = LauncherSettings.MIN_RAM.toFloat()..maxRam.toFloat(),
            steps = ((maxRam - LauncherSettings.MIN_RAM) / LauncherSettings.RAM_STEP - 1).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth()
        )
        PixelText(
            text = "Tu equipo sostiene hasta $maxRam MB. Más que eso y Android cierra el juego por falta de memoria.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
    }

    SectionLabel("Motor de ejecución")
    BedrockOptionRow(
        label = "Consola de la JRE",
        description = "Abre una consola y arranca la máquina virtual instalada (-version) sin Minecraft, para ver si JLI_Launch, libjvm.so y el heap arrancan y qué escribe HotSpot."
    ) {
        McButton(
            text = "PROBAR JRE",
            onClick = onTestJre,
            icon = IconPlay,
            tone = McButtonTone.Success,
            height = 36.dp
        )
    }

    InfoRow("Versión activa", state.settings.selectedVersion, BedrockText)
    InfoRow("Pantalla", "Horizontal, sin bordes", BedrockTextDim)
}

@Composable
private fun JavaSettings(
    state: UiState,
    runtimeUrl: String,
    onRuntimeUrl: (String) -> Unit,
    targetMajor: Int,
    onTargetMajor: (Int) -> Unit,
    onDownload: (String, Int) -> Unit,
    onPickFile: () -> Unit,
    onTest: (Int) -> Unit,
    onRemove: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(art = IconJava, size = 14.dp, tint = Gold)
        Spacer(Modifier.width(7.dp))
        SectionLabel("Runtimes instalados")
    }
    listOf(8, 17, 21, 25).forEach { major ->
        val installed = major in state.installedRuntimes
        val busy = state.runtimeImporting && state.runtimeInstallingMajor == major
        BedrockOptionRow(
            label = "Java $major",
            description = when {
                busy -> "Descargando…"
                installed -> if (major == 25) "Listo: se usa solo en 1.20.5+" else "Listo para lanzar"
                major == 8 -> "Minecraft 1.16.5 y anteriores"
                major == 17 -> "Minecraft 1.17 a 1.20.4"
                major == 21 -> "Minecraft 1.20.5 a 1.21.x"
                else -> "Minecraft 1.20.5+, 1.21 y 26.x (más rápido)"
            }
        ) {
            if (installed) {
                // Solo iconos: con texto se comían la etiqueta de la fila.
                McButton(
                    text = "",
                    onClick = { onTest(major) },
                    icon = IconPlay,
                    height = 26.dp,
                    enabled = !state.runtimeImporting,
                    modifier = Modifier.width(34.dp).padding(end = 4.dp)
                )
                McButton(
                    text = "",
                    onClick = { onRemove(major) },
                    icon = IconTrash,
                    tone = McButtonTone.Ghost,
                    height = 26.dp,
                    modifier = Modifier.width(34.dp)
                )
            } else {
                val preset = RuntimeManager.presetUrl(major)
                // Botón solo-icono: con texto se comía la etiqueta de la fila.
                McButton(
                    text = "",
                    onClick = { preset?.let { onDownload(it, major) } },
                    icon = IconDownload,
                    tone = McButtonTone.Success,
                    enabled = !state.runtimeImporting && preset != null,
                    height = 28.dp,
                    modifier = Modifier.width(38.dp)
                )
            }
            McTag(
                if (installed) "OK" else "—",
                if (installed) BedrockGreen else BedrockTextDim
            )
        }
    }

    PixelDivider()
    SectionLabel("Instalar motor propio")
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        McButton(
            "JAVA 8",
            { onTargetMajor(8) },
            tone = if (targetMajor == 8) McButtonTone.Primary else McButtonTone.Ghost,
            height = 28.dp,
            modifier = Modifier.weight(1f)
        )
        McButton(
            "JAVA 17",
            { onTargetMajor(17) },
            tone = if (targetMajor == 17) McButtonTone.Primary else McButtonTone.Ghost,
            height = 28.dp,
            modifier = Modifier.weight(1f)
        )
        McButton(
            "JAVA 21",
            { onTargetMajor(21) },
            tone = if (targetMajor == 21) McButtonTone.Primary else McButtonTone.Ghost,
            height = 28.dp,
            modifier = Modifier.weight(1f)
        )
        McButton(
            "JAVA 25",
            { onTargetMajor(25) },
            tone = if (targetMajor == 25) McButtonTone.Primary else McButtonTone.Ghost,
            height = 28.dp,
            modifier = Modifier.weight(1f)
        )
    }
    McTextField(
        value = runtimeUrl,
        onValueChange = onRuntimeUrl,
        placeholder = "https://…/jre8-arm64.tar.xz"
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        McButton(
            text = "DESCARGAR URL",
            onClick = { onDownload(runtimeUrl, targetMajor) },
            enabled = !state.runtimeImporting && runtimeUrl.isNotBlank(),
            modifier = Modifier.weight(1f),
            height = 30.dp
        )
        McButton(
            text = "ARCHIVO",
            onClick = onPickFile,
            enabled = !state.runtimeImporting,
            tone = McButtonTone.Ghost,
            modifier = Modifier.weight(1f),
            height = 30.dp
        )
    }
    PixelText(
        text = ".zip, .tar.gz y .tar.xz con bin/java. Una build de escritorio (glibc) no " +
            "arranca en Android: el motor debe ser de Android ARM64.",
        color = BedrockTextDim.copy(alpha = 0.85f),
        style = MaterialTheme.typography.bodySmall,
        maxLines = 3
    )
}

@Composable
private fun StorageSettings(paths: GamePaths, onOpenLogs: () -> Unit) {
    val report by produceState<StorageReport?>(initialValue = null, paths) {
        value = withContext(Dispatchers.IO) { StorageUsage.report(paths) }
    }

    SectionLabel("Espacio del dispositivo")
    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        val data = report
        if (data == null) {
            PixelText(
                text = "Midiendo el almacenamiento…",
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(art = IconDisk, size = 15.dp, tint = BedrockText)
                Spacer(Modifier.width(8.dp))
                PixelText(
                    text = StorageUsage.format(data.usedBytes) + " usados",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                McTag(StorageUsage.format(data.freeBytes) + " LIBRES", BedrockGreen)
            }

            StorageBar(data)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                data.slices.forEach { slice ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .background(SliceColor(slice.kind))
                                .border(1.dp, BedrockBorder)
                        )
                        Spacer(Modifier.width(5.dp))
                        PixelText(
                            text = slice.label + " " + StorageUsage.format(slice.bytes),
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
            InfoRow("Total del dispositivo", StorageUsage.format(data.totalBytes), BedrockTextDim)
        }
    }

    SectionLabel("Versiones instaladas")
    val versions = report?.versions.orEmpty()
    if (report != null && versions.isEmpty()) {
        PixelText(
            text = "Ninguna versión descargada todavía.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall
        )
    } else {
        versions.forEach { (name, bytes) ->
            StorageRow(IconWorld, name, StorageUsage.format(bytes), BedrockText)
        }
    }

    SectionLabel("Motores Java")
    val runtimes = report?.runtimes.orEmpty()
    if (report != null && runtimes.isEmpty()) {
        PixelText(
            text = "Sin runtimes instalados. Ve a Java para añadir uno.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall
        )
    } else {
        runtimes.forEach { (major, bytes) ->
            StorageRow(IconJava, "Java $major", StorageUsage.format(bytes), Gold)
        }
    }

    SectionLabel("Rutas")
    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        InfoRow("Instancias", paths.instancesDir.absolutePath, BedrockText)
        InfoRow("Runtimes", paths.runtimesDir.absolutePath, BedrockText)
        InfoRow("Raíz del juego", paths.gameRoot.absolutePath, BedrockText)
    }

    McButton(
        text = "ABRIR REGISTRO",
        onClick = onOpenLogs,
        tone = McButtonTone.Ghost,
        modifier = Modifier.fillMaxWidth(),
        height = 32.dp
    )
}

/** Barra tipo Bedrock: tramos de color y lo libre en gris. */
@Composable
private fun StorageBar(report: StorageReport) {
    val total = report.totalBytes.coerceAtLeast(1L)
    Row(
        Modifier
            .fillMaxWidth()
            .height(22.dp)
            .background(BedrockVoid)
            .border(1.dp, BedrockBorder)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        report.slices.forEach { slice ->
            val weight = (slice.bytes.toFloat() / total).coerceAtLeast(0.005f)
            Box(
                Modifier
                    .fillMaxHeight()
                    .weight(weight)
                    .background(SliceColor(slice.kind))
            )
        }
        val freeWeight = (report.freeBytes.toFloat() / total).coerceAtLeast(0.005f)
        Box(
            Modifier
                .fillMaxHeight()
                .weight(freeWeight)
                .background(BedrockRow.copy(alpha = 0.35f))
        )
    }
}

@Composable
private fun StorageRow(icon: PixelArt, label: String, value: String, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .background(BedrockRow.copy(alpha = 0.5f))
            .border(1.dp, BedrockBorderSoft.copy(alpha = 0.7f))
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelIcon(art = icon, size = 13.dp, tint = color.copy(alpha = 0.9f))
        Spacer(Modifier.width(8.dp))
        PixelText(
            text = label,
            color = BedrockText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        PixelText(text = value, color = color, style = MaterialTheme.typography.labelMedium)
    }
}

private fun SliceColor(kind: StorageKind): Color = when (kind) {
    StorageKind.Versions -> BedrockGreen
    StorageKind.Runtimes -> Gold
    StorageKind.Assets -> Color(0xFF54C4E8)
    StorageKind.Logs -> BedrockTextDim
    StorageKind.Other -> Color(0xFF8A8A98)
}

@Composable
private fun AboutSettings(onShowTutorial: () -> Unit = {}) {
    McPanel(padding = androidx.compose.foundation.layout.PaddingValues(10.dp)) {
        PixelText(
            text = "GLauncher ${com.zyrovent.glauncher.BuildConfig.VERSION_NAME}",
            color = BedrockText,
            style = MaterialTheme.typography.titleMedium
        )
        PixelText(
            text = "Launcher no oficial. No afiliado a Mojang ni Microsoft.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
        PixelDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            McTag("BETA", Gold)
            McButton(
                text = "VER GUÍA DE INICIO",
                onClick = onShowTutorial,
                tone = McButtonTone.Primary,
                height = 30.dp
            )
        }
        PixelText(
            text = "Interfaz adaptable entre Minecraft Bedrock y Material You 3.",
            color = BedrockTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2
        )
    }
    SectionLabel("Atajos")
    InfoRow("Jugar / detener", "Botón principal de Inicio", BedrockTextDim)
    InfoRow("Volver", "Gestos del sistema", BedrockTextDim)
    InfoRow("Motor Java", "Ajustes → Java", BedrockTextDim)
}

/** Paleta de acentos rápidos; el jugador elige y toda la app se tiñe. */
private val ACENTOS = listOf(
    0xFFCFBCFFL, // lavanda
    0xFF7FD1AE, // menta
    0xFFF5BF6B, // oro
    0xFFF2B8B5, // coral
    0xFF8AB4F8, // azul
    0xFFE07BE0, // magenta
    0xFF9FE870, // verde
    0xFFFF8FA3  // rosa
)

/** Círculo de color para elegir el acento. */
@Composable
private fun FichaAcento(
    color: androidx.compose.ui.graphics.Color,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(30.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(color)
            .border(
                if (seleccionado) 3.dp else 1.dp,
                if (seleccionado) BedrockText else BedrockBorderSoft,
                androidx.compose.foundation.shape.CircleShape
            )
            .clickable { onClick() }
    )
}
