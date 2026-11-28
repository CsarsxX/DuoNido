package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CoupleEvent
import com.example.data.model.CoupleMood
import com.example.data.model.PetType
import com.example.data.model.SharedTask
import com.example.ui.components.CountdownBanner
import com.example.ui.components.LowPolyCard
import com.example.ui.components.PixelBadge
import com.example.ui.components.PixelPetCanvas
import com.example.ui.theme.PixelFontFamily
import com.example.ui.viewmodel.DuoDashboardState
import com.example.utils.ImageUtils
import com.example.widget.DuoPhotoWidgetUpdater

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    dashboard: DuoDashboardState,
    tasks: List<SharedTask>,
    events: List<CoupleEvent>,
    nowMillis: Long,
    onUpdateMood: (CoupleMood, String) -> Unit,
    onSendHugPing: () -> Unit,
    onSendWidgetPhoto: (Uri, String) -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val couple = dashboard.coupleRoom ?: return

    var showMoodDialog by remember { mutableStateOf(false) }
    var pendingWidgetUri by remember { mutableStateOf<Uri?>(null) }
    var widgetCaptionInput by remember { mutableStateOf("") }

    val widgetPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            widgetCaptionInput = ""
            pendingWidgetUri = uri
        }
    }

    val widgetBitmap = remember(couple.widgetPhotoBase64) {
        ImageUtils.decodeBase64ToImageBitmap(couple.widgetPhotoBase64)
    }

    val nextCountdown = remember(events, nowMillis) {
        events.firstOrNull { it.countdownEnabled && it.eventDateMillis >= nowMillis - 86_400_000L }
    }
    val pendingTasksCount = remember(tasks) { tasks.count { !it.completed } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Couple Code Banner (especially prominent while waiting for partner)
        if (dashboard.partnerUid == null) {
            item {
                LowPolyCard(accentColor = MaterialTheme.colorScheme.secondary) {
                    PixelBadge(
                        text = "INVITA A TU PAREJA",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Comparte este código secreto para unir vuestros celulares:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = couple.inviteCode,
                            fontFamily = PixelFontFamily,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Código DuoNido", couple.inviteCode))
                                    onShowMessage("Código copiado: ${couple.inviteCode}")
                                },
                                modifier = Modifier.testTag("copy_invite_code_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar código")
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "¡Únete a nuestro nido en DuoNido! Usa este código: ${couple.inviteCode}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Compartir código"))
                                },
                                modifier = Modifier.testTag("share_invite_code_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Compartir código")
                            }
                        }
                    }
                }
            }
        }

        // 2. Real-time Mood Sync Section
        item {
            LowPolyCard(accentColor = MaterialTheme.colorScheme.primary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Estados de Ánimo en Vivo",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    PixelBadge(
                        text = "SYNC",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MoodMiniPanel(
                        title = dashboard.myName,
                        mood = dashboard.myMood,
                        note = dashboard.myMoodNote.ifBlank { "Toca para cambiar" },
                        isInteractive = true,
                        onClick = { showMoodDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("my_mood_card")
                    )
                    MoodMiniPanel(
                        title = dashboard.partnerName,
                        mood = dashboard.partnerMood,
                        note = if (dashboard.partnerUid == null) "Esperando conexión" else dashboard.partnerMoodNote.ifBlank { "Sin nota aún" },
                        isInteractive = false,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showMoodDialog = true },
                        shape = CutCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_mood_button")
                    ) {
                        Text("Mi ánimo")
                    }
                    Button(
                        onClick = onSendHugPing,
                        shape = CutCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_hug_button")
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enviar abrazo")
                    }
                }
            }
        }

        // 3. Shared Home Screen Photo Widget Studio
        item {
            LowPolyCard(accentColor = MaterialTheme.colorScheme.secondary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Widget de Fotos en Pareja",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Envía una foto directo al widget de la pantalla de inicio de tu pareja.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_widget_frame),
                        contentDescription = null,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.45f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                        ) {
                            if (widgetBitmap != null) {
                                Image(
                                    bitmap = widgetBitmap,
                                    contentDescription = "Foto compartida en el widget",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_couple_lowpoly_hero),
                                    contentDescription = "Imagen inicial del widget",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (couple.widgetUpdatedByName.isNotBlank()) "💌 De ${couple.widgetUpdatedByName}" else "✨ Listo para estrenar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = couple.widgetCaption.ifBlank { "Sube una selfie o momento bonito para sorprenderle" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            widgetPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = CutCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("send_widget_photo_button")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enviar foto")
                    }

                    if (DuoPhotoWidgetUpdater.canPinWidget(context)) {
                        OutlinedButton(
                            onClick = {
                                val launched = DuoPhotoWidgetUpdater.requestPinWidget(context)
                                if (!launched) {
                                    onShowMessage("Puedes añadir el widget 'Foto en Pareja' desde tu pantalla de inicio.")
                                }
                            },
                            shape = CutCornerShape(10.dp),
                            modifier = Modifier.testTag("pin_widget_button")
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = "Fijar widget en inicio", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Fijar")
                        }
                    }
                }
            }
        }

        // 4. Special Date Countdown Highlight
        if (nextCountdown != null) {
            item {
                CountdownBanner(
                    event = nextCountdown,
                    nowMillis = nowMillis,
                    onClick = { onNavigateToTab(2) }
                )
            }
        }

        // 5. Quick Shortcuts: Shared Pet & Daily Tasks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LowPolyCard(
                    modifier = Modifier.weight(1f),
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateToTab(1) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PixelPetCanvas(
                            petType = PetType.fromRaw(couple.petType),
                            happiness = couple.petHappiness,
                            energy = couple.petEnergy,
                            isBurstingHearts = false,
                            sizeDp = 52.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = couple.petName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Niv. ${couple.petLevel} · ${couple.petHappiness}% feliz",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                LowPolyCard(
                    modifier = Modifier.weight(1f),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    onClick = { onNavigateToTab(2) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Tareas",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "$pendingTasksCount tareas",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Pendientes hoy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMoodDialog) {
        var pickedMood by remember { mutableStateOf(dashboard.myMood) }
        var noteText by remember { mutableStateOf(dashboard.myMoodNote) }

        AlertDialog(
            onDismissRequest = { showMoodDialog = false },
            title = { Text("¿Cómo te sientes ahora?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CoupleMood.entries.forEach { mood ->
                            FilterChip(
                                selected = pickedMood == mood,
                                onClick = { pickedMood = mood },
                                label = { Text("${mood.emoji} ${mood.labelEs}") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { if (it.length <= 120) noteText = it },
                        label = { Text("Nota rápida para tu pareja") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMood(pickedMood, noteText)
                        showMoodDialog = false
                    }
                ) {
                    Text("Sincronizar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMoodDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (pendingWidgetUri != null) {
        AlertDialog(
            onDismissRequest = { pendingWidgetUri = null },
            title = { Text("Mensaje para el widget") },
            text = {
                OutlinedTextField(
                    value = widgetCaptionInput,
                    onValueChange = { if (it.length <= 120) widgetCaptionInput = it },
                    label = { Text("Dedicatoria (opcional)") },
                    placeholder = { Text("Ej: ¡Pensando en ti! ❤️") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingWidgetUri?.let { uri ->
                            onSendWidgetPhoto(uri, widgetCaptionInput)
                        }
                        pendingWidgetUri = null
                    }
                ) {
                    Text("Enviar al widget")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingWidgetUri = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MoodMiniPanel(
    title: String,
    mood: CoupleMood,
    note: String,
    isInteractive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(mood.hexAccent)
    Column(
        modifier = modifier
            .clip(CutCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.2.dp, accent.copy(alpha = 0.45f), CutCornerShape(12.dp))
            .then(if (isInteractive) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = mood.emoji, fontSize = 26.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = mood.labelEs,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
