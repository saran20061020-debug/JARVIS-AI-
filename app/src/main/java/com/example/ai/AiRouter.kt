package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PrivacyMode

enum class RouteEngine {
    CLOUD,
    OFFLINE,
    WEB,
}

sealed interface RouteOutcome {
    data class HandledOffline(
        val text: String,
        val engine: RouteEngine = RouteEngine.OFFLINE,
        val pendingAction: PendingAction? = null,
        val executeImmediately: Boolean = false,
        val createNote: Pair<String, String>? = null,
        val createReminder: Pair<String, Long>? = null,
        val createTask: String? = null,
        val createMemory: String? = null,
        val requestBriefing: Boolean = false,
        val requestScene: JarvisScene? = null,
    ) : RouteOutcome

    data class StreamCloud(
        val engine: RouteEngine,
        val webSearchAction: PendingAction.WebSearch? = null,
    ) : RouteOutcome
}

class AiRouter(
    private val context: Context,
    private val networkMonitor: NetworkMonitor,
    private val geminiService: GeminiService,
) {
    fun decideRoute(
        input: String,
        hasImage: Boolean,
        settings: AssistantSettings,
    ): RouteOutcome {
        val strictLocal = settings.privacyMode == PrivacyMode.STRICT_LOCAL
        val online = networkMonitor.isCurrentlyOnline() && !settings.offlineOnlyMode && !strictLocal

        if (hasImage) {
            return if (online) {
                RouteOutcome.StreamCloud(engine = RouteEngine.CLOUD)
            } else {
                RouteOutcome.HandledOffline(
                    text = if (strictLocal) {
                        "Strict Local privacy mode is active — cloud image analysis is blocked."
                    } else {
                        "Image analysis requires Cloud AI. Please reconnect to the internet or disable Offline Only mode in Settings."
                    },
                )
            }
        }

        return when (val offline = OfflineEngine.process(context, input, settings, online)) {
            is OfflineResult.Reply -> RouteOutcome.HandledOffline(
                text = offline.text,
                engine = RouteEngine.OFFLINE,
                pendingAction = offline.pendingAction,
                executeImmediately = offline.executeImmediately,
                createNote = offline.createNote,
                createReminder = offline.createReminder,
                createTask = offline.createTask,
                createMemory = offline.createMemory,
                requestBriefing = offline.requestBriefing,
                requestScene = offline.requestScene,
            )
            is OfflineResult.NeedsCloud -> {
                if (online) {
                    val engine = if (offline.webSearchQuery != null) RouteEngine.WEB else RouteEngine.CLOUD
                    RouteOutcome.StreamCloud(
                        engine = engine,
                        webSearchAction = offline.webSearchQuery?.let { PendingAction.WebSearch(it) },
                    )
                } else {
                    if (offline.webSearchQuery != null) {
                        RouteOutcome.HandledOffline(
                            text = "Offline or Strict Local mode is active, so live search is paused for \"${offline.webSearchQuery}\".",
                            engine = RouteEngine.OFFLINE,
                        )
                    } else {
                        RouteOutcome.HandledOffline(
                            text = "Offline / Strict Local mode is active. Try local commands like \"daily briefing\", \"turn on flashlight\", \"play music\", \"morning mode\", \"remember that ...\", or \"call Mom\".",
                            engine = RouteEngine.OFFLINE,
                        )
                    }
                }
            }
        }
    }

    suspend fun streamCloud(
        prompt: String,
        imageBitmap: Bitmap?,
        history: List<ChatMessageEntity>,
        memories: List<MemoryEntity>,
        settings: AssistantSettings,
        onPartial: (String) -> Unit,
    ): String = geminiService.streamReply(
        prompt = prompt,
        imageBitmap = imageBitmap,
        historyMessages = history,
        memories = memories,
        settings = settings,
        onPartial = onPartial,
    )
}
