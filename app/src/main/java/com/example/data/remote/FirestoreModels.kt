package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    val userId: String = "",
    val displayName: String = "Robin",
    val voiceTone: String = "NATURAL_MALE",
    val preferredVoiceName: String = "",
    val friendlyLevel: Double = 0.72,
    val formalLevel: Double = 0.45,
    val creativeLevel: Double = 0.65,
    val ttsEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val backgroundWakeEnabled: Boolean = false,
    val offlineOnlyMode: Boolean = false,
    val interestTech: Boolean = true,
    val interestProductivity: Boolean = true,
    val dailyRoutineOptimization: Boolean = true,
    val connectedApps: List<String> = emptyList(),
    val autoCloudSync: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val triggerAtMillis: Long = 0L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val priority: String = "NORMAL",
    val done: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CloudBackupSnapshot(
    val profile: CloudUserProfile? = null,
    val notes: List<CloudNote> = emptyList(),
    val reminders: List<CloudReminder> = emptyList(),
    val tasks: List<CloudTask> = emptyList(),
)

data class BackupSummary(
    val notesCount: Int,
    val remindersCount: Int,
    val tasksCount: Int,
)
