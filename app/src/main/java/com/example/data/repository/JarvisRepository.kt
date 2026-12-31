package com.example.data.repository

import com.example.data.local.AuditLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.JarvisDao
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.SettingsStore
import kotlinx.coroutines.flow.Flow

class JarvisRepository(
    private val dao: JarvisDao,
    private val settingsStore: SettingsStore,
) {
    val sessions: Flow<List<ChatSessionEntity>> = dao.observeSessions()
    val latestMessage: Flow<ChatMessageEntity?> = dao.observeLatestMessage()
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()
    val tasks: Flow<List<TaskEntity>> = dao.observeTasks()
    val memories: Flow<List<MemoryEntity>> = dao.observeMemories()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val settings: Flow<AssistantSettings> = settingsStore.settings

    fun messagesForSession(sessionId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(sessionId)

    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity> =
        dao.getMessagesForSession(sessionId)

    suspend fun createSession(title: String = "New conversation"): Long =
        dao.insertSession(ChatSessionEntity(title = title))

    suspend fun updateSessionMeta(id: Long, title: String) =
        dao.updateSessionMeta(id, title, System.currentTimeMillis())

    suspend fun touchSession(id: Long) =
        dao.touchSession(id, System.currentTimeMillis())

    suspend fun deleteSession(id: Long) = dao.deleteSession(id)

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        content: String,
        source: String,
        hasImage: Boolean = false,
    ): Long {
        val id = dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                source = source,
                hasImage = hasImage,
            )
        )
        dao.touchSession(sessionId, System.currentTimeMillis())
        return id
    }

    suspend fun updateMessage(id: Long, content: String, source: String) =
        dao.updateMessage(id, content, source)

    suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long) =
        dao.deleteMessagesFrom(sessionId, fromMessageId)

    suspend fun addNote(title: String, body: String, category: String = "General"): Long =
        dao.insertNote(NoteEntity(title = title.trim(), body = body.trim(), category = category))

    suspend fun updateNote(note: NoteEntity) =
        dao.updateNote(note.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    suspend fun addReminder(title: String, triggerAtMillis: Long): Long =
        dao.insertReminder(ReminderEntity(title = title.trim(), triggerAtMillis = triggerAtMillis))

    suspend fun setReminderCompleted(id: Long, completed: Boolean) =
        dao.setReminderCompleted(id, completed)

    suspend fun deleteReminder(id: Long) = dao.deleteReminder(id)

    suspend fun addTask(title: String, priority: String = "NORMAL"): Long =
        dao.insertTask(TaskEntity(title = title.trim(), priority = priority))

    suspend fun setTaskDone(id: Long, done: Boolean) = dao.setTaskDone(id, done)

    suspend fun deleteTask(id: Long) = dao.deleteTask(id)

    suspend fun updateSettings(transform: (AssistantSettings) -> AssistantSettings) =
        settingsStore.update(transform)

    suspend fun getAllNotesSnapshot(): List<NoteEntity> = dao.getAllNotes()
    suspend fun getAllRemindersSnapshot(): List<ReminderEntity> = dao.getAllReminders()
    suspend fun getAllTasksSnapshot(): List<TaskEntity> = dao.getAllTasks()
    suspend fun getAllMemoriesSnapshot(): List<MemoryEntity> = dao.getAllMemories()

    suspend fun addMemory(content: String, category: String = "Preference"): Long =
        dao.insertMemory(MemoryEntity(content = content.trim(), category = category.trim().ifEmpty { "Preference" }))

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun logAudit(category: String, action: String, status: String) {
        dao.insertAuditLog(
            AuditLogEntity(
                category = category.take(24),
                action = action.take(240),
                status = status.take(20),
            )
        )
    }

    suspend fun clearAllLocalData() {
        dao.clearAllSessions()
        dao.clearAllNotes()
        dao.clearAllReminders()
        dao.clearAllTasks()
        dao.clearAllMemories()
        settingsStore.clearAll()
    }

    suspend fun replaceLocalRecords(
        notes: List<NoteEntity>,
        reminders: List<ReminderEntity>,
        tasks: List<TaskEntity>,
    ): List<ReminderEntity> {
        dao.clearAllNotes()
        dao.clearAllReminders()
        dao.clearAllTasks()
        notes.forEach { dao.insertNote(it) }
        val insertedReminders = reminders.map { rem ->
            val id = dao.insertReminder(rem)
            rem.copy(id = id)
        }
        tasks.forEach { dao.insertTask(it) }
        return insertedReminders
    }
}
