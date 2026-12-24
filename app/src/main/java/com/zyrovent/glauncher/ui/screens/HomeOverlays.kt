package com.zyrovent.glauncher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.Screen
import com.zyrovent.glauncher.UiState
import com.zyrovent.glauncher.data.LauncherEvent
import com.zyrovent.glauncher.ui.components.IconBell
import com.zyrovent.glauncher.ui.components.IconBlock
import com.zyrovent.glauncher.ui.components.IconChat
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconDownload
import com.zyrovent.glauncher.ui.components.IconGear
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconHome
import com.zyrovent.glauncher.ui.components.IconList
import com.zyrovent.glauncher.ui.components.IconNote
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelPng
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGold
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.zyrovent.glauncher.ui.theme.WindowShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.BedrockRed
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.IconTrash

/**
 * Menú superior (Upper Menu): se desliza desde la izquierda con la marca, la
 * navegación, el aviso de novedades y el pie con versión + jugar.
 */
@Composable
fun HomeUpperMenu(
    visible: Boolean,
    state: UiState,
    launcherVersion: String,
    onClose: () -> Unit,
    onNavigate: (Screen) -> Unit,
    onUpdate: () -> Unit,
    onNotifications: () -> Unit,
    onProfile: () -> Unit,
    onPlay: () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        // Velo: un toque fuera del panel lo cierra.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BedrockVoid.copy(alpha = 0.6f))
                .clickable { onClose() }
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { -it } + fadeIn(),
        exit = slideOutHorizontally { -it } + fadeOut()
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(268.dp)
                .background(BedrockPanel)
                .border(1.dp, BedrockBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = "GLAUNCHER",
                        color = BedrockGold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    PixelText(
                        text = "A Minecraft Launcher",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Box(
                    modifier = Modifier.size(26.dp).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp)
            ) {
                MenuEntry("Inicio", png = R.drawable.ico_home, resaltado = state.screen == Screen.HOME) {
                    onNavigate(Screen.HOME)
                }
                MenuEntry("Versiones", IconBlock, resaltado = state.screen == Screen.VERSIONS) {
                    onNavigate(Screen.VERSIONS)
                }
                MenuEntry("Cuentas", png = R.drawable.ico_account, resaltado = state.screen == Screen.ACCOUNTS) {
                    onNavigate(Screen.ACCOUNTS)
                }
                MenuEntry("GMusic", png = R.drawable.ico_music, resaltado = state.screen == Screen.MUSIC) {
                    onNavigate(Screen.MUSIC)
                }
                MenuEntry("Mods", png = R.drawable.ico_mods, resaltado = state.screen == Screen.MODS) {
                    onNavigate(Screen.MODS)
                }
                MenuEntry("Ajustes", png = R.drawable.ico_settings, resaltado = state.screen == Screen.SETTINGS) {
                    onNavigate(Screen.SETTINGS)
                }
                MenuEntry("Registro", IconChat, resaltado = false) {
                    onNavigate(Screen.SETTINGS)
                }

                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(1.dp)
                        .background(BedrockBorderSoft)
                )
                Spacer(Modifier.height(4.dp))

                val sinLeer = state.events.count { !it.read }
                MenuEntry(
                    text = if (sinLeer > 0) "Notificaciones ($sinLeer)" else "Notificaciones",
                    png = R.drawable.ico_bell,
                    resaltado = false,
                    onClick = onNotifications
                )
                MenuEntry("Mi cuenta", png = R.drawable.ico_account, resaltado = false, onClick = onProfile)
                MenuEntry("Actualizaciones", IconDownload, resaltado = false, onClick = onUpdate)
            }

            // Pie: versión seleccionada + jugar.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockVoid.copy(alpha = 0.45f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BedrockRow)
                        .border(1.dp, BedrockBorder)
                        .clickable { onNavigate(Screen.VERSIONS) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIcon(art = IconBlock, size = 13.dp, tint = BedrockGreen)
                    Box(Modifier.width(6.dp))
                    PixelText(
                        text = "Minecraft ${state.settings.selectedVersion.ifBlank { "1.18" }}",
                        color = BedrockText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    PixelText(
                        text = "▼",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                McButton(
                    text = if (state.gameRunning) "VOLVER AL JUEGO" else if (state.launching) "INICIANDO…" else "JUGAR",
                    onClick = onPlay,
                    enabled = !state.launching,
                    tone = McButtonTone.Success,
                    icon = IconPlay,
                    modifier = Modifier.fillMaxWidth(),
                    height = 40.dp
                )
                PixelText(
                    text = "GLauncher v$launcherVersion",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun MenuEntry(
    text: String,
    art: com.zyrovent.glauncher.ui.components.PixelArt? = null,
    @androidx.annotation.DrawableRes png: Int? = null,
    resaltado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (resaltado) BedrockRow else BedrockPanel)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tinte = if (resaltado) BedrockGold else BedrockTextDim
        if (png != null) {
            PixelPng(png, size = 14.dp, tint = tinte)
        } else if (art != null) {
            PixelIcon(art = art, size = 14.dp, tint = tinte)
        }
        Box(Modifier.width(9.dp))
        PixelText(
            text = text,
            color = if (resaltado) BedrockText else BedrockTextDim,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Modal de actualización con soporte nativo de GitHub Releases (descarga e instalación). */
@Composable
fun UpdateModal(
    visible: Boolean,
    state: UiState,
    launcherVersion: String,
    onClose: () -> Unit
) {
    if (!visible) return
    val context = androidx.compose.ui.platform.LocalContext.current
    var estado by remember { mutableStateOf("Toca BUSCAR para comprobar GitHub Releases.") }
    var buscando by remember { mutableStateOf(false) }
    var descargando by remember { mutableStateOf(false) }
    var progresoDescarga by remember { mutableStateOf(0) }
    var nuevaRelease by remember { mutableStateOf<com.zyrovent.glauncher.data.GitHubRelease?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BedrockVoid.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.9f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIcon(art = IconDownload, size = 15.dp, tint = BedrockGold)
                Box(Modifier.width(8.dp))
                PixelText(
                    text = "ACTUALIZACIÓN GITHUB",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.size(26.dp).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(art = IconBlock, size = 34.dp, tint = BedrockGreen)
                    Box(Modifier.width(10.dp))
                    Column {
                        PixelText(
                            text = "GLauncher v$launcherVersion",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleSmall
                        )
                        PixelText(
                            text = "Minecraft ${state.settings.selectedVersion}",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BedrockVoid)
                        .border(1.dp, BedrockBorderSoft)
                        .padding(9.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelText(
                            text = "Estado",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelMedium
                        )
                        PixelText(
                            text = estado,
                            color = BedrockText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (descargando) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelText(
                            text = "Descargando actualización: $progresoDescarga%",
                            color = BedrockGold,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(Color(0xFF222222))
                                .border(1.dp, BedrockBorderSoft)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progresoDescarga / 100f)
                                    .background(BedrockGold)
                            )
                        }
                    }
                }

                val releaseActual = nuevaRelease
                if (releaseActual != null && releaseActual.apkUrl != null && !descargando) {
                    McButton(
                        text = "DESCARGAR E INSTALAR (${releaseActual.apkName ?: "APK"})",
                        onClick = {
                            descargando = true
                            estado = "Descargando versión v${releaseActual.tagName}..."
                            scope.launch {
                                val file = com.zyrovent.glauncher.data.GitHubUpdater.downloadApk(
                                    context = context,
                                    downloadUrl = releaseActual.apkUrl,
                                    fileName = releaseActual.apkName ?: "glauncher-update.apk",
                                    onProgress = { progresoDescarga = it }
                                )
                                descargando = false
                                if (file != null) {
                                    estado = "Descarga completa. Abriendo instalador..."
                                    com.zyrovent.glauncher.data.GitHubUpdater.installApk(context, file)
                                } else {
                                    estado = "Error al descargar el APK. Intenta de nuevo."
                                }
                            }
                        },
                        tone = McButtonTone.Success,
                        modifier = Modifier.fillMaxWidth(),
                        height = 40.dp
                    )
                } else if (!descargando) {
                    McButton(
                        text = if (buscando) "BUSCANDO EN GITHUB…" else "BUSCAR EN GITHUB",
                        onClick = {
                            if (buscando) return@McButton
                            buscando = true
                            estado = "Consultando GitHub Releases..."
                            scope.launch {
                                val release = com.zyrovent.glauncher.data.GitHubUpdater.checkLatestRelease()
                                buscando = false
                                if (release == null) {
                                    estado = "No se pudo conectar a GitHub o no hay releases disponibles."
                                } else {
                                    val isNewer = com.zyrovent.glauncher.data.GitHubUpdater.isNewerVersion(release.tagName, launcherVersion)
                                    if (isNewer) {
                                        nuevaRelease = release
                                        estado = "¡Nueva versión v${release.tagName} encontrada!\n${release.body.take(120)}"
                                    } else {
                                        nuevaRelease = null
                                        estado = "Ya estás en la versión más reciente (v$launcherVersion)."
                                    }
                                }
                            }
                        },
                        enabled = !buscando,
                        tone = McButtonTone.Primary,
                        modifier = Modifier.fillMaxWidth(),
                        height = 40.dp
                    )
                }
            }
        }
    }
}

/** Notificaciones: historial de avisos del launcher. */
@Composable
fun NotificationsModal(
    visible: Boolean,
    events: List<LauncherEvent>,
    remote: List<com.zyrovent.glauncher.data.RemoteNotification> = emptyList(),
    onClose: () -> Unit,
    onClear: () -> Unit
) {
    if (!visible) return
    val total = events.size + remote.size
    // En un Dialog propio queda por encima de la barra, las tarjetas y
    // cualquier otra capa del launcher; antes se dibujaba detrás de ellas.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BedrockVoid.copy(alpha = 0.78f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            // ---- Cabecera ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIcon(art = IconBell, size = 15.dp, tint = BedrockGold)
                Box(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = "Notificaciones",
                        color = BedrockText,
                        style = MaterialTheme.typography.titleMedium
                    )
                    PixelText(
                        text = if (total == 0) "Todo al día" else "$total avisos",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                McTag(if (total == 0) "0" else "$total", if (total == 0) BedrockTextDim else BedrockGreen)
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(ChipShape)
                        .background(BedrockRow)
                        .border(1.dp, BedrockBorderSoft, ChipShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            if (total == 0) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelIcon(art = IconBell, size = 30.dp, tint = BedrockTextDim)
                        PixelText(
                            text = "Sin notificaciones",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        PixelText(
                            text = "Aquí llegarán las novedades del launcher, los avisos del servidor y el fin de las descargas.",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(remote) { notice ->
                        NoticeRow(
                            title = notice.title,
                            body = notice.body,
                            meta = when (notice.kind) {
                                "update" -> "VERSIÓN"
                                "event" -> "EVENTO"
                                "warning" -> "AVISO"
                                else -> "INFO"
                            },
                            accent = when (notice.kind) {
                                "warning" -> BedrockRed
                                "update" -> BedrockGold
                                else -> BedrockGreen
                            }
                        )
                    }
                    items(events) { event ->
                        NoticeRow(
                            title = event.title,
                            body = event.detail,
                            meta = hace(event.time),
                            accent = BedrockTextDim
                        )
                    }
                }
            }

            // ---- Pie ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockVoid.copy(alpha = 0.45f))
                    .padding(9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                McButton(
                    text = "LIMPIAR",
                    onClick = onClear,
                    enabled = total > 0,
                    tone = McButtonTone.Ghost,
                    icon = IconTrash,
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                )
                McButton(
                    text = "CERRAR",
                    onClick = onClose,
                    tone = McButtonTone.Success,
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                )
            }
        }
    }
    }
}

/** Fila de aviso: icono con acento, título, detalle y la etiqueta a la derecha. */
@Composable
private fun NoticeRow(title: String, body: String, meta: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(BedrockRow)
            .border(1.dp, BedrockBorderSoft, ControlShape)
            .padding(9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(ChipShape)
                .background(BedrockVoid),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(art = IconBell, size = 13.dp, tint = accent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PixelText(
                text = title,
                color = BedrockText,
                style = MaterialTheme.typography.labelMedium
            )
            if (body.isNotBlank()) {
                PixelText(
                    text = body,
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3
                )
            }
        }
        PixelText(
            text = meta,
            color = accent,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

/** "ahora", "hace 5 min", "hace 2 h", "hace 3 d". */
private fun hace(time: Long): String {
    val diff = (System.currentTimeMillis() - time) / 1000
    return when {
        diff < 60 -> "ahora"
        diff < 3600 -> "hace ${diff / 60} min"
        diff < 86_400 -> "hace ${diff / 3600} h"
        else -> "hace ${diff / 86_400} d"
    }
}
