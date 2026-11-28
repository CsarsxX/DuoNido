package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CoupleRepository
import com.example.data.model.ChatMessageType
import com.example.data.model.CoupleEvent
import com.example.data.model.CoupleMood
import com.example.data.model.CoupleRoom
import com.example.data.model.DecryptedChatMessage
import com.example.data.model.DecryptedMemoryItem
import com.example.data.model.EncryptedChatMessage
import com.example.data.model.EventCategory
import com.example.data.model.KeyMode
import com.example.data.model.MemoryItem
import com.example.data.model.NotificationPreferences
import com.example.data.model.PetCareAction
import com.example.data.model.PetType
import com.example.data.model.SharedTask
import com.example.data.model.TaskCategory
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.prefs.UserPreferencesManager
import com.example.notifications.DuoChannel
import com.example.notifications.DuoNotificationHelper
import com.example.security.E2eeCryptoManager
import com.example.utils.ImageUtils
import com.example.widget.DuoPhotoWidgetUpdater
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.crypto.SecretKey

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DuoDashboardState(
    val userProfile: UserProfile? = null,
    val coupleRoom: CoupleRoom? = null,
    val partnerUid: String? = null,
    val partnerName: String = "Esperando pareja",
    val partnerMood: CoupleMood = CoupleMood.FELIZ,
    val partnerMoodNote: String = "",
    val myName: String = "Tú",
    val myMood: CoupleMood = CoupleMood.FELIZ,
    val myMoodNote: String = "",
    val isE2eeReadyWithPartner: Boolean = false,
    val safetyFingerprint: String = "PENDIENTE"
)

@OptIn(ExperimentalCoroutinesApi::class)
class DuoViewModel(
    private val repository: CoupleRepository,
    private val prefsManager: UserPreferencesManager,
    private val cryptoManager: E2eeCryptoManager,
    private val notificationHelper: DuoNotificationHelper,
    private val appContext: Context,
    val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    // Live ticker for special date countdowns (updates every 30 seconds)
    val nowMillisFlow: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), System.currentTimeMillis())

    val themeMode: StateFlow<ThemeMode> = prefsManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.SYSTEM)

    val notificationPrefs: StateFlow<NotificationPreferences> = prefsManager.notificationPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationPreferences())

    private val myPublicKeyB64: String = cryptoManager.getPublicKeyB64(currentUserId)

    // Tracking state for partner notifications (skip initial snapshot load)
    private var coupleInitialized = false
    private var lastSeenPartnerMood: String? = null
    private var lastSeenHugNonce: Long = -1L
    private var lastSeenWidgetNonce: Long = -1L
    private var lastSeenPetAction: String = ""
    private var lastSyncedMemberCount: Int = 0
    private var tasksInitialized = false
    private var knownTaskIds = setOf<String>()
    private var eventsInitialized = false
    private var knownEventIds = setOf<String>()
    private var memoriesInitialized = false
    private var knownMemoryIds = setOf<String>()
    private var messagesInitialized = false
    private var knownMessageIds = setOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultDisplayName)
        }
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("No se pudo cargar tu perfil")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val activeCoupleFlow: Flow<CoupleRoom?> = userProfileState
        .flatMapLatest { state ->
            val coupleId = (state as? UiState.Success)?.data?.coupleId.orEmpty()
            if (coupleId.isBlank()) {
                coupleInitialized = false
                tasksInitialized = false
                eventsInitialized = false
                memoriesInitialized = false
                messagesInitialized = false
                flowOf(null)
            } else {
                repository.observeCouple(coupleId, currentUserId)
            }
        }

    val dashboardState: StateFlow<UiState<DuoDashboardState>> = combine(
        userProfileState,
        activeCoupleFlow
    ) { profileUi, couple ->
        when (profileUi) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(profileUi.message)
            is UiState.Success -> {
                val profile = profileUi.data
                if (couple == null) {
                    UiState.Success(
                        DuoDashboardState(
                            userProfile = profile,
                            coupleRoom = null,
                            myName = profile?.displayName ?: "Tú"
                        )
                    )
                } else {
                    handleCoupleSideEffects(couple)
                    val partnerUid = couple.memberUids.firstOrNull { it != currentUserId }
                    val partnerPub = partnerUid?.let { couple.memberPublicKeys[it] }
                    val myName = couple.memberNames[currentUserId] ?: profile?.displayName ?: "Tú"
                    val partnerName = partnerUid?.let { couple.memberNames[it] } ?: "Esperando pareja"
                    val myMood = CoupleMood.fromRaw(couple.memberMoods[currentUserId])
                    val partnerMood = CoupleMood.fromRaw(partnerUid?.let { couple.memberMoods[it] })
                    val myNote = couple.memberMoodNotes[currentUserId].orEmpty()
                    val partnerNote = partnerUid?.let { couple.memberMoodNotes[it] }.orEmpty()
                    val e2eeReady = partnerUid != null && !partnerPub.isNullOrBlank()
                    val fingerprint = cryptoManager.computeSafetyFingerprint(myPublicKeyB64, partnerPub)

                    UiState.Success(
                        DuoDashboardState(
                            userProfile = profile,
                            coupleRoom = couple,
                            partnerUid = partnerUid,
                            partnerName = partnerName,
                            partnerMood = partnerMood,
                            partnerMoodNote = partnerNote,
                            myName = myName,
                            myMood = myMood,
                            myMoodNote = myNote,
                            isE2eeReadyWithPartner = e2eeReady,
                            safetyFingerprint = fingerprint
                        )
                    )
                }
            }
        }
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(UiState.Error(firestoreError?.message ?: error.message ?: "Error sincronizando pareja"))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tasksState: StateFlow<UiState<List<SharedTask>>> = activeCoupleFlow
        .flatMapLatest { couple ->
            if (couple == null) flowOf(emptyList())
            else repository.observeTasks(couple.id, currentUserId).map { list ->
                if (!tasksInitialized) {
                    tasksInitialized = true
                    knownTaskIds = list.map { it.id }.toSet()
                } else {
                    val newPartnerTasks = list.filter { it.id !in knownTaskIds && it.createdByUid != currentUserId }
                    if (newPartnerTasks.isNotEmpty() && notificationPrefs.value.tasksEnabled) {
                        notificationHelper.sendNotification(
                            DuoChannel.TASKS_CALENDAR,
                            "Nueva tarea compartida",
                            "${newPartnerTasks.first().title} (${TaskCategory.fromRaw(newPartnerTasks.first().category).emoji})",
                            targetTab = 2
                        )
                    }
                    knownTaskIds = list.map { it.id }.toSet()
                }
                list
            }
        }
        .asUiState("Error cargando tareas")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val eventsState: StateFlow<UiState<List<CoupleEvent>>> = activeCoupleFlow
        .flatMapLatest { couple ->
            if (couple == null) flowOf(emptyList())
            else repository.observeEvents(couple.id, currentUserId).map { list ->
                if (!eventsInitialized) {
                    eventsInitialized = true
                    knownEventIds = list.map { it.id }.toSet()
                } else {
                    val newEvents = list.filter { it.id !in knownEventIds && it.createdByUid != currentUserId }
                    if (newEvents.isNotEmpty() && notificationPrefs.value.tasksEnabled) {
                        notificationHelper.sendNotification(
                            DuoChannel.TASKS_CALENDAR,
                            "Nueva fecha especial",
                            "${newEvents.first().title} · ${newEvents.first().eventDateKey}",
                            targetTab = 2
                        )
                    }
                    knownEventIds = list.map { it.id }.toSet()
                }
                list
            }
        }
        .asUiState("Error cargando calendario")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<DecryptedMemoryItem>>> = combine(
        activeCoupleFlow.flatMapLatest { couple ->
            if (couple == null) flowOf(emptyList())
            else repository.observeMemories(couple.id, currentUserId)
        },
        activeCoupleFlow
    ) { rawList, couple ->
        if (!memoriesInitialized) {
            memoriesInitialized = true
            knownMemoryIds = rawList.map { it.id }.toSet()
        } else {
            val newMemories = rawList.filter { it.id !in knownMemoryIds && it.createdByUid != currentUserId }
            if (newMemories.isNotEmpty() && notificationPrefs.value.memoriesEnabled) {
                val first = newMemories.first()
                notificationHelper.sendNotification(
                    DuoChannel.MEMORIES,
                    "Nuevo recuerdo en vuestro álbum",
                    "${first.authorName}: ${first.title}",
                    targetTab = 3
                )
            }
            knownMemoryIds = rawList.map { it.id }.toSet()
        }

        val duoKey = deriveDuoKey(couple)
        val soloKey = cryptoManager.deriveSoloKey(currentUserId)
        rawList.map { item ->
            decryptMemory(item, duoKey, soloKey)
        }
    }
        .asUiState("Error cargando álbum")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<DecryptedChatMessage>>> = combine(
        activeCoupleFlow.flatMapLatest { couple ->
            if (couple == null) flowOf(emptyList())
            else repository.observeMessages(couple.id, currentUserId)
        },
        activeCoupleFlow
    ) { rawList, couple ->
        val duoKey = deriveDuoKey(couple)
        val soloKey = cryptoManager.deriveSoloKey(currentUserId)
        val decrypted = rawList.map { msg -> decryptChatMessage(msg, duoKey, soloKey) }

        if (!messagesInitialized) {
            messagesInitialized = true
            knownMessageIds = rawList.map { it.id }.toSet()
        } else {
            val incomingMsgs = decrypted.filter { it.id !in knownMessageIds && it.senderUid != currentUserId }
            if (incomingMsgs.isNotEmpty() && notificationPrefs.value.chatEnabled) {
                val latest = incomingMsgs.last()
                val preview = when {
                    latest.decryptionFailed -> "Mensaje cifrado recibido"
                    latest.messageType == ChatMessageType.PHOTO -> "📷 Envió una foto cifrada"
                    else -> latest.text.ifBlank { "🔒 Nuevo mensaje privado" }
                }
                notificationHelper.sendNotification(
                    DuoChannel.CHAT,
                    "🔒 ${latest.senderName}",
                    preview,
                    targetTab = 4
                )
            }
            knownMessageIds = rawList.map { it.id }.toSet()
        }
        decrypted
    }
        .asUiState("Error cargando chat cifrado")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private fun handleCoupleSideEffects(couple: CoupleRoom) {
        // Publish public key if missing or rotated
        if (couple.memberPublicKeys[currentUserId] != myPublicKeyB64) {
            val myName = couple.memberNames[currentUserId] ?: "Mi Amor"
            viewModelScope.launch {
                repository.publishMemberKeyAndName(couple.id, myName, myPublicKeyB64)
            }
        }

        // Sync pre-join subcollection docs when partner joins
        if (couple.memberUids.size == 2 && lastSyncedMemberCount < 2) {
            lastSyncedMemberCount = 2
            viewModelScope.launch {
                repository.syncSubcollectionMembership(couple.id, couple.memberUids)
            }
        } else if (couple.memberUids.size < 2) {
            lastSyncedMemberCount = couple.memberUids.size
        }

        // Refresh Home Screen Photo Widget whenever photo/caption changes
        if (couple.widgetPhotoBase64.isNotBlank()) {
            DuoPhotoWidgetUpdater.saveAndRefresh(
                context = appContext,
                photoBase64 = couple.widgetPhotoBase64,
                caption = couple.widgetCaption,
                senderName = couple.widgetUpdatedByName
            )
        }

        val partnerUid = couple.memberUids.firstOrNull { it != currentUserId }
        val partnerMood = partnerUid?.let { couple.memberMoods[it] }
        val partnerName = partnerUid?.let { couple.memberNames[it] } ?: "Tu pareja"
        val prefs = notificationPrefs.value

        if (!coupleInitialized) {
            coupleInitialized = true
            lastSeenPartnerMood = partnerMood
            lastSeenHugNonce = couple.lastHugNonce
            lastSeenWidgetNonce = couple.widgetUpdatedNonce
            lastSeenPetAction = couple.lastPetActionText
        } else {
            if (partnerMood != null && partnerMood != lastSeenPartnerMood) {
                lastSeenPartnerMood = partnerMood
                if (prefs.moodEnabled) {
                    val moodObj = CoupleMood.fromRaw(partnerMood)
                    notificationHelper.sendNotification(
                        DuoChannel.MOOD,
                        "$partnerName ahora se siente ${moodObj.emoji} ${moodObj.labelEs}",
                        couple.memberMoodNotes[partnerUid].orEmpty().ifBlank { "Toca para responder con tu estado o un abrazo" },
                        targetTab = 0
                    )
                }
            }
            if (couple.lastHugNonce > lastSeenHugNonce) {
                lastSeenHugNonce = couple.lastHugNonce
                if (couple.lastHugFromUid != currentUserId && prefs.moodEnabled) {
                    notificationHelper.sendNotification(
                        DuoChannel.MOOD,
                        "🫂 ¡Abrazo recibido!",
                        "${couple.lastHugFromName} te acaba de enviar un abrazo cálido",
                        targetTab = 0
                    )
                }
            }
            if (couple.widgetUpdatedNonce > lastSeenWidgetNonce) {
                lastSeenWidgetNonce = couple.widgetUpdatedNonce
                if (couple.widgetUpdatedByUid != currentUserId && prefs.widgetEnabled) {
                    notificationHelper.sendNotification(
                        DuoChannel.WIDGET,
                        "📸 ¡Nueva foto en tu Widget!",
                        "${couple.widgetUpdatedByName}: ${couple.widgetCaption.ifBlank { "Actualizó la foto de tu pantalla de inicio" }}",
                        targetTab = 0
                    )
                }
            }
            if (couple.lastPetActionText.isNotBlank() && couple.lastPetActionText != lastSeenPetAction) {
                lastSeenPetAction = couple.lastPetActionText
                if (couple.lastPetActionBy != currentUserId && prefs.petEnabled) {
                    notificationHelper.sendNotification(
                        DuoChannel.PET,
                        "🐾 ${couple.petName}",
                        couple.lastPetActionText,
                        targetTab = 1
                    )
                }
            }
        }
    }

    private fun deriveDuoKey(couple: CoupleRoom?): SecretKey? {
        if (couple == null) return null
        val partnerUid = couple.memberUids.firstOrNull { it != currentUserId } ?: return null
        val partnerPub = couple.memberPublicKeys[partnerUid] ?: return null
        return cryptoManager.deriveDuoKey(currentUserId, partnerUid, partnerPub)
    }

    private fun decryptMemory(
        item: MemoryItem,
        duoKey: SecretKey?,
        soloKey: SecretKey
    ): DecryptedMemoryItem {
        if (!item.encrypted) {
            return DecryptedMemoryItem(raw = item, decryptedPhotoBase64 = item.photoBase64)
        }
        val key = when (KeyMode.fromRaw(item.keyMode)) {
            KeyMode.DUO -> duoKey
            KeyMode.SOLO -> if (item.createdByUid == currentUserId) soloKey else null
            KeyMode.NONE -> null
        }
        val plainB64 = if (key != null) {
            cryptoManager.decryptString(item.photoBase64, item.ivB64, key)
        } else null

        return DecryptedMemoryItem(
            raw = item,
            decryptedPhotoBase64 = plainB64,
            decryptionError = plainB64 == null
        )
    }

    private fun decryptChatMessage(
        msg: EncryptedChatMessage,
        duoKey: SecretKey?,
        soloKey: SecretKey
    ): DecryptedChatMessage {
        val mode = KeyMode.fromRaw(msg.keyMode)
        val key = when (mode) {
            KeyMode.DUO -> duoKey
            KeyMode.SOLO -> if (msg.senderUid == currentUserId) soloKey else null
            KeyMode.NONE -> null
        }
        val body = if (key != null) {
            cryptoManager.decryptMessageBody(msg.ciphertextB64, msg.ivB64, key)
        } else null

        return DecryptedChatMessage(
            id = msg.id,
            senderUid = msg.senderUid,
            senderName = msg.senderName,
            messageType = ChatMessageType.fromRaw(msg.messageType),
            text = body?.text ?: "",
            photoBase64 = body?.photoBase64,
            keyMode = mode,
            createdAt = msg.createdAt,
            decryptionFailed = body == null
        )
    }

    // --- ACTIONS ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsManager.setThemeMode(mode) }
    }

    fun updateNotificationPref(update: (NotificationPreferences) -> NotificationPreferences) {
        viewModelScope.launch { prefsManager.updateNotificationPrefs(update) }
    }

    fun sendTestNotification(channel: DuoChannel) {
        notificationHelper.sendNotification(
            channel = channel,
            title = "Prueba · ${channel.titleEs}",
            body = "¡Así llegarán tus avisos personalizados de DuoNido!",
            targetTab = 0
        )
    }

    fun createCouple(displayName: String, petName: String, petType: PetType) {
        runAction {
            repository.createCoupleRoom(displayName, myPublicKeyB64, petName, petType)
                .onSuccess { _toastMessage.tryEmit("¡Nido creado! Comparte tu código con tu pareja.") }
        }
    }

    fun joinCouple(code: String, displayName: String) {
        runAction {
            repository.joinCoupleByCode(code, displayName, myPublicKeyB64)
                .onSuccess { _toastMessage.tryEmit("¡Conectados! Bienvenidos a DuoNido.") }
        }
    }

    fun leaveCouple() {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        runAction {
            repository.leaveCouple(couple)
                .onSuccess { _toastMessage.tryEmit("Saliste del nido.") }
        }
    }

    fun updateMyMood(mood: CoupleMood, note: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.updateMood(couple.id, mood, note)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "Error al actualizar ánimo") }
                .onSuccess { _toastMessage.tryEmit("Estado sincronizado ${mood.emoji}") }
        }
    }

    fun sendHugPing() {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        viewModelScope.launch {
            repository.sendHugPing(couple.id, data.myName, couple.lastHugNonce)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "No se pudo enviar abrazo") }
                .onSuccess { _toastMessage.tryEmit("🫂 ¡Abrazo enviado en tiempo real!") }
        }
    }

    fun careForPet(action: PetCareAction) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        viewModelScope.launch {
            repository.careForPet(couple, action, data.myName)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "No se pudo cuidar a la mascota") }
        }
    }

    fun customizePet(newName: String, newType: PetType) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        runAction {
            repository.customizePet(couple.id, newName, newType, data.myName)
                .onSuccess { _toastMessage.tryEmit("Mascotita actualizada ✨") }
        }
    }

    fun sendPhotoToWidget(uri: Uri, caption: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        runAction {
            val base64 = ImageUtils.uriToCompressedBase64(appContext, uri, maxDimension = 540, maxBase64Chars = 320_000)
                ?: return@runAction Result.failure<Unit>(IllegalArgumentException("No se pudo procesar la foto."))
            repository.updateWidgetPhoto(
                coupleId = couple.id,
                photoBase64 = base64,
                caption = caption,
                senderName = data.myName,
                currentNonce = couple.widgetUpdatedNonce
            ).onSuccess {
                _toastMessage.tryEmit("📸 ¡Foto enviada al widget de tu pareja!")
            }
        }
    }

    fun addTask(title: String, category: TaskCategory, dueDate: String, points: Int) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        runAction {
            repository.addTask(couple.id, couple.memberUids, title, category, dueDate, points)
                .onSuccess { _toastMessage.tryEmit("Tarea añadida ✓") }
        }
    }

    fun toggleTask(task: SharedTask) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.toggleTask(couple.id, task)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "No se pudo actualizar la tarea") }
        }
    }

    fun deleteTask(taskId: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.deleteTask(couple.id, taskId)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "No se pudo eliminar") }
        }
    }

    fun addEvent(
        title: String,
        description: String,
        eventDateMillis: Long,
        eventDateKey: String,
        category: EventCategory,
        countdownEnabled: Boolean,
        repeatYearly: Boolean
    ) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        runAction {
            repository.addEvent(
                coupleId = couple.id,
                memberUids = couple.memberUids,
                title = title,
                description = description,
                eventDateMillis = eventDateMillis,
                eventDateKey = eventDateKey,
                category = category,
                countdownEnabled = countdownEnabled,
                repeatYearly = repeatYearly
            ).onSuccess { _toastMessage.tryEmit("Fecha guardada en el calendario 📅") }
        }
    }

    fun deleteEvent(eventId: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.deleteEvent(couple.id, eventId)
                .onFailure { _toastMessage.tryEmit(it.localizedMessage ?: "Error al borrar evento") }
        }
    }

    fun addMemory(
        uri: Uri,
        title: String,
        caption: String,
        memoryDate: String,
        moodTag: CoupleMood,
        encryptPrivately: Boolean
    ) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        runAction {
            val rawB64 = ImageUtils.uriToCompressedBase64(appContext, uri, maxDimension = 600, maxBase64Chars = 280_000)
                ?: return@runAction Result.failure<Unit>(IllegalArgumentException("No se pudo comprimir la foto."))

            val duoKey = deriveDuoKey(couple)
            if (encryptPrivately) {
                val (key, mode) = if (duoKey != null) duoKey to KeyMode.DUO else cryptoManager.deriveSoloKey(currentUserId) to KeyMode.SOLO
                val encrypted = cryptoManager.encryptString(rawB64, key)
                if (encrypted.ciphertextB64.length > 440_000) {
                    return@runAction Result.failure<Unit>(IllegalArgumentException("Foto demasiado pesada tras cifrado."))
                }
                repository.addMemory(
                    coupleId = couple.id,
                    memberUids = couple.memberUids,
                    authorName = data.myName,
                    title = title,
                    caption = caption,
                    memoryDate = memoryDate,
                    photoPayload = encrypted.ciphertextB64,
                    encrypted = true,
                    ivB64 = encrypted.ivB64,
                    keyMode = mode,
                    moodTag = moodTag
                )
            } else {
                repository.addMemory(
                    coupleId = couple.id,
                    memberUids = couple.memberUids,
                    authorName = data.myName,
                    title = title,
                    caption = caption,
                    memoryDate = memoryDate,
                    photoPayload = rawB64,
                    encrypted = false,
                    ivB64 = "",
                    keyMode = KeyMode.NONE,
                    moodTag = moodTag
                )
            }.onSuccess {
                _toastMessage.tryEmit(if (encryptPrivately) "🔐 Recuerdo cifrado guardado" else "📸 Recuerdo guardado en el álbum")
            }
        }
    }

    fun toggleMemoryReaction(memoryId: String, emoji: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.toggleMemoryReaction(couple.id, memoryId, emoji)
        }
    }

    fun deleteMemory(memoryId: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.deleteMemory(couple.id, memoryId)
        }
    }

    fun sendEncryptedText(text: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            val duoKey = deriveDuoKey(couple)
            val (key, mode) = if (duoKey != null) duoKey to KeyMode.DUO else cryptoManager.deriveSoloKey(currentUserId) to KeyMode.SOLO
            val payload = cryptoManager.encryptMessageBody(trimmed, null, key)
            repository.sendEncryptedMessage(
                coupleId = couple.id,
                memberUids = couple.memberUids,
                senderName = data.myName,
                messageType = ChatMessageType.TEXT,
                ciphertextB64 = payload.ciphertextB64,
                ivB64 = payload.ivB64,
                keyMode = mode
            ).onFailure {
                _toastMessage.tryEmit(it.localizedMessage ?: "No se pudo enviar el mensaje")
            }
        }
    }

    fun sendEncryptedPhoto(uri: Uri, caption: String) {
        val data = (dashboardState.value as? UiState.Success)?.data ?: return
        val couple = data.coupleRoom ?: return
        runAction {
            val rawB64 = ImageUtils.uriToCompressedBase64(appContext, uri, maxDimension = 540, maxBase64Chars = 260_000)
                ?: return@runAction Result.failure<Unit>(IllegalArgumentException("No se pudo procesar la foto."))
            val duoKey = deriveDuoKey(couple)
            val (key, mode) = if (duoKey != null) duoKey to KeyMode.DUO else cryptoManager.deriveSoloKey(currentUserId) to KeyMode.SOLO
            val payload = cryptoManager.encryptMessageBody(caption.trim(), rawB64, key)
            if (payload.ciphertextB64.length > 440_000) {
                return@runAction Result.failure<Unit>(IllegalArgumentException("Foto demasiado grande para chat cifrado."))
            }
            repository.sendEncryptedMessage(
                coupleId = couple.id,
                memberUids = couple.memberUids,
                senderName = data.myName,
                messageType = ChatMessageType.PHOTO,
                ciphertextB64 = payload.ciphertextB64,
                ivB64 = payload.ivB64,
                keyMode = mode
            )
        }
    }

    fun deleteMessage(messageId: String) {
        val couple = (dashboardState.value as? UiState.Success)?.data?.coupleRoom ?: return
        viewModelScope.launch {
            repository.deleteMessage(couple.id, messageId)
        }
    }

    private fun runAction(block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block().onFailure { err ->
                    _toastMessage.tryEmit(err.localizedMessage ?: "Ocurrió un error")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("DuoViewModel", fallbackError, rootError)
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
}
