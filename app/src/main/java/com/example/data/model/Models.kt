package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val labelEs: String) {
    SYSTEM("Automático"),
    LIGHT("Día claro"),
    DARK("Noche oscura")
}

enum class CoupleMood(val labelEs: String, val emoji: String, val hexAccent: Long) {
    FELIZ("Feliz", "😊", 0xFFFFB703),
    ENAMORADO("Enamorad@", "🥰", 0xFFFF5D73),
    RELAJADO("Relajad@", "🌿", 0xFF2EC4B6),
    EMOCIONADO("Emocionad@", "✨", 0xFF7B61FF),
    CANSADO("Cansad@", "😴", 0xFF64748B),
    ESTRESADO("Estresad@", "🌧️", 0xFF3B82F6),
    NOSTALGICO("Extrañándote", "🥺", 0xFFEC4899),
    TRAVIESO("Travies@", "😜", 0xFFF97316);

    companion object {
        fun fromRaw(raw: String?): CoupleMood =
            entries.firstOrNull { it.name == raw } ?: FELIZ
    }
}

enum class PetType(val labelEs: String, val emoji: String) {
    FOX("Zorro Origami", "🦊"),
    CAT("Gatito Pixel", "🐱"),
    AXOLOTL("Ajolote Mágico", "🩷"),
    DRAGON("Dragón Bebé", "🐉");

    companion object {
        fun fromRaw(raw: String?): PetType =
            entries.firstOrNull { it.name == raw } ?: FOX
    }
}

enum class PetCareAction(val labelEs: String, val emoji: String) {
    FEED("Alimentar", "🍓"),
    PET("Acariciar", "💖"),
    PLAY("Jugar", "🎲"),
    SLEEP("Descansar", "🌙")
}

enum class TaskCategory(val labelEs: String, val emoji: String) {
    HOGAR("Hogar", "🏡"),
    CITA("Cita", "🕯️"),
    COMPRAS("Compras", "🛍️"),
    AMOR("Detalle", "💌"),
    SALUD("Bienestar", "🌱");

    companion object {
        fun fromRaw(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: HOGAR
    }
}

enum class EventCategory(val labelEs: String, val emoji: String) {
    CITA("Cita", "🥂"),
    ANIVERSARIO("Aniversario", "💍"),
    VIAJE("Viaje", "✈️"),
    PLAN("Plan", "🎯"),
    ESPECIAL("Día especial", "🎉");

    companion object {
        fun fromRaw(raw: String?): EventCategory =
            entries.firstOrNull { it.name == raw } ?: ESPECIAL
    }
}

enum class KeyMode {
    NONE,
    SOLO,
    DUO;

    companion object {
        fun fromRaw(raw: String?): KeyMode =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class ChatMessageType {
    TEXT,
    PHOTO,
    PING;

    companion object {
        fun fromRaw(raw: String?): ChatMessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarEmoji: String = "🦊",
    val coupleId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoupleRoom(
    @DocumentId val id: String = "",
    val creatorUid: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberMoods: Map<String, String> = emptyMap(),
    val memberMoodNotes: Map<String, String> = emptyMap(),
    val memberPublicKeys: Map<String, String> = emptyMap(),
    val lastHugFromUid: String = "",
    val lastHugFromName: String = "",
    val lastHugNonce: Long = 0L,
    val petName: String = "Mochi",
    val petType: String = PetType.FOX.name,
    val petHunger: Int = 80,
    val petHappiness: Int = 85,
    val petEnergy: Int = 90,
    val petXp: Int = 0,
    val petLevel: Int = 1,
    val lastPetActionBy: String = "",
    val lastPetActionText: String = "",
    val widgetPhotoBase64: String = "",
    val widgetCaption: String = "",
    val widgetUpdatedByUid: String = "",
    val widgetUpdatedByName: String = "",
    val widgetUpdatedNonce: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedTask(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val title: String = "",
    val category: String = TaskCategory.HOGAR.name,
    val assignedToUid: String = "",
    val dueDate: String = "",
    val completed: Boolean = false,
    val completedByUid: String = "",
    val points: Int = 10,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoupleEvent(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val title: String = "",
    val description: String = "",
    val eventDateMillis: Long = 0L,
    val eventDateKey: String = "",
    val category: String = EventCategory.ESPECIAL.name,
    val countdownEnabled: Boolean = true,
    val repeatYearly: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val createdByUid: String = "",
    val authorName: String = "",
    val title: String = "",
    val caption: String = "",
    val memoryDate: String = "",
    val photoBase64: String = "",
    val encrypted: Boolean = false,
    val ivB64: String = "",
    val keyMode: String = KeyMode.NONE.name,
    val moodTag: String = CoupleMood.ENAMORADO.name,
    val reactions: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DecryptedMemoryItem(
    val raw: MemoryItem,
    val decryptedPhotoBase64: String?,
    val decryptionError: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class EncryptedChatMessage(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val messageType: String = ChatMessageType.TEXT.name,
    val ciphertextB64: String = "",
    val ivB64: String = "",
    val keyMode: String = KeyMode.DUO.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DecryptedChatMessage(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val messageType: ChatMessageType,
    val text: String,
    val photoBase64: String?,
    val keyMode: KeyMode,
    val createdAt: Timestamp?,
    val decryptionFailed: Boolean = false
)

data class NotificationPreferences(
    val chatEnabled: Boolean = true,
    val widgetEnabled: Boolean = true,
    val moodEnabled: Boolean = true,
    val petEnabled: Boolean = true,
    val tasksEnabled: Boolean = true,
    val memoriesEnabled: Boolean = true
)
