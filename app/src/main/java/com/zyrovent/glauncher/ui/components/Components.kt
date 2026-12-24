package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zyrovent.glauncher.R
import com.zyrovent.glauncher.ui.theme.BedrockBar
import com.zyrovent.glauncher.ui.theme.BedrockBorder
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockGold
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockHighlight
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockRed
import com.zyrovent.glauncher.ui.theme.BedrockRow
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.ChipShape
import com.zyrovent.glauncher.ui.theme.ControlShape
import com.zyrovent.glauncher.ui.theme.WindowShape
import com.zyrovent.glauncher.ui.theme.FieldFont
import com.zyrovent.glauncher.ui.theme.LauncherStyle
import com.zyrovent.glauncher.ui.theme.LauncherStyleState
import com.zyrovent.glauncher.ui.theme.Minecraftia
import com.zyrovent.glauncher.ui.theme.TextMuted
import com.zyrovent.glauncher.ui.theme.TextPrimary

fun wallpaperRes(index: Int): Int = when (index) {
    1 -> R.drawable.bg_1
    3 -> R.drawable.bg_3
    4 -> R.drawable.bg_4
    5 -> R.drawable.bg_5
    else -> R.drawable.bg_2
}

/**
 * Sombra dura de un píxel, como el texto de Minecraft. En Material You 3 el
 * texto va limpio, sin sombra.
 */
val PixelShadow: Shadow
    get() = if (LauncherStyleState.style == LauncherStyle.MATERIAL_YOU) {
        Shadow(color = Color.Transparent, offset = Offset.Zero, blurRadius = 0f)
    } else {
        Shadow(color = Color.Black.copy(alpha = 0.8f), offset = Offset(2f, 2f), blurRadius = 0f)
    }

@Composable
fun PixelText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = BedrockText,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = 1,
    textAlign: TextAlign? = null
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = style.copy(shadow = PixelShadow),
        maxLines = maxLines,
        textAlign = textAlign ?: TextAlign.Unspecified,
        overflow = TextOverflow.Ellipsis
    )
}

/** Fondo: la imagen del launcher muy oscurecida, como el difuminado de Bedrock. */
@Composable
fun GLauncherWallpaper(
    index: Int,
    customPath: String = "",
    modifier: Modifier = Modifier
) {
    val veil = remember {
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.62f),
            0.5f to Color.Black.copy(alpha = 0.70f),
            1f to Color.Black.copy(alpha = 0.82f)
        )
    }
    Box(modifier.fillMaxSize()) {
        if (customPath.isNotBlank() && java.io.File(customPath).exists()) {
            FondoPropio(customPath)
        } else {
            Image(
                painter = painterResource(wallpaperRes(index)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(Modifier.matchParentSize().background(veil))
    }
}

/**
 * Fondo elegido por el jugador.
 *
 * Soporta video (.mp4, .webm, .mkv, .mov) con ExoPlayer en bucle y sin sonido,
 * GIF/WebP animado con el decodificador nativo de Android, y fotos fijas.
 */
@Composable
private fun FondoPropio(path: String) {
    val esVideo = path.endsWith(".mp4", true) ||
        path.endsWith(".webm", true) ||
        path.endsWith(".mkv", true) ||
        path.endsWith(".mov", true)
    val animado = path.endsWith(".gif", true) || path.endsWith(".webp", true)
    when {
        esVideo -> FondoVideo(path)
        animado && android.os.Build.VERSION.SDK_INT >= 28 -> {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { contexto ->
                    android.widget.ImageView(contexto).apply {
                        scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                        runCatching {
                            val fuente = android.graphics.ImageDecoder.createSource(java.io.File(path))
                            setImageDrawable(android.graphics.ImageDecoder.decodeDrawable(fuente))
                            (drawable as? android.graphics.drawable.AnimatedImageDrawable)?.start()
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        else -> {
            val mapa = remember(path) {
                runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
            }
            if (mapa != null) {
                Image(
                    bitmap = mapa.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(wallpaperRes(2)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Fondo de video (.mp4 / .webm / .mkv / .mov) sobre TextureView con ExoPlayer:
 * mudo, en bucle, escalado tipo center-crop y pausado automáticamente al salir.
 */
@Composable
private fun FondoVideo(path: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val player = remember(path) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            setMediaItem(
                androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(java.io.File(path)))
            )
            prepare()
        }
    }

    androidx.compose.runtime.DisposableEffect(player, lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> player.play()
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { player.release() }
        }
    }

    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            android.view.TextureView(ctx).apply {
                isOpaque = true
                var videoW = 0
                var videoH = 0

                fun ajustarCenterCrop(viewW: Int, viewH: Int) {
                    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
                    val ratioVista = viewW.toFloat() / viewH.toFloat()
                    val ratioVideo = videoW.toFloat() / videoH.toFloat()
                    val scaleX: Float
                    val scaleY: Float
                    if (ratioVideo > ratioVista) {
                        scaleX = ratioVideo / ratioVista
                        scaleY = 1f
                    } else {
                        scaleX = 1f
                        scaleY = ratioVista / ratioVideo
                    }
                    val matrix = android.graphics.Matrix()
                    matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
                    setTransform(matrix)
                }

                player.addListener(object : androidx.media3.common.Player.Listener {
                    override fun onVideoSizeChanged(size: androidx.media3.common.VideoSize) {
                        videoW = size.width
                        videoH = size.height
                        post { ajustarCenterCrop(width, height) }
                    }
                })
                addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
                    ajustarCenterCrop(right - left, bottom - top)
                }
                player.setVideoTextureView(this)
            }
        },
        update = { view ->
            player.setVideoTextureView(view)
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Ventana de Bedrock: borde claro de 2dp, fondo casi negro y cabecera con el
 * título centrado. Todo lo demás se dibuja dentro.
 */
@Composable
fun BedrockWindow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: PixelArt? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    fillHeight: Boolean = false,
    contentModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    Column(
        modifier
            .clip(WindowShape)
            .then(
                if (material) {
                    Modifier
                        .background(BedrockPanel.copy(alpha = 0.96f))
                        .border(1.dp, BedrockBorderSoft.copy(alpha = 0.55f), WindowShape)
                } else {
                    // Marco biselado clásico de Minecraft Bedrock: borde negro
                    // exterior, aro gris claro y cuerpo oscuro.
                    Modifier
                        .background(Color(0xFF0A0A0A).copy(alpha = 0.92f))
                        .border(2.dp, Color(0xFF070707), WindowShape)
                        .padding(2.dp)
                        .border(2.dp, BedrockBorder.copy(alpha = 0.9f), WindowShape)
                        .padding(2.dp)
                        .background(BedrockPanel.copy(alpha = 0.97f))
                }
            )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(if (material) BedrockPanel else BedrockBar)
        ) {
            if (!material) {
                // Filo superior iluminado típico de los paneles Bedrock/Ore UI.
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.18f))
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (material) 11.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    if (material) {
                        Box(
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .size(34.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(BedrockGreen.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon(
                                art = icon,
                                size = 16.dp,
                                tint = BedrockHighlight,
                                accent = BedrockGreen
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(end = 9.dp)
                                .size(26.dp)
                                .clip(ChipShape)
                                .background(BedrockVoid.copy(alpha = 0.65f))
                                .border(1.dp, BedrockBorderSoft, ChipShape),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon(
                                art = icon,
                                size = 14.dp,
                                tint = BedrockHighlight,
                                accent = BedrockGreen
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = title,
                        color = BedrockText,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (subtitle != null) {
                        PixelText(
                            text = subtitle,
                            color = BedrockTextDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                trailing?.invoke(this)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (material) 1.dp else 1.dp)
                .background(if (material) BedrockBorderSoft.copy(alpha = 0.45f) else BedrockVoid)
        )
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (fillHeight) Modifier.weight(1f) else Modifier)
                .background(if (material) Color.Transparent else BedrockVoid.copy(alpha = 0.35f))
                .padding(if (material) 12.dp else 10.dp)
                .then(contentModifier),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            content = content
        )
    }
}

/** Caja interior de Bedrock: filo claro de 1dp y fondo gris oscuro. */
@Composable
fun McPanel(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(10.dp),
    borderColor: Color = BedrockBorderSoft,
    background: Color = BedrockRow.copy(alpha = 0.85f),
    content: @Composable ColumnScope.() -> Unit
) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    Column(
        modifier = modifier
            .clip(ControlShape)
            .background(if (material) BedrockRow.copy(alpha = 0.65f) else background)
            .border(
                1.dp,
                if (material) borderColor.copy(alpha = 0.45f) else borderColor,
                ControlShape
            )
            .padding(padding),
        content = content
    )
}

/**
 * Fila de opción de los ajustes: etiqueta a la izquierda y control a la derecha,
 * separada por una línea de 1dp. Se adapta automáticamente a Bedrock y Material You 3.
 */
@Composable
fun BedrockOptionRow(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    Row(
        modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(if (material) BedrockRow.copy(alpha = 0.55f) else BedrockRow.copy(alpha = 0.70f))
            .border(
                1.dp,
                if (material) BedrockBorderSoft.copy(alpha = 0.4f) else BedrockBorderSoft.copy(alpha = 0.85f),
                ControlShape
            )
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = if (material) 14.dp else 11.dp, vertical = if (material) 10.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onClick != null && !material) {
            Box(
                Modifier
                    .padding(end = 9.dp)
                    .width(2.dp)
                    .height(22.dp)
                    .background(BedrockGreen.copy(alpha = 0.55f))
            )
        }
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            PixelText(text = label, color = BedrockText, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Spacer(Modifier.height(2.dp))
                PixelText(
                    text = description,
                    color = BedrockTextDim.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3
                )
            }
        }
        trailing()
    }
}

enum class McButtonTone { Primary, Success, Ghost, Danger }

/**
 * Botón de Minecraft: cara con degradado, marco negro de 2dp, filo claro arriba y
 * texto con sombra. Se oscurece al pulsarlo en vez de escalar.
 */
@Composable
fun McButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: McButtonTone = McButtonTone.Primary,
    icon: PixelArt? = null,
    png: Int? = null,
    height: Dp = 40.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val alpha by animateFloatAsState(targetValue = if (enabled) 1f else 0.4f, label = "btnAlpha")
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    // En un botón solo-icono no debe reservarse el hueco del texto: si no, el
    // icono queda aplastado y se ve cortado (el botón de llamada, por ejemplo).
    val soloIcono = text.isBlank()

    val face = when (tone) {
        McButtonTone.Primary -> listOf(Color(0xFF848484), Color(0xFF545454))
        McButtonTone.Success -> listOf(Color(0xFF6FC25D), Color(0xFF417F36))
        McButtonTone.Danger -> listOf(Color(0xFFC55F5F), Color(0xFF843636))
        McButtonTone.Ghost -> listOf(Color(0xFF454545), Color(0xFF2A2A2A))
    }

    if (material) {
        // Material You 3: botón plano, relleno tonal y texto de contraste, sin
        // el marco negro ni las líneas de relieve de Minecraft.
        val container = when (tone) {
            McButtonTone.Primary -> BedrockRow
            McButtonTone.Success -> BedrockGreen
            McButtonTone.Danger -> BedrockRed
            McButtonTone.Ghost -> Color.Transparent
        }
        val content = when (tone) {
            McButtonTone.Success, McButtonTone.Danger -> BedrockVoid
            else -> BedrockText
        }
        val outline = when (tone) {
            McButtonTone.Ghost, McButtonTone.Primary -> BedrockBorderSoft
            else -> Color.Transparent
        }
        Box(
            modifier = modifier
                .height(height)
                .graphicsLayer { this.alpha = alpha }
                .clip(ControlShape)
                .background(if (pressed) container.copy(alpha = 0.75f) else container)
                .border(1.dp, outline, ControlShape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = if (soloIcono) 4.dp else 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (png != null) {
                    Box(if (soloIcono) Modifier else Modifier.padding(end = 6.dp)) {
                        PixelPng(png, size = 15.dp, tint = content)
                    }
                } else if (icon != null) {
                    PixelIcon(
                        art = icon,
                        size = 15.dp,
                        tint = content,
                        accent = content,
                        modifier = if (soloIcono) Modifier else Modifier.padding(end = 6.dp)
                    )
                }
                if (!soloIcono) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer { this.alpha = alpha }
            .clip(ControlShape)
            .background(Color(0xFF070707))
            .border(1.dp, BedrockBorder, ControlShape)
            .padding(1.dp)
            .background(Brush.verticalGradient(if (pressed) listOf(face[1], face[1]) else face))
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Relieve de Minecraft: filo claro arriba y sombra abajo.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = if (pressed) 0.06f else 0.24f))
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.Black.copy(alpha = 0.34f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer { translationY = if (pressed) 1.5f else 0f }
        ) {
            if (png != null) {
                Box(if (soloIcono) Modifier else Modifier.padding(end = 6.dp)) {
                    PixelPng(png, size = 15.dp, tint = BedrockText)
                }
            } else if (icon != null) {
                PixelIcon(
                    art = icon,
                    size = 14.dp,
                    tint = BedrockText,
                    accent = BedrockGreen,
                    modifier = if (soloIcono) Modifier else Modifier.padding(end = 6.dp)
                )
            }
            if (!soloIcono) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(shadow = PixelShadow),
                    color = BedrockText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Etiqueta de estado con marco: verde activo, gris inactivo. */
@Composable
fun McTag(text: String, color: Color = BedrockGreen, modifier: Modifier = Modifier) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    Box(
        modifier = modifier
            .clip(ChipShape)
            .background(if (material) color.copy(alpha = 0.16f) else BedrockVoid.copy(alpha = 0.55f))
            .then(
                if (material) Modifier
                else Modifier.border(1.dp, color.copy(alpha = 0.55f), ChipShape)
            )
            .padding(horizontal = if (material) 8.dp else 6.dp, vertical = if (material) 3.dp else 2.dp)
    ) {
        Text(
            text = if (material) text else text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(shadow = PixelShadow),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(shadow = PixelShadow),
        color = BedrockTextDim,
        modifier = modifier,
        maxLines = 1
    )
}

@Composable
fun PixelDivider(modifier: Modifier = Modifier, color: Color = BedrockBorderSoft) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = BedrockTextDim) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = BedrockTextDim,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(shadow = PixelShadow),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Casilla cuadrada de Bedrock: verde con marca al estar activa. */
@Composable
fun BedrockToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val fill by animateColorAsState(
        targetValue = if (checked) BedrockGreen else BedrockBar,
        animationSpec = tween(140),
        label = "toggleFill"
    )
    Box(
        Modifier
            .size(24.dp)
            .clip(ChipShape)
            .background(BedrockVoid)
            .border(2.dp, Color(0xFF141414), ChipShape)
            .padding(2.dp)
            .background(fill)
            .border(1.dp, if (checked) Color.White.copy(alpha = 0.25f) else BedrockBorder)
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            // Marca dibujada a mano: dos trazos de 2dp, sin depender de iconos.
            Box(Modifier.size(11.dp)) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 1.dp, bottom = 2.dp)
                        .size(width = 2.dp, height = 6.dp)
                        .graphicsLayer { rotationZ = -45f }
                        .background(Color.White)
                )
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 1.dp, top = 1.dp)
                        .size(width = 2.dp, height = 10.dp)
                        .graphicsLayer { rotationZ = 40f }
                        .background(Color.White)
                )
            }
        }
    }
}

/** Selector «◀ valor ▶» de los ajustes de Bedrock. */
@Composable
fun BedrockSelector(
    value: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier
            .height(34.dp)
            .clip(ControlShape)
            .background(BedrockBar)
            .border(1.dp, BedrockBorder, ControlShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(width = 30.dp, height = 34.dp)
                .background(BedrockRow.copy(alpha = 0.6f))
                .clickable(enabled = enabled) { onPrevious() },
            contentAlignment = Alignment.Center
        ) {
            Text("◀", color = if (enabled) BedrockHighlight else BedrockTextDim, fontSize = 13.sp)
        }
        Text(
            text = value,
            color = BedrockText,
            style = MaterialTheme.typography.labelMedium.copy(shadow = PixelShadow),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = 82.dp)
                .padding(horizontal = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            Modifier
                .size(width = 30.dp, height = 34.dp)
                .background(BedrockRow.copy(alpha = 0.6f))
                .clickable(enabled = enabled) { onNext() },
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = if (enabled) BedrockHighlight else BedrockTextDim, fontSize = 13.sp)
        }
    }
}

/** Barra de progreso animada de Bedrock / Material You. */
@Composable
fun BedrockProgress(progress: Float, modifier: Modifier = Modifier, height: Dp = 14.dp) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260),
        label = "progressFill"
    )
    val trackShape = if (material) androidx.compose.foundation.shape.CircleShape else ChipShape
    Box(
        modifier
            .height(height)
            .clip(trackShape)
            .background(BedrockVoid.copy(alpha = if (material) 0.45f else 0.7f))
            .border(1.dp, if (material) BedrockBorderSoft.copy(alpha = 0.5f) else BedrockBorder, trackShape)
            .padding(2.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxSize()
                .clip(trackShape)
                .background(BedrockGreen)
        )
    }
}

@Composable
fun BedrockSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps.coerceAtLeast(0),
        modifier = modifier.height(28.dp),
        colors = SliderDefaults.colors(
            thumbColor = BedrockHighlight,
            activeTrackColor = BedrockHighlight,
            inactiveTrackColor = BedrockVoid,
            activeTickColor = BedrockBar,
            inactiveTickColor = BedrockBorder
        )
    )
}

/** Pestaña del menú lateral de Bedrock: fila que se ilumina al seleccionarla. */
@Composable
fun BedrockTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: PixelArt? = null,
    badge: String? = null
) {
    val material = LauncherStyleState.style == LauncherStyle.MATERIAL_YOU
    val tabShape = if (material) androidx.compose.foundation.shape.RoundedCornerShape(50) else ControlShape
    val background by animateColorAsState(
        targetValue = when {
            selected && material -> BedrockGreen.copy(alpha = 0.18f)
            selected -> BedrockRow
            else -> Color.Transparent
        },
        animationSpec = tween(140),
        label = "tabBg"
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(tabShape)
            .background(background)
            .border(
                1.dp,
                when {
                    selected && material -> BedrockGreen.copy(alpha = 0.45f)
                    selected -> BedrockGreen.copy(alpha = 0.7f)
                    else -> Color.Transparent
                },
                tabShape
            )
            .clickable(onClick = onClick)
    ) {
        if (selected && !material) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.16f))
            )
        }
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = if (material) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!material) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(if (selected) BedrockGreen else Color.Transparent)
                )
                Spacer(Modifier.width(8.dp))
            }
            if (icon != null) {
                PixelIcon(
                    art = icon,
                    size = 13.dp,
                    tint = if (selected) BedrockHighlight else BedrockTextDim,
                    accent = BedrockGreen,
                    modifier = Modifier.padding(end = 7.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(shadow = PixelShadow),
                color = if (selected) BedrockText else BedrockTextDim,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) BedrockGreen else BedrockGold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun McTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    fontFamily: FontFamily = FieldFont,
    fontSize: Int = 14,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    verticalPadding: Dp = 16.dp
) {
    // Mismo `BasicTextField` que usa el login (que sí abre el teclado): el
    // `OutlinedTextField` de Material3 de esta versión se quedaba sin foco al
    // tocarlo dentro de las ventanas y no dejaba escribir. El borde y el
    // placeholder se dibujan a mano en el `decorationBox`, así se ve igual.
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = fontFamily,
        fontSize = fontSize.sp,
        color = BedrockText
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        interactionSource = interaction,
        visualTransformation = visualTransformation,
        textStyle = textStyle,
        cursorBrush = SolidColor(BedrockHighlight),
        modifier = modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(BedrockVoid.copy(alpha = if (focused) 0.8f else 0.65f))
            .border(1.dp, if (focused) BedrockBorder else BedrockBorderSoft, ControlShape)
            .padding(horizontal = 14.dp, vertical = verticalPadding),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = BedrockTextDim.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                inner()
            }
        }
    )
}

/** Campo de una sola línea compacto: altura configurable con soporte de placeholder y visualTransformation. */
@Composable
fun McCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = FieldFont,
    fontSize: Int = 13,
    height: Dp = 40.dp,
    visualTransformation: VisualTransformation = VisualTransformation.None
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        interactionSource = interaction,
        visualTransformation = visualTransformation,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = fontFamily,
            fontSize = fontSize.sp,
            color = BedrockText
        ),
        cursorBrush = SolidColor(BedrockHighlight),
        modifier = modifier
            .height(height)
            .clip(ControlShape)
            .background(BedrockVoid.copy(alpha = if (enabled) 0.85f else 0.45f))
            .border(1.dp, if (focused) BedrockGreen else BedrockBorderSoft, ControlShape),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = fontFamily,
                            fontSize = fontSize.sp
                        ),
                        color = BedrockTextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                inner()
            }
        }
    )
}

@Composable
fun PlayerAvatar(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(ChipShape)
            .background(BedrockVoid.copy(alpha = 0.6f))
            .border(1.dp, BedrockBorderSoft, ChipShape)
            .padding(3.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.avatar_default),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PixelText(text = title, color = BedrockText, style = MaterialTheme.typography.headlineMedium)
            if (subtitle != null) {
                PixelText(
                    text = subtitle,
                    color = BedrockTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun VSpace(height: Dp) = Spacer(Modifier.height(height))

@Composable
fun HSpace(width: Dp) = Spacer(Modifier.width(width))

// Compatibilidad con pantallas antiguas.
val TextPrimaryLegacy = TextPrimary
val TextMutedLegacy = TextMuted
