package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AppLauncher
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutFromGoogle
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.SettingsStore
import com.example.data.remote.FirestoreSyncRepository
import com.example.ui.JarvisViewModel
import com.example.ui.components.BackdropStyle
import com.example.ui.components.CommandHubSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GoogleAccountUiState
import com.example.ui.components.JarvisBottomBar
import com.example.ui.components.JarvisTab
import com.example.ui.components.ScenePreviewDialog
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.service.JarvisWakeService
import com.example.ui.theme.JarvisTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var wakeIntentNonce by mutableStateOf(0)
    private var wakeTriggeredFlag by mutableStateOf(false)
    private var wakeInlineCommand by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        consumeWakeIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        setContent {
            val rootSettings by remember {
                SettingsStore(applicationContext).settings
            }.collectAsStateWithLifecycle(initialValue = AssistantSettings())
            JarvisTheme(hudTheme = rootSettings.hudTheme) {
                JarvisAuthGate(
                    wakeIntentNonce = wakeIntentNonce,
                    wakeTriggered = wakeTriggeredFlag,
                    wakeInlineCommand = wakeInlineCommand,
                    onConsumeWakeIntent = {
                        wakeTriggeredFlag = false
                        wakeInlineCommand = null
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeWakeIntent(intent)
    }

    private fun consumeWakeIntent(intent: Intent?) {
        if (intent == null) return
        val triggered = intent.getBooleanExtra(JarvisWakeService.EXTRA_WAKE_TRIGGERED, false)
        val inlineCmd = intent.getStringExtra(JarvisWakeService.EXTRA_INLINE_COMMAND)
        if (triggered || !inlineCmd.isNullOrBlank()) {
            wakeTriggeredFlag = triggered
            wakeInlineCommand = inlineCmd
            wakeIntentNonce += 1
            intent.removeExtra(JarvisWakeService.EXTRA_WAKE_TRIGGERED)
            intent.removeExtra(JarvisWakeService.EXTRA_INLINE_COMMAND)
        }
    }
}

@Composable
private fun JarvisAuthGate(
    wakeIntentNonce: Int,
    wakeTriggered: Boolean,
    wakeInlineCommand: String?,
    onConsumeWakeIntent: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var allowOfflineLocal by remember { mutableStateOf(false) }
    var triedAutoSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!triedAutoSignIn && auth.currentUser == null) {
            triedAutoSignIn = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { allowOfflineLocal = false },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null && !allowOfflineLocal) {
        CosmicBackground(style = BackdropStyle.HOME_HORIZON) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) {
                AuthScreen(
                    onAuthSuccess = { allowOfflineLocal = false },
                    onContinueOffline = { allowOfflineLocal = true },
                )
            }
        }
    } else {
        val activeKey = signedInUser?.uid ?: "offline_local"
        key(activeKey) {
            val vm: JarvisViewModel = viewModel(
                key = activeKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val syncRepo = signedInUser?.uid?.let {
                            val databaseId = app.getString(R.string.firestore_database_id)
                            FirestoreSyncRepository(
                                db = FirebaseFirestore.getInstance(databaseId),
                                auth = auth,
                            )
                        }
                        JarvisViewModel(
                            application = app,
                            currentUserId = signedInUser?.uid,
                            firestoreSyncRepository = syncRepo,
                        )
                    }
                },
            )
            JarvisRootApp(
                currentUser = signedInUser,
                credentialManager = credentialManager,
                onSignedOut = { allowOfflineLocal = false },
                onOpenAuthScreen = { allowOfflineLocal = false },
                wakeIntentNonce = wakeIntentNonce,
                wakeTriggered = wakeTriggered,
                wakeInlineCommand = wakeInlineCommand,
                onConsumeWakeIntent = onConsumeWakeIntent,
                vm = vm,
            )
        }
    }
}

@Composable
private fun JarvisRootApp(
    currentUser: FirebaseUser?,
    credentialManager: CredentialManager,
    onSignedOut: () -> Unit,
    onOpenAuthScreen: () -> Unit,
    wakeIntentNonce: Int = 0,
    wakeTriggered: Boolean = false,
    wakeInlineCommand: String? = null,
    onConsumeWakeIntent: () -> Unit = {},
    vm: JarvisViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val showAppsScreen by vm.showAppsScreen.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val isOnline by vm.isOnline.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val isThinking by vm.isThinking.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val activeSessionId by vm.activeSessionId.collectAsStateWithLifecycle()
    val messages by vm.currentMessages.collectAsStateWithLifecycle()
    val latestMessage by vm.latestMessage.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val attachedImageUri by vm.attachedImageUri.collectAsStateWithLifecycle()
    val pendingAction by vm.pendingAction.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val needsNotifPermission by vm.needsNotificationPermissionForReminder.collectAsStateWithLifecycle()
    val isSyncingCloud by vm.isSyncingCloud.collectAsStateWithLifecycle()
    val cloudSyncStatus by vm.cloudSyncStatus.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
    val torchOn by vm.torchOn.collectAsStateWithLifecycle()
    val pendingScene by vm.pendingScene.collectAsStateWithLifecycle()
    val lastSceneUndo by vm.lastSceneUndo.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var isInForeground by remember { mutableStateOf(true) }
    var pendingWakeWordEnable by remember { mutableStateOf(false) }
    var showCommandHub by remember { mutableStateOf(false) }
    var commandHubInitialTab by remember { mutableStateOf(0) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCallPermission by remember { mutableStateOf(AppLauncher.hasCallPermission(context)) }
    var hasContactsPermission by remember { mutableStateOf(AppLauncher.hasContactsPermission(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasCallPermission = AppLauncher.hasCallPermission(context)
                    hasContactsPermission = AppLauncher.hasContactsPermission(context)
                    isInForeground = true
                }
                Lifecycle.Event.ON_PAUSE -> isInForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.syncWakeWordState(enabled = false, inForeground = false)
        }
    }

    // Yield mic cleanly between foreground VoiceManager and background JarvisWakeService
    LaunchedEffect(settings.wakeWordEnabled, settings.backgroundWakeEnabled, hasMicPermission, isInForeground) {
        val wakeEnabled = settings.wakeWordEnabled && hasMicPermission
        if (!wakeEnabled) {
            vm.syncWakeWordState(enabled = false, inForeground = false)
            if (JarvisWakeService.isRunning) {
                JarvisWakeService.stop(context)
            }
            return@LaunchedEffect
        }

        if (isInForeground) {
            if (JarvisWakeService.isRunning) {
                JarvisWakeService.stop(context)
                delay(400L)
            }
            vm.syncWakeWordState(enabled = true, inForeground = true)
        } else {
            vm.syncWakeWordState(enabled = false, inForeground = false)
            if (settings.backgroundWakeEnabled && !JarvisWakeService.isRunning) {
                delay(250L)
                JarvisWakeService.start(context)
            }
        }
    }

    LaunchedEffect(wakeIntentNonce) {
        if (wakeIntentNonce > 0) {
            if (!wakeInlineCommand.isNullOrBlank()) {
                vm.submitPrompt(wakeInlineCommand, navigateToChat = true, speakReply = true)
            } else if (wakeTriggered) {
                vm.startVoiceListening()
            }
            onConsumeWakeIntent()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            if (pendingWakeWordEnable) {
                pendingWakeWordEnable = false
                vm.updateSettings { it.copy(wakeWordEnabled = true) }
                vm.showNotice("\"Hey Jarvis\" wake word enabled.")
            } else {
                vm.toggleVoiceListening()
            }
        } else {
            pendingWakeWordEnable = false
            vm.updateSettings { it.copy(wakeWordEnabled = false) }
            vm.showNotice("Microphone permission is required for voice commands.")
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCallPermission = granted
        vm.updateSettings { it.copy(directCallEnabled = granted) }
        vm.showNotice(
            if (granted) "Direct calling enabled."
            else "Call permission denied—JARVIS will open the dialer instead.",
        )
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasContactsPermission = granted
        vm.updateSettings { it.copy(contactsAccessEnabled = granted) }
        vm.showNotice(
            if (granted) "Contacts connected for voice calling."
            else "Contacts permission denied—use Quick Call Contacts instead.",
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            vm.showNotice("Notifications are disabled—reminders are still saved in Alert.")
        }
    }

    val triggerVoiceWithPermission: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.toggleVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(needsNotifPermission) {
        if (needsNotifPermission) {
            vm.clearReminderPermissionPrompt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    LaunchedEffect(voiceState.errorMessage) {
        voiceState.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(err)
            vm.clearVoiceError()
        }
    }

    BackHandler(enabled = showAppsScreen || currentTab != JarvisTab.HOME) {
        vm.handleBack()
    }

    val backdropStyle = when {
        showAppsScreen -> BackdropStyle.SUBTLE
        currentTab == JarvisTab.HOME -> BackdropStyle.HOME_HORIZON
        currentTab == JarvisTab.CHAT -> BackdropStyle.CHAT_CORNER
        else -> BackdropStyle.SUBTLE
    }

    CosmicBackground(style = backdropStyle) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 84.dp),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val activeKey = if (showAppsScreen) "APPS" else currentTab.name
                    Crossfade(targetState = activeKey, label = "screen_fade") { key ->
                        when (key) {
                            "APPS" -> AppsScreen(
                                appConnectsEnabled = settings.appConnectsEnabled,
                                connectedApps = settings.connectedApps,
                                onToggleAppConnects = vm::toggleAppConnectsEnabled,
                                onLaunchRequest = vm::requestLaunch,
                                onToggleConnectApp = vm::toggleConnectedApp,
                                onBack = vm::closeAppsLauncher,
                            )
                            JarvisTab.HOME.name -> HomeScreen(
                                settings = settings,
                                isOnline = isOnline,
                                voiceState = voiceState,
                                isThinking = isThinking,
                                hasMicPermission = hasMicPermission,
                                latestMessage = latestMessage,
                                notesCount = notes.size,
                                remindersCount = reminders.count { !it.isCompleted },
                                tasksCount = tasks.count { !it.isDone },
                                onOrbClick = triggerVoiceWithPermission,
                                onWakePillClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        hasMicPermission = true
                                        vm.updateSettings { it.copy(wakeWordEnabled = true) }
                                        vm.showNotice("\"Hey Jarvis\" enabled — replies \"Yes boss\".")
                                    } else {
                                        pendingWakeWordEnable = true
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onQuickPrompt = { prompt ->
                                    vm.submitPrompt(prompt, navigateToChat = true, speakReply = false)
                                },
                                onOpenApps = vm::openAppsLauncher,
                                onOpenCommandHub = {
                                    commandHubInitialTab = 0
                                    showCommandHub = true
                                },
                                onOpenChat = { vm.selectTab(JarvisTab.CHAT) },
                                onOpenTasks = { vm.selectTab(JarvisTab.TASKS) },
                                onSubmitPrompt = { prompt ->
                                    vm.submitPrompt(prompt, navigateToChat = true, speakReply = false)
                                },
                            )
                            JarvisTab.CHAT.name -> ChatScreen(
                                messages = messages,
                                sessions = sessions,
                                activeSessionId = activeSessionId,
                                isOnline = isOnline,
                                offlineOnlyMode = settings.offlineOnlyMode,
                                aiMode = settings.aiMode,
                                isThinking = isThinking,
                                voiceState = voiceState,
                                attachedImageUri = attachedImageUri,
                                onSelectAiMode = vm::setAiMode,
                                onAttachImage = vm::attachImage,
                                onSubmitPrompt = { prompt ->
                                    vm.submitPrompt(prompt, navigateToChat = false, speakReply = false)
                                },
                                onStopGenerating = vm::stopGenerating,
                                onRegenerateReply = vm::regenerateReply,
                                onEditAndResend = vm::editAndResend,
                                onSaveReplyAsNote = vm::saveReplyAsNote,
                                onNewChat = vm::startNewChat,
                                onSelectSession = vm::selectSession,
                                onRenameSession = vm::renameSession,
                                onDeleteSession = vm::deleteSession,
                                onVoiceTap = triggerVoiceWithPermission,
                                onSpeak = vm::speakText,
                                onStopSpeak = vm::stopSpeaking,
                                onShowNotice = vm::showNotice,
                            )
                            JarvisTab.TASKS.name -> TasksScreen(
                                notes = notes,
                                reminders = reminders,
                                tasks = tasks,
                                onAddNote = vm::addNote,
                                onDeleteNote = vm::deleteNote,
                                onAddReminder = vm::addReminder,
                                onToggleReminder = vm::toggleReminder,
                                onDeleteReminder = vm::deleteReminder,
                                onAddTask = vm::addTask,
                                onToggleTask = vm::toggleTask,
                                onDeleteTask = vm::deleteTask,
                            )
                            JarvisTab.SETTINGS.name -> SettingsScreen(
                                settings = settings,
                                voiceState = voiceState,
                                accountState = GoogleAccountUiState(
                                    isSignedIn = currentUser != null,
                                    displayName = currentUser?.displayName,
                                    email = currentUser?.email,
                                    photoUrl = currentUser?.photoUrl?.toString(),
                                    autoCloudSync = settings.autoCloudSync,
                                    lastBackupMillis = settings.lastBackupMillis,
                                    isSyncing = isSyncingCloud,
                                    statusText = cloudSyncStatus,
                                ),
                                isOnline = isOnline,
                                hasMicPermission = hasMicPermission,
                                hasCallPermission = hasCallPermission,
                                hasContactsPermission = hasContactsPermission,
                                onSignInGoogle = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            vm.showNotice("Google account connected securely.")
                                        },
                                        onAuthError = { msg ->
                                            vm.showNotice(msg)
                                            onOpenAuthScreen()
                                        },
                                    )
                                },
                                onToggleAutoSync = vm::toggleAutoCloudSync,
                                onBackupNow = vm::backupToCloud,
                                onRestoreCloud = vm::restoreFromCloud,
                                onClearLocalData = vm::clearLocalData,
                                onDeleteCloudData = vm::deleteCloudData,
                                onSignOutGoogle = { clearLocalCache ->
                                    signOutFromGoogle(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        beforeSignOut = {
                                            if (clearLocalCache) {
                                                vm.clearLocalDataSuspend()
                                            }
                                        },
                                        onSignOutComplete = onSignedOut,
                                    )
                                },
                                onUpdateSettings = vm::updateSettings,
                                onToggleWakeWord = { enable ->
                                    if (enable) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            hasMicPermission = true
                                            vm.updateSettings { it.copy(wakeWordEnabled = true) }
                                            vm.showNotice("\"Hey Jarvis\" enabled — replies \"Yes boss\".")
                                        } else {
                                            pendingWakeWordEnable = true
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    } else {
                                        vm.updateSettings {
                                            it.copy(wakeWordEnabled = false, backgroundWakeEnabled = false)
                                        }
                                        if (JarvisWakeService.isRunning) {
                                            JarvisWakeService.stop(context)
                                        }
                                        vm.showNotice("\"Hey Jarvis\" wake word turned off.")
                                    }
                                },
                                onToggleBackgroundWake = { enable ->
                                    if (enable) {
                                        val micOk = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!micOk) {
                                            pendingWakeWordEnable = true
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            return@SettingsScreen
                                        }
                                        hasMicPermission = true
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            val notifOk = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (!notifOk) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        vm.updateSettings {
                                            it.copy(wakeWordEnabled = true, backgroundWakeEnabled = true)
                                        }
                                        vm.showNotice("Background \"Hey Jarvis\" enabled.")
                                    } else {
                                        vm.updateSettings { it.copy(backgroundWakeEnabled = false) }
                                        if (JarvisWakeService.isRunning) {
                                            JarvisWakeService.stop(context)
                                        }
                                        vm.showNotice("Background wake engine turned off.")
                                    }
                                },
                                onToggleAppConnects = vm::toggleAppConnectsEnabled,
                                onToggleConnectApp = vm::toggleConnectedApp,
                                onToggleDirectCall = { enable ->
                                    if (enable) {
                                        if (AppLauncher.hasCallPermission(context)) {
                                            hasCallPermission = true
                                            vm.updateSettings { it.copy(directCallEnabled = true) }
                                        } else {
                                            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                                        }
                                    } else {
                                        vm.updateSettings { it.copy(directCallEnabled = false) }
                                    }
                                },
                                onToggleContactsAccess = { enable ->
                                    if (enable) {
                                        if (AppLauncher.hasContactsPermission(context)) {
                                            hasContactsPermission = true
                                            vm.updateSettings { it.copy(contactsAccessEnabled = true) }
                                        } else {
                                            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                        }
                                    } else {
                                        vm.updateSettings { it.copy(contactsAccessEnabled = false) }
                                    }
                                },
                                onAddQuickContact = vm::addQuickContact,
                                onDeleteQuickContact = vm::deleteQuickContact,
                                onCallQuickContact = vm::callQuickContact,
                                onTestVoice = vm::testVoice,
                                onSetGuardrailMode = vm::setGuardrailMode,
                                onSetPrivacyMode = vm::setPrivacyMode,
                                onOpenCommandHubTab = { tab ->
                                    commandHubInitialTab = tab
                                    showCommandHub = true
                                },
                            )
                        }
                    }
                }

                // Sleek flush bottom navigation dock matching the right mockup
                JarvisBottomBar(
                    currentTab = currentTab,
                    isListening = voiceState.isListening,
                    onSelectTab = vm::selectTab,
                    onVoiceTap = triggerVoiceWithPermission,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    pendingAction?.let { action ->
        val (title, message) = AppLauncher.describe(context, action)
        ConfirmActionDialog(
            title = title,
            message = message,
            confirmLabel = stringResource(R.string.confirm_launch_action),
            cancelLabel = stringResource(R.string.confirm_cancel_action),
            onConfirm = vm::confirmPendingAction,
            onDismiss = vm::dismissPendingAction,
        )
    }

    if (showCommandHub) {
        CommandHubSheet(
            settings = settings,
            diagnostics = diagnostics,
            torchOn = torchOn,
            memories = memories,
            auditLogs = auditLogs,
            lastSceneUndo = lastSceneUndo,
            initialTab = commandHubInitialTab,
            onDismiss = { showCommandHub = false },
            onRefreshDiagnostics = vm::refreshDiagnostics,
            onToggleTorch = vm::toggleTorch,
            onControlMusic = vm::controlMusic,
            onOpenSystemSetting = vm::openSystemSetting,
            onRunBriefing = { vm.runDailyBriefing(navigateToChat = true, speakReply = false) },
            onPreviewScene = vm::requestScenePreview,
            onUndoScene = vm::undoLastScene,
            onAddMemory = vm::addMemory,
            onDeleteMemory = vm::deleteMemory,
            onSelectHudTheme = { theme -> vm.updateSettings { it.copy(hudTheme = theme) } },
        )
    }

    pendingScene?.let { scene ->
        ScenePreviewDialog(
            scene = scene,
            onConfirm = { vm.confirmScene(scene) },
            onDismiss = vm::dismissScenePreview,
        )
    }
}
