package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.VoiceState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.prefs.AiMode
import com.example.ui.components.AiModePickerSheet
import com.example.ui.components.AiToolsSheet
import com.example.ui.components.EditPromptDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveWaveformBars
import com.example.ui.components.MarkdownText
import com.example.ui.components.MessageSourceBadge
import com.example.ui.components.RenameSessionDialog
import com.example.ui.theme.CloudEmerald
import com.example.ui.theme.CyanBorder
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassNavy
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.SlateBlue
import java.text.SimpleDateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    sessions: List<ChatSessionEntity>,
    activeSessionId: Long?,
    isOnline: Boolean,
    offlineOnlyMode: Boolean,
    aiMode: AiMode,
    isThinking: Boolean,
    voiceState: VoiceState,
    attachedImageUri: Uri?,
    onSelectAiMode: (AiMode) -> Unit,
    onAttachImage: (Uri?) -> Unit,
    onSubmitPrompt: (String) -> Unit,
    onStopGenerating: () -> Unit,
    onRegenerateReply: (ChatMessageEntity) -> Unit,
    onEditAndResend: (ChatMessageEntity, String) -> Unit,
    onSaveReplyAsNote: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onRenameSession: (Long, String) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onVoiceTap: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showModeSheet by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var renamingSession by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var historyQuery by rememberSaveable { mutableStateOf("") }

    val listState = rememberLazyListState()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val currentLocale = LocalLocale.current.platformLocale
    val effectiveOnline = isOnline && !offlineOnlyMode

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun shareReply(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share AI reply"))
        }.onFailure {
            onShowNotice("Unable to open share sheet.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
    ) {
        // Header with Online/Offline indicator + AI Mode pill (Fast / Smart / Think)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SmartToy,
                    contentDescription = null,
                    tint = Color(0xFF9DD5FF),
                    modifier = Modifier.size(32.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "JARVIS AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFF9DD5FF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (effectiveOnline) CloudEmerald else OfflineAmber),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (effectiveOnline) "Online" else "Offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistBlue,
                            )
                        }
                        Surface(
                            onClick = { showModeSheet = true },
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF102042),
                            border = BorderStroke(1.dp, CyanBorder.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_mode_pill"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = aiMode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_ai_mode),
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("chat_history_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.cd_chat_history),
                        tint = Color(0xFFAEC4E8),
                    )
                }
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("chat_new_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddComment,
                        contentDescription = stringResource(R.string.cd_new_chat),
                        tint = Color(0xFFAEC4E8),
                    )
                }
            }
        }

        // Messages list
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    GlassCard(
                        modifier = Modifier.widthIn(max = 318.dp),
                        shape = RoundedCornerShape(10.dp),
                        borderColor = Color(0xFF283A5E),
                        backgroundColor = Color(0xFF040710).copy(alpha = 0.94f),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Hello! Ask anything, summarize text, translate languages, write emails, debug code, analyze photos, or use voice commands.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = IceWhite,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = SimpleDateFormat("HH:mm", currentLocale).format(Date()),
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateBlue,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "TRY ASKING",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateBlue,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SuggestionRow("Explain quantum computing simply") { onSubmitPrompt(it) }
                    Spacer(modifier = Modifier.height(8.dp))
                    SuggestionRow("Summarize:\n") { inputText = it }
                    Spacer(modifier = Modifier.height(8.dp))
                    SuggestionRow("Draft a polite follow-up email") { onSubmitPrompt(it) }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickChip("Translate") { inputText = "Translate this to English:\n" }
                        QuickChip("Fix grammar") { inputText = "Fix grammar and rewrite clearly:\n" }
                        QuickChip("Brainstorm") { inputText = "Brainstorm 7 ideas for: " }
                        QuickChip("Code help") { inputText = "Write or debug code for: " }
                        QuickChip("Quiz me") { onSubmitPrompt("Give me a quick 5-question general knowledge quiz.") }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    CyberMessageCard(
                        message = msg,
                        isSpeaking = voiceState.isSpeaking,
                        isThinking = isThinking,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(msg.content))
                            onShowNotice("Copied to clipboard.")
                        },
                        onCopyCode = { code ->
                            clipboardManager.setText(AnnotatedString(code))
                            onShowNotice("Code copied to clipboard.")
                        },
                        onSpeak = { onSpeak(msg.content) },
                        onStopSpeak = onStopSpeak,
                        onRegenerate = { onRegenerateReply(msg) },
                        onSaveAsNote = { onSaveReplyAsNote(msg.content) },
                        onShare = { shareReply(msg.content) },
                        onEdit = { editingMessage = msg },
                    )
                }
            }
        }

        // Attached photo preview
        if (attachedImageUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, CyanBorder, RoundedCornerShape(10.dp)),
                ) {
                    AsyncImage(
                        model = attachedImageUri,
                        contentDescription = "Attached photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Photo attached for visual AI",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onAttachImage(null) },
                    modifier = Modifier.testTag("chat_remove_image_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_image),
                        tint = MistBlue,
                    )
                }
            }
        }

        // Composer: (+ Tools/Attach | Message ... | Mic) + circular Send/Stop button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF172042).copy(alpha = 0.94f))
                    .border(1.dp, Color(0xFF2B3D70).copy(alpha = 0.75f), RoundedCornerShape(26.dp))
                    .padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { showToolsSheet = true },
                    modifier = Modifier.testTag("chat_attach_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_ai_tools),
                        tint = MistBlue,
                    )
                }

                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (voiceState.isListening) {
                                voiceState.partialTranscript.ifBlank { "Listening..." }
                            } else {
                                "Ask JARVIS ..."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (voiceState.isListening) ElectricCyan else SlateBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = IceWhite),
                        cursorBrush = SolidColor(ElectricCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!isThinking && (inputText.isNotBlank() || attachedImageUri != null)) {
                                    val prompt = inputText
                                    inputText = ""
                                    onSubmitPrompt(prompt)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_input_field"),
                    )
                }

                IconButton(
                    onClick = onVoiceTap,
                    modifier = Modifier.testTag("chat_mic_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_voice_mic),
                        tint = if (voiceState.isListening) ElectricCyan else MistBlue,
                    )
                }
            }

            // Send / Stop circular button
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        if (isThinking) {
                            Brush.linearGradient(colors = listOf(Color(0xFF3E4EB8), Color(0xFF23306B)))
                        } else {
                            Brush.linearGradient(colors = listOf(Color(0xFF7CD4FF), Color(0xFF4B7BFF), Color(0xFF3E4EB8)))
                        },
                    )
                    .border(
                        1.dp,
                        if (isThinking) ElectricCyan else Color(0xFFAADFFF).copy(alpha = 0.6f),
                        CircleShape,
                    )
                    .testTag(if (isThinking) "chat_stop_button" else "chat_send_button")
                    .clickable {
                        if (isThinking) {
                            onStopGenerating()
                        } else if (inputText.isNotBlank() || attachedImageUri != null) {
                            val prompt = inputText
                            inputText = ""
                            onSubmitPrompt(prompt)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isThinking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(
                        if (isThinking) R.string.cd_stop_generating else R.string.cd_send_message,
                    ),
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // Breathing room above bottom dock
        Spacer(modifier = Modifier.height(74.dp))
    }

    if (showToolsSheet) {
        AiToolsSheet(
            currentMode = aiMode,
            onDismiss = { showToolsSheet = false },
            onPickPhoto = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onSelectWebSearch = {
                inputText = "Search the web for: "
            },
            onSelectTool = { tool ->
                inputText = tool.promptPrefix
            },
            onSelectMode = onSelectAiMode,
        )
    }

    if (showModeSheet) {
        AiModePickerSheet(
            currentMode = aiMode,
            onDismiss = { showModeSheet = false },
            onSelectMode = onSelectAiMode,
        )
    }

    editingMessage?.let { msg ->
        EditPromptDialog(
            initialText = msg.content,
            onDismiss = { editingMessage = null },
            onConfirm = { updatedText ->
                editingMessage = null
                onEditAndResend(msg, updatedText)
            },
        )
    }

    renamingSession?.let { session ->
        RenameSessionDialog(
            initialTitle = session.title,
            onDismiss = { renamingSession = null },
            onConfirm = { newTitle ->
                renamingSession = null
                onRenameSession(session.id, newTitle)
            },
        )
    }

    if (showHistorySheet) {
        val filteredSessions = remember(sessions, historyQuery) {
            val q = historyQuery.trim()
            if (q.isEmpty()) sessions else sessions.filter { it.title.contains(q, ignoreCase = true) }
        }
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GlassNavy,
            contentColor = IceWhite,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Chat History",
                        style = MaterialTheme.typography.headlineMedium,
                        color = IceWhite,
                    )
                    Surface(
                        onClick = {
                            showHistorySheet = false
                            onNewChat()
                        },
                        shape = RoundedCornerShape(50),
                        color = ElectricCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanBorder),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New", color = ElectricCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = historyQuery,
                    onValueChange = { historyQuery = it },
                    placeholder = { Text("Search chats...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = SlateBlue,
                        )
                    },
                    trailingIcon = if (historyQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { historyQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MistBlue,
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (filteredSessions.isEmpty()) {
                    Text(
                        text = if (historyQuery.isBlank()) "No conversations saved yet." else "No matching chats.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateBlue,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(340.dp),
                    ) {
                        items(filteredSessions, key = { it.id }) { session ->
                            val selected = session.id == activeSessionId
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        onSelectSession(session.id)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                borderColor = if (selected) ElectricCyan else GlassBorder,
                                backgroundColor = if (selected) Color(0xFF152548) else ElevatedNavy,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IceWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = SimpleDateFormat("MMM d, HH:mm", currentLocale)
                                                .format(Date(session.updatedAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateBlue,
                                        )
                                    }
                                    IconButton(onClick = { renamingSession = session }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.cd_rename_chat),
                                            tint = MistBlue,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(session.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_item),
                                            tint = MistBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SuggestionRow(text: String, onClick: (String) -> Unit) {
    Surface(
        onClick = { onClick(text) },
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0A1226),
        border = BorderStroke(1.dp, Color(0xFF23355A)),
        modifier = Modifier.height(48.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = text.trimEnd(),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9CD4FF),
            )
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color(0xFF0F1B36),
        border = BorderStroke(1.dp, Color(0xFF2A416F)),
        modifier = Modifier.height(48.dp),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MistBlue,
            )
        }
    }
}

@Composable
private fun CyberMessageCard(
    message: ChatMessageEntity,
    isSpeaking: Boolean,
    isThinking: Boolean,
    onCopy: () -> Unit,
    onCopyCode: (String) -> Unit,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onSaveAsNote: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
) {
    val isUser = message.role == "user"
    val currentLocale = LocalLocale.current.platformLocale
    val timeLabel = remember(message.timestamp, currentLocale) {
        SimpleDateFormat("HH:mm", currentLocale).format(Date(message.timestamp))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = if (isUser) 300.dp else 334.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isUser) {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A284A), Color(0xFF0F1830)),
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF040710), Color(0xFF03050B)),
                        )
                    },
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isUser -> Color(0xFF334A78)
                        message.source == "ERROR" -> ErrorCoral.copy(alpha = 0.6f)
                        else -> Color(0xFF233352)
                    },
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column {
                if (isUser && message.hasImage) {
                    Text(
                        text = "Photo attached",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                if (message.content.isBlank() && !isUser) {
                    LiveWaveformBars(active = true, amplitude = 0.65f, barCount = 12)
                } else if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = IceWhite,
                    )
                } else {
                    MarkdownText(
                        markdown = message.content,
                        textColor = if (message.source == "ERROR") ErrorCoral else IceWhite,
                        onCopyCode = onCopyCode,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateBlue,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (isUser) {
                        IconButton(
                            onClick = onEdit,
                            enabled = !isThinking,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_prompt),
                                tint = SlateBlue,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_reply),
                                tint = SlateBlue,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else if (message.content.isNotBlank()) {
                        MessageSourceBadge(message.source)
                    }
                }

                if (!isUser && message.content.isNotBlank()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (message.source != "ERROR") {
                            IconButton(
                                onClick = if (isSpeaking) onStopSpeak else onSpeak,
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                    contentDescription = stringResource(
                                        if (isSpeaking) R.string.cd_stop_speaking else R.string.cd_speak_reply,
                                    ),
                                    tint = Color(0xFF9DD5FF),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = onCopy) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_reply),
                                    tint = SlateBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(onClick = onSaveAsNote) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = stringResource(R.string.cd_save_note),
                                    tint = SlateBlue,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            IconButton(onClick = onShare) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.cd_share_reply),
                                    tint = SlateBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onRegenerate,
                            enabled = !isThinking,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_regenerate_reply),
                                tint = if (message.source == "ERROR") ElectricCyan else SlateBlue,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
