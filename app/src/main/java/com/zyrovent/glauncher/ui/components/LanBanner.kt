package com.zyrovent.glauncher.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zyrovent.glauncher.launch.LanHostInfo
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockTextDim

/**
 * Aviso flotante estilo iPhone que cae desde arriba cuando Minecraft abre un
 * mundo en LAN. Antes se abría el panel entero encima del juego (te tapaba la
 * partida); ahora es una tarjeta que se va sola a los 8 segundos y, si la
 * tocas, abre el panel para invitar a tus amigos.
 */
@Composable
fun LanBanner(
    info: LanHostInfo,
    visible: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(animationSpec = tween(320)) { -it } + fadeIn(tween(220)),
        exit = slideOutVertically(animationSpec = tween(240)) { -it } + fadeOut(tween(180)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 430.dp)
                .shadow(18.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xF217171A))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(22.dp))
                .clickable(onClick = onOpen)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Icono redondeado tipo app de iOS.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BedrockGreen.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(art = IconWorld, size = 20.dp, tint = BedrockGreen)
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Partida en LAN",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "AHORA",
                        color = BedrockTextDim,
                        fontSize = 9.sp
                    )
                }
                Text(
                    text = "${info.ip}:${info.port} · toca para invitar a tus amigos",
                    color = Color(0xFFB9BCC4),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            // Cerrar: círculo tenue, como en el aviso de iOS.
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                PixelIcon(art = IconClose, size = 11.dp, tint = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}
