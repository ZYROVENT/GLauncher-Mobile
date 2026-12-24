package com.zyrovent.glauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.data.LoaderKind
import com.zyrovent.glauncher.data.LoaderRepository
import com.zyrovent.glauncher.ui.components.BedrockProgress
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRed
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.WindowShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Modal que aparece al tocar una versión: deja elegir el loader (Vanilla,
 * Fabric, Forge o NeoForge) y la versión concreta de ese loader.
 */
@Composable
fun VersionInstallSheet(
    gameVersion: String,
    initialLoader: LoaderKind,
    installing: Boolean = false,
    progress: Float = 0f,
    stage: String = "",
    onClose: () -> Unit,
    onConfirm: (LoaderKind, String?) -> Unit
) {
    val repository = remember { LoaderRepository() }
    var loader by remember(gameVersion) { mutableStateOf(initialLoader) }
    var versiones by remember(gameVersion, loader) { mutableStateOf<List<String>>(emptyList()) }
    var loaderVersion by remember(gameVersion) { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(gameVersion, loader) {
        loaderVersion = null
        error = null
        if (loader == LoaderKind.VANILLA) {
            versiones = emptyList()
            cargando = false
            return@LaunchedEffect
        }
        cargando = true
        runCatching {
            // Tope de 20 s: si el maven de Forge no contesta, el botón se libera
            // igual y el launcher resuelve la última versión al instalar.
            kotlinx.coroutines.withTimeoutOrNull(20_000) {
                withContext(Dispatchers.IO) { repository.loaderVersions(loader, gameVersion) }
            } ?: emptyList()
        }.onSuccess { lista ->
            versiones = lista
            loaderVersion = lista.firstOrNull()
            error = if (lista.isEmpty()) "${loader.label} no tiene versiones para $gameVersion." else null
        }.onFailure { error = it.message ?: "No se pudo consultar el loader." }
        cargando = false
    }

    // Mientras se instala, el modal cambia a la pantalla de carga.
    if (installing) {
        InstallProgressModal(gameVersion, progress, stage)
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockGreen, WindowShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ---- Cabecera ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(art = IconPlay, size = 15.dp, tint = BedrockGreen)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        PixelText(
                            text = "Instalar Minecraft $gameVersion",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        PixelText(
                            text = "Elige el loader y su versión",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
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
            PixelDivider()

            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelText("LOADER", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LoaderKind.entries.forEach { kind ->
                        val activo = loader == kind
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ControlShape)
                                .background(if (activo) BedrockRow else BedrockVoid.copy(alpha = 0.4f))
                                .border(
                                    1.dp,
                                    if (activo) BedrockGreen else BedrockBorderSoft,
                                    ControlShape
                                )
                                .clickable { loader = kind }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelText(
                                text = kind.label,
                                color = if (activo) BedrockText else BedrockTextDim,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (activo) {
                                PixelIcon(art = IconCheck, size = 13.dp, tint = BedrockGreen)
                            }
                        }
                    }
                }

                if (loader != LoaderKind.VANILLA) {
                    PixelText(
                        "VERSIÓN DE ${loader.label.uppercase()}",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (cargando) {
                        PixelText(
                            "Consultando versiones…",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (error != null) {
                        PixelText(
                            error ?: "",
                            color = BedrockRed,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            versiones.forEach { version ->
                                SheetChip(version, loaderVersion == version) { loaderVersion = version }
                            }
                        }
                    }
                }
            }

            // ---- Pie ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McTag(
                    text = when (loader) {
                        LoaderKind.VANILLA -> "SIN LOADER"
                        else -> loader.label.uppercase()
                    },
                    color = BedrockGreen
                )
                McTag(
                    text = "JAVA ${com.zyrovent.glauncher.data.RuntimeManager.fallbackMajor(gameVersion)} AUTO",
                    color = BedrockTextDim
                )
                Spacer(Modifier.weight(1f))
                McButton(
                    text = "CANCELAR",
                    onClick = onClose,
                    tone = McButtonTone.Ghost,
                    height = 34.dp,
                    modifier = Modifier.width(110.dp)
                )
                McButton(
                    text = if (loader == LoaderKind.VANILLA) "USAR" else "INSTALAR",
                    onClick = { onConfirm(loader, loaderVersion) },
                    // Nunca se bloquea: sin versión elegida se instala la última.
                    enabled = loader == LoaderKind.VANILLA ||
                        loaderVersion != null ||
                        error == null,
                    tone = McButtonTone.Success,
                    icon = IconCheck,
                    height = 34.dp,
                    modifier = Modifier.width(130.dp)
                )
            }
            Spacer(Modifier.height(0.dp))
        }
    }
}

/** Progreso de la instalación: porcentaje, barra y el paso en el que va. */
@Composable
private fun InstallProgressModal(gameVersion: String, progress: Float, stage: String) {
    val porcentaje = (progress.coerceIn(0f, 1f) * 100f).toInt()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth(0.9f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockGreen, WindowShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PixelText(
                text = "INSTALANDO MINECRAFT ${gameVersion.uppercase()}",
                color = BedrockText,
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelText(
                    text = "CARGANDO…",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelMedium
                )
                PixelText(
                    text = "$porcentaje %",
                    color = BedrockGreen,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            BedrockProgress(progress, Modifier.fillMaxWidth())
            PixelText(
                text = stage.ifBlank { "Preparando la instalación…" },
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3
            )
            PixelText(
                text = "No cierres el launcher hasta que termine.",
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SheetChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(ChipShape)
            .background(if (selected) BedrockRow else Color.Transparent)
            .border(1.dp, if (selected) BedrockGreen else BedrockBorderSoft, ChipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        PixelText(
            text = text,
            color = if (selected) BedrockText else BedrockTextDim,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
