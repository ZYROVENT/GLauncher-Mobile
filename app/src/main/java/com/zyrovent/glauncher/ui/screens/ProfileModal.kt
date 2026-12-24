package com.zyrovent.glauncher.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.data.Account
import com.zyrovent.glauncher.data.AccountType
import com.zyrovent.glauncher.data.BannerImage
import com.zyrovent.glauncher.data.CosmeticItem
import com.zyrovent.glauncher.data.CosmeticsApi
import com.zyrovent.glauncher.data.SessionStore
import com.zyrovent.glauncher.data.StreakStore
import com.zyrovent.glauncher.data.SupabaseStorage
import com.zyrovent.glauncher.ui.components.BannerPresets
import com.zyrovent.glauncher.ui.components.IconBack
import com.zyrovent.glauncher.ui.components.IconCart
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconFolder
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.RemoteIcon
import com.zyrovent.glauncher.ui.components.UserBanner
import com.zyrovent.glauncher.ui.components.bannerPresetForCosmetic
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
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.Gold
import com.zyrovent.glauncher.ui.theme.WindowShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ficha MiCuenta del móvil: banner de la cuenta (elegible aquí), cosméticos
 * equipados, saldo real de GCoins y pestañas Info / Logros. El banner y los
 * cosméticos son los mismos objetos que usa el PC, así que lo que se equipe
 * aquí aparece también en la web y en el escritorio.
 */
@Composable
fun ProfileModal(
    visible: Boolean,
    account: Account?,
    selectedVersion: String,
    onClose: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenShop: () -> Unit = {}
) {
    if (!visible) return

    val context = LocalContext.current
    val streakStore = remember { StreakStore(context.applicationContext) }
    val streak by streakStore.state.collectAsState()

    var tab by remember { mutableStateOf(0) } // 0 = info, 1 = logros
    var pickerOpen by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var subiendo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val sessionStore = remember { SessionStore(context.applicationContext) }
    val session by sessionStore.session.collectAsState()
    val token = session?.token

    // Galería del teléfono: se recorta a 3:1, se comprime y se sube al bucket
    // público de banners. Se guarda la URL como banner de la cuenta.
    val galeria = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        subiendo = true
        aviso = "Preparando y subiendo la imagen…"
        val userId = session?.userId ?: "invitado"
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = BannerImage.compress(context, uri)
                    val path = "${userId}_${System.currentTimeMillis()}.jpg"
                    SupabaseStorage.uploadBanner(bytes, path)
                }
            }.onSuccess { url ->
                sessionStore.setBanner(url)
                aviso = "Banner de la galería aplicado."
            }.onFailure { error ->
                aviso = error.message ?: "No se pudo subir el banner."
            }
            subiendo = false
        }
    }

    // Catálogo e inventario: banners del catálogo y cosméticos equipados.
    var catalog by remember { mutableStateOf<List<CosmeticItem>>(emptyList()) }
    var equipped by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var owned by remember { mutableStateOf<List<CosmeticItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible, token, reload) {
        if (!visible || token == null) return@LaunchedEffect
        runCatching {
            withContext(Dispatchers.IO) {
                CosmeticsApi.catalog(token) to CosmeticsApi.mine(token)
            }
        }.onSuccess { (catalogo, inventario) ->
            catalog = catalogo
            owned = inventario.first
            equipped = inventario.second
        }
    }

    // El banner de cuenta es el que guarda el dispositivo (preset), igual que
    // en el PC; el servidor no admite equipar banners del catálogo.
    val bannerValue = session?.bannerUrl
    val badge = owned.firstOrNull { it.type == "badge" && equipped["badge"] == it.itemId }
    val nametag = owned.firstOrNull { it.type == "nametag" && equipped["nametag"] == it.itemId }
    val bannersCatalogo = catalog.filter { it.type == "banner" }

    fun elegirPreset(presetId: String?) {
        sessionStore.setBanner(presetId)
        aviso = if (presetId == null) "Banner quitado" else "Banner actualizado"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BedrockVoid.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, BedrockBorder, WindowShape)
        ) {
            // ---- Cabecera ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockBar)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIcon(art = IconHead, size = 15.dp, tint = BedrockGold)
                Box(Modifier.width(8.dp))
                PixelText(
                    text = "MI CUENTA",
                    color = BedrockText,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                PixelText(
                    text = "INFO",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall
                )
                Box(
                    modifier = Modifier.size(26.dp).clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
                }
            }

            // El contenido central se desplaza para que las acciones queden
            // siempre visibles en pantallas bajas como la del celular en apaisado.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
            // ---- Banner + botón de cambio ----
            Box(Modifier.fillMaxWidth()) {
                UserBanner(
                    value = bannerValue,
                    modifier = Modifier.fillMaxWidth(),
                    height = 72.dp
                )
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    McButton(
                        text = if (pickerOpen) "CERRAR" else "BANNER",
                        onClick = { pickerOpen = !pickerOpen },
                        tone = McButtonTone.Ghost,
                        height = 26.dp,
                        modifier = Modifier.width(84.dp)
                    )
                }
            }

            // ---- Selector de banner ----
            if (pickerOpen) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BedrockVoid.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    PixelText(
                        text = "Elige tu banner",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BannerPresets.forEach { preset ->
                            val activo = session?.bannerUrl == preset.id
                            Column(
                                modifier = Modifier
                                    .width(74.dp)
                                    .clip(ChipShape)
                                    .background(if (activo) BedrockRow else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (activo) BedrockGreen else BedrockBorderSoft,
                                        ChipShape
                                    )
                                    .clickable { elegirPreset(preset.id) }
                                    .padding(3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .clip(ChipShape)
                                        .background(Brush.horizontalGradient(preset.colors))
                                )
                                PixelText(
                                    text = preset.label,
                                    color = if (activo) BedrockGreen else BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (bannersCatalogo.isNotEmpty()) {
                        PixelText(
                            text = "Banners del catálogo",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            bannersCatalogo.forEach { item ->
                                val preset = bannerPresetForCosmetic(item.itemId)
                                val activo = preset != null && session?.bannerUrl == preset
                                Column(
                                    modifier = Modifier
                                        .width(84.dp)
                                        .clip(ChipShape)
                                        .background(if (activo) BedrockRow else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (activo) BedrockGreen else BedrockBorderSoft,
                                            ChipShape
                                        )
                                        .clickable { elegirPreset(preset) }
                                        .padding(3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    UserBanner(
                                        value = bannerPresetForCosmetic(item.itemId),
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 26.dp
                                    )
                                    PixelText(
                                        text = item.name,
                                        color = if (activo) BedrockGreen else BedrockTextDim,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        McButton(
                            text = if (subiendo) "SUBIENDO…" else "GALERÍA",
                            onClick = { galeria.launch("image/*") },
                            enabled = !subiendo,
                            tone = McButtonTone.Success,
                            icon = IconFolder,
                            height = 30.dp,
                            modifier = Modifier.width(128.dp)
                        )
                        McButton(
                            text = "QUITAR BANNER",
                            onClick = { elegirPreset(null) },
                            enabled = !subiendo,
                            tone = McButtonTone.Ghost,
                            height = 30.dp,
                            modifier = Modifier.width(148.dp)
                        )
                    }
                }
            }

            // ---- Identidad y datos ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .background(BedrockVoid)
                            .border(2.dp, BedrockBorder),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteIcon(
                            url = session?.avatarUrl,
                            size = 58.dp,
                            fallback = IconHead
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PixelText(
                            text = session?.username?.ifBlank { null } ?: account?.username ?: "SIN CUENTA",
                            color = if (session != null || account != null) BedrockText else BedrockGold,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        if (badge != null) {
                            Spacer(Modifier.width(4.dp))
                            PixelText(
                                text = badge.icon.ifBlank { "✦" },
                                color = Gold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (nametag != null) {
                        PixelText(
                            text = when (nametag.itemId) {
                                "tag_pro" -> "[PRO]"
                                "tag_vip" -> "[VIP]"
                                "tag_glitch" -> "[GLITCH]"
                                else -> nametag.icon.ifBlank { nametag.name }
                            },
                            color = BedrockGold,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    PixelText(
                        text = session?.role ?: account?.type?.label ?: "Offline",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatChip(
                            label = "Sesión",
                            value = if (session != null) "online" else "offline",
                            tint = if (session != null) BedrockGreen else BedrockTextDim
                        )
                        StatChip(
                            label = "GCoins",
                            value = (session?.gcoins ?: 0).toString(),
                            tint = BedrockGold
                        )
                        StatChip(
                            label = "Rol",
                            value = session?.role ?: "—",
                            tint = BedrockText
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TabPill("INFO", active = tab == 0, modifier = Modifier.weight(1f)) { tab = 0 }
                        TabPill("LOGROS", active = tab == 1, modifier = Modifier.weight(1f)) { tab = 1 }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 148.dp)
                            .background(BedrockVoid)
                            .border(1.dp, BedrockBorderSoft)
                            .padding(9.dp)
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (tab == 0) {
                                PixelText(
                                    text = "Descripción",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                PixelText(
                                    text = if (session == null && account == null) {
                                        "Crea un perfil offline para empezar a jugar."
                                    } else if (session != null) {
                                        "Perfil ${session?.role?.lowercase()} de GLauncher. " +
                                            "Juega Minecraft $selectedVersion con el mando virtual."
                                    } else {
                                        "Perfil ${account?.type?.label?.lowercase()} de GLauncher. " +
                                            "Juega Minecraft $selectedVersion con el mando virtual."
                                    },
                                    color = BedrockText,
                                    style = MaterialTheme.typography.bodySmall
                                )

                                if (owned.isNotEmpty()) {
                                    Spacer(Modifier.height(3.dp))
                                    PixelText(
                                        text = "Cosméticos equipados",
                                        color = BedrockTextDim,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    val tipos = listOf("banner", "badge", "nametag", "bubble")
                                    val activos = tipos.mapNotNull { tipo ->
                                        equipped[tipo]?.let { id ->
                                            owned.firstOrNull { it.itemId == id }?.let { tipo to it }
                                        }
                                    }
                                    if (activos.isEmpty()) {
                                        PixelText(
                                            text = "Ninguno todavía. Consíguelos en la Tienda.",
                                            color = BedrockTextDim.copy(alpha = 0.85f),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    } else {
                                        Row(
                                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            activos.forEach { (tipo, item) ->
                                                McTag(
                                                    text = "${tipo.take(1).uppercase()}· ${item.name}",
                                                    color = item.colorArgb?.let { Color(it) } ?: BedrockGreen
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(3.dp))
                                KeyValue("Versión activa", "Minecraft $selectedVersion")
                                KeyValue("Motor", "Java por versión (8 / 17 / 21)")
                                KeyValue("Racha", "${streak.current} días")
                            } else {
                                KeyValue("Racha actual", "${streak.current} días")
                                KeyValue("Récord", "${streak.longest} días")
                                KeyValue("Días firmados", "${streak.total}")
                                Spacer(Modifier.height(3.dp))
                                PixelText(
                                    text = "Últimos 7 días",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    streak.days.forEach { firmado ->
                                        Box(
                                            Modifier
                                                .size(16.dp)
                                                .background(if (firmado) BedrockGreen else BedrockRow)
                                                .border(1.dp, BedrockBorderSoft)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    aviso?.let { texto ->
                        PixelText(
                            text = texto,
                            color = Gold,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2
                        )
                    }
                }
            }

            }

            // ---- Acciones ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BedrockVoid.copy(alpha = 0.45f))
                    .padding(9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                McButton(
                    text = "CUENTAS",
                    onClick = {
                        onClose()
                        onOpenAccounts()
                    },
                    tone = McButtonTone.Ghost,
                    icon = IconHead,
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                )
                McButton(
                    text = "TIENDA",
                    onClick = {
                        onClose()
                        onOpenShop()
                    },
                    tone = McButtonTone.Success,
                    icon = IconCart,
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                )
                McButton(
                    text = "VOLVER",
                    onClick = onClose,
                    tone = McButtonTone.Primary,
                    icon = IconBack,
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                )
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, tint: Color) {
    Column(
        modifier = Modifier
            .clip(ChipShape)
            .background(BedrockRow)
            .border(1.dp, BedrockBorderSoft, ChipShape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        PixelText(
            text = label,
            color = BedrockTextDim,
            style = MaterialTheme.typography.labelSmall
        )
        PixelText(
            text = value,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun TabPill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(26.dp)
            .clip(ChipShape)
            .background(if (active) BedrockRow else BedrockPanel)
            .border(1.dp, if (active) BedrockGold else BedrockBorderSoft, ChipShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        PixelText(
            text = text,
            color = if (active) BedrockGold else BedrockTextDim,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun KeyValue(key: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        PixelText(
            text = key,
            color = BedrockTextDim,
            style = MaterialTheme.typography.labelSmall
        )
        PixelText(
            text = value,
            color = BedrockText,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
