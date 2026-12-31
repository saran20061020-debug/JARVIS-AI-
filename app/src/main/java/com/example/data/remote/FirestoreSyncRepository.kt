package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.prefs.AssistantSettings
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val VALID_VOICE_TONES = setOf("NATURAL_MALE", "WARM_FEMALE", "CRISP_NEUTRAL")
private val VALID_PRIORITIES = setOf("HIGH", "NORMAL", "LOW")

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing cloud storage."
        }
        return uid
    }

    private fun safeDocId(prefix: String, rawId: Long): String {
        val cleaned = rawId.coerceAtLeast(1L)
        return "${prefix}_$cleaned"
    }

    fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Active account mismatch." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        CloudUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(settings: AssistantSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val safeTone = if (settings.voiceTone.name in VALID_VOICE_TONES) {
                settings.voiceTone.name
            } else {
                "NATURAL_MALE"
            }
            val safeApps = settings.connectedApps
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(20)

            val mutableFields = mapOf<String, Any>(
                "displayName" to settings.userName.trim().ifEmpty { "Robin" }.take(80),
                "voiceTone" to safeTone,
                "preferredVoiceName" to settings.preferredVoiceName.take(120),
                "friendlyLevel" to settings.friendlyLevel.toDouble().coerceIn(0.0, 1.0),
                "formalLevel" to settings.formalLevel.toDouble().coerceIn(0.0, 1.0),
                "creativeLevel" to settings.creativeLevel.toDouble().coerceIn(0.0, 1.0),
                "ttsEnabled" to settings.ttsEnabled,
                "wakeWordEnabled" to settings.wakeWordEnabled,
                "backgroundWakeEnabled" to settings.backgroundWakeEnabled,
                "offlineOnlyMode" to settings.offlineOnlyMode,
                "interestTech" to settings.interestTech,
                "interestProductivity" to settings.interestProductivity,
                "dailyRoutineOptimization" to settings.dailyRoutineOptimization,
                "connectedApps" to safeApps,
                "autoCloudSync" to settings.autoCloudSync,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun backupAll(
        settings: AssistantSettings,
        notes: List<NoteEntity>,
        reminders: List<ReminderEntity>,
        tasks: List<TaskEntity>,
    ): Result<BackupSummary> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            currentPath = userRef.path

            val profileResult = upsertUserProfile(settings)
            if (profileResult.isFailure) {
                return Result.failure(
                    profileResult.exceptionOrNull() ?: IllegalStateException("Failed to sync profile.")
                )
            }

            // Sync notes
            var syncedNotes = 0
            for (note in notes) {
                val docId = safeDocId("note", note.id)
                val docRef = userRef.collection("notes").document(docId)
                currentPath = docRef.path
                val cleanTitle = note.title.trim().ifEmpty { "Untitled Note" }.take(160)
                val cleanBody = note.body.take(4000)
                val cleanCategory = note.category.trim().ifEmpty { "General" }.take(40)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(
                        mapOf(
                            "title" to cleanTitle,
                            "body" to cleanBody,
                            "category" to cleanCategory,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "title" to cleanTitle,
                            "body" to cleanBody,
                            "category" to cleanCategory,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                syncedNotes++
            }

            // Sync reminders
            var syncedReminders = 0
            for (reminder in reminders) {
                val docId = safeDocId("rem", reminder.id)
                val docRef = userRef.collection("reminders").document(docId)
                currentPath = docRef.path
                val cleanTitle = reminder.title.trim().ifEmpty { "Reminder" }.take(200)
                val safeTrigger = reminder.triggerAtMillis.coerceAtLeast(0L)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(
                        mapOf(
                            "title" to cleanTitle,
                            "triggerAtMillis" to safeTrigger,
                            "completed" to reminder.isCompleted,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "title" to cleanTitle,
                            "triggerAtMillis" to safeTrigger,
                            "completed" to reminder.isCompleted,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                syncedReminders++
            }

            // Sync tasks
            var syncedTasks = 0
            for (task in tasks) {
                val docId = safeDocId("task", task.id)
                val docRef = userRef.collection("tasks").document(docId)
                currentPath = docRef.path
                val cleanTitle = task.title.trim().ifEmpty { "Task" }.take(200)
                val safePriority = task.priority.uppercase().let {
                    if (it in VALID_PRIORITIES) it else "NORMAL"
                }
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(
                        mapOf(
                            "title" to cleanTitle,
                            "priority" to safePriority,
                            "done" to task.isDone,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "title" to cleanTitle,
                            "priority" to safePriority,
                            "done" to task.isDone,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
                syncedTasks++
            }

            Result.success(
                BackupSummary(
                    notesCount = syncedNotes,
                    remindersCount = syncedReminders,
                    tasksCount = syncedTasks,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllBackup(): Result<CloudBackupSnapshot> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)

            currentPath = userRef.path
            val profileDoc = userRef.get().await()
            val profile = if (profileDoc.exists()) {
                profileDoc.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            } else {
                null
            }

            currentPath = "${userRef.path}/notes"
            val notes = userRef.collection("notes").get().await()
                .toObjects(CloudNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "${userRef.path}/reminders"
            val reminders = userRef.collection("reminders").get().await()
                .toObjects(CloudReminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "${userRef.path}/tasks"
            val tasks = userRef.collection("tasks").get().await()
                .toObjects(CloudTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            Result.success(
                CloudBackupSnapshot(
                    profile = profile,
                    notes = notes,
                    reminders = reminders,
                    tasks = tasks,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }

    suspend fun syncNote(note: NoteEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("notes").document(safeDocId("note", note.id))
            docPath = docRef.path
            val fields = mapOf<String, Any>(
                "title" to note.title.trim().ifEmpty { "Untitled Note" }.take(160),
                "body" to note.body.take(4000),
                "category" to note.category.trim().ifEmpty { "General" }.take(40),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (docRef.get().await().exists()) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncReminder(reminder: ReminderEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("reminders").document(safeDocId("rem", reminder.id))
            docPath = docRef.path
            val fields = mapOf<String, Any>(
                "title" to reminder.title.trim().ifEmpty { "Reminder" }.take(200),
                "triggerAtMillis" to reminder.triggerAtMillis.coerceAtLeast(0L),
                "completed" to reminder.isCompleted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (docRef.get().await().exists()) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncTask(task: TaskEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("tasks").document(safeDocId("task", task.id))
            docPath = docRef.path
            val safePriority = task.priority.uppercase().let {
                if (it in VALID_PRIORITIES) it else "NORMAL"
            }
            val fields = mapOf<String, Any>(
                "title" to task.title.trim().ifEmpty { "Task" }.take(200),
                "priority" to safePriority,
                "done" to task.isDone,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (docRef.get().await().exists()) {
                docRef.update(fields).await()
            } else {
                docRef.set(fields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRecord(subcollection: String, prefix: String, localId: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$subcollection"
        return try {
            val uid = requireUserId()
            require(subcollection in setOf("notes", "reminders", "tasks")) { "Invalid collection" }
            val docRef = db.collection("users").document(uid)
                .collection(subcollection).document(safeDocId(prefix, localId))
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserCloudData(): Result<Unit> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)

            for (sub in listOf("notes", "reminders", "tasks")) {
                currentPath = "${userRef.path}/$sub"
                val snapshot = userRef.collection(sub).get().await()
                val chunks = snapshot.documents.chunked(400)
                for (chunk in chunks) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            currentPath = userRef.path
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }
}
