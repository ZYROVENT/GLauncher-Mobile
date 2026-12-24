package com.zyrovent.glauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.ui.components.IconBlock
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.WindowShape

/**
 * Selector de la versión con la que arranca el juego. Solo lista lo que ya está
 * descargado: lo que no está instalado no se puede iniciar, así que no aparece.
 */
@Composable
fun InstalledVersionsModal(
    visible: Boolean,
    versions: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onSeeAll: () -> Unit,
    onClose: () -> Unit
) {
    if (!visible) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BedrockVoid.copy(alpha = 0.78f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.9f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIcon(art = IconBlock, size = 15.dp, tint = BedrockGreen)
                Box(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = "VERSIONES DESCARGADAS",
                        color = BedrockText,
                        style = MaterialTheme.typography.labelLarge
                    )
                    PixelText(
                        text = "${versions.size} lista(s) para jugar",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                McTag(if (selected.isBlank()) "SIN ELEGIR" else selected, BedrockGreen)
                Box(Modifier.width(6.dp))
                McButton(
                    text = "",
                    onClick = onClose,
                    icon = IconClose,
                    tone = McButtonTone.Ghost,
                    height = 28.dp,
                    modifier = Modifier.width(34.dp)
                )
            }

            if (versions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelText(
                            text = "NO HAY NINGUNA VERSIÓN DESCARGADA",
                            color = BedrockText,
                            style = MaterialTheme.typography.labelMedium
                        )
                        PixelText(
                            text = "Abre VERSIONES y descarga la que quieras jugar.",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(versions) { id ->
                        val activa = id == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ControlShape)
                                .background(if (activa) BedrockRow else BedrockVoid.copy(alpha = 0.45f))
                                .border(
                                    1.dp,
                                    if (activa) BedrockGreen else BedrockBorderSoft.copy(alpha = 0.6f),
                                    ControlShape
                                )
                                .clickable { onSelect(id) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelText(
                                text = id,
                                color = BedrockText,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (activa) {
                                PixelIcon(art = IconCheck, size = 14.dp, tint = BedrockGreen)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McButton(
                    text = "DESCARGAR MÁS",
                    onClick = onSeeAll,
                    tone = McButtonTone.Primary,
                    height = 34.dp,
                    modifier = Modifier.weight(1f)
                )
                McButton(
                    text = "CERRAR",
                    onClick = onClose,
                    tone = McButtonTone.Ghost,
                    height = 34.dp,
                    modifier = Modifier.width(110.dp)
                )
            }
            Spacer(Modifier.height(0.dp))
        }
    }
}
