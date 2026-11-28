package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CoupleMood
import com.example.data.model.DecryptedMemoryItem
import com.example.ui.components.LowPolyCard
import com.example.ui.components.PixelBadge
import com.example.utils.ImageUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MEMORY_REACTIONS = listOf("❤️", "🥰", "✨", "🔥", "🥹")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoriesScreen(
    memories: List<DecryptedMemoryItem>,
    currentUserId: String,
    onAddMemory: (Uri, String, String, String, CoupleMood, Boolean) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onDeleteMemory: (String) -> Unit
) {
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var inspectedMemory by remember { mutableStateOf<DecryptedMemoryItem?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pendingPhotoUri = uri
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(CutCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_memories_banner),
                        contentDescription = "Banner low-poly del álbum de recuerdos",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f))
                            .padding(16.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Column {
                            PixelBadge(
                                text = "ÁLBUM INTERACTIVO",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Nuestros Recuerdos (${memories.size})",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            if (memories.isEmpty()) {
                item {
                    LowPolyCard(accentColor = MaterialTheme.colorScheme.secondary) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Filled.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Vuestro álbum está listo", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Guarda fotos especiales, reacciona con emojis y cifra tus recuerdos más íntimos con E2EE.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(memories, key = { it.raw.id }) { mem ->
                    MemoryPolaroidCard(
                        memory = mem,
                        currentUserId = currentUserId,
                        onOpen = { inspectedMemory = mem },
                        onReact = { emoji -> onToggleReaction(mem.raw.id, emoji) },
                        onDelete = { onDeleteMemory(mem.raw.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            shape = CutCornerShape(14.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_memory_fab")
        ) {
            Icon(Icons.Filled.AddAPhoto, contentDescription = "Añadir recuerdo")
        }
    }

    if (pendingPhotoUri != null) {
        var title by remember { mutableStateOf("") }
        var caption by remember { mutableStateOf("") }
        var mood by remember { mutableStateOf(CoupleMood.ENAMORADO) }
        var encryptPrivately by remember { mutableStateOf(true) }
        val todayStr = remember {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Nuevo recuerdo compartido") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text("Título del momento") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 280) caption = it },
                        label = { Text("Historia o dedicatoria") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(CoupleMood.ENAMORADO, CoupleMood.FELIZ, CoupleMood.EMOCIONADO, CoupleMood.NOSTALGICO).forEach { m ->
                            FilterChip(
                                selected = mood == m,
                                onClick = { mood = m },
                                label = { Text("${m.emoji} ${m.labelEs}") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cifrar foto E2EE", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Solo vosotros dos podéis descifrarla", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = encryptPrivately, onCheckedChange = { encryptPrivately = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingPhotoUri
                        if (uri != null && title.isNotBlank()) {
                            onAddMemory(uri, title, caption, todayStr, mood, encryptPrivately)
                            pendingPhotoUri = null
                        }
                    }
                ) { Text("Guardar recuerdo") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Cancelar") }
            }
        )
    }

    if (inspectedMemory != null) {
        val mem = inspectedMemory!!
        val bitmap = remember(mem.decryptedPhotoBase64) {
            ImageUtils.decodeBase64ToImageBitmap(mem.decryptedPhotoBase64)
        }
        var flipped by remember { mutableStateOf(false) }

        Dialog(
            onDismissRequest = { inspectedMemory = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                shape = CutCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mem.raw.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { inspectedMemory = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cerrar vista")
                        }
                    }
                    Text(
                        text = "Toca la tarjeta para ver la nota detrás",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { flipped = !flipped },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!flipped && bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = mem.raw.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                val m = CoupleMood.fromRaw(mem.raw.moodTag)
                                Text(m.emoji, fontSize = 40.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = mem.raw.caption.ifBlank { "Sin dedicatoria adicional." },
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Por ${mem.raw.authorName} · ${mem.raw.memoryDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MEMORY_REACTIONS.forEach { emoji ->
                            val active = mem.raw.reactions[currentUserId] == emoji
                            FilterChip(
                                selected = active,
                                onClick = { onToggleReaction(mem.raw.id, emoji) },
                                label = { Text(emoji, fontSize = 18.sp) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryPolaroidCard(
    memory: DecryptedMemoryItem,
    currentUserId: String,
    onOpen: () -> Unit,
    onReact: (String) -> Unit,
    onDelete: () -> Unit
) {
    val bitmap = remember(memory.decryptedPhotoBase64) {
        ImageUtils.decodeBase64ToImageBitmap(memory.decryptedPhotoBase64)
    }
    val mood = CoupleMood.fromRaw(memory.raw.moodTag)

    LowPolyCard(
        accentColor = MaterialTheme.colorScheme.primary,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(mood.emoji, fontSize = 20.sp)
                Column {
                    Text(
                        text = memory.raw.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${memory.raw.authorName} · ${memory.raw.memoryDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (memory.raw.encrypted) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Recuerdo cifrado",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar recuerdo")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                memory.decryptionError -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Recuerdo cifrado con llave previa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                bitmap != null -> {
                    Image(
                        bitmap = bitmap,
                        contentDescription = memory.raw.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        if (memory.raw.caption.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = memory.raw.caption,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MEMORY_REACTIONS.forEach { emoji ->
                val count = memory.raw.reactions.values.count { it == emoji }
                val mine = memory.raw.reactions[currentUserId] == emoji
                FilterChip(
                    selected = mine,
                    onClick = { onReact(emoji) },
                    label = {
                        Text(if (count > 0) "$emoji $count" else emoji)
                    }
                )
            }
        }
    }
}
