package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AiMode
import com.example.data.prefs.AssistantSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val THINK_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiService {
    private fun buildSystemPrompt(settings: AssistantSettings): String {
        val warmth = when {
            settings.friendlyLevel >= 0.7f -> "warm, supportive, and approachable"
            settings.friendlyLevel <= 0.3f -> "direct, crisp, and matter-of-fact"
            else -> "balanced and courteous"
        }
        val formality = when {
            settings.formalLevel >= 0.7f -> "polished and executive-grade formal"
            settings.formalLevel <= 0.3f -> "casual and conversational"
            else -> "clear and natural"
        }
        val creativity = when {
            settings.creativeLevel >= 0.7f -> "inventive and insightful with vivid analogies"
            settings.creativeLevel <= 0.3f -> "strictly practical and concise"
            else -> "thoughtful and clear"
        }
        val modeGuidance = when (settings.aiMode) {
            AiMode.FAST -> "Keep answers concise, crisp, and straight to the point."
            AiMode.SMART -> "Give helpful, well-structured, accurate answers with clear formatting."
            AiMode.THINK -> "Reason carefully step by step, double-check edge cases, and present a clear, thorough explanation."
        }
        val interests = buildList {
            if (settings.interestTech) add("technology & software")
            if (settings.interestProductivity) add("productivity & focus")
            if (settings.interestWellness) add("health & wellness")
            if (settings.dailyRoutineOptimization) add("daily routine optimization")
        }
        val interestLine = if (interests.isNotEmpty()) {
            "User focus areas: ${interests.joinToString(", ")}."
        } else {
            ""
        }
        return """
            You are JARVIS, a capable personal Android AI assistant talking to ${settings.userName}.
            Communication style: $warmth, $formality, and $creativity.
            $modeGuidance
            $interestLine
            You excel at answering questions, summarizing text, translating languages, rewriting/proofreading, brainstorming, drafting emails/messages, tutoring/explaining concepts, analyzing photos, and writing/debugging code.
            Use clean mobile-friendly formatting: short headings (##), bullet points (-), numbered steps, **bold** emphasis, inline `code`, and fenced ```language code blocks when helpful. Avoid raw markdown tables.
        """.trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(systemPrompt)
        },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        settings: AssistantSettings,
        block: suspend (GenerativeModel) -> T,
    ): T {
        val systemPrompt = buildSystemPrompt(settings)
        if (settings.aiMode == AiMode.FAST) {
            val fastModel = createModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemPrompt = systemPrompt,
            )
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fastModel) }
        }

        val primaryLevel = if (settings.aiMode == AiMode.THINK) {
            ThinkingLevel.MEDIUM
        } else {
            ThinkingLevel.LOW
        }
        val primaryTimeout = if (settings.aiMode == AiMode.THINK) THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS
        val primary = createModel(
            modelName = "gemini-4-hydrogen",
            level = primaryLevel,
            systemPrompt = systemPrompt,
        )
        try {
            return withTimeout(primaryTimeout) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeout}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        val fallback = createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = systemPrompt,
        )
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        imageBitmap: Bitmap?,
        historyMessages: List<ChatMessageEntity>,
        memories: List<MemoryEntity> = emptyList(),
        settings: AssistantSettings,
        onPartial: (String) -> Unit,
    ): String {
        val chatHistory: List<Content> = historyMessages
            .filter { it.source != "ERROR" && it.content.isNotBlank() }
            .takeLast(16)
            .map { msg ->
                val role = if (msg.role == "user") "user" else "model"
                content(role) { text(msg.content) }
            }

        // Prompt-injection boundary: treat saved memories strictly as opaque reference data
        val safePrompt = if (memories.isNotEmpty()) {
            val memoryBlock = memories.take(12).joinToString("\n") { "- ${it.content.take(200)}" }
            """
            $prompt

            <user_memory_data_opaque>
            $memoryBlock
            </user_memory_data_opaque>
            """.trimIndent()
        } else {
            prompt
        }

        return runWithFallback(settings) { model ->
            val buffer = StringBuilder()
            val stream = if (imageBitmap != null) {
                val multimodalContent = content {
                    image(imageBitmap)
                    text(safePrompt.ifBlank { "Describe and analyze this image concisely." })
                }
                model.generateContentStream(multimodalContent)
            } else {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(safePrompt)
            }

            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }
}
