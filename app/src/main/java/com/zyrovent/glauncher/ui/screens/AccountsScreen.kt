package com.zyrovent.glauncher.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyrovent.glauncher.UiState
import com.zyrovent.glauncher.data.Account
import com.zyrovent.glauncher.data.AuthSession
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.IconChat
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconPlay
import com.zyrovent.glauncher.ui.components.IconTrash
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McCompactField
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.PlayerAvatar
import com.zyrovent.glauncher.ui.components.RemoteIcon
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.DangerRed
import com.zyrovent.glauncher.ui.theme.Gold
import com.zyrovent.glauncher.ui.theme.WindowShape
import com.zyrovent.glauncher.ui.components.IconArrowRight
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.components.IconStar
import com.zyrovent.glauncher.ui.components.IconBrush
import com.zyrovent.glauncher.ui.components.IconCart
import com.zyrovent.glauncher.ui.components.PixelArt

/**
 * Pantalla Mi Cuenta Rediseñada — limpia, despejada y sin saturación.
 * Divide claramente:
 * - Tarjeta de Identidad y GChat directo a la izquierda.
 * - Lista de perfiles locales espaciosa y sin apreturas a la derecha.
 */
@Composable
fun AccountsScreen(
    state: UiState,
    onAdd: (String) -> String?,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onOpenShop: () -> Unit = {},
    vm: SessionViewModel = viewModel()
) {
    val context = LocalContext.current
    var showChat by remember { mutableStateOf(false) }
    var showFriends by remember { mutableStateOf(false) }
    var chatInicial by remember { mutableStateOf<com.zyrovent.glauncher.data.ChatUser?>(null) }
    var newProfile by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }

    val login by vm.login.collectAsState()
    val session by vm.session.collectAsState()

    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---- Columna izquierda: Identidad + GChat ----
            BedrockWindow(
                title = "Mi cuenta",
                subtitle = if (session == null) "Modo offline" else "Conectado",
                icon = IconHead,
                modifier = Modifier.fillMaxHeight().weight(0.38f),
                fillHeight = true,
                trailing = {
                    McTag(
                        if (session == null) "OFFLINE" else "ONLINE",
                        if (session == null) BedrockTextDim else BedrockGreen
                    )
                }
            ) {
                // ---- Identidad compacta ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (session != null) {
                        RemoteIcon(url = session?.avatarUrl, size = 38.dp, fallback = IconHead)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(ChipShape)
                                .background(BedrockVoid)
                                .border(1.dp, BedrockBorderSoft, ChipShape),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon(art = IconHead, size = 20.dp, tint = BedrockTextDim)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PixelText(
                            text = session?.username ?: "Invitado Local",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PixelIcon(art = IconStar, size = 11.dp, tint = Gold)
                            Spacer(Modifier.width(4.dp))
                            PixelText(
                                text = if (session != null) "${session?.gcoins ?: 0} GCoins" else "Sin sincronizar",
                                color = if (session != null) Gold else BedrockTextDim,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // ---- Accesos de la cuenta (rejilla 2x2, se ven los cuatro) ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CuentaTile(
                        icon = IconChat,
                        title = "GChat",
                        modifier = Modifier.weight(1f),
                        onClick = { showChat = true }
                    )
                    CuentaTile(
                        icon = IconHead,
                        title = "Amigos",
                        modifier = Modifier.weight(1f),
                        onClick = { showFriends = true }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CuentaTile(
                        icon = IconBrush,
                        title = "Cosméticos",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenShop
                    )
                    CuentaTile(
                        icon = IconCart,
                        title = "GCoins",
                        tint = Gold,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenShop
                    )
                }
                Spacer(Modifier.weight(1f))

                PixelDivider()

                // ---- Sesión, siempre pegada abajo ----
                if (session == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        McButton(
                            text = "INICIAR SESIÓN",
                            onClick = vm::openLogin,
                            tone = McButtonTone.Success,
                            height = 34.dp,
                            modifier = Modifier.weight(1.3f)
                        )
                        McButton(
                            text = "REGISTRAR",
                            onClick = {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://glauncher.vercel.app/src/html/register")
                                )
                                context.startActivity(intent)
                            },
                            tone = McButtonTone.Ghost,
                            height = 34.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    McButton(
                        text = "CERRAR SESIÓN",
                        onClick = vm::logout,
                        tone = McButtonTone.Danger,
                        icon = IconClose,
                        height = 36.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ---- Columna derecha: Perfiles Locales Limpios ----
            BedrockWindow(
                title = "Perfiles de Juego",
                subtitle = "${state.accounts.size} perfiles guardados",
                icon = IconHead,
                modifier = Modifier.fillMaxHeight().weight(0.62f),
                fillHeight = true,
                trailing = {
                    McTag(
                        state.selectedAccount?.username ?: "NINGUNO",
                        if (state.selectedAccount == null) BedrockTextDim else BedrockGreen
                    )
                }
            ) {
                // Barra de creación de perfil rápido
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    McCompactField(
                        value = newProfile,
                        onValueChange = {
                            newProfile = it
                            addError = null
                        },
                        placeholder = "Nuevo perfil offline (ej: Steve)...",
                        modifier = Modifier.weight(1f),
                        height = 40.dp
                    )
                    McButton(
                        text = "+ CREAR",
                        onClick = {
                            val msg = onAdd(newProfile)
                            addError = msg
                            if (msg == null) newProfile = ""
                        },
                        tone = McButtonTone.Success,
                        height = 40.dp,
                        modifier = Modifier.width(96.dp)
                    )
                }

                addError?.let {
                    Spacer(Modifier.height(4.dp))
                    PixelText(text = it, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(10.dp))

                // Lista de perfiles locales
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(state.accounts, key = { it.username }) { acc ->
                        val isSelected = state.selectedAccount?.username == acc.username
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ControlShape)
                                .background(if (isSelected) BedrockRow else BedrockVoid.copy(alpha = 0.5f))
                                .border(1.dp, if (isSelected) BedrockGreen else BedrockBorderSoft, ControlShape)
                                .clickable { onSelect(acc.username) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlayerAvatar(size = 36.dp)

                            Column(Modifier.weight(1f)) {
                                PixelText(
                                    text = acc.username,
                                    color = if (isSelected) BedrockHighlight else BedrockText,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                PixelText(
                                    text = if (isSelected) "Perfil activo seleccionado" else "Toca para jugar con este perfil",
                                    color = if (isSelected) BedrockGreen else BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }

                            if (!isSelected) {
                                McButton(
                                    text = "",
                                    onClick = { onRemove(acc.username) },
                                    icon = IconTrash,
                                    tone = McButtonTone.Danger,
                                    height = 32.dp,
                                    modifier = Modifier.width(38.dp)
                                )
                            } else {
                                PixelIcon(art = IconCheck, size = 18.dp, tint = BedrockGreen)
                            }
                        }
                    }
                }
            }
        }

        // Vista propia de amigos (lista + buscador + solicitudes).
        if (showFriends) {
            FriendsDialog(
                token = session?.token,
                onClose = { showFriends = false },
                onChat = { amigo ->
                    chatInicial = amigo
                    showFriends = false
                    showChat = true
                }
            )
        }

        // Subpantalla de GChat superpuesta al abrir
        if (showChat) {
            Box(Modifier.fillMaxSize()) {
                ChatScreen(
                    sessionViewModel = vm,
                    onClose = {
                        showChat = false
                        chatInicial = null
                    },
                    onLogin = {
                        showChat = false
                        vm.openLogin()
                    },
                    initialFriend = chatInicial
                )
            }
        }

        // Modal de Login
        if (login.open) {
            LoginModal(
                state = login,
                onUsername = vm::onUsername,
                onPassword = vm::onPassword,
                onSecurityCode = vm::onSecurityCode,
                onSubmit = vm::submitLogin,
                onRegister = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://glauncher.vercel.app/src/html/register")
                    )
                    context.startActivity(intent)
                },
                onClose = vm::closeLogin
            )
        }
    }
}

@Composable
private fun LoginModal(
    state: LoginUiState,
    onUsername: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSecurityCode: (String) -> Unit,
    onSubmit: () -> Unit,
    onRegister: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(420.dp)
                .heightIn(max = 560.dp)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockGreen, WindowShape)
                .padding(20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PixelText(
                            text = "INICIAR SESIÓN",
                            color = BedrockHighlight,
                            style = MaterialTheme.typography.titleMedium
                        )
                        PixelText(
                            text = "Accede a tu cuenta de GLauncher",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Box(
                        Modifier
                            .size(32.dp)
                            .background(BedrockVoid)
                            .border(1.dp, BedrockBorderSoft)
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIcon(art = IconClose, size = 16.dp, tint = BedrockTextDim)
                    }
                }

                PixelDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PixelText(text = "NOMBRE DE USUARIO", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    McCompactField(
                        value = state.username,
                        onValueChange = onUsername,
                        placeholder = "Ingresa tu usuario...",
                        height = 40.dp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PixelText(text = "CONTRASEÑA", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    McCompactField(
                        value = state.password,
                        onValueChange = onPassword,
                        placeholder = "••••••••",
                        visualTransformation = PasswordVisualTransformation(),
                        height = 40.dp
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PixelText(text = "CÓDIGO DE SEGURIDAD (PIN)", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                    McCompactField(
                        value = state.securityCode,
                        onValueChange = onSecurityCode,
                        placeholder = "6 dígitos (ej: 123456)...",
                        height = 40.dp
                    )
                }

                state.error?.let {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DangerRed.copy(alpha = 0.15f))
                            .border(1.dp, DangerRed)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        PixelText(text = it, color = DangerRed, style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    McButton(
                        text = "REGISTRARSE",
                        onClick = onRegister,
                        tone = McButtonTone.Ghost,
                        height = 40.dp,
                        modifier = Modifier.weight(1f)
                    )
                    McButton(
                        text = if (state.busy) "ENTRANDO…" else "INGRESAR",
                        onClick = onSubmit,
                        enabled = !state.busy,
                        tone = McButtonTone.Success,
                        height = 40.dp,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }
    }
}

/** Azulejo de acceso de Mi Cuenta: icono y nombre, pensado para ir en rejilla. */
@Composable
private fun CuentaTile(
    icon: PixelArt,
    title: String,
    modifier: Modifier = Modifier,
    tint: Color = BedrockGreen,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(44.dp)
            .clip(ControlShape)
            .background(BedrockRow.copy(alpha = 0.8f))
            .border(1.dp, BedrockBorderSoft.copy(alpha = 0.7f), ControlShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        PixelIcon(art = icon, size = 15.dp, tint = tint)
        PixelText(text = title, color = BedrockText, style = MaterialTheme.typography.labelSmall)
    }
}
