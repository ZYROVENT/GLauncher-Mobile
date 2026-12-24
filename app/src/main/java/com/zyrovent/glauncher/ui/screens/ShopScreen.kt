package com.zyrovent.glauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clip
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.WindowShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zyrovent.glauncher.UiState
import com.zyrovent.glauncher.data.CosmeticItem
import com.zyrovent.glauncher.data.CosmeticsApi
import com.zyrovent.glauncher.data.SessionStore
import com.zyrovent.glauncher.data.ShopStore
import com.zyrovent.glauncher.data.StoredShopItem
import com.zyrovent.glauncher.gss.GssCodeEditor
import com.zyrovent.glauncher.gss.GssEngine
import com.zyrovent.glauncher.ui.components.BedrockWindow
import com.zyrovent.glauncher.ui.components.IconBrush
import com.zyrovent.glauncher.ui.components.IconCart
import com.zyrovent.glauncher.ui.components.IconCheck
import com.zyrovent.glauncher.ui.components.IconClose
import com.zyrovent.glauncher.ui.components.IconGamepad
import com.zyrovent.glauncher.ui.components.IconHead
import com.zyrovent.glauncher.ui.components.IconStar
import com.zyrovent.glauncher.ui.components.McButton
import com.zyrovent.glauncher.ui.components.McButtonTone
import com.zyrovent.glauncher.ui.components.McCompactField
import com.zyrovent.glauncher.ui.components.McTag
import com.zyrovent.glauncher.ui.components.PixelDivider
import com.zyrovent.glauncher.ui.components.PixelIcon
import com.zyrovent.glauncher.ui.components.PixelText
import com.zyrovent.glauncher.ui.components.UserBanner
import com.zyrovent.glauncher.ui.components.bannerPresetForCosmetic
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGold
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.Gold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ShopItem(
    val id: String,
    val title: String,
    val author: String,
    val category: String, // "HUDs", "Temas .GSS", "Controles"
    val priceGCoins: Int,
    val description: String,
    val version: String = "1.0",
    val primaryColor: Color = BedrockGreen,
    val secondaryColor: Color = BedrockHighlight,
    val gssScript: String = "",
    /** Botones del HUD cuando la creación es un layout de controles. */
    val hudLayout: String = ""
)

private val ShopCategories = listOf("Todo", "HUDs", "Temas .GSS", "Controles", "Cosméticos")

/** Categorías que se pueden publicar: las insignias ya no se crean desde aquí. */
private val PublishCategories = listOf("HUDs", "Temas .GSS", "Controles")

/** Filtros internos de la pestaña de cosméticos (los tipos del catálogo). */
private val CosmeticFilters = listOf(
    "Todo" to null,
    "Banners" to "banner",
    "Burbujas" to "bubble",
    "Etiquetas" to "nametag",
    "Insignias" to "badge",
    "Skins" to "skin"
)

/** Temas que ya vienen con el launcher, para que la tienda nunca esté vacía. */
private val FeaturedItems = listOf(
    ShopItem(
        id = "oficial_neon",
        title = "Neón Ciberpunk",
        author = "GLauncher",
        category = "Temas .GSS",
        priceGCoins = 0,
        description = "Bordes neón y fondos translúcidos para toda la interfaz.",
        version = "7.0",
        primaryColor = Color(0xFF00F0FF),
        secondaryColor = Color(0xFFFF3DA6),
        gssScript = """
            local neon = "#00f0ff"
            navbar:
                fondo: "rgba(10, 15, 20, 0.95)"
                borde: "2px solid " + neon
                redondeado: "14px"
            end
            button:
                fondo: neon
                letra: "#000000"
                redondeado: "10px"
            end
            card:
                fondo: "rgba(15, 20, 28, 0.90)"
                borde: "1px solid " + neon
                redondeado: "12px"
            end
            modal:
                fondo: "rgba(8, 12, 18, 0.97)"
                borde: "2px solid " + neon
                redondeado: "16px"
            end
        """.trimIndent()
    ),
    ShopItem(
        id = "oficial_bosque",
        title = "Bosque Profundo",
        author = "GLauncher",
        category = "Temas .GSS",
        priceGCoins = 0,
        description = "Verdes apagados y textura de madera, estilo supervivencia.",
        version = "7.0",
        primaryColor = Color(0xFF5BC236),
        secondaryColor = Color(0xFF2E7D32),
        gssScript = """
            navbar:
                fondo: "rgba(18, 26, 16, 0.94)"
                borde: "2px solid #5bc236"
                redondeado: "10px"
            end
            button:
                fondo: "#3f8f24"
                letra: "#ffffff"
                redondeado: "8px"
            end
            card:
                fondo: "rgba(22, 32, 20, 0.90)"
                borde: "1px solid #2e7d32"
                redondeado: "10px"
            end
        """.trimIndent()
    ),
    ShopItem(
        id = "oficial_ambar",
        title = "Ámbar Nether",
        author = "GLauncher",
        category = "HUDs",
        priceGCoins = 120,
        description = "HUD con acentos dorados y marcos gruesos para PvP.",
        version = "1.2",
        primaryColor = Color(0xFFFFA726),
        secondaryColor = Color(0xFFFF6D00),
        gssScript = """
            navbar:
                fondo: "rgba(30, 16, 8, 0.95)"
                borde: "2px solid #ffa726"
                redondeado: "6px"
            end
            button:
                fondo: "#ff6d00"
                letra: "#1a0f05"
                redondeado: "6px"
            end
        """.trimIndent()
    )
)

/**
 * Tienda oficial de GLauncher Mobile: catálogo de temas .GSS y HUDs con vista
 * previa, y editor para publicar creaciones propias.
 */
@Composable
fun ShopScreen(
    state: UiState,
    /** Aplica un HUD publicado: cambia el layout de controles del launcher. */
    onApplyHud: (List<com.zyrovent.glauncher.data.VirtualButton>) -> Unit = {},
    /** Lleva a Cuentas cuando la tienda de cosméticos necesita sesión. */
    onOpenAccounts: () -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf("Todo") }
    var searchQuery by remember { mutableStateOf("") }
    var previewItem by remember { mutableStateOf<ShopItem?>(null) }
    var showPublishModal by remember { mutableStateOf(false) }
    var appliedId by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var publicados by remember { mutableStateOf(ShopStore.load().map { it.toShopItem() }) }

    // --- Cosméticos de la API (los mismos que vende el PC) ---
    val context = LocalContext.current
    val sessionStore = remember { SessionStore(context.applicationContext) }
    val session by sessionStore.session.collectAsState()
    val token = session?.token
    val scope = rememberCoroutineScope()
    var cosmeticos by remember { mutableStateOf<List<CosmeticItem>>(emptyList()) }
    var poseidos by remember { mutableStateOf<Set<String>>(emptySet()) }
    var equipados by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var cargandoCosmeticos by remember { mutableStateOf(false) }
    var cosmeticFilter by remember { mutableStateOf("Todo") }
    var recargarCosmeticos by remember { mutableIntStateOf(0) }
    var comprando by remember { mutableStateOf<String?>(null) }

    val enCosmeticos = selectedCategory == "Cosméticos"

    LaunchedEffect(aviso) {
        if (aviso != null) {
            delay(3200)
            aviso = null
        }
    }

    LaunchedEffect(token, recargarCosmeticos) {
        if (token == null) {
            cosmeticos = emptyList()
            poseidos = emptySet()
            equipados = emptyMap()
            return@LaunchedEffect
        }
        cargandoCosmeticos = true
        runCatching {
            withContext(Dispatchers.IO) {
                CosmeticsApi.catalog(token) to CosmeticsApi.mine(token)
            }
        }.onSuccess { (catalogo, inventario) ->
            cosmeticos = catalogo.sortedBy { item ->
                CosmeticItem.TYPE_ORDER.indexOf(item.type).let { if (it < 0) 99 else it }
            }
            poseidos = inventario.first.map { it.itemId }.toSet()
            equipados = inventario.second
        }.onFailure {
            aviso = it.message ?: "No se pudo cargar el catálogo de cosméticos"
        }
        cargandoCosmeticos = false
    }

    val catalog = remember(publicados) { FeaturedItems + publicados }
    val filteredItems = catalog.filter { item ->
        (selectedCategory == "Todo" || item.category == selectedCategory) &&
            (searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.author.contains(searchQuery, ignoreCase = true))
    }

    val tipoFiltro = CosmeticFilters.firstOrNull { it.first == cosmeticFilter }?.second
    val cosmeticosVisibles = cosmeticos.filter { item ->
        (tipoFiltro == null || item.type == tipoFiltro) &&
            (searchQuery.isBlank() ||
                item.name.contains(searchQuery, ignoreCase = true) ||
                item.description.contains(searchQuery, ignoreCase = true))
    }

    fun comprarCosmetico(item: CosmeticItem) {
        val t = token ?: return
        if (comprando != null) return
        comprando = item.itemId
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { CosmeticsApi.purchase(t, item.itemId) } }
                .onSuccess {
                    aviso = "${item.name}: ${it}"
                    recargarCosmeticos++
                    // Refresca también los GCoins que muestra el perfil.
                    runCatching {
                        withContext(Dispatchers.IO) {
                            sessionStore.save(t, com.zyrovent.glauncher.data.AuthApi.userInfo(t))
                        }
                    }
                }
                .onFailure { aviso = it.message ?: "No se pudo completar la compra" }
            comprando = null
        }
    }

    fun equiparCosmetico(item: CosmeticItem) {
        val t = token ?: return
        val yaEquipado = equipados[item.type] == item.itemId
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    CosmeticsApi.equip(t, item.type, if (yaEquipado) null else item.itemId)
                }
            }
                .onSuccess {
                    aviso = it
                    recargarCosmeticos++
                }
                .onFailure { aviso = it.message ?: "No se pudo equipar el cosmético" }
        }
    }

    /**
     * Los banners no pasan por el equipamiento del servidor (solo acepta
     * burbujas, insignias y etiquetas): se guardan como el banner de la cuenta
     * en el dispositivo, igual que el preset del PC.
     */
    fun usarBannerCosmetico(item: CosmeticItem) {
        val preset = bannerPresetForCosmetic(item.itemId) ?: return
        sessionStore.setBanner(preset)
        aviso = "Banner en uso: ${item.name}"
    }

    fun aplicar(item: ShopItem) {
        // Los HUD son layouts de botones, no scripts: se cargan directamente.
        if (item.hudLayout.isNotBlank()) {
            val botones = com.zyrovent.glauncher.data.VirtualButtonCodec.decode(item.hudLayout)
            if (botones == null) {
                aviso = "El HUD \"${item.title}\" está dañado"
                return
            }
            onApplyHud(botones)
            appliedId = item.id
            aviso = "HUD aplicado: ${item.title} (${botones.size} botones)"
            return
        }
        if (item.gssScript.isBlank()) {
            aviso = "\"${item.title}\" no trae script .gss ni layout de HUD"
            return
        }
        GssEngine.parseAndRunGss(item.gssScript, "${item.id}.gss")
            .onSuccess {
                appliedId = item.id
                aviso = "Tema aplicado: ${item.title}"
            }
            .onFailure { aviso = it.message ?: "El script .gss tiene errores" }
    }

    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        BedrockWindow(
            title = "Tienda",
            subtitle = buildString {
                if (enCosmeticos) {
                    append("${cosmeticos.size} cosméticos · ${cosmeticosVisibles.size} visibles")
                } else {
                    append("${catalog.size} creaciones · ${filteredItems.size} en pantalla")
                }
                session?.let { append(" · ${it.gcoins} GCoins") }
            },
            icon = IconCart,
            modifier = Modifier.fillMaxSize(),
            fillHeight = true,
            trailing = {
                if (!enCosmeticos) {
                    McButton(
                        text = "+ PUBLICAR",
                        onClick = { showPublishModal = true },
                        tone = McButtonTone.Success,
                        icon = IconStar,
                        height = 30.dp,
                        modifier = Modifier.width(140.dp)
                    )
                }
            }
        ) {
            // ---- Categorías en una sola fila que se desliza ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShopCategories.forEach { cat ->
                    ShopChip(
                        text = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            // ---- Buscador ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                McCompactField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = if (enCosmeticos) "Buscar banners, burbujas, insignias…"
                    else "Buscar temas .gss, HUDs, autores...",
                    modifier = Modifier.weight(1f),
                    height = 32.dp
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(ControlShape)
                        .background(BedrockRow)
                        .border(1.dp, if (searchQuery.isBlank()) BedrockBorderSoft.copy(alpha = 0.4f) else BedrockBorder, ControlShape)
                        .clickable(enabled = searchQuery.isNotBlank()) { searchQuery = "" },
                    contentAlignment = Alignment.Center
                ) {
                    PixelIcon(
                        art = IconClose,
                        size = 12.dp,
                        tint = if (searchQuery.isBlank()) BedrockTextDim.copy(alpha = 0.4f) else BedrockText
                    )
                }
            }

            // ---- Catálogo de cosméticos de la API ----
            if (enCosmeticos) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CosmeticFilters.forEach { (label, _) ->
                        ShopChip(
                            text = label,
                            selected = cosmeticFilter == label,
                            onClick = { cosmeticFilter = label }
                        )
                    }
                }

                when {
                    token == null -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PixelIcon(art = IconStar, size = 28.dp, tint = Gold)
                                PixelText(
                                    text = "Inicia sesión para ver los cosméticos",
                                    color = BedrockText,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                PixelText(
                                    text = "Banners, burbujas, etiquetas e insignias del catálogo \n" +
                                        "de GLauncher, los mismos que usa el PC.",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(4.dp))
                                McButton(
                                    text = "IR A CUENTAS",
                                    onClick = onOpenAccounts,
                                    tone = McButtonTone.Success,
                                    icon = IconHead,
                                    height = 34.dp,
                                    modifier = Modifier.width(170.dp)
                                )
                            }
                        }
                    }

                    cargandoCosmeticos && cosmeticos.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            PixelText(
                                text = "Cargando catálogo de cosméticos…",
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    cosmeticosVisibles.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PixelIcon(art = IconCart, size = 28.dp, tint = BedrockTextDim)
                                PixelText(
                                    text = if (cosmeticos.isEmpty()) "Sin cosméticos en el catálogo" else "Nada por aquí",
                                    color = BedrockText,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                PixelText(
                                    text = if (cosmeticos.isEmpty())
                                        "La tienda aún no tiene objetos publicados."
                                    else
                                        "Prueba con otro tipo o cambia la búsqueda.",
                                    color = BedrockTextDim,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(bottom = 4.dp)
                        ) {
                            items(cosmeticosVisibles, key = { it.itemId }) { item ->
                                CosmeticShopCard(
                                    item = item,
                                    owned = poseidos.contains(item.itemId),
                                    equipped = if (item.type == "banner") {
                                        session?.bannerUrl == bannerPresetForCosmetic(item.itemId)
                                    } else {
                                        equipados[item.type] == item.itemId
                                    },
                                    busy = comprando == item.itemId,
                                    onBuy = { comprarCosmetico(item) },
                                    onEquip = {
                                        if (item.type == "banner") usarBannerCosmetico(item)
                                        else equiparCosmetico(item)
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (filteredItems.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PixelIcon(art = IconCart, size = 28.dp, tint = BedrockTextDim)
                        PixelText(
                            text = if (catalog.isEmpty()) "La tienda está vacía" else "Nada por aquí",
                            color = BedrockText,
                            style = MaterialTheme.typography.titleMedium
                        )
                        PixelText(
                            text = if (catalog.isEmpty())
                                "Publica tu primer tema .gss y aparecerá en el catálogo."
                            else
                                "Prueba con otra categoría o cambia la búsqueda.",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(4.dp))
                        McButton(
                            text = "PUBLICAR UNA CREACIÓN",
                            onClick = { showPublishModal = true },
                            tone = McButtonTone.Success,
                            height = 32.dp,
                            modifier = Modifier.width(230.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 4.dp)
                ) {
                    items(filteredItems, key = { it.id }) { item ->
                        ShopItemCard(
                            item = item,
                            isApplied = appliedId == item.id,
                            onPreview = { previewItem = item },
                            onApply = { aplicar(item) }
                        )
                    }
                }
            }
        }

        // ---- Aviso flotante ----
        aviso?.let { texto ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .background(BedrockVoid)
                    .border(1.dp, BedrockGold)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                PixelText(text = texto, color = BedrockGold, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    previewItem?.let { item ->
        ItemPreviewModal(
            item = item,
            onClose = { previewItem = null },
            onApply = {
                aplicar(item)
                previewItem = null
            }
        )
    }

    if (showPublishModal) {
        PublishItemModal(
            currentButtons = state.settings.virtualButtons,
            onClose = { showPublishModal = false },
            onPublish = { newItem ->
                val guardados = ShopStore.load() + newItem.toStored()
                ShopStore.save(guardados)
                publicados = guardados.map { it.toShopItem() }
                selectedCategory = "Todo"
                searchQuery = ""
                showPublishModal = false
                aviso = "Publicado: ${newItem.title}"
            }
        )
    }
}

@Composable
private fun ShopChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(ChipShape)
            .background(if (selected) BedrockRow else Color.Transparent)
            .border(1.dp, if (selected) BedrockGreen else BedrockBorderSoft.copy(alpha = 0.55f), ChipShape)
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

private fun categoryIcon(category: String) = when (category) {
    "HUDs" -> IconGamepad
    "Temas .GSS" -> IconBrush
    "Controles" -> IconGamepad
    else -> IconCart
}

@Composable
private fun ShopItemCard(
    item: ShopItem,
    isApplied: Boolean,
    onPreview: () -> Unit,
    onApply: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(BedrockRow.copy(alpha = 0.85f))
            .border(1.dp, if (isApplied) BedrockGreen else BedrockBorderSoft, ControlShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(ChipShape)
                .background(BedrockVoid)
                .border(1.dp, item.primaryColor.copy(alpha = 0.6f), ChipShape),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(art = categoryIcon(item.category), size = 16.dp, tint = item.primaryColor)
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelText(
                    text = item.title,
                    color = BedrockText,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.width(6.dp))
                McTag(item.category, item.primaryColor)
            }
            PixelText(
                text = "${item.author} · v${item.version}",
                color = BedrockGreen,
                style = MaterialTheme.typography.labelSmall
            )
            PixelText(
                text = item.description,
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
        }

        PixelText(
            text = if (item.priceGCoins == 0) "GRATIS" else "${item.priceGCoins} GCoins",
            color = if (item.priceGCoins == 0) BedrockGreen else Gold,
            style = MaterialTheme.typography.labelMedium
        )

        McButton(
            text = "PREVIA",
            onClick = onPreview,
            tone = McButtonTone.Ghost,
            height = 30.dp,
            modifier = Modifier.width(74.dp)
        )

        McButton(
            text = if (isApplied) "APLICADO" else "APLICAR",
            onClick = onApply,
            tone = if (isApplied) McButtonTone.Ghost else McButtonTone.Success,
            height = 30.dp,
            modifier = Modifier.width(84.dp)
        )
    }
}

/** Etiqueta corta de las etiquetas de nombre del catálogo (tag_pro…). */
private fun nametagLabel(itemId: String, fallback: String): String = when (itemId) {
    "tag_pro" -> "[PRO]"
    "tag_vip" -> "[VIP]"
    "tag_glitch" -> "[GLITCH]"
    else -> fallback.ifBlank { itemId }
}

/**
 * Tarjeta de cosmético del catálogo de la API: vista previa real (banner,
 * burbuja, etiqueta, insignia), precio y compra/equipado igual que en el PC.
 */
@Composable
private fun CosmeticShopCard(
    item: CosmeticItem,
    owned: Boolean,
    equipped: Boolean,
    busy: Boolean,
    onBuy: () -> Unit,
    onEquip: () -> Unit
) {
    val accent = item.colorArgb?.let { Color(it) } ?: Gold
    val previewModifier = Modifier.size(48.dp).clip(ControlShape)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(BedrockRow.copy(alpha = 0.85f))
            .border(1.dp, if (equipped) BedrockGreen else BedrockBorderSoft, ControlShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (item.type) {
            "banner" -> UserBanner(
                value = bannerPresetForCosmetic(item.itemId),
                modifier = previewModifier,
                height = 48.dp
            )

            "bubble" -> Box(
                previewModifier
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.dp, accent, ControlShape),
                contentAlignment = Alignment.Center
            ) {
                PixelText(text = "¡Hola!", color = accent, style = MaterialTheme.typography.labelSmall)
            }

            "nametag" -> Box(
                previewModifier
                    .background(BedrockVoid)
                    .border(1.dp, accent.copy(alpha = 0.6f), ControlShape),
                contentAlignment = Alignment.Center
            ) {
                PixelText(
                    text = nametagLabel(item.itemId, item.icon.ifBlank { item.name }),
                    color = accent,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }

            "badge" -> Box(
                previewModifier
                    .background(BedrockVoid)
                    .border(1.dp, accent.copy(alpha = 0.6f), ControlShape),
                contentAlignment = Alignment.Center
            ) {
                PixelText(
                    text = item.icon.ifBlank { "✦" },
                    color = accent,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            else -> Box(
                previewModifier
                    .background(BedrockVoid)
                    .border(1.dp, accent.copy(alpha = 0.6f), ControlShape),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(art = IconStar, size = 16.dp, tint = accent)
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelText(
                    text = item.name,
                    color = BedrockText,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1
                )
                Spacer(Modifier.width(6.dp))
                McTag(item.typeLabel, accent)
            }
            if (item.description.isNotBlank()) {
                PixelText(
                    text = item.description,
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
            }
            PixelText(
                text = when {
                    equipped -> "Equipado"
                    owned -> "En posesión"
                    item.price > 0 -> "${item.price} GCoins"
                    else -> "GRATIS"
                },
                color = when {
                    equipped -> BedrockGreen
                    owned -> BedrockGreen.copy(alpha = 0.8f)
                    item.price > 0 -> Gold
                    else -> BedrockGreen
                },
                style = MaterialTheme.typography.labelSmall
            )
        }

        McButton(
            text = when {
                busy -> "…"
                equipped -> if (item.type == "banner") "EN USO" else "QUITAR"
                owned -> if (item.type == "banner") "USAR" else "EQUIPAR"
                else -> "COMPRAR"
            },
            onClick = { if (owned) onEquip() else onBuy() },
            enabled = !busy && !(equipped && item.type == "banner"),
            tone = if (equipped) McButtonTone.Ghost else McButtonTone.Success,
            height = 32.dp,
            modifier = Modifier.width(96.dp)
        )
    }
}

/**
 * Marco común de los modales de la tienda: ocupa la pantalla con un velo, se
 * queda dentro de los límites del dispositivo y no se cierra al tocar dentro.
 */
@Composable
private fun ShopModal(
    accent: Color,
    onDismiss: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .imePadding()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.96f)
                .clip(WindowShape)
                .background(BedrockPanel)
                .border(2.dp, accent, WindowShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun ModalHeader(
    title: String,
    accent: Color,
    icon: com.zyrovent.glauncher.ui.components.PixelArt,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(art = icon, size = 16.dp, tint = accent)
            Spacer(Modifier.width(8.dp))
            PixelText(text = title, color = BedrockText, style = MaterialTheme.typography.titleMedium)
        }
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(BedrockRow)
                .border(1.dp, BedrockBorderSoft)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            PixelIcon(art = IconClose, size = 12.dp, tint = BedrockTextDim)
        }
    }
    PixelDivider()
}

@Composable
private fun ItemPreviewModal(
    item: ShopItem,
    onClose: () -> Unit,
    onApply: () -> Unit
) {
    ShopModal(accent = item.primaryColor, onDismiss = onClose) {
        ModalHeader("VISTA PREVIA — ${item.title}", item.primaryColor, IconBrush, onClose)

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (item.hudLayout.isNotBlank()) {
                val botonesHud = com.zyrovent.glauncher.data.VirtualButtonCodec
                    .decode(item.hudLayout).orEmpty()
                HudMiniPreview(
                    buttons = botonesHud,
                    accent = item.primaryColor,
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
                PixelText(
                    text = "HUD · ${botonesHud.size} botones · se aplica a tus controles virtuales",
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.labelSmall
                )
            } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(BedrockVoid)
                    .border(1.dp, item.primaryColor)
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .background(item.secondaryColor.copy(alpha = 0.2f))
                            .border(1.dp, item.primaryColor.copy(alpha = 0.5f))
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PixelText(
                            text = "GLAUNCHER MOBILE",
                            color = item.primaryColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                        PixelText(
                            text = "100%",
                            color = BedrockGreen,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .background(item.primaryColor.copy(alpha = 0.15f))
                                .border(1.dp, item.primaryColor.copy(alpha = 0.4f))
                                .padding(6.dp)
                        ) {
                            PixelText(
                                text = "Minecraft 1.21.4",
                                color = BedrockText,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(86.dp)
                                .height(34.dp)
                                .background(item.primaryColor),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelText(
                                text = "JUGAR",
                                color = Color.Black,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                McTag(item.category, item.primaryColor)
                Spacer(Modifier.width(8.dp))
                PixelText(
                    text = "por ${item.author} · v${item.version}",
                    color = BedrockGreen,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            PixelText(
                text = item.description,
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            McButton(
                text = "CERRAR",
                onClick = onClose,
                tone = McButtonTone.Ghost,
                height = 34.dp,
                modifier = Modifier.weight(1f)
            )
            McButton(
                text = "APLICAR AHORA",
                onClick = onApply,
                tone = McButtonTone.Success,
                height = 34.dp,
                icon = IconCheck,
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

/**
 * Editor para publicar una creación. Valida el nombre y el script antes de
 * dejar publicar, y muestra el error de GSS si lo hay.
 */
@Composable
private fun PublishItemModal(
    currentButtons: List<com.zyrovent.glauncher.data.VirtualButton>,
    onClose: () -> Unit,
    onPublish: (ShopItem) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("MiUsuario") }
    var category by remember { mutableStateOf("Temas .GSS") }
    var description by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var script by remember { mutableStateOf(DefaultGssTemplate) }
    // Un HUD se publica con el layout actual de controles, no con un script.
    var hudLayout by remember { mutableStateOf("") }
    val esHud = category == "HUDs" || category == "Controles"

    fun publicar() {
        val nombre = title.trim()
        if (nombre.length < 3) {
            error = "Ponle un nombre de al menos 3 letras."
            return
        }
        if (esHud) {
            if (hudLayout.isBlank()) {
                error = "Elige tu layout de controles para publicar el HUD."
                return
            }
        } else {
            if (script.isBlank()) {
                error = "El script .gss está vacío."
                return
            }
            var fallo: String? = null
            GssEngine.parseAndRunGss(script, "validacion.gss", apply = false)
                .onFailure { fallo = it.message ?: "El script .gss tiene errores." }
            if (fallo != null) {
                error = fallo
                return
            }
        }
        val botones = com.zyrovent.glauncher.data.VirtualButtonCodec.decode(hudLayout)?.size ?: 0
        onPublish(
            ShopItem(
                id = "user_${System.currentTimeMillis()}",
                title = nombre,
                author = author.trim().ifBlank { "Anónimo" },
                category = category,
                priceGCoins = 0,
                description = description.trim().ifBlank {
                    if (esHud) "HUD con $botones botones listo para jugar."
                    else "Publicado por la comunidad con GSS v7.0."
                },
                gssScript = if (esHud) "" else script,
                hudLayout = if (esHud) hudLayout else ""
            )
        )
    }

    ShopModal(accent = BedrockGreen, onDismiss = onClose) {
        ModalHeader("PUBLICAR CREACIÓN", BedrockGreen, IconStar, onClose)

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ---- Datos ----
            Column(
                modifier = Modifier
                    .width(210.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PixelText("NOMBRE", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                McCompactField(
                    value = title,
                    onValueChange = {
                        title = it.take(40)
                        error = null
                    },
                    placeholder = "Escribe el nombre aquí",
                    modifier = Modifier.fillMaxWidth(),
                    height = 34.dp
                )

                PixelText("AUTOR", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                McCompactField(
                    value = author,
                    onValueChange = { author = it.take(24) },
                    placeholder = "Tu usuario (ej: Steve)",
                    modifier = Modifier.fillMaxWidth(),
                    height = 32.dp
                )

                PixelText("CATEGORÍA", color = BedrockTextDim, style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PublishCategories.forEach { cat ->
                        ShopChip(
                            text = cat,
                            selected = category == cat,
                            onClick = {
                                category = cat
                                error = null
                            }
                        )
                    }
                }
                PixelText(
                    if (esHud)
                        "Los HUD se publican con tu layout de controles actual: no llevan script .gss."
                    else
                        "Los temas se publican con su script .gss.",
                    color = BedrockTextDim.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 3
                )

                error?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BedrockVoid)
                            .border(1.dp, Color(0xFFE5405E))
                            .padding(6.dp)
                    ) {
                        PixelText(
                            text = msg,
                            color = Color(0xFFFF8A9B),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3
                        )
                    }
                }
            }

            // ---- Script .gss o layout de HUD ----
            if (esHud) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelText(
                            text = "LAYOUT DEL HUD",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                        PixelText(
                            text = "${currentButtons.size} botones en tu mando",
                            color = BedrockTextDim.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    HudMiniPreview(
                        buttons = com.zyrovent.glauncher.data.VirtualButtonCodec
                            .decode(hudLayout) ?: currentButtons,
                        accent = BedrockGreen,
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )

                    McButton(
                        text = if (hudLayout.isBlank())
                            "USAR MI LAYOUT ACTUAL (${currentButtons.size})"
                        else
                            "CARGAR DE NUEVO MI LAYOUT",
                        onClick = {
                            hudLayout = com.zyrovent.glauncher.data.VirtualButtonCodec
                                .encode(currentButtons)
                            error = null
                        },
                        tone = McButtonTone.Success,
                        height = 36.dp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    PixelText(
                        text = "Arrastra y personaliza tus botones dentro de la partida; luego vuelve aquí y publícalo.",
                        color = BedrockTextDim.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelText(
                            text = "SCRIPT .GSS v7.0",
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                        PixelText(
                            text = "${script.lines().size} líneas",
                            color = BedrockTextDim.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    GssCodeEditor(
                        code = script,
                        onCodeChange = {
                            script = it
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            McCompactField(
                value = description,
                onValueChange = { description = it.take(90) },
                placeholder = "Descripción corta para el catálogo",
                modifier = Modifier.weight(1f),
                height = 34.dp
            )
            McButton(
                text = "CANCELAR",
                onClick = onClose,
                tone = McButtonTone.Ghost,
                height = 34.dp,
                modifier = Modifier.width(110.dp)
            )
            McButton(
                text = "PUBLICAR",
                onClick = { publicar() },
                tone = McButtonTone.Success,
                height = 34.dp,
                icon = IconCheck,
                modifier = Modifier.width(130.dp)
            )
        }
    }
}

/**
 * Vista en miniatura de un HUD: dibuja cada botón en su posición relativa para
 * que se vea cómo queda el layout antes de aplicarlo.
 */
@Composable
private fun HudMiniPreview(
    buttons: List<com.zyrovent.glauncher.data.VirtualButton>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(ControlShape)
            .background(BedrockVoid)
            .border(1.dp, accent.copy(alpha = 0.6f), ControlShape)
    ) {
        val ancho = maxWidth
        val alto = maxHeight
        buttons.forEach { b ->
            val lado = ancho * (b.size / 380f).coerceIn(0.05f, 0.16f)
            Box(
                modifier = Modifier
                    .offset(x = ancho * b.x - lado / 2f, y = alto * b.y - lado / 2f)
                    .size(lado)
                    .clip(ChipShape)
                    .background(Color(b.color))
                    .border(1.dp, accent.copy(alpha = 0.45f), ChipShape),
                contentAlignment = Alignment.Center
            ) {
                PixelText(
                    text = b.label.take(3),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private const val DefaultGssTemplate = """-- ===============================
-- Mi nuevo tema .GSS v7.0
-- ===============================
local color_neon = "#00f0ff"

navbar:
    fondo: "rgba(10, 15, 20, 0.95)"
    borde: "2px solid " + color_neon
    redondeado: "14px"
end

button:
    fondo: color_neon
    letra: "#000000"
    redondeado: "10px"
end

card:
    fondo: "rgba(15, 20, 28, 0.9)"
    borde: "1px solid " + color_neon
    redondeado: "12px"
end

notify("¡Tema aplicado!")"""

private fun StoredShopItem.toShopItem() = ShopItem(
    id = id,
    title = title,
    author = author,
    category = category,
    priceGCoins = price,
    description = description,
    version = version,
    primaryColor = Color(primaryColor),
    secondaryColor = Color(secondaryColor),
    gssScript = gssScript,
    hudLayout = hudLayout
)

private fun ShopItem.toStored() = StoredShopItem(
    id = id,
    title = title,
    author = author,
    category = category,
    price = priceGCoins,
    description = description,
    version = version,
    primaryColor = primaryColor.toArgb(),
    secondaryColor = secondaryColor.toArgb(),
    gssScript = gssScript,
    hudLayout = hudLayout
)
