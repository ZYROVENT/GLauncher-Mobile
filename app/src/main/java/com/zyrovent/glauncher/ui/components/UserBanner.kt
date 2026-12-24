package com.zyrovent.glauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zyrovent.glauncher.ui.theme.BedrockBorderSoft
import com.zyrovent.glauncher.ui.theme.BedrockVoid
import com.zyrovent.glauncher.ui.theme.ChipShape

/**
 * Banner de perfil. El mismo valor que guarda la web y el PC:
 * `preset:cyber-grid`, `preset:aurora-neon`, `preset:cerezo`, `preset:nether`
 * o la URL de una imagen. Los banners comprados en el catálogo se traducen a
 * su preset con [bannerPresetForCosmetic].
 */
data class BannerPreset(
    val id: String,
    val label: String,
    val colors: List<Color>,
    val accent: Color
)

val BannerPresets: List<BannerPreset> = listOf(
    BannerPreset(
        id = "preset:cyber-grid",
        label = "Cyber Grid",
        colors = listOf(Color(0xFF081326), Color(0xFF16305F), Color(0xFF0A2A44)),
        accent = Color(0xFF4FD8FF)
    ),
    BannerPreset(
        id = "preset:aurora-neon",
        label = "Aurora Neón",
        colors = listOf(Color(0xFF1B0B38), Color(0xFF0A6CFF), Color(0xFF00F3FF)),
        accent = Color(0xFF8C6CFF)
    ),
    BannerPreset(
        id = "preset:cerezo",
        label = "Cerezo",
        colors = listOf(Color(0xFF2A0F1E), Color(0xFFB34A6C), Color(0xFF6E2340)),
        accent = Color(0xFFFF9DC0)
    ),
    BannerPreset(
        id = "preset:nether",
        label = "Nether",
        colors = listOf(Color(0xFF260808), Color(0xFF8C2B0B), Color(0xFF3D0B0B)),
        accent = Color(0xFFFF8A3D)
    )
)

/** Id del catálogo (`banner_cyber`…) a preset de banner. */
fun bannerPresetForCosmetic(itemId: String?): String? = when (itemId) {
    "banner_cyber" -> "preset:cyber-grid"
    "banner_aurora" -> "preset:aurora-neon"
    "banner_cerezo" -> "preset:cerezo"
    "banner_nether" -> "preset:nether"
    else -> null
}

fun bannerPresetFor(value: String?): BannerPreset? =
    value?.let { id -> BannerPresets.firstOrNull { it.id == id } }

/**
 * Pinta el banner: degradado del preset o la imagen remota. Sin banner deja un
 * fondo oscuro neutro para que el hueco no se vea roto.
 */
@Composable
fun UserBanner(
    value: String?,
    modifier: Modifier = Modifier,
    height: Dp = 64.dp
) {
    val preset = bannerPresetFor(value)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(ChipShape)
            .background(BedrockVoid.copy(alpha = 0.65f))
            .border(1.dp, BedrockBorderSoft.copy(alpha = 0.6f), ChipShape)
    ) {
        when {
            preset != null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(preset.colors))
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.10f), Color.Transparent)
                            )
                        )
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(1.dp, preset.accent.copy(alpha = 0.35f), ChipShape)
                )
            }

            !value.isNullOrBlank() && (value.startsWith("http") || value.startsWith("data:image")) -> {
                AsyncImage(
                    model = value,
                    contentDescription = "Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF14141C), Color(0xFF1E1E2A), Color(0xFF14141C))
                            )
                        )
                )
            }
        }
    }
}
