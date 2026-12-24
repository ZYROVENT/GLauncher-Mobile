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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import com.zyrovent.glauncher.data.ModFile
import com.zyrovent.glauncher.data.ModHit
import com.zyrovent.glauncher.data.ModVersionOption
import com.zyrovent.glauncher.data.ModsRepository
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconDownload
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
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
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.WindowShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Modal de instalación de un mod: se elige la versión de Minecraft, el
 * modloader y la versión concreta del archivo. Lo que no es compatible con la
 * selección no se muestra.
 */
@Composable
fun ModInstallSheet(
    hit: ModHit,
    onClose: () -> Unit,
    onInstall: (String, ModFile) -> Unit
) {
    val repository = remember { ModsRepository() }
    var opciones by remember { mutableStateOf<List<ModVersionOption>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var mcVersion by remember { mutableStateOf<String?>(null) }
    var loader by remember { mutableStateOf<String?>(null) }
    var versionId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hit.id) {
        cargando = true
        runCatching {
            withContext(Dispatchers.IO) { repository.versions(hit.id) }
        }.onSuccess { lista ->
            opciones = lista
            mcVersion = lista.flatMap { it.gameVersions }.distinct().firstOrNull()
            loader = lista.flatMap { it.loaders }.distinct()
                .firstOrNull { it in listOf("fabric", "forge", "neoforge") }
            error = if (lista.isEmpty()) "Este proyecto no tiene archivos publicados." else null
        }.onFailure { error = it.message ?: "No se pudo consultar Modrinth." }
        cargando = false
    }

    val mcVersiones = opciones.flatMap { it.gameVersions }.distinct()
    val loaders = opciones.flatMap { it.loaders }.distinct()
        .filter { it in listOf("fabric", "forge", "neoforge") }
    val compatibles = opciones.filter { option ->
        (mcVersion == null || option.gameVersions.contains(mcVersion)) &&
            (loader == null || option.loaders.contains(loader))
    }
    LaunchedEffect(mcVersion, loader, opciones) {
        versionId = compatibles.firstOrNull()?.id
    }
    val elegida = compatibles.firstOrNull { it.id == versionId } ?: compatibles.firstOrNull()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .imePadding()
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.94f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockGreen, WindowShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = "INSTALAR ${hit.title.uppercase()}",
                        color = BedrockText,
                        style = MaterialTheme.typography.titleMedium
                    )
                    PixelText(
                        text = hit.author,
                        color = BedrockGreen,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Box(
                    modifier = Modifier.size(26.dp).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }
            PixelDivider()

            if (cargando) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    PixelText(
                        "Consultando versiones…",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (error != null) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    PixelText(
                        error ?: "",
                        color = BedrockRed,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelText("VERSIÓN DE MINECRAFT", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        mcVersiones.forEach { version ->
                            SheetChip(version, mcVersion == version) { mcVersion = version }
                        }
                    }

                    PixelText("MODLOADER", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (loaders.isEmpty()) {
                            PixelText(
                                "No depende de ningún loader.",
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        loaders.forEach { nombre ->
                            SheetChip(nombre.replaceFirstChar { it.uppercase() }, loader == nombre) {
                                loader = nombre
                            }
                        }
                    }

                    PixelText("VERSIÓN DEL MOD", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (compatibles.isEmpty()) {
                            PixelText(
                                "No hay versión para esa combinación.",
                                color = BedrockRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        compatibles.forEach { option ->
                            SheetChip(option.name, elegida?.id == option.id) { versionId = option.id }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelText(
                    text = mcVersion?.let { "Se instalará en $it" } ?: "",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f)
                )
                McButton(
                    text = "CANCELAR",
                    onClick = onClose,
                    tone = McButtonTone.Ghost,
                    height = 34.dp,
                    modifier = Modifier.width(110.dp)
                )
                McButton(
                    text = "INSTALAR",
                    onClick = {
                        val file = elegida?.file
                        val mc = mcVersion
                        if (file != null && mc != null) onInstall(mc, file)
                    },
                    enabled = elegida?.file != null && mcVersion != null && !cargando,
                    tone = McButtonTone.Success,
                    icon = IconDownload,
                    height = 34.dp,
                    modifier = Modifier.width(130.dp)
                )
            }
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
