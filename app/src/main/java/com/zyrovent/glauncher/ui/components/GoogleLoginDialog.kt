package com.zyrovent.glauncher.ui.components

import android.accounts.AccountManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zyrovent.glauncher.ui.theme.BedrockGreen
import com.zyrovent.glauncher.ui.theme.BedrockPanel
import com.zyrovent.glauncher.ui.theme.BedrockText
import com.zyrovent.glauncher.ui.theme.BedrockTextDim
import com.zyrovent.glauncher.ui.theme.Gold

/**
 * Modal para iniciar sesión con Google antes de escuchar música.
 *
 * Muestra las cuentas de Google que ya están en el teléfono para ahorrar
 * tiempo. Si no hay cuentas, o si se elige «Usar otra cuenta», se abre la
 * página de Google con el correo ya puesto.
 */
@Composable
fun GoogleLoginDialog(
    onDismiss: () -> Unit,
    onContinuar: (String?) -> Unit
) {
    val contexto = LocalContext.current
    val cuentas = remember {
        runCatching {
            AccountManager.get(contexto)
                .getAccountsByType("com.google")
                .map { it.name }
                .distinct()
        }.getOrDefault(emptyList())
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(BedrockPanel)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "G",
                        color = Color(0xFF4285F4),
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    PixelText(
                        text = "Iniciar sesión con Google",
                        color = BedrockText,
                        style = MaterialTheme.typography.titleMedium
                    )
                    PixelText(
                        text = "para escuchar música",
                        color = BedrockTextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            PixelText(
                text = "YouTube pide una cuenta para reproducir sin cortes. " +
                    "Elige tu cuenta de Google y entra en segundos.",
                color = BedrockTextDim,
                style = MaterialTheme.typography.bodySmall
            )

            if (cuentas.isNotEmpty()) {
                PixelText(
                    text = "Cuentas en este teléfono",
                    color = Gold,
                    style = MaterialTheme.typography.labelMedium
                )
                cuentas.forEach { cuenta ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { onContinuar(cuenta) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(BedrockGreen.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cuenta.take(1).uppercase(),
                                color = BedrockGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            PixelText(
                                text = cuenta,
                                color = BedrockText,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                            PixelText(
                                text = "Cuenta de Google",
                                color = BedrockTextDim,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        PixelText(
                            text = "Entrar",
                            color = BedrockGreen,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                PixelText(
                    text = "Usar otra cuenta",
                    color = BedrockGreen,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onContinuar(null) }
                        .padding(vertical = 8.dp),
                    textAlign = TextAlign.Center
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable { onContinuar(null) }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "G",
                        color = Color(0xFF4285F4),
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Iniciar sesión con Google",
                        color = Color(0xFF1F1F1F),
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                }
            }

            PixelText(
                text = "Próximamente funcionará sin iniciar sesión.",
                color = BedrockTextDim,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            PixelText(
                text = "Ahora no",
                color = BedrockTextDim,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 8.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}
