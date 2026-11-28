package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.NotificationPreferences
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "duonido_settings")

class UserPreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val NOTIF_CHAT = booleanPreferencesKey("notif_chat")
        val NOTIF_WIDGET = booleanPreferencesKey("notif_widget")
        val NOTIF_MOOD = booleanPreferencesKey("notif_mood")
        val NOTIF_PET = booleanPreferencesKey("notif_pet")
        val NOTIF_TASKS = booleanPreferencesKey("notif_tasks")
        val NOTIF_MEMORIES = booleanPreferencesKey("notif_memories")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val notificationPrefs: Flow<NotificationPreferences> = context.dataStore.data.map { prefs ->
        NotificationPreferences(
            chatEnabled = prefs[Keys.NOTIF_CHAT] ?: true,
            widgetEnabled = prefs[Keys.NOTIF_WIDGET] ?: true,
            moodEnabled = prefs[Keys.NOTIF_MOOD] ?: true,
            petEnabled = prefs[Keys.NOTIF_PET] ?: true,
            tasksEnabled = prefs[Keys.NOTIF_TASKS] ?: true,
            memoriesEnabled = prefs[Keys.NOTIF_MEMORIES] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateNotificationPrefs(update: (NotificationPreferences) -> NotificationPreferences) {
        context.dataStore.edit { prefs ->
            val current = NotificationPreferences(
                chatEnabled = prefs[Keys.NOTIF_CHAT] ?: true,
                widgetEnabled = prefs[Keys.NOTIF_WIDGET] ?: true,
                moodEnabled = prefs[Keys.NOTIF_MOOD] ?: true,
                petEnabled = prefs[Keys.NOTIF_PET] ?: true,
                tasksEnabled = prefs[Keys.NOTIF_TASKS] ?: true,
                memoriesEnabled = prefs[Keys.NOTIF_MEMORIES] ?: true
            )
            val next = update(current)
            prefs[Keys.NOTIF_CHAT] = next.chatEnabled
            prefs[Keys.NOTIF_WIDGET] = next.widgetEnabled
            prefs[Keys.NOTIF_MOOD] = next.moodEnabled
            prefs[Keys.NOTIF_PET] = next.petEnabled
            prefs[Keys.NOTIF_TASKS] = next.tasksEnabled
            prefs[Keys.NOTIF_MEMORIES] = next.memoriesEnabled
        }
    }
}
