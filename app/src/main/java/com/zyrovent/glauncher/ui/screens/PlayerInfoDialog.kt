package com.zyrovent.glauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.data.ChatUser
import com.zyrovent.glauncher.ui.components.IconBack
import com.zyrovent.glauncher.ui.components.IconChat
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconPhone
import com.zyrovent.glauncher.ui.components.IconTrash
import com.zyrovent.glauncher.ui.components.InfoRow
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.RemoteIcon
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.Gold
import com.zyrovent.glauncher.ui.theme.WindowShape

/**
 * Ficha de un jugador del GChat: lo que la web muestra al abrir un perfil
 * (avatar, nombre, rol y estado) con las acciones que permite la API de
 * amigos. Se abre desde los resultados del buscador y desde la lista de amigos.
 */
@Composable
fun PlayerInfoDialog(
    user: ChatUser,
    isFriend: Boolean,
    onClose: () -> Unit,
    onChat: () -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    onCall: () -> Unit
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
                .fillMaxWidth(0.92f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
                .clickable(enabled = false) {}
        ) {
            // ---- Cabecera ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIcon(art = IconHead, size = 15.dp, tint = Gold)
                Spacer(Modifier.width(8.dp))
                PixelText(
                    text = "INFO DEL JUGADOR",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier.size(26.dp).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RemoteIcon(
                        url = user.avatarUrl,
                        size = 72.dp,
                        fallback = IconHead
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        PixelText(
                            text = user.username,
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            McTag(user.role, Gold)
                            McTag(
                                text = if (isFriend) "Amigo" else "No agregado",
                                color = if (isFriend) BedrockGreen else BedrockTextDim
                            )
                        }
                        PixelText(
                            text = user.status,
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                PixelDivider()

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    InfoRow(label = "Usuario", value = user.username, valueColor = BedrockText)
                    InfoRow(label = "Rol", value = user.role)
                    InfoRow(label = "Estado", value = user.status)
                    InfoRow(
                        label = "ID",
                        value = user.id.take(8).ifBlank { "—" },
                        valueColor = BedrockTextDim
                    )
                }

                PixelText(
                    text = if (isFriend) {
                        "Escribe o llama desde el GChat. El historial se guarda en la nube."
                    } else {
                        "Envía una solicitud de amistad para chatear y llamar."
                    },
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }

            // ---- Acciones ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockVoid.copy(alpha = 0.45f))
                    .padding(9.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (isFriend) {
                    McButton(
                        text = "CHAT",
                        onClick = {
                            onChat()
                            onClose()
                        },
                        tone = McButtonTone.Success,
                        icon = IconChat,
                        height = 36.dp,
                        modifier = Modifier.weight(1f)
                    )
                    McButton(
                        text = "LLAMAR",
                        onClick = onCall,
                        tone = McButtonTone.Ghost,
                        icon = IconPhone,
                        height = 36.dp,
                        modifier = Modifier.weight(1f)
                    )
                    McButton(
                        text = "",
                        onClick = {
                            onRemove()
                            onClose()
                        },
                        tone = McButtonTone.Danger,
                        icon = IconTrash,
                        height = 36.dp,
                        modifier = Modifier.width(42.dp)
                    )
                } else {
                    McButton(
                        text = "AGREGAR",
                        onClick = {
                            onAdd()
                            onClose()
                        },
                        tone = McButtonTone.Success,
                        icon = IconCheck,
                        height = 36.dp,
                        modifier = Modifier.weight(1.2f)
                    )
                    McButton(
                        text = "CERRAR",
                        onClick = onClose,
                        tone = McButtonTone.Ghost,
                        icon = IconBack,
                        height = 36.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
