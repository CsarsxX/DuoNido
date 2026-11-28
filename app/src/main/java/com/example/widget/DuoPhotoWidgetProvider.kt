package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

class DuoPhotoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        DuoPhotoWidgetUpdater.updateWidgets(context, appWidgetManager, appWidgetIds)
    }
}

object DuoPhotoWidgetUpdater {
    private const val PREFS_NAME = "duonido_widget_cache"
    private const val KEY_PHOTO_B64 = "widget_photo_b64"
    private const val KEY_CAPTION = "widget_caption"
    private const val KEY_SENDER = "widget_sender"

    fun saveAndRefresh(
        context: Context,
        photoBase64: String,
        caption: String,
        senderName: String
    ) {
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PHOTO_B64, photoBase64)
            .putString(KEY_CAPTION, caption)
            .putString(KEY_SENDER, senderName)
            .apply()

        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, DuoPhotoWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            updateWidgets(appContext, manager, ids)
        }
    }

    fun updateWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val photoB64 = prefs.getString(KEY_PHOTO_B64, "") ?: ""
        val caption = prefs.getString(KEY_CAPTION, "") ?: ""
        val sender = prefs.getString(KEY_SENDER, "") ?: ""

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            2001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_duo_photo)
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            if (sender.isNotBlank()) {
                views.setTextViewText(R.id.widget_sender, "💌 De $sender · DuoNido")
            } else {
                views.setTextViewText(R.id.widget_sender, "DuoNido · Foto en vivo")
            }

            views.setTextViewText(
                R.id.widget_caption,
                caption.ifBlank { "Envía una foto desde la app para sorprender a tu pareja" }
            )

            if (photoB64.isNotBlank()) {
                try {
                    val bytes = Base64.decode(photoB64, Base64.NO_WRAP)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) {
                        views.setImageViewBitmap(R.id.widget_photo, bitmap)
                    } else {
                        views.setImageViewResource(R.id.widget_photo, R.drawable.img_couple_lowpoly_hero)
                    }
                } catch (_: Exception) {
                    views.setImageViewResource(R.id.widget_photo, R.drawable.img_couple_lowpoly_hero)
                }
            } else {
                views.setImageViewResource(R.id.widget_photo, R.drawable.img_couple_lowpoly_hero)
            }

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    fun canPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context)
        return manager.isRequestPinAppWidgetSupported
    }

    fun requestPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, DuoPhotoWidgetProvider::class.java)
        return manager.requestPinAppWidget(provider, null, null)
    }
}
