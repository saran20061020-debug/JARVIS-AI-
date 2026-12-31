package com.example.ai

import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PrivacyMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class JarvisScene(
    val id: String,
    val label: String,
    val summary: String,
    val steps: List<String>,
    val targetPrivacyMode: PrivacyMode,
    val targetOfflineOnly: Boolean,
    val targetTorchOn: Boolean,
    val haSceneEntityId: String,
) {
    MORNING(
        id = "morning",
        label = "Morning",
        summary = "Full assistant mode, flashlight off & daily briefing",
        steps = listOf(
            "Switch Privacy Mode to Guarded",
            "Disable Offline-Only Mode for Cloud AI",
            "Turn flashlight off",
            "Generate today's context-aware briefing",
            "Trigger Home Assistant scene.morning (if configured)",
        ),
        targetPrivacyMode = PrivacyMode.GUARDED,
        targetOfflineOnly = false,
        targetTorchOn = false,
        haSceneEntityId = "scene.morning",
    ),
    FOCUS(
        id = "focus",
        label = "Focus",
        summary = "Guarded privacy, quiet mode & flashlight off",
        steps = listOf(
            "Switch Privacy Mode to Guarded",
            "Turn flashlight off",
            "Trigger Home Assistant scene.focus (if configured)",
        ),
        targetPrivacyMode = PrivacyMode.GUARDED,
        targetOfflineOnly = false,
        targetTorchOn = false,
        haSceneEntityId = "scene.focus",
    ),
    AWAY(
        id = "away",
        label = "Away",
        summary = "Strict local privacy & zero cloud egress",
        steps = listOf(
            "Switch Privacy Mode to Strict Local",
            "Enable Offline-Only Mode",
            "Turn flashlight off",
            "Trigger Home Assistant scene.away (if configured)",
        ),
        targetPrivacyMode = PrivacyMode.STRICT_LOCAL,
        targetOfflineOnly = true,
        targetTorchOn = false,
        haSceneEntityId = "scene.away",
    ),
    SLEEP(
        id = "sleep",
        label = "Sleep",
        summary = "Strict local mode & flashlight off for night",
        steps = listOf(
            "Switch Privacy Mode to Strict Local",
            "Enable Offline-Only Mode",
            "Turn flashlight off",
            "Trigger Home Assistant scene.sleep (if configured)",
        ),
        targetPrivacyMode = PrivacyMode.STRICT_LOCAL,
        targetOfflineOnly = true,
        targetTorchOn = false,
        haSceneEntityId = "scene.sleep",
    ),
}

data class SceneUndoSnapshot(
    val sceneLabel: String,
    val previousPrivacyMode: PrivacyMode,
    val previousOfflineOnly: Boolean,
    val previousTorchOn: Boolean,
)

object SceneEngine {
    /**
     * Synthesizes a real context-aware daily briefing from live local state.
     */
    fun buildDailyBriefing(
        settings: AssistantSettings,
        diagnostics: DeviceDiagnostics,
        tasks: List<TaskEntity>,
        reminders: List<ReminderEntity>,
        notes: List<NoteEntity>,
        memories: List<MemoryEntity>,
    ): String {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        val dateLabel = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
        val timeLabel = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

        val openTasks = tasks.filter { !it.isDone }
        val highTasks = openTasks.filter { it.priority.equals("HIGH", ignoreCase = true) }
        val activeReminders = reminders.filter { !it.isCompleted }.sortedBy { it.triggerAtMillis }
        val nextReminderText = activeReminders.firstOrNull()?.let { rem ->
            val t = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(rem.triggerAtMillis))
            "\"${rem.title}\" ($t)"
        } ?: "none scheduled"

        val batteryLine = if (diagnostics.batteryPercent >= 0) {
            "${diagnostics.batteryPercent}% ${if (diagnostics.isCharging) "(charging)" else "on battery"}"
        } else {
            "unavailable"
        }

        return buildString {
            appendLine("## $greeting, ${settings.userName}")
            appendLine("It is **$timeLabel** on **$dateLabel**.")
            appendLine()
            appendLine("### System & Readiness")
            appendLine("- **Battery:** $batteryLine")
            appendLine("- **Privacy Mode:** ${settings.privacyMode.label} • Guardrails: ${settings.guardrailMode.label}")
            appendLine("- **Available Memory:** ${diagnostics.freeRamMb} MB RAM • %.1f GB storage free".format(Locale.US, diagnostics.freeStorageGb))
            appendLine()
            appendLine("### Today's Agenda")
            appendLine("- **Open Tasks:** ${openTasks.size}${if (highTasks.isNotEmpty()) " (${highTasks.size} high priority)" else ""}")
            highTasks.take(3).forEach { task ->
                appendLine("  - Priority: ${task.title}")
            }
            appendLine("- **Active Reminders:** ${activeReminders.size} • Next: $nextReminderText")
            appendLine("- **Saved Notes:** ${notes.size} • **Smart Memories:** ${memories.size}")
            if (memories.isNotEmpty()) {
                appendLine()
                appendLine("### Remembered Context")
                memories.take(3).forEach { mem ->
                    appendLine("- ${mem.content}")
                }
            }
        }.trim()
    }

    /**
     * Triggers an optional user-configured local Home Assistant scene over HTTP/HTTPS.
     * Never logs or persists any hardcoded credentials.
     */
    suspend fun triggerHomeAssistantScene(
        baseUrl: String,
        entityId: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Home Assistant URL is not configured."))
        }
        val parsed = runCatching { URL(trimmed) }.getOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid Home Assistant URL."))
        if (parsed.protocol != "http" && parsed.protocol != "https") {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://."))
        }

        val endpoint = URL("$trimmed/api/services/scene/turn_on")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 4000
            readTimeout = 4000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            val payload = JSONObject().put("entity_id", entityId).toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                Result.success("Home Assistant scene $entityId activated.")
            } else {
                Result.failure(IllegalStateException("Home Assistant returned HTTP $code."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }
}
