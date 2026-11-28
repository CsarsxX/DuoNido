package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PetType
import com.example.ui.components.LowPolyBackground
import com.example.ui.components.LowPolyCard
import com.example.ui.components.PixelBadge
import com.example.ui.components.PixelPetCanvas

@Composable
fun PairingScreen(
    initialName: String,
    isBusy: Boolean,
    onCreateCouple: (displayName: String, petName: String, petType: PetType) -> Unit,
    onJoinCouple: (code: String, displayName: String) -> Unit,
    onSignOut: () -> Unit
) {
    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Create, 1 = Join
    var displayName by remember(initialName) { mutableStateOf(initialName) }
    var petName by remember { mutableStateOf("Mochi") }
    var selectedPetType by remember { mutableStateOf(PetType.FOX) }
    var inviteCodeInput by remember { mutableStateOf("") }

    LowPolyBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 540.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelBadge(
                        text = "CONEXIÓN DE PAREJA",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("pairing_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Cerrar sesión"
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Prepara vuestro Nido",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Crea un espacio privado para 2 personas o únete con el código secreto de tu pareja.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = modeIndex == 0,
                        onClick = { modeIndex = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("tab_create_couple")
                    ) {
                        Text("Crear nido")
                    }
                    SegmentedButton(
                        selected = modeIndex == 1,
                        onClick = { modeIndex = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("tab_join_couple")
                    ) {
                        Text("Tengo código")
                    }
                }

                Spacer(Modifier.height(18.dp))

                LowPolyCard(accentColor = MaterialTheme.colorScheme.primary) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 40) displayName = it },
                        label = { Text("Tu apodo o nombre") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pairing_name_input")
                    )

                    Spacer(Modifier.height(14.dp))

                    if (modeIndex == 0) {
                        Text(
                            text = "Elige vuestra mascotita inicial",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            PixelPetCanvas(
                                petType = selectedPetType,
                                happiness = 90,
                                energy = 90,
                                isBurstingHearts = true,
                                sizeDp = 120.dp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PetType.entries.take(2).forEach { type ->
                                FilterChip(
                                    selected = selectedPetType == type,
                                    onClick = { selectedPetType = type },
                                    label = { Text("${type.emoji} ${type.labelEs}") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PetType.entries.drop(2).forEach { type ->
                                FilterChip(
                                    selected = selectedPetType == type,
                                    onClick = { selectedPetType = type },
                                    label = { Text("${type.emoji} ${type.labelEs}") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = petName,
                            onValueChange = { if (it.length <= 24) petName = it },
                            label = { Text("Nombre de la mascota") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pairing_pet_name_input")
                        )

                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { onCreateCouple(displayName, petName, selectedPetType) },
                            enabled = !isBusy && displayName.isNotBlank(),
                            shape = CutCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_couple_button")
                        ) {
                            Icon(Icons.Filled.AddCircleOutline, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Crear nido y generar código", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = "Código de invitación (6 caracteres)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = inviteCodeInput,
                            onValueChange = { raw ->
                                val filtered = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                                inviteCodeInput = filtered
                            },
                            label = { Text("Ej: DUO77K") },
                            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_code_input")
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { onJoinCouple(inviteCodeInput, displayName) },
                            enabled = !isBusy && inviteCodeInput.length == 6 && displayName.isNotBlank(),
                            shape = CutCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("join_couple_button")
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = null)
                            Spacer(Modifier.padding(4.dp))
                            Text("Unirme a mi pareja", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
