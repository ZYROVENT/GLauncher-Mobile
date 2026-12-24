package com.zyrovent.glauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyrovent.glauncher.data.ChatMessage
import com.zyrovent.glauncher.ui.screens.ChatUiState
import com.zyrovent.glauncher.ui.screens.ChatViewModel
import com.zyrovent.glauncher.ui.screens.SessionViewModel
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.WindowShape
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.zyrovent.glauncher.audio.CallManager
import com.zyrovent.glauncher.ui.components.IconPhone
import com.zyrovent.glauncher.data.SessionStore

/**
 * GChat recortado para el menú del juego: lista de amigos a la izquierda y la
 * conversación a la derecha, en una ventana que cabe en pantalla apaisada.
 */
@Composable
fun GchatMiniPanel(
    modifier: Modifier = Modifier,
    sessionViewModel: SessionViewModel = viewModel(),
    vm: ChatViewModel = viewModel(),
    onClose: () -> Unit
) {
    val session by sessionViewModel.session.collectAsState()
    val state by vm.state.collectAsState()

    LaunchedEffect(session?.userId) {
        if (session != null) vm.refreshFriends()
    }

    val activo = state.active
    val contexto = LocalContext.current
    val tokenLlamada = remember { SessionStore(contexto.applicationContext).token }
    val pedirMicro = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        val amigo = state.active
        if (concedido && amigo != null && tokenLlamada != null) {
            CallManager.attach(contexto, tokenLlamada)
            CallManager.llamar(amigo.id, amigo.username)
        }
    }

    fun llamar() {
        val amigo = state.active ?: return
        if (tokenLlamada == null) return
        CallManager.attach(contexto, tokenLlamada)
        val permiso = ContextCompat.checkSelfPermission(
            contexto,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (permiso) CallManager.llamar(amigo.id, amigo.username)
        else pedirMicro.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(
        modifier = modifier
            .clip(WindowShape)
            .background(BedrockPanel)
            .border(2.dp, BedrockBorder, WindowShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BedrockVoid.copy(alpha = 0.5f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelIcon(art = IconChat, size = 14.dp, tint = BedrockGreen)
            Box(Modifier.width(6.dp))
            PixelText(
                text = if (activo == null) "GCHAT · AMIGOS" else "GCHAT · ${activo.username}",
                color = BedrockText,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
            if (activo != null) {
                McButton(
                    text = "",
                    onClick = { llamar() },
                    icon = IconPhone,
                    tone = McButtonTone.Success,
                    height = 26.dp,
                    modifier = Modifier.width(32.dp)
                )
                Box(Modifier.width(4.dp))
            }
            McButton(
                text = "",
                onClick = onClose,
                icon = IconClose,
                tone = McButtonTone.Ghost,
                height = 26.dp,
                modifier = Modifier.width(32.dp)
            )
        }

        if (session == null) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                PixelText(
                    text = "INICIA SESIÓN PARA USAR GCHAT",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier.fillMaxWidth()
                .height(if (state.gifOpen) 132.dp else 190.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // --- Amigos ---
            Column(
                modifier = Modifier.width(132.dp).fillMaxHeight()
                    .background(BedrockVoid.copy(alpha = 0.35f))
            ) {
                // Búsqueda de jugadores también desde el panel rápido del juego.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    McCompactField(
                        value = state.query,
                        onValueChange = vm::onQuery,
                        placeholder = "Buscar…",
                        modifier = Modifier.weight(1f),
                        height = 26.dp,
                        fontSize = 10
                    )
                    McButton(
                        text = "",
                        onClick = vm::search,
                        icon = IconSearch,
                        tone = McButtonTone.Ghost,
                        height = 26.dp,
                        modifier = Modifier.width(30.dp)
                    )
                }

                if (state.searchResults.isNotEmpty()) {
                    state.searchResults.take(1).forEach { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.addFriend(user.username) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelText(
                                text = user.username,
                                color = BedrockGreen,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            PixelText(
                                text = "+",
                                color = BedrockGreen,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(state.bundle.friends) { amigo ->
                        val elegido = amigo.id == activo?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ChipShape)
                                .background(if (elegido) BedrockRow else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (elegido) BedrockGreen else BedrockBorderSoft.copy(alpha = 0.4f),
                                    ChipShape
                                )
                                .clickable { if (elegido) vm.closeChat() else vm.openChat(amigo) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(6.dp).clip(ChipShape).background(BedrockGreen)
                            )
                            Box(Modifier.width(5.dp))
                            PixelText(
                                text = amigo.username,
                                color = BedrockText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // --- Conversación ---
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (activo == null) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        PixelText(
                            text = "Elige un amigo para hablar",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(state.messages) { _, mensaje ->
                            MiniBubble(mensaje, state)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(ControlShape)
                                .background(BedrockVoid.copy(alpha = 0.6f))
                                .border(1.dp, BedrockBorderSoft, ControlShape)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.draft.isBlank()) {
                                PixelText(
                                    text = "Escribe…",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            BasicTextField(
                                value = state.draft,
                                onValueChange = vm::onDraft,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = BedrockText,
                                    fontSize = 12.sp
                                ),
                                cursorBrush = SolidColor(BedrockGreen),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        McButton(
                            text = "GIF",
                            onClick = vm::toggleGifs,
                            tone = if (state.gifOpen) McButtonTone.Success else McButtonTone.Primary,
                            height = 30.dp,
                            modifier = Modifier.width(52.dp)
                        )
                        McButton(
                            text = "ENVIAR",
                            onClick = vm::send,
                            tone = McButtonTone.Success,
                            height = 30.dp,
                            modifier = Modifier.width(74.dp)
                        )
                    }
                }
            }
        }

        // Selector de GIFs del GChat, en versión reducida.
        if (state.active != null && state.gifOpen) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(ChipShape)
                        .background(BedrockVoid.copy(alpha = 0.6f))
                        .border(1.dp, BedrockBorderSoft, ChipShape)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.gifQuery.isBlank()) {
                        PixelText(
                            text = "Buscar GIFs…",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    BasicTextField(
                        value = state.gifQuery,
                        onValueChange = vm::onGifQuery,
                        singleLine = true,
                        textStyle = TextStyle(color = BedrockText, fontSize = 12.sp),
                        cursorBrush = SolidColor(BedrockGreen),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
                if (state.gifLoading) {
                    PixelText(
                        text = "CARGANDO GIFS…",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.fillMaxWidth().height(108.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(state.gifs) { gif ->
                            GifThumbnail(
                                url = gif.previewUrl,
                                onClick = {
                                    vm.sendGif(gif.url)
                                    vm.closeGifs()
                                },
                                modifier = Modifier.height(50.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniBubble(mensaje: ChatMessage, state: ChatUiState) {
    // El servidor devuelve el id del autor: si no es el amigo abierto, es mío.
    val mio = mensaje.senderId != state.active?.id
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mio) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .clip(ChipShape)
                .background(if (mio) BedrockRow else BedrockVoid.copy(alpha = 0.55f))
                .border(1.dp, BedrockBorderSoft.copy(alpha = 0.5f), ChipShape)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            PixelText(
                text = state.authorName(mensaje),
                color = if (mio) BedrockGreen else BedrockTextDim,
                style = MaterialTheme.typography.labelSmall
            )
            PixelText(
                text = mensaje.content,
                color = BedrockText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 4
            )
        }
    }
}
