package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoupleRoom
import com.example.data.model.PetCareAction
import com.example.data.model.PetType
import com.example.ui.components.LowPolyCard
import com.example.ui.components.PixelBadge
import com.example.ui.components.PixelPetCanvas
import kotlinx.coroutines.delay

@Composable
fun PetScreen(
    couple: CoupleRoom,
    onCareAction: (PetCareAction) -> Unit,
    onCustomizePet: (String, PetType) -> Unit
) {
    val petType = PetType.fromRaw(couple.petType)
    var burstHearts by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    LaunchedEffect(burstHearts) {
        if (burstHearts) {
            delay(1400)
            burstHearts = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LowPolyCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        PixelBadge(
                            text = "NIVEL ${couple.petLevel} · ${couple.petXp}/${couple.petLevel * 100} XP",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = couple.petName,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${petType.emoji} ${petType.labelEs}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("customize_pet_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Personalizar mascota")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .clickable {
                            burstHearts = true
                            onCareAction(PetCareAction.PET)
                        }
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        PixelPetCanvas(
                            petType = petType,
                            happiness = couple.petHappiness,
                            energy = couple.petEnergy,
                            isBurstingHearts = burstHearts,
                            sizeDp = 168.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Toca a ${couple.petName} para darle mimos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (couple.lastPetActionText.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "🐾 Último cuidado: ${couple.lastPetActionText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        item {
            LowPolyCard(accentColor = MaterialTheme.colorScheme.secondary) {
                Text(
                    text = "Estado Compartido",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                PetStatRow("🍓 Hambre", couple.petHunger, MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(10.dp))
                PetStatRow("💖 Felicidad", couple.petHappiness, MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(10.dp))
                PetStatRow("⚡ Energía", couple.petEnergy, MaterialTheme.colorScheme.tertiary)
            }
        }

        item {
            LowPolyCard(accentColor = MaterialTheme.colorScheme.tertiary) {
                Text(
                    text = "Cuidar juntos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Cada acción suma XP y sincroniza el progreso entre ambos teléfonos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PetActionButton(
                        action = PetCareAction.FEED,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = { onCareAction(PetCareAction.FEED) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pet_feed_button")
                    )
                    PetActionButton(
                        action = PetCareAction.PET,
                        color = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            burstHearts = true
                            onCareAction(PetCareAction.PET)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pet_cuddle_button")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PetActionButton(
                        action = PetCareAction.PLAY,
                        color = MaterialTheme.colorScheme.tertiary,
                        onClick = { onCareAction(PetCareAction.PLAY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pet_play_button")
                    )
                    PetActionButton(
                        action = PetCareAction.SLEEP,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onCareAction(PetCareAction.SLEEP) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pet_sleep_button")
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(couple.petName) }
        var pickedType by remember { mutableStateOf(petType) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Personalizar mascotita") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 24) nameInput = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PetType.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { t ->
                                    FilterChip(
                                        selected = pickedType == t,
                                        onClick = { pickedType = t },
                                        label = { Text("${t.emoji} ${t.labelEs}") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank()) {
                            onCustomizePet(nameInput, pickedType)
                            showEditDialog = false
                        }
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun PetStatRow(label: String, value: Int, color: Color) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(text = "$value%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun PetActionButton(
    action: PetCareAction,
    color: Color,
    contentColor: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = CutCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = contentColor),
        modifier = modifier.height(50.dp)
    ) {
        Text(text = action.emoji, fontSize = 18.sp)
        Spacer(Modifier.width(6.dp))
        Text(text = action.labelEs, fontWeight = FontWeight.Bold)
    }
}
