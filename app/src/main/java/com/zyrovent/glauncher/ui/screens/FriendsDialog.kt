package com.zyrovent.glauncher.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.data.AuthApi
import com.zyrovent.glauncher.data.ChatUser
import com.zyrovent.glauncher.data.FriendsBundle
import com.zyrovent.glauncher.ui.components.IconChat
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconTrash
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McCompactField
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Vista propia de amigos dentro de Mi Cuenta.
 *
 * Antes el botón "Amigos" abría directamente el GChat; ahora muestra esta
 * pantalla con la lista de amigos, las solicitudes recibidas y un buscador de
 * jugadores para agregarlos, sin salir de la cuenta.
 */
@Composable
fun FriendsDialog(
    token: String?,
    onClose: () -> Unit,
    onChat: (ChatUser) -> Unit
) {
    BackHandler(onBack = onClose)

    val scope = rememberCoroutineScope()
    var bundle by remember { mutableStateOf(FriendsBundle()) }
    var query by remember { mutableStateOf("") }
    var resultados by remember { mutableStateOf<List<ChatUser>>(emptyList()) }
    var buscando by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var recargar by remember { mutableStateOf(0) }

    fun refrescar() {
        val t = token ?: return
        cargando = true
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { AuthApi.friends(t) } }
                .onSuccess { bundle = it }
                .onFailure { aviso = it.message ?: "No se pudieron cargar los amigos" }
            cargando = false
        }
    }

    LaunchedEffect(token, recargar) {
        if (token == null) return@LaunchedEffect
        refrescar()
    }

    fun buscar() {
        val texto = query.trim()
        if (texto.length < 2) {
            aviso = "Escribe al menos 2 letras para buscar."
            return
        }
        buscando = true
        aviso = null
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { AuthApi.searchUsers(texto, token) } }
                .onSuccess { lista ->
                    resultados = lista.filter { user ->
                        bundle.friends.none { it.id == user.id }
                    }
                    if (resultados.isEmpty()) aviso = "Sin resultados para \"$texto\"."
                }
                .onFailure { aviso = it.message ?: "No se pudo buscar jugadores" }
            buscando = false
        }
    }

    fun agregar(user: ChatUser) {
        val t = token ?: return
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { AuthApi.addFriend(t, user.username) } }
                .onSuccess {
                    aviso = it
                    resultados = resultados.filterNot { r -> r.id == user.id }
                    recargar++
                }
                .onFailure { aviso = it.message ?: "No se pudo enviar la solicitud" }
        }
    }

    fun aceptar(user: ChatUser) {
        val t = token ?: return
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { AuthApi.acceptFriend(t, user.id) } }
                .onSuccess {
                    aviso = it
                    recargar++
                }
                .onFailure { aviso = it.message ?: "No se pudo aceptar la solicitud" }
        }
    }

    fun eliminar(user: ChatUser) {
        val t = token ?: return
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { AuthApi.removeFriend(t, user.id) } }
                .onSuccess {
                    aviso = it
                    recargar++
                }
                .onFailure { aviso = it.message ?: "No se pudo eliminar al amigo" }
        }
    }

    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BedrockVoid.copy(alpha = if (material) 0.72f else 0.82f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .clip(WindowShape)
                .background(BedrockPanel.copy(alpha = 0.97f))
                .then(
                    if (material) Modifier.border(1.dp, BedrockBorderSoft.copy(alpha = 0.55f), WindowShape)
                    else Modifier.border(2.dp, BedrockBorder, WindowShape)
                )
        ) {
            // ---- Cabecera ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (material) BedrockPanel else BedrockBar)
                    .padding(horizontal = 14.dp, vertical = if (material) 11.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (material) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(BedrockGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon(art = IconHead, size = 15.dp, tint = BedrockGreen)
                    }
                } else {
                    PixelIcon(art = IconHead, size = 16.dp, tint = Gold)
                }
                Spacer(Modifier.width(if (material) 10.dp else 8.dp))
                PixelText(
                    text = "AMIGOS",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.width(8.dp))
                McTag(
                    text = "${bundle.friends.size}",
                    color = if (bundle.friends.isEmpty()) BedrockTextDim else BedrockGreen
                )
                if (bundle.pending.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    McTag("${bundle.pending.size} pendientes", Gold)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .then(if (material) Modifier.background(BedrockRow.copy(alpha = 0.8f)) else Modifier)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            if (token == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelText(
                            text = "Inicia sesión para ver tus amigos",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        McButton(
                            text = "CERRAR",
                            onClick = onClose,
                            tone = McButtonTone.Ghost,
                            height = 34.dp,
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
                return@Column
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // ---- Buscador ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    McCompactField(
                        value = query,
                        onValueChange = { query = it.take(32) },
                        placeholder = "Buscar jugadores por nombre…",
                        modifier = Modifier.weight(1f),
                        height = 36.dp
                    )
                    McButton(
                        text = if (buscando) "…" else "BUSCAR",
                        onClick = { buscar() },
                        enabled = !buscando,
                        tone = McButtonTone.Success,
                        height = 36.dp,
                        modifier = Modifier.width(120.dp)
                    )
                    McButton(
                        text = "RECARGAR",
                        onClick = { recargar++ },
                        enabled = !cargando,
                        tone = McButtonTone.Ghost,
                        height = 36.dp,
                        modifier = Modifier.width(120.dp)
                    )
                }

                aviso?.let {
                    PixelText(
                        text = it,
                        color = Gold,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2
                    )
                }

                if (resultados.isNotEmpty()) {
                    PixelText(
                        text = "RESULTADOS",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(0.4f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(resultados, key = { "r_${it.id}" }) { user ->
                            AmigoRow(
                                user = user,
                                etiqueta = "No agregado",
                                etiquetaColor = BedrockTextDim,
                                accion = "AGREGAR",
                                onAccion = { agregar(user) }
                            )
                        }
                    }
                    PixelDivider()
                }

                if (bundle.pending.isNotEmpty()) {
                    PixelText(
                        text = "SOLICITUDES",
                        color = Gold,
                        style = MaterialTheme.typography.labelSmall
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(0.32f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(bundle.pending, key = { "p_${it.id}" }) { user ->
                            AmigoRow(
                                user = user,
                                etiqueta = "Quiere ser tu amigo",
                                etiquetaColor = Gold,
                                accion = "ACEPTAR",
                                onAccion = { aceptar(user) }
                            )
                        }
                    }
                    PixelDivider()
                }

                PixelText(
                    text = "TUS AMIGOS",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall
                )
                if (bundle.friends.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        PixelText(
                            text = if (cargando) "Cargando amigos…" else "Aún no tienes amigos. Busca a alguien arriba.",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(bundle.friends, key = { "f_${it.id}" }) { user ->
                            AmigoRow(
                                user = user,
                                etiqueta = user.status,
                                etiquetaColor = BedrockGreen,
                                accion = "CHAT",
                                onAccion = {
                                    onChat(user)
                                    onClose()
                                },
                                onEliminar = { eliminar(user) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmigoRow(
    user: ChatUser,
    etiqueta: String,
    etiquetaColor: Color,
    accion: String,
    onAccion: () -> Unit,
    onEliminar: (() -> Unit)? = null
) {
    val material = com.zyrovent.glauncher.ui.theme.LauncherStyleState.style ==
        com.zyrovent.glauncher.ui.theme.LauncherStyle.MATERIAL_YOU
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(com.zyrovent.glauncher.ui.theme.ControlShape)
            .background(
                if (material) BedrockRow.copy(alpha = 0.55f)
                else BedrockRow.copy(alpha = 0.85f)
            )
            .then(
                if (material) Modifier
                else Modifier.border(1.dp, com.zyrovent.glauncher.ui.theme.BedrockBorderSoft, com.zyrovent.glauncher.ui.theme.ChipShape)
            )
            .padding(horizontal = if (material) 10.dp else 8.dp, vertical = if (material) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RemoteIcon(url = user.avatarUrl, size = 34.dp, fallback = IconHead)
        Column(Modifier.weight(1f)) {
            PixelText(
                text = user.username,
                color = BedrockText,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                McTag(user.role, Gold)
                Spacer(Modifier.width(4.dp))
                PixelText(
                    text = etiqueta,
                    color = etiquetaColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }
        if (onEliminar != null) {
            McButton(
                text = "",
                onClick = onEliminar,
                tone = McButtonTone.Danger,
                icon = IconTrash,
                height = 32.dp,
                modifier = Modifier.width(38.dp)
            )
        }
        McButton(
            text = accion,
            onClick = onAccion,
            tone = McButtonTone.Success,
            icon = if (accion == "CHAT") IconChat else IconCheck,
            height = 32.dp,
            modifier = Modifier.width(104.dp)
        )
    }
}
