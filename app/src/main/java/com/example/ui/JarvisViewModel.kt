package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiRouter
import com.example.ai.AppLauncher
import com.example.ai.DeviceController
import com.example.ai.DeviceDiagnostics
import com.example.ai.GeminiService
import com.example.ai.GuardrailsEngine
import com.example.ai.JarvisScene
import com.example.ai.NetworkMonitor
import com.example.ai.PendingAction
import com.example.ai.RouteOutcome
import com.example.ai.SceneEngine
import com.example.ai.SceneUndoSnapshot
import com.example.ai.VoiceManager
import com.example.ai.VoiceState
import com.example.data.local.AuditLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.data.prefs.AiMode
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.GuardrailMode
import com.example.data.prefs.PrivacyMode
import com.example.data.prefs.SettingsStore
import com.example.data.prefs.VoiceTone
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.JarvisRepository
import com.example.notifications.ReminderScheduler
import com.example.ui.components.JarvisTab
import com.example.ui.components.stripMarkdownForSpeech
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "JarvisViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class JarvisViewModel @JvmOverloads constructor(
    application: Application,
    private val currentUserId: String? = null,
    private val firestoreSyncRepository: FirestoreSyncRepository? = null,
) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val db = JarvisDatabase.getInstance(context)
    private val repository = JarvisRepository(db.jarvisDao(), SettingsStore(context))
    private val networkMonitor = NetworkMonitor(context)
    private val aiRouter = AiRouter(context, networkMonitor, GeminiService())

    val voiceManager = VoiceManager(
        context = context,
        onWakeWordTriggered = {
            _showAppsScreen.value = false
            _snackbarMessage.value = settings.value.wakeGreeting.ifBlank { "Yes boss" }
        },
        onFinalTranscript = { spokenText ->
            submitPrompt(spokenText, navigateToChat = true, speakReply = true)
        },
    )

    val voiceState: StateFlow<VoiceState> = voiceManager.state

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), networkMonitor.isCurrentlyOnline())

    val settings: StateFlow<AssistantSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantSettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestMessage: StateFlow<ChatMessageEntity?> = repository.latestMessage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val notes: StateFlow<List<NoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = repository.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskEntity>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _diagnostics = MutableStateFlow(DeviceController.readDiagnostics(context))
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    private val _torchOn = MutableStateFlow(DeviceController.isTorchOn)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _pendingScene = MutableStateFlow<JarvisScene?>(null)
    val pendingScene: StateFlow<JarvisScene?> = _pendingScene.asStateFlow()

    private val _lastSceneUndo = MutableStateFlow<SceneUndoSnapshot?>(null)
    val lastSceneUndo: StateFlow<SceneUndoSnapshot?> = _lastSceneUndo.asStateFlow()

    private val _currentTab = MutableStateFlow(JarvisTab.HOME)
    val currentTab: StateFlow<JarvisTab> = _currentTab.asStateFlow()

    private val _showAppsScreen = MutableStateFlow(false)
    val showAppsScreen: StateFlow<Boolean> = _showAppsScreen.asStateFlow()

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    val currentMessages: StateFlow<List<ChatMessageEntity>> = _activeSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.messagesForSession(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _streamingMessageId = MutableStateFlow<Long?>(null)
    val streamingMessageId: StateFlow<Long?> = _streamingMessageId.asStateFlow()

    private val _pendingAction = MutableStateFlow<PendingAction?>(null)
    val pendingAction: StateFlow<PendingAction?> = _pendingAction.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<Uri?>(null)
    val attachedImageUri: StateFlow<Uri?> = _attachedImageUri.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _lastSpokenReply = MutableStateFlow<String?>(null)
    val lastSpokenReply: StateFlow<String?> = _lastSpokenReply.asStateFlow()

    private val _needsNotificationPermissionForReminder = MutableStateFlow(false)
    val needsNotificationPermissionForReminder: StateFlow<Boolean> =
        _needsNotificationPermissionForReminder.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow<String?>(null)
    val cloudSyncStatus: StateFlow<String?> = _cloudSyncStatus.asStateFlow()

    private var activeGenerationJob: Job? = null

    init {
        viewModelScope.launch {
            sessions.collect { list ->
                if (_activeSessionId.value == null && list.isNotEmpty()) {
                    _activeSessionId.value = list.first().id
                }
            }
        }
        viewModelScope.launch {
            settings.collect { current ->
                voiceManager.setVoiceProfile(
                    tone = current.voiceTone,
                    preferredVoiceName = current.preferredVoiceName,
                    pitchMultiplier = current.voicePitch,
                    speechRateMultiplier = current.voiceSpeechRate,
                )
                voiceManager.setWakeGreeting(current.wakeGreeting)
            }
        }
    }

    fun toggleAppConnectsEnabled(enabled: Boolean) {
        updateSettings { current -> current.copy(appConnectsEnabled = enabled) }
        _snackbarMessage.value = if (enabled) {
            "App connects enabled."
        } else {
            "App connects turned off — JARVIS won't open other apps."
        }
    }

    fun toggleConnectedApp(appId: String, enabled: Boolean) {
        updateSettings { current ->
            val updated = if (enabled) current.connectedApps + appId else current.connectedApps - appId
            current.copy(connectedApps = updated)
        }
    }

    fun selectTab(tab: JarvisTab) {
        _showAppsScreen.value = false
        _currentTab.value = tab
    }

    fun openAppsLauncher() {
        _showAppsScreen.value = true
    }

    fun closeAppsLauncher() {
        _showAppsScreen.value = false
    }

    fun handleBack(): Boolean {
        if (_showAppsScreen.value) {
            _showAppsScreen.value = false
            return true
        }
        if (_currentTab.value != JarvisTab.HOME) {
            _currentTab.value = JarvisTab.HOME
            return true
        }
        return false
    }

    fun startNewChat() {
        viewModelScope.launch {
            val id = repository.createSession("New conversation")
            _activeSessionId.value = id
            _showAppsScreen.value = false
            _currentTab.value = JarvisTab.CHAT
        }
    }

    fun selectSession(id: Long) {
        _activeSessionId.value = id
        _showAppsScreen.value = false
        _currentTab.value = JarvisTab.CHAT
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch {
            repository.deleteSession(id)
            if (_activeSessionId.value == id) {
                val remaining = sessions.value.filterNot { it.id == id }
                _activeSessionId.value = remaining.firstOrNull()?.id
            }
        }
    }

    fun renameSession(id: Long, newTitle: String) {
        val cleaned = newTitle.trim().take(60)
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.updateSessionMeta(id, cleaned)
            _snackbarMessage.value = "Conversation renamed."
        }
    }

    fun setAiMode(mode: AiMode) {
        updateSettings { it.copy(aiMode = mode) }
    }

    fun attachImage(uri: Uri?) {
        _attachedImageUri.value = uri
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showNotice(message: String) {
        _snackbarMessage.value = message
    }

    fun requestLaunch(action: PendingAction) {
        if (action is PendingAction.OpenApp && !settings.value.appConnectsEnabled) {
            _snackbarMessage.value = "App connects are turned off in Settings."
            return
        }
        if (action.isImmediateLaunch()) {
            executeActionNow(action)
            return
        }
        _pendingAction.value = action
    }

    private fun PendingAction.isImmediateLaunch(): Boolean =
        this is PendingAction.OpenApp ||
            this is PendingAction.OpenExternalApp ||
            this is PendingAction.OpenDeviceSetting ||
            this is PendingAction.PlayMusic

    private fun executeActionNow(action: PendingAction) {
        AppLauncher.execute(context, action)
            .onSuccess { msg ->
                _snackbarMessage.value = msg
                viewModelScope.launch {
                    repository.logAudit("TOOL", describeAuditAction(action), "EXECUTED")
                }
            }
            .onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to open external app."
                viewModelScope.launch {
                    repository.logAudit("TOOL", "Failed ${describeAuditAction(action)}", "FAILED")
                }
            }
    }

    fun dismissPendingAction() {
        _pendingAction.value = null
    }

    fun confirmPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        if (action is PendingAction.OpenApp && !settings.value.appConnectsEnabled) {
            _snackbarMessage.value = "App connects are turned off in Settings."
            viewModelScope.launch {
                repository.logAudit("TOOL", "Blocked OpenApp(${action.app.label}): App Connects off", "BLOCKED")
            }
            return
        }
        val result = AppLauncher.execute(context, action)
        result.onSuccess { msg ->
            _snackbarMessage.value = msg
            viewModelScope.launch {
                repository.logAudit("TOOL", describeAuditAction(action), "EXECUTED")
            }
        }.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Unable to open external app."
            viewModelScope.launch {
                repository.logAudit("TOOL", "Failed ${describeAuditAction(action)}", "FAILED")
            }
        }
    }

    private fun describeAuditAction(action: PendingAction): String = when (action) {
        is PendingAction.OpenApp -> "Opened app ${action.app.label}"
        is PendingAction.SetAlarm -> "Set alarm %02d:%02d".format(action.hour, action.minute)
        is PendingAction.SetTimer -> "Set timer ${action.seconds}s"
        is PendingAction.WebSearch -> "Web search: ${action.query.take(60)}"
        is PendingAction.CallNumber -> "Call ${action.name} (${action.phoneNumber})"
        is PendingAction.WhatsAppChat -> "WhatsApp ${action.name}"
        is PendingAction.PlayMusic -> "Play music: ${action.query.take(60)}"
        is PendingAction.OpenDeviceSetting -> "Open ${action.label}"
        is PendingAction.OpenExternalApp -> "Opened app ${action.label}"
    }

    fun refreshDiagnostics() {
        _diagnostics.value = DeviceController.readDiagnostics(context)
        _torchOn.value = DeviceController.isTorchOn
    }

    fun toggleTorch() {
        val res = DeviceController.toggleTorch(context)
        _torchOn.value = DeviceController.isTorchOn
        res.onSuccess { msg ->
            _snackbarMessage.value = msg
            viewModelScope.launch {
                repository.logAudit("DEVICE", msg, "EXECUTED")
            }
        }.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Flashlight unavailable."
            viewModelScope.launch {
                repository.logAudit("DEVICE", "Flashlight toggle failed", "FAILED")
            }
        }
    }

    fun controlMusic(action: String) {
        val res = when (action) {
            "next" -> DeviceController.nextTrack(context)
            "prev" -> DeviceController.previousTrack(context)
            else -> DeviceController.playPauseMusic(context)
        }
        res.onSuccess { msg ->
            _snackbarMessage.value = msg
            viewModelScope.launch {
                repository.logAudit("MEDIA", msg, "EXECUTED")
            }
        }.onFailure { err ->
            _snackbarMessage.value = err.localizedMessage ?: "Music control failed."
        }
    }

    fun openSystemSetting(settingsAction: String, label: String) {
        DeviceController.openSystemSettings(context, settingsAction, label)
            .onSuccess { msg ->
                _snackbarMessage.value = msg
                viewModelScope.launch {
                    repository.logAudit("DEVICE", msg, "EXECUTED")
                }
            }
            .onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to open $label."
            }
    }

    fun addMemory(content: String, category: String = "Preference") {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.addMemory(cleaned, category)
            repository.logAudit("MEMORY", "Saved memory: ${cleaned.take(80)}", "EXECUTED")
            _snackbarMessage.value = "Saved to Smart Memory."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteMemory(id)
            repository.logAudit("MEMORY", "Deleted memory #$id", "EXECUTED")
        }
    }

    fun setGuardrailMode(mode: GuardrailMode) {
        updateSettings { it.copy(guardrailMode = mode) }
        viewModelScope.launch {
            repository.logAudit("SECURITY", "Guardrail mode set to ${mode.label}", "EXECUTED")
        }
        _snackbarMessage.value = "Guardrails: ${mode.label} mode."
    }

    fun setPrivacyMode(mode: PrivacyMode) {
        updateSettings {
            it.copy(
                privacyMode = mode,
                offlineOnlyMode = if (mode == PrivacyMode.STRICT_LOCAL) true else it.offlineOnlyMode,
            )
        }
        viewModelScope.launch {
            repository.logAudit("SECURITY", "Privacy mode set to ${mode.label}", "EXECUTED")
        }
        _snackbarMessage.value = "Privacy: ${mode.label} mode."
    }

    fun runDailyBriefing(navigateToChat: Boolean = true, speakReply: Boolean = false) {
        viewModelScope.launch {
            val diag = DeviceController.readDiagnostics(context)
            _diagnostics.value = diag
            val memList = repository.getAllMemoriesSnapshot()
            val briefing = SceneEngine.buildDailyBriefing(
                settings = settings.value,
                diagnostics = diag,
                tasks = tasks.value,
                reminders = reminders.value,
                notes = notes.value,
                memories = memList,
            )
            val sessionId = _activeSessionId.value ?: repository.createSession("Daily Briefing")
                .also { _activeSessionId.value = it }
            repository.addMessage(
                sessionId = sessionId,
                role = "assistant",
                content = briefing,
                source = "OFFLINE",
            )
            repository.logAudit("BRIEFING", "Generated context-aware daily briefing", "EXECUTED")
            if (navigateToChat) {
                _showAppsScreen.value = false
                _currentTab.value = JarvisTab.CHAT
            }
            if (speakReply || settings.value.ttsEnabled) {
                val current = settings.value
                voiceManager.speak(
                    stripMarkdownForSpeech(briefing),
                    current.voiceTone,
                    current.preferredVoiceName,
                    current.voicePitch,
                    current.voiceSpeechRate,
                )
            }
        }
    }

    fun requestScenePreview(scene: JarvisScene) {
        _pendingScene.value = scene
    }

    fun dismissScenePreview() {
        _pendingScene.value = null
    }

    fun confirmScene(scene: JarvisScene) {
        _pendingScene.value = null
        viewModelScope.launch {
            val current = settings.value
            val prevTorch = DeviceController.isTorchOn
            _lastSceneUndo.value = SceneUndoSnapshot(
                sceneLabel = scene.label,
                previousPrivacyMode = current.privacyMode,
                previousOfflineOnly = current.offlineOnlyMode,
                previousTorchOn = prevTorch,
            )

            repository.updateSettings {
                it.copy(
                    privacyMode = scene.targetPrivacyMode,
                    offlineOnlyMode = scene.targetOfflineOnly,
                )
            }
            if (DeviceController.isTorchAvailable(context) && prevTorch != scene.targetTorchOn) {
                DeviceController.setTorch(context, scene.targetTorchOn)
                _torchOn.value = DeviceController.isTorchOn
            }
            repository.logAudit("SCENE", "Executed ${scene.label} scene", "EXECUTED")

            var haSuffix = ""
            if (current.homeAssistantEnabled && current.homeAssistantUrl.isNotBlank()) {
                val haRes = SceneEngine.triggerHomeAssistantScene(
                    baseUrl = current.homeAssistantUrl,
                    entityId = scene.haSceneEntityId,
                )
                haRes.onSuccess {
                    haSuffix = " • Home Assistant synced"
                    repository.logAudit("SMARTHOME", "Triggered ${scene.haSceneEntityId}", "EXECUTED")
                }.onFailure { err ->
                    haSuffix = " • HA offline"
                    repository.logAudit(
                        "SMARTHOME",
                        "HA ${scene.haSceneEntityId} failed: ${err.localizedMessage ?: "error"}",
                        "FAILED",
                    )
                }
            }

            _snackbarMessage.value = "${scene.label} scene active$haSuffix. Tap Undo in Control Hub to revert."
            refreshDiagnostics()
            if (scene == JarvisScene.MORNING) {
                runDailyBriefing(navigateToChat = true, speakReply = false)
            }
        }
    }

    fun undoLastScene() {
        val snap = _lastSceneUndo.value ?: return
        _lastSceneUndo.value = null
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    privacyMode = snap.previousPrivacyMode,
                    offlineOnlyMode = snap.previousOfflineOnly,
                )
            }
            if (DeviceController.isTorchAvailable(context)) {
                DeviceController.setTorch(context, snap.previousTorchOn)
                _torchOn.value = DeviceController.isTorchOn
            }
            repository.logAudit("SCENE", "Undid ${snap.sceneLabel} scene", "UNDONE")
            _snackbarMessage.value = "Reverted ${snap.sceneLabel} scene."
            refreshDiagnostics()
        }
    }

    fun toggleVoiceListening() {
        if (voiceState.value.isSpeaking) {
            voiceManager.stopSpeaking()
            return
        }
        if (voiceState.value.isListening) {
            voiceManager.stopListening()
        } else {
            voiceManager.startListening()
        }
    }

    fun startVoiceListening() {
        voiceManager.startListening()
    }

    fun syncWakeWordState(enabled: Boolean, inForeground: Boolean) {
        voiceManager.configureWakeWord(enabled, inForeground)
    }

    fun speakText(text: String) {
        val current = settings.value
        val cleanText = stripMarkdownForSpeech(text)
        if (cleanText.isNotEmpty()) {
            voiceManager.speak(
                cleanText,
                current.voiceTone,
                current.preferredVoiceName,
                current.voicePitch,
                current.voiceSpeechRate,
            )
        }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun stopGenerating() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _isThinking.value = false
        _streamingMessageId.value = null
        _snackbarMessage.value = "Generation stopped."
    }

    fun saveReplyAsNote(content: String) {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return
        val firstLine = stripMarkdownForSpeech(cleaned.lineSequence().firstOrNull { it.isNotBlank() } ?: "AI Note")
        val title = firstLine.split(" ").take(6).joinToString(" ").take(56).ifBlank { "AI Note" }
        addNote(title = title, body = cleaned, category = "AI Reply")
    }

    fun clearVoiceError() {
        voiceManager.clearError()
    }

    fun testVoice() {
        val current = settings.value
        voiceManager.speak(
            "Hi ${current.userName}, I'm ready. Let me know what you need and I'll take care of it.",
            current.voiceTone,
            current.preferredVoiceName,
            current.voicePitch,
            current.voiceSpeechRate,
        )
    }

    fun addQuickContact(name: String, phoneNumber: String) {
        val cleanName = name.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanName.isEmpty() || cleanPhone.isEmpty()) return
        updateSettings { current ->
            val newContact = com.example.data.prefs.QuickContact(
                id = java.util.UUID.randomUUID().toString(),
                name = cleanName,
                phoneNumber = cleanPhone,
            )
            current.copy(quickContacts = current.quickContacts + newContact)
        }
        _snackbarMessage.value = "Added $cleanName to Direct Call contacts."
    }

    fun deleteQuickContact(id: String) {
        updateSettings { current ->
            current.copy(quickContacts = current.quickContacts.filterNot { it.id == id })
        }
    }

    fun callQuickContact(contact: com.example.data.prefs.QuickContact) {
        val directAllowed = settings.value.directCallEnabled && AppLauncher.hasCallPermission(context)
        val action = PendingAction.CallNumber(
            name = contact.name,
            phoneNumber = contact.phoneNumber,
            directCall = directAllowed,
        )
        if (directAllowed) {
            AppLauncher.execute(context, action)
                .onSuccess { _snackbarMessage.value = it }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Unable to call." }
        } else {
            _pendingAction.value = action
        }
    }

    fun regenerateReply(assistantMessage: ChatMessageEntity) {
        if (_isThinking.value) return
        val sessionId = assistantMessage.sessionId
        viewModelScope.launch {
            val history = repository.getMessagesSnapshot(sessionId)
            val index = history.indexOfFirst { it.id == assistantMessage.id }
            if (index <= 0) return@launch
            val userPrompt = history.subList(0, index).lastOrNull { it.role == "user" } ?: return@launch
            repository.deleteMessagesFrom(sessionId, assistantMessage.id)
            streamPromptIntoSession(
                sessionId = sessionId,
                displayPrompt = userPrompt.content,
                imageUri = null,
                insertUserMessage = false,
                speakReply = false,
            )
        }
    }

    fun editAndResend(userMessage: ChatMessageEntity, newPrompt: String) {
        val cleaned = newPrompt.trim()
        if (cleaned.isEmpty() || _isThinking.value) return
        val sessionId = userMessage.sessionId
        viewModelScope.launch {
            repository.deleteMessagesFrom(sessionId, userMessage.id)
            streamPromptIntoSession(
                sessionId = sessionId,
                displayPrompt = cleaned,
                imageUri = null,
                insertUserMessage = true,
                speakReply = false,
            )
        }
    }

    fun submitPrompt(
        rawText: String,
        navigateToChat: Boolean = false,
        speakReply: Boolean = false,
    ) {
        val prompt = rawText.trim()
        val imageUri = _attachedImageUri.value
        if (prompt.isEmpty() && imageUri == null) return

        val displayPrompt = if (prompt.isEmpty()) "Analyze this attached image" else prompt
        _attachedImageUri.value = null
        if (navigateToChat) {
            _showAppsScreen.value = false
            _currentTab.value = JarvisTab.CHAT
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            val sessionId = _activeSessionId.value ?: repository.createSession(
                displayPrompt.take(36),
            ).also { _activeSessionId.value = it }

            streamPromptIntoSession(
                sessionId = sessionId,
                displayPrompt = displayPrompt,
                imageUri = imageUri,
                insertUserMessage = true,
                speakReply = speakReply,
            )
        }
    }

    private suspend fun streamPromptIntoSession(
        sessionId: Long,
        displayPrompt: String,
        imageUri: Uri?,
        insertUserMessage: Boolean,
        speakReply: Boolean,
    ) {
        val currentSettings = settings.value
        val existingHistory = repository.getMessagesSnapshot(sessionId)

        // Run independent Guardrails Engine before storing/routing prompt
        val inputGuard = GuardrailsEngine.scan(displayPrompt, currentSettings.guardrailMode)
        if (inputGuard.findings.isNotEmpty()) {
            val foundText = inputGuard.findings.joinToString(", ")
            val status = when {
                inputGuard.blocked -> "BLOCKED"
                inputGuard.redacted -> "REDACTED"
                else -> "WARNED"
            }
            repository.logAudit("GUARDRAIL", "Input flagged ($foundText)", status)
            if (inputGuard.blocked) {
                if (insertUserMessage) {
                    repository.addMessage(
                        sessionId = sessionId,
                        role = "assistant",
                        content = "Blocked by Security Guardrails (Block mode). Detected: $foundText. Remove sensitive data or switch Guardrails to Warn/Redact in Settings.",
                        source = "SECURITY",
                    )
                }
                _snackbarMessage.value = "Blocked by Guardrails ($foundText)."
                return
            } else if (inputGuard.redacted) {
                _snackbarMessage.value = "Guardrails redacted: $foundText"
            } else {
                _snackbarMessage.value = "Guardrails warning: $foundText detected"
            }
        }

        val effectivePrompt = if (inputGuard.redacted) inputGuard.sanitizedText else displayPrompt

        if (insertUserMessage) {
            if (existingHistory.isEmpty()) {
                repository.updateSessionMeta(sessionId, effectivePrompt.take(36))
            }
            repository.addMessage(
                sessionId = sessionId,
                role = "user",
                content = effectivePrompt,
                source = "USER",
                hasImage = imageUri != null,
            )
        }

        val route = aiRouter.decideRoute(
            input = effectivePrompt,
            hasImage = imageUri != null,
            settings = currentSettings,
        )

        when (route) {
            is RouteOutcome.HandledOffline -> {
                _torchOn.value = DeviceController.isTorchOn
                route.createNote?.let { (title, body) ->
                    repository.addNote(title, body, category = "Voice Note")
                    repository.logAudit("NOTE", "Saved note: ${title.take(60)}", "EXECUTED")
                }
                route.createReminder?.let { (title, triggerAt) ->
                    val reminderId = repository.addReminder(title, triggerAt)
                    ReminderScheduler.schedule(context, reminderId, title, triggerAt)
                    _needsNotificationPermissionForReminder.value = true
                    repository.logAudit("REMINDER", "Scheduled reminder: ${title.take(60)}", "EXECUTED")
                }
                route.createTask?.let { taskTitle ->
                    repository.addTask(taskTitle, priority = "NORMAL")
                    repository.logAudit("TASK", "Added task: ${taskTitle.take(60)}", "EXECUTED")
                }
                route.createMemory?.let { memoryFact ->
                    repository.addMemory(memoryFact, category = "Voice Memory")
                    repository.logAudit("MEMORY", "Remembered: ${memoryFact.take(80)}", "EXECUTED")
                }
                if (route.requestBriefing) {
                    runDailyBriefing(navigateToChat = false, speakReply = speakReply)
                    return
                }
                route.requestScene?.let { scene ->
                    _pendingScene.value = scene
                    repository.logAudit("SCENE", "Previewed ${scene.label} scene", "EXECUTED")
                }
                repository.addMessage(
                    sessionId = sessionId,
                    role = "assistant",
                    content = route.text,
                    source = route.engine.name,
                )
                _lastSpokenReply.value = route.text
                if (speakReply || currentSettings.ttsEnabled) {
                    voiceManager.speak(
                        stripMarkdownForSpeech(route.text),
                        currentSettings.voiceTone,
                        currentSettings.preferredVoiceName,
                        currentSettings.voicePitch,
                        currentSettings.voiceSpeechRate,
                    )
                }
                route.pendingAction?.let { action ->
                    if (route.executeImmediately || action.isImmediateLaunch()) {
                        executeActionNow(action)
                    } else {
                        _pendingAction.value = action
                    }
                }
            }

            is RouteOutcome.StreamCloud -> {
                _isThinking.value = true
                val placeholderId = repository.addMessage(
                    sessionId = sessionId,
                    role = "assistant",
                    content = "",
                    source = route.engine.name,
                )
                _streamingMessageId.value = placeholderId
                var lastPartial = ""
                try {
                    val bitmap = imageUri?.let { loadScaledBitmap(it) }
                    val memList = repository.getAllMemoriesSnapshot()
                    val finalReply = aiRouter.streamCloud(
                        prompt = effectivePrompt,
                        imageBitmap = bitmap,
                        history = existingHistory,
                        memories = memList,
                        settings = currentSettings,
                    ) { partial ->
                        lastPartial = partial
                        viewModelScope.launch {
                            repository.updateMessage(placeholderId, partial, route.engine.name)
                        }
                    }

                    if (finalReply.isNotBlank()) {
                        val outputGuard = GuardrailsEngine.scan(finalReply, currentSettings.guardrailMode)
                        val safeReply = if (outputGuard.redacted) outputGuard.sanitizedText else finalReply
                        if (outputGuard.findings.isNotEmpty()) {
                            repository.logAudit(
                                "GUARDRAIL",
                                "Output flagged (${outputGuard.findings.joinToString(", ")})",
                                if (outputGuard.redacted) "REDACTED" else "WARNED",
                            )
                        }
                        repository.updateMessage(placeholderId, safeReply, route.engine.name)
                        _lastSpokenReply.value = safeReply
                        if (speakReply || currentSettings.ttsEnabled) {
                            voiceManager.speak(
                                stripMarkdownForSpeech(safeReply),
                                currentSettings.voiceTone,
                                currentSettings.preferredVoiceName,
                                currentSettings.voicePitch,
                                currentSettings.voiceSpeechRate,
                            )
                        }
                    } else {
                        repository.updateMessage(
                            placeholderId,
                            "Cloud AI returned an empty response. Please try again.",
                            "ERROR",
                        )
                    }

                    route.webSearchAction?.let { webAction ->
                        _pendingAction.value = webAction
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(TAG, "Cloud AI timed out", e)
                    repository.updateMessage(
                        placeholderId,
                        "Cloud AI timed out. Please try again or switch to Fast mode.",
                        "ERROR",
                    )
                } catch (e: CancellationException) {
                    if (lastPartial.isBlank()) {
                        repository.updateMessage(placeholderId, "Generation stopped.", "OFFLINE")
                    }
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Cloud AI request failed", e)
                    repository.updateMessage(
                        placeholderId,
                        e.localizedMessage ?: "Cloud AI request failed. Check your connection.",
                        "ERROR",
                    )
                } finally {
                    _isThinking.value = false
                    _streamingMessageId.value = null
                    activeGenerationJob = null
                }
            }
        }
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = 1024
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        }.getOrNull()
    }

    // Offline Personal Task Manager actions (with optional encrypted auto-cloud sync when signed in)
    fun addNote(title: String, body: String, category: String) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            val cleanTitle = title.ifBlank { "Untitled Note" }
            val id = repository.addNote(cleanTitle, body, category)
            _snackbarMessage.value = "Note saved offline."
            autoSyncIfEnabled { repo ->
                repo.syncNote(NoteEntity(id = id, title = cleanTitle, body = body, category = category))
            }
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
            autoSyncIfEnabled { repo -> repo.deleteRecord("notes", "note", id) }
        }
    }

    fun addReminder(title: String, triggerAtMillis: Long) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.addReminder(title, triggerAtMillis)
            ReminderScheduler.schedule(context, id, title, triggerAtMillis)
            _needsNotificationPermissionForReminder.value = true
            _snackbarMessage.value = "Reminder scheduled offline."
            autoSyncIfEnabled { repo ->
                repo.syncReminder(ReminderEntity(id = id, title = title, triggerAtMillis = triggerAtMillis, isCompleted = false))
            }
        }
    }

    fun clearReminderPermissionPrompt() {
        _needsNotificationPermissionForReminder.value = false
    }

    fun toggleReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val next = !reminder.isCompleted
            repository.setReminderCompleted(reminder.id, next)
            if (next) {
                ReminderScheduler.cancel(context, reminder.id)
            } else {
                ReminderScheduler.schedule(context, reminder.id, reminder.title, reminder.triggerAtMillis)
            }
            autoSyncIfEnabled { repo -> repo.syncReminder(reminder.copy(isCompleted = next)) }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancel(context, id)
            repository.deleteReminder(id)
            autoSyncIfEnabled { repo -> repo.deleteRecord("reminders", "rem", id) }
        }
    }

    fun addTask(title: String, priority: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = repository.addTask(title, priority)
            _snackbarMessage.value = "Task added offline."
            autoSyncIfEnabled { repo ->
                repo.syncTask(TaskEntity(id = id, title = title, priority = priority, isDone = false))
            }
        }
    }

    fun toggleTask(task: TaskEntity) {
        viewModelScope.launch {
            val next = !task.isDone
            repository.setTaskDone(task.id, next)
            autoSyncIfEnabled { repo -> repo.syncTask(task.copy(isDone = next)) }
        }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch {
            repository.deleteTask(id)
            autoSyncIfEnabled { repo -> repo.deleteRecord("tasks", "task", id) }
        }
    }

    private suspend fun autoSyncIfEnabled(block: suspend (FirestoreSyncRepository) -> Result<Unit>) {
        val repo = firestoreSyncRepository ?: return
        if (currentUserId.isNullOrBlank() || !settings.value.autoCloudSync) return
        val res = block(repo)
        if (res.isSuccess) {
            repository.updateSettings { it.copy(lastBackupMillis = System.currentTimeMillis()) }
        }
    }

    // Settings updates
    fun updateSettings(transform: (AssistantSettings) -> AssistantSettings) {
        viewModelScope.launch {
            repository.updateSettings(transform)
        }
    }

    // Google Account Cloud Backup, Restore & Security Wipe
    fun toggleAutoCloudSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoCloudSync = enabled) }
            val repo = firestoreSyncRepository
            if (currentUserId != null && repo != null) {
                val updated = settings.value.copy(autoCloudSync = enabled)
                repo.upsertUserProfile(updated)
            }
        }
    }

    fun backupToCloud() {
        val repo = firestoreSyncRepository
        if (currentUserId.isNullOrBlank() || repo == null) {
            _snackbarMessage.value = "Sign in with Google to back up your data."
            return
        }
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            _cloudSyncStatus.value = "Encrypting and uploading backup..."
            try {
                val currentSettings = settings.value
                val notesList = repository.getAllNotesSnapshot()
                val remindersList = repository.getAllRemindersSnapshot()
                val tasksList = repository.getAllTasksSnapshot()
                val result = repo.backupAll(currentSettings, notesList, remindersList, tasksList)
                result.onSuccess { summary ->
                    val now = System.currentTimeMillis()
                    repository.updateSettings { it.copy(lastBackupMillis = now) }
                    val msg = "Backed up ${summary.notesCount} notes, ${summary.remindersCount} reminders, ${summary.tasksCount} tasks."
                    _cloudSyncStatus.value = msg
                    _snackbarMessage.value = msg
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Cloud backup failed. Check your connection."
                    _cloudSyncStatus.value = msg
                    _snackbarMessage.value = msg
                }
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun restoreFromCloud() {
        val repo = firestoreSyncRepository
        if (currentUserId.isNullOrBlank() || repo == null) {
            _snackbarMessage.value = "Sign in with Google to restore your backup."
            return
        }
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            _cloudSyncStatus.value = "Checking cloud backup..."
            try {
                val result = repo.fetchAllBackup()
                result.onSuccess { snapshot ->
                    val hasAny = snapshot.profile != null ||
                        snapshot.notes.isNotEmpty() ||
                        snapshot.reminders.isNotEmpty() ||
                        snapshot.tasks.isNotEmpty()
                    if (!hasAny) {
                        val msg = "No cloud backup found for this Google account yet."
                        _cloudSyncStatus.value = msg
                        _snackbarMessage.value = msg
                        return@onSuccess
                    }

                    // Cancel existing local reminder alarms before replacing records
                    repository.getAllRemindersSnapshot().forEach { rem ->
                        ReminderScheduler.cancel(context, rem.id)
                    }

                    val restoredNotes = snapshot.notes.map { n ->
                        NoteEntity(
                            title = n.title.ifBlank { "Untitled Note" },
                            body = n.body,
                            category = n.category.ifBlank { "General" },
                            updatedAt = n.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                        )
                    }
                    val restoredReminders = snapshot.reminders.map { r ->
                        ReminderEntity(
                            title = r.title.ifBlank { "Reminder" },
                            triggerAtMillis = r.triggerAtMillis,
                            isCompleted = r.completed,
                            createdAt = r.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        )
                    }
                    val restoredTasks = snapshot.tasks.map { t ->
                        val safePriority = t.priority.uppercase().let {
                            if (it in setOf("HIGH", "NORMAL", "LOW")) it else "NORMAL"
                        }
                        TaskEntity(
                            title = t.title.ifBlank { "Task" },
                            priority = safePriority,
                            isDone = t.done,
                            createdAt = t.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        )
                    }

                    val insertedReminders = repository.replaceLocalRecords(
                        notes = restoredNotes,
                        reminders = restoredReminders,
                        tasks = restoredTasks,
                    )
                    insertedReminders.filter { !it.isCompleted && it.triggerAtMillis > System.currentTimeMillis() }
                        .forEach { rem ->
                            ReminderScheduler.schedule(context, rem.id, rem.title, rem.triggerAtMillis)
                        }

                    snapshot.profile?.let { profile ->
                        val tone = VoiceTone.entries.firstOrNull { it.name == profile.voiceTone }
                            ?: VoiceTone.NATURAL_MALE
                        repository.updateSettings { local ->
                            local.copy(
                                userName = profile.displayName.ifBlank { local.userName },
                                voiceTone = tone,
                                preferredVoiceName = profile.preferredVoiceName,
                                friendlyLevel = profile.friendlyLevel.toFloat().coerceIn(0f, 1f),
                                formalLevel = profile.formalLevel.toFloat().coerceIn(0f, 1f),
                                creativeLevel = profile.creativeLevel.toFloat().coerceIn(0f, 1f),
                                ttsEnabled = profile.ttsEnabled,
                                wakeWordEnabled = profile.wakeWordEnabled,
                                backgroundWakeEnabled = profile.backgroundWakeEnabled,
                                offlineOnlyMode = profile.offlineOnlyMode,
                                interestTech = profile.interestTech,
                                interestProductivity = profile.interestProductivity,
                                dailyRoutineOptimization = profile.dailyRoutineOptimization,
                                connectedApps = if (profile.connectedApps.isEmpty()) local.connectedApps else profile.connectedApps.toSet(),
                                autoCloudSync = profile.autoCloudSync,
                                lastBackupMillis = System.currentTimeMillis(),
                            )
                        }
                    }

                    val msg = "Restored ${restoredNotes.size} notes, ${restoredReminders.size} reminders, ${restoredTasks.size} tasks."
                    _cloudSyncStatus.value = msg
                    _snackbarMessage.value = msg
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to restore cloud backup."
                    _cloudSyncStatus.value = msg
                    _snackbarMessage.value = msg
                }
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun deleteCloudData() {
        val repo = firestoreSyncRepository
        if (currentUserId.isNullOrBlank() || repo == null) {
            _snackbarMessage.value = "Sign in with Google first."
            return
        }
        if (_isSyncingCloud.value) return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            _cloudSyncStatus.value = "Deleting cloud records..."
            try {
                repo.deleteAllUserCloudData()
                    .onSuccess {
                        repository.updateSettings { it.copy(lastBackupMillis = 0L) }
                        val msg = "Cloud backup deleted permanently."
                        _cloudSyncStatus.value = msg
                        _snackbarMessage.value = msg
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Unable to delete cloud backup."
                        _cloudSyncStatus.value = msg
                        _snackbarMessage.value = msg
                    }
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    suspend fun clearLocalDataSuspend() {
        repository.getAllRemindersSnapshot().forEach { rem ->
            ReminderScheduler.cancel(context, rem.id)
        }
        repository.clearAllLocalData()
        _activeSessionId.value = null
        _attachedImageUri.value = null
        _cloudSyncStatus.value = null
    }

    fun clearLocalData() {
        viewModelScope.launch {
            clearLocalDataSuspend()
            _snackbarMessage.value = "All local device data cleared securely."
        }
    }

    override fun onCleared() {
        voiceManager.release()
        super.onCleared()
    }
}
