package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationPreferences
import com.example.data.model.ThemeMode
import com.example.notifications.DuoChannel
import com.example.notifications.DuoNotificationHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    inviteCode: String,
    safetyFingerprint: String,
    themeMode: ThemeMode,
    notifPrefs: NotificationPreferences,
    onDismiss: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onUpdateNotifPrefs: ((NotificationPreferences) -> NotificationPreferences) -> Unit,
    onTestNotification: (DuoChannel) -> Unit,
    onLeaveCouple: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val notifHelper = remember(context) { DuoNotificationHelper(context) }
    var hasNotifPerm by remember { mutableStateOf(notifHelper.hasNotificationPermission()) }
    var confirmLeave by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) onTestNotification(DuoChannel.MOOD)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Ajustes del Nido", style = MaterialTheme.typography.headlineMedium)

            // Dark Mode Configurator
            Text("Apariencia / Modo Oscuro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                        modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.labelEs, maxLines = 1)
                    }
                }
            }

            HorizontalDivider()

            // Custom Notifications per interaction
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notificaciones Personalizadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Elige qué interacciones te avisan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        shape = CutCornerShape(8.dp)
                    ) {
                        Text("Activar")
                    }
                } else {
                    TextButton(
                        onClick = { onTestNotification(DuoChannel.MOOD) },
                        modifier = Modifier.testTag("test_notification_button")
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Probar")
                    }
                }
            }

            NotifSwitchRow("💬 Chat cifrado E2EE", notifPrefs.chatEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(chatEnabled = checked) }
            }
            NotifSwitchRow("📸 Fotos en el Widget", notifPrefs.widgetEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(widgetEnabled = checked) }
            }
            NotifSwitchRow("🫂 Estados de ánimo y abrazos", notifPrefs.moodEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(moodEnabled = checked) }
            }
            NotifSwitchRow("🐾 Cuidados de la mascota", notifPrefs.petEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(petEnabled = checked) }
            }
            NotifSwitchRow("📅 Tareas y fechas especiales", notifPrefs.tasksEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(tasksEnabled = checked) }
            }
            NotifSwitchRow("🖼️ Álbum de recuerdos", notifPrefs.memoriesEnabled) { checked ->
                onUpdateNotifPrefs { it.copy(memoriesEnabled = checked) }
            }

            HorizontalDivider()

            Text("Código de pareja: $inviteCode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("Huella E2EE: $safetyFingerprint", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { confirmLeave = true },
                    shape = CutCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Salir del nido")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    shape = CutCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Cerrar sesión")
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("¿Salir de este nido?") },
            text = { Text("Podrás crear un nido nuevo o unirte con otro código después.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLeave = false
                        onDismiss()
                        onLeaveCouple()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun NotifSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
