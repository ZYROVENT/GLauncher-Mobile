package com.zyrovent.glauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zyrovent.glauncher.data.Macro
import com.zyrovent.glauncher.data.MacroStep
import com.zyrovent.glauncher.data.VirtualButton
import com.zyrovent.glauncher.launch.MacroRunner

/**
 * Editor de macros.
 *
 * Una macro es una lista de pasos: teclas normales, teclas mantenidas (minar,
 * caminar, agacharse), clics del ratón, giros de rueda y esperas. Se puede
 * reordenar y borrar cada paso, y probar la macro en el momento.
 */
@Composable
fun MacroEditor(
    inicial: Macro,
    onSave: (Macro) -> Unit,
    onClose: () -> Unit
) {
    var nombre by remember(inicial.id) { mutableStateOf(inicial.nombre) }
    val pasos = remember(inicial.id) { mutableStateListOf<MacroStep>().apply { addAll(inicial.pasos) } }
    // Panel abierto para elegir la tecla: null = cerrado.
    var eligiendoTecla by remember { mutableStateOf<String?>(null) }
    var esperaMs by remember { mutableStateOf(300f) }
    var pulsado by remember { mutableStateOf<String?>(null) }

    val colorFondo = Color(0xFF14131A)
    val colorPanel = Color(0xFF1E1C26)
    val colorTexto = Color(0xFFEDE7FF)
    val colorSuave = Color(0xFF9E97B8)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.95f)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colorFondo)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "MACRO",
                    color = colorTexto,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp
                )
                Text(
                    "✕",
                    color = colorSuave,
                    fontSize = 18.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onClose() }
                        .padding(horizontal = 8.dp)
                )
            }

            TextField(
                value = nombre,
                onValueChange = { nombre = it },
                singleLine = true,
                placeholder = { Text("Nombre de la macro", color = colorSuave) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colorPanel,
                    unfocusedContainerColor = colorPanel,
                    focusedTextColor = colorTexto,
                    unfocusedTextColor = colorTexto,
                    cursorColor = colorTexto,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // ---- Pasos ----
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(pasos.size) { indice ->
                    val paso = pasos[indice]
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorPanel)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${indice + 1}",
                            color = colorSuave,
                            fontSize = 12.sp,
                            modifier = Modifier.widthIn(min = 16.dp)
                        )
                        Text(
                            paso.descripcion,
                            color = colorTexto,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "▲",
                            color = colorSuave,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable(enabled = indice > 0) {
                                    val anterior = pasos[indice - 1]
                                    pasos[indice - 1] = paso
                                    pasos[indice] = anterior
                                }
                                .padding(4.dp)
                        )
                        Text(
                            "✕",
                            color = Color(0xFFFF8A80),
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable { pasos.removeAt(indice) }
                                .padding(4.dp)
                        )
                    }
                }
            }

            // ---- Añadir pasos ----
            Text("AÑADIR PASO", color = colorSuave, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                McButton("+ TECLA", onClick = { eligiendoTecla = MacroStep.TIPO_TECLA }, height = 32.dp)
                McButton("+ MANTENER", onClick = { eligiendoTecla = MacroStep.TIPO_MANTENER }, height = 32.dp)
                McButton("+ ESPERA", onClick = {
                    pasos.add(MacroStep(MacroStep.TIPO_ESPERA, 0, esperaMs.toInt()))
                }, height = 32.dp)
            }

            // El clic elige botón y la rueda el sentido con un toque rápido.
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VirtualButton.MOUSE_CHOICES.forEach { (etiqueta, codigo) ->
                    if (codigo < VirtualButton.MOUSE_SCROLL_UP) {
                        McButton(etiqueta, onClick = {
                            pasos.add(MacroStep(MacroStep.TIPO_RATON, codigo, 120))
                        }, height = 28.dp, tone = McButtonTone.Ghost)
                    } else {
                        val sentido = if (codigo == VirtualButton.MOUSE_SCROLL_UP) 1 else -1
                        McButton(etiqueta, onClick = {
                            pasos.add(MacroStep(MacroStep.TIPO_RUEDA, sentido, 120))
                        }, height = 28.dp, tone = McButtonTone.Ghost)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ESPERA", color = colorSuave, fontSize = 11.sp)
                Slider(
                    value = esperaMs,
                    onValueChange = { esperaMs = it },
                    valueRange = 50f..3000f,
                    colors = SliderDefaults.colors(
                        thumbColor = colorTexto,
                        activeTrackColor = colorTexto,
                        inactiveTrackColor = colorPanel
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text("${esperaMs.toInt()} ms", color = colorTexto, fontSize = 11.sp)
            }

            // ---- Selector de tecla ----
            eligiendoTecla?.let { tipo ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colorPanel)
                        .padding(8.dp)
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            "ELIGE TECLA",
                            color = colorSuave,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        VirtualButton.KEY_CHOICES.chunked(4).forEach { fila ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                fila.forEach { (etiqueta, codigo) ->
                                    Box(Modifier.weight(1f).padding(vertical = 3.dp)) {
                                        McButton(
                                            etiqueta,
                                            onClick = {
                                                pasos.add(MacroStep(tipo, codigo, 120))
                                                eligiendoTecla = null
                                            },
                                            height = 30.dp,
                                            tone = McButtonTone.Ghost,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                        McButton(
                            "CANCELAR",
                            onClick = { eligiendoTecla = null },
                            height = 30.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ---- Acciones ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                McButton(
                    "PROBAR",
                    onClick = {
                        pulsado = "Ejecutando ${pasos.size} pasos…"
                        MacroRunner.ejecutar(Macro(inicial.id, nombre, pasos.toList()))
                    },
                    tone = McButtonTone.Ghost,
                    modifier = Modifier.weight(1f)
                )
                McButton(
                    "GUARDAR",
                    onClick = {
                        onSave(Macro(inicial.id, nombre.ifBlank { "Macro" }, pasos.toList()))
                        onClose()
                    },
                    tone = McButtonTone.Success,
                    modifier = Modifier.weight(1f)
                )
            }
            pulsado?.let {
                Text(it, color = colorSuave, fontSize = 11.sp)
            }
        }
    }
}
