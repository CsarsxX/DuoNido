package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

enum class DuoChannel(
    val channelId: String,
    val titleEs: String,
    val descriptionEs: String,
    val notifIdBase: Int
) {
    CHAT("duonido_chat", "Chat Cifrado E2EE", "Mensajes y fotos cifradas de tu pareja", 1001),
    WIDGET("duonido_widget", "Widget de Fotos", "Cuando tu pareja actualiza la foto de inicio", 1002),
    MOOD("duonido_mood", "Estados de Ánimo y Abrazos", "Cambios de ánimo y abrazos en tiempo real", 1003),
    PET("duonido_pet", "Mascota Compartida", "Cuidados y mimos a vuestra mascotita", 1004),
    TASKS_CALENDAR("duonido_agenda", "Tareas y Fechas Especiales", "Tareas completadas y eventos del calendario", 1005),
    MEMORIES("duonido_memories", "Álbum de Recuerdos", "Nuevos recuerdos y reacciones en el álbum", 1006)
}

class DuoNotificationHelper(private val context: Context) {

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            DuoChannel.entries.forEach { ch ->
                val channel = NotificationChannel(
                    ch.channelId,
                    ch.titleEs,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = ch.descriptionEs
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendNotification(
        channel: DuoChannel,
        title: String,
        body: String,
        targetTab: Int = 0
    ) {
        if (!hasNotificationPermission()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("target_tab", targetTab)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            channel.notifIdBase,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channel.channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(
                channel.notifIdBase + (System.currentTimeMillis() % 100).toInt(),
                builder.build()
            )
        } catch (_: SecurityException) {
            // Permission may have been revoked in settings
        }
    }
}
