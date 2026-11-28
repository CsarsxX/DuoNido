package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessageType
import com.example.data.model.CoupleEvent
import com.example.data.model.CoupleMood
import com.example.data.model.CoupleRoom
import com.example.data.model.EncryptedChatMessage
import com.example.data.model.EventCategory
import com.example.data.model.KeyMode
import com.example.data.model.MemoryItem
import com.example.data.model.PetCareAction
import com.example.data.model.PetType
import com.example.data.model.SharedTask
import com.example.data.model.TaskCategory
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID

class CoupleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de continuar.")

    private fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "users/$uid", uid)
                throw error
            }

    suspend fun ensureUserProfile(defaultName: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = defaultName)
                Result.success(profile)
            } else {
                val safeName = defaultName.trim().ifBlank { "Mi Amor" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "avatarEmoji" to "🦊",
                    "coupleId" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(UserProfile(id = uid, userId = uid, displayName = safeName, avatarEmoji = "🦊", coupleId = ""))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserName(newName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "users/$uid"
        return try {
            val safeName = newName.trim().take(60)
            require(safeName.isNotEmpty()) { "El nombre no puede estar vacío" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createCoupleRoom(
        displayName: String,
        publicKeyB64: String,
        petName: String,
        petType: PetType
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val coupleId = UUID.randomUUID().toString().replace("-", "")
        val path = "couples/$coupleId"
        return try {
            var code = generateInviteCode()
            // Avoid unlikely code collision
            for (attempt in 0 until 4) {
                val existingCode = db.collection("inviteCodes").document(code).get().await()
                if (!existingCode.exists()) break
                code = generateInviteCode()
            }

            val safeName = displayName.trim().ifBlank { "Mi Amor" }.take(60)
            val safePetName = petName.trim().ifBlank { "Mochi" }.take(30)

            val batch = db.batch()
            val coupleRef = db.collection("couples").document(coupleId)
            val codeRef = db.collection("inviteCodes").document(code)
            val userRef = db.collection("users").document(uid)

            val couplePayload = mapOf(
                "creatorUid" to uid,
                "inviteCode" to code,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to safeName),
                "memberMoods" to mapOf(uid to CoupleMood.FELIZ.name),
                "memberMoodNotes" to mapOf(uid to "¡Acabo de crear nuestro nido!"),
                "memberPublicKeys" to mapOf(uid to publicKeyB64),
                "lastHugFromUid" to "",
                "lastHugFromName" to "",
                "lastHugNonce" to 0L,
                "petName" to safePetName,
                "petType" to petType.name,
                "petHunger" to 85,
                "petHappiness" to 90,
                "petEnergy" to 90,
                "petXp" to 0,
                "petLevel" to 1,
                "lastPetActionBy" to uid,
                "lastPetActionText" to "$safeName adoptó a $safePetName",
                "widgetPhotoBase64" to "",
                "widgetCaption" to "",
                "widgetUpdatedByUid" to "",
                "widgetUpdatedByName" to "",
                "widgetUpdatedNonce" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(coupleRef, couplePayload)
            batch.set(
                codeRef,
                mapOf(
                    "coupleId" to coupleId,
                    "creatorUid" to uid,
                    "memberCount" to 1,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "displayName" to safeName,
                    "coupleId" to coupleId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(coupleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinCoupleByCode(
        rawCode: String,
        displayName: String,
        publicKeyB64: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("El código debe tener 6 letras o números."))
        }
        val path = "inviteCodes/$code"
        return try {
            val codeSnap = db.collection("inviteCodes").document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("Código no encontrado. Verifica con tu pareja."))
            }
            val coupleId = codeSnap.getString("coupleId").orEmpty()
            val creatorUid = codeSnap.getString("creatorUid").orEmpty()
            val memberCount = (codeSnap.getLong("memberCount") ?: 0L).toInt()
            if (coupleId.isBlank() || creatorUid.isBlank()) {
                return Result.failure(IllegalStateException("Código de pareja inválido."))
            }
            if (creatorUid == uid) {
                return Result.failure(IllegalArgumentException("Este código pertenece a tu propio nido."))
            }
            if (memberCount >= 2) {
                return Result.failure(IllegalStateException("Este nido ya está completo con 2 personas."))
            }

            val safeName = displayName.trim().ifBlank { "Mi Amor" }.take(60)
            val batch = db.batch()
            batch.update(
                db.collection("couples").document(coupleId),
                mapOf(
                    "memberUids" to listOf(creatorUid, uid),
                    "memberNames.$uid" to safeName,
                    "memberMoods.$uid" to CoupleMood.ENAMORADO.name,
                    "memberMoodNotes.$uid" to "¡Ya estamos conectados!",
                    "memberPublicKeys.$uid" to publicKeyB64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("inviteCodes").document(code),
                mapOf("memberCount" to 2)
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "displayName" to safeName,
                    "coupleId" to coupleId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(coupleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveCouple(couple: CoupleRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/${couple.id}"
        return try {
            val batch = db.batch()
            if (couple.memberUids.size <= 1 && couple.creatorUid == uid) {
                batch.delete(db.collection("couples").document(couple.id))
                if (couple.inviteCode.isNotBlank()) {
                    batch.delete(db.collection("inviteCodes").document(couple.inviteCode))
                }
            } else {
                batch.update(
                    db.collection("couples").document(couple.id),
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (couple.inviteCode.isNotBlank()) {
                    batch.update(
                        db.collection("inviteCodes").document(couple.inviteCode),
                        mapOf("memberCount" to 1)
                    )
                }
            }
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "coupleId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCouple(coupleId: String, uid: String): Flow<CoupleRoom?> =
        db.collection("couples").document(coupleId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(CoupleRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "couples/$coupleId", uid)
                throw error
            }

    /**
     * Ensures pre-join tasks/events/memories/messages created while solo get updated
     * with the full 2-member list once the partner joins.
     */
    suspend fun syncSubcollectionMembership(coupleId: String, memberUids: List<String>) {
        val uid = auth.currentUser?.uid ?: return
        if (memberUids.size != 2 || uid !in memberUids) return
        val collections = listOf("tasks", "events", "memories", "messages")
        for (col in collections) {
            try {
                val snap = db.collection("couples").document(coupleId)
                    .collection(col)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val needsSync = snap.documents.filter { doc ->
                    val existingMembers = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                    existingMembers.toSet() != memberUids.toSet()
                }
                if (needsSync.isNotEmpty()) {
                    val batch = db.batch()
                    needsSync.forEach { doc ->
                        val payload = if (col == "messages") {
                            mapOf("memberUids" to memberUids)
                        } else {
                            mapOf(
                                "memberUids" to memberUids,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        batch.update(doc.reference, payload)
                    }
                    batch.commit().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "couples/$coupleId/$col")
            }
        }
    }

    suspend fun publishMemberKeyAndName(
        coupleId: String,
        displayName: String,
        publicKeyB64: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/$coupleId"
        return try {
            db.collection("couples").document(coupleId).update(
                mapOf(
                    "memberNames.$uid" to displayName.trim().ifBlank { "Mi Amor" }.take(60),
                    "memberPublicKeys.$uid" to publicKeyB64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMood(coupleId: String, mood: CoupleMood, note: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/$coupleId"
        return try {
            db.collection("couples").document(coupleId).update(
                mapOf(
                    "memberMoods.$uid" to mood.name,
                    "memberMoodNotes.$uid" to note.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendHugPing(coupleId: String, senderName: String, currentNonce: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/$coupleId"
        return try {
            db.collection("couples").document(coupleId).update(
                mapOf(
                    "lastHugFromUid" to uid,
                    "lastHugFromName" to senderName.trim().ifBlank { "Tu pareja" }.take(60),
                    "lastHugNonce" to (currentNonce + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun careForPet(
        couple: CoupleRoom,
        action: PetCareAction,
        actorName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/${couple.id}"
        return try {
            var hunger = couple.petHunger
            var happiness = couple.petHappiness
            var energy = couple.petEnergy
            var xp = couple.petXp
            var level = couple.petLevel

            val verb = when (action) {
                PetCareAction.FEED -> {
                    hunger = (hunger + 22).coerceIn(0, 100)
                    happiness = (happiness + 6).coerceIn(0, 100)
                    xp += 15
                    "alimentó a"
                }
                PetCareAction.PET -> {
                    happiness = (happiness + 20).coerceIn(0, 100)
                    xp += 12
                    "mimó a"
                }
                PetCareAction.PLAY -> {
                    happiness = (happiness + 18).coerceIn(0, 100)
                    energy = (energy - 12).coerceIn(0, 100)
                    hunger = (hunger - 6).coerceIn(0, 100)
                    xp += 22
                    "jugó con"
                }
                PetCareAction.SLEEP -> {
                    energy = (energy + 28).coerceIn(0, 100)
                    hunger = (hunger - 4).coerceIn(0, 100)
                    xp += 10
                    "arropó a"
                }
            }
            if (xp >= level * 100) {
                xp -= level * 100
                level = (level + 1).coerceAtMost(999)
            }
            val safeActor = actorName.trim().ifBlank { "Alguien" }.take(25)
            val actionText = "$safeActor $verb ${couple.petName}".take(100)

            db.collection("couples").document(couple.id).update(
                mapOf(
                    "petHunger" to hunger,
                    "petHappiness" to happiness,
                    "petEnergy" to energy,
                    "petXp" to xp,
                    "petLevel" to level,
                    "lastPetActionBy" to uid,
                    "lastPetActionText" to actionText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun customizePet(
        coupleId: String,
        newName: String,
        newType: PetType,
        actorName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/$coupleId"
        return try {
            val safePetName = newName.trim().take(30)
            require(safePetName.isNotEmpty()) { "El nombre de la mascota no puede estar vacío" }
            val safeActor = actorName.trim().ifBlank { "Tu pareja" }.take(25)
            db.collection("couples").document(coupleId).update(
                mapOf(
                    "petName" to safePetName,
                    "petType" to newType.name,
                    "lastPetActionBy" to uid,
                    "lastPetActionText" to "$safeActor personalizó a $safePetName".take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWidgetPhoto(
        coupleId: String,
        photoBase64: String,
        caption: String,
        senderName: String,
        currentNonce: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val path = "couples/$coupleId"
        return try {
            require(photoBase64.isNotBlank() && photoBase64.length <= 450_000) {
                "La foto es demasiado grande para el widget"
            }
            db.collection("couples").document(coupleId).update(
                mapOf(
                    "widgetPhotoBase64" to photoBase64,
                    "widgetCaption" to caption.trim().take(140),
                    "widgetUpdatedByUid" to uid,
                    "widgetUpdatedByName" to senderName.trim().ifBlank { "Tu pareja" }.take(60),
                    "widgetUpdatedNonce" to (currentNonce + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TASKS ---

    fun observeTasks(coupleId: String, uid: String): Flow<List<SharedTask>> =
        db.collection("couples").document(coupleId).collection("tasks")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SharedTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<SharedTask> { it.completed }.thenByDescending { it.createdAt?.seconds ?: 0L })
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "couples/$coupleId/tasks", uid)
                throw error
            }

    suspend fun addTask(
        coupleId: String,
        memberUids: List<String>,
        title: String,
        category: TaskCategory,
        dueDate: String,
        points: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("tasks").document()
        return try {
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Escribe un título para la tarea" }
            val payload = mapOf(
                "memberUids" to memberUids,
                "createdByUid" to uid,
                "title" to safeTitle,
                "category" to category.name,
                "assignedToUid" to "",
                "dueDate" to dueDate.trim().take(20),
                "completed" to false,
                "completedByUid" to "",
                "points" to points.coerceIn(5, 50),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleTask(coupleId: String, task: SharedTask): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("tasks").document(task.id)
        return try {
            val nextDone = !task.completed
            docRef.update(
                mapOf(
                    "completed" to nextDone,
                    "completedByUid" to if (nextDone) uid else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(coupleId: String, taskId: String): Result<Unit> {
        val docRef = db.collection("couples").document(coupleId).collection("tasks").document(taskId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CALENDAR EVENTS & COUNTDOWNS ---

    fun observeEvents(coupleId: String, uid: String): Flow<List<CoupleEvent>> =
        db.collection("couples").document(coupleId).collection("events")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CoupleEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.eventDateMillis }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "couples/$coupleId/events", uid)
                throw error
            }

    suspend fun addEvent(
        coupleId: String,
        memberUids: List<String>,
        title: String,
        description: String,
        eventDateMillis: Long,
        eventDateKey: String,
        category: EventCategory,
        countdownEnabled: Boolean,
        repeatYearly: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("events").document()
        return try {
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotEmpty()) { "El evento necesita un título" }
            require(eventDateKey.length == 10) { "Fecha inválida" }
            val payload = mapOf(
                "memberUids" to memberUids,
                "createdByUid" to uid,
                "title" to safeTitle,
                "description" to description.trim().take(300),
                "eventDateMillis" to eventDateMillis,
                "eventDateKey" to eventDateKey,
                "category" to category.name,
                "countdownEnabled" to countdownEnabled,
                "repeatYearly" to repeatYearly,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(coupleId: String, eventId: String): Result<Unit> {
        val docRef = db.collection("couples").document(coupleId).collection("events").document(eventId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- DIGITAL MEMORIES ALBUM ---

    fun observeMemories(coupleId: String, uid: String): Flow<List<MemoryItem>> =
        db.collection("couples").document(coupleId).collection("memories")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "couples/$coupleId/memories", uid)
                throw error
            }

    suspend fun addMemory(
        coupleId: String,
        memberUids: List<String>,
        authorName: String,
        title: String,
        caption: String,
        memoryDate: String,
        photoPayload: String,
        encrypted: Boolean,
        ivB64: String,
        keyMode: KeyMode,
        moodTag: CoupleMood
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("memories").document()
        return try {
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Agrega un título al recuerdo" }
            require(photoPayload.isNotBlank() && photoPayload.length <= 450_000) {
                "La foto excede el tamaño permitido"
            }
            val payload = mapOf(
                "memberUids" to memberUids,
                "createdByUid" to uid,
                "authorName" to authorName.trim().ifBlank { "Mi Amor" }.take(60),
                "title" to safeTitle,
                "caption" to caption.trim().take(400),
                "memoryDate" to memoryDate.take(20),
                "photoBase64" to photoPayload,
                "encrypted" to encrypted,
                "ivB64" to ivB64.take(64),
                "keyMode" to keyMode.name,
                "moodTag" to moodTag.name,
                "reactions" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemoryReaction(coupleId: String, memoryId: String, emoji: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("memories").document(memoryId)
        return try {
            docRef.update(
                mapOf(
                    "reactions.$uid" to emoji.take(12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(coupleId: String, memoryId: String): Result<Unit> {
        val docRef = db.collection("couples").document(coupleId).collection("memories").document(memoryId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- E2EE PRIVATE CHAT ---

    fun observeMessages(coupleId: String, uid: String): Flow<List<EncryptedChatMessage>> =
        db.collection("couples").document(coupleId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(EncryptedChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                unwrapAndLog(error, OperationType.LIST, "couples/$coupleId/messages", uid)
                throw error
            }

    suspend fun sendEncryptedMessage(
        coupleId: String,
        memberUids: List<String>,
        senderName: String,
        messageType: ChatMessageType,
        ciphertextB64: String,
        ivB64: String,
        keyMode: KeyMode
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
        val docRef = db.collection("couples").document(coupleId).collection("messages").document()
        return try {
            require(ciphertextB64.isNotBlank() && ciphertextB64.length <= 450_000) {
                "El mensaje cifrado excede el tamaño permitido"
            }
            val payload = mapOf(
                "memberUids" to memberUids,
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "Mi Amor" }.take(60),
                "messageType" to messageType.name,
                "ciphertextB64" to ciphertextB64,
                "ivB64" to ivB64.take(64),
                "keyMode" to keyMode.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(coupleId: String, messageId: String): Result<Unit> {
        val docRef = db.collection("couples").document(coupleId).collection("messages").document(messageId)
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
