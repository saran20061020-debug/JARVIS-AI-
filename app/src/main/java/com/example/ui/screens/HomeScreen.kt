package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.MicMode
import com.example.ai.VoiceState
import com.example.data.local.ChatMessageEntity
import com.example.data.prefs.AssistantSettings
import com.example.ui.components.EngineStatusPill
import com.example.ui.components.JarvisNeuralOrb
import com.example.ui.components.LiveWaveformBars
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LocalJarvisPalette
import com.example.ui.theme.MistBlue

@Composable
fun HomeScreen(
    settings: AssistantSettings,
    isOnline: Boolean,
    voiceState: VoiceState,
    isThinking: Boolean,
    hasMicPermission: Boolean = true,
    @Suppress("UNUSED_PARAMETER") latestMessage: ChatMessageEntity?,
    @Suppress("UNUSED_PARAMETER") notesCount: Int,
    @Suppress("UNUSED_PARAMETER") remindersCount: Int,
    @Suppress("UNUSED_PARAMETER") tasksCount: Int,
    onOrbClick: () -> Unit,
    onWakePillClick: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onQuickPrompt: (String) -> Unit,
    onOpenApps: () -> Unit,
    onOpenCommandHub: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenChat: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenTasks: () -> Unit,
    onSubmitPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val effectiveOnline = isOnline && !settings.offlineOnlyMode
    val palette = LocalJarvisPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .widthIn(max = 600.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Minimal clean header matching the serene left mockup
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val wakeArmed = settings.wakeWordEnabled && hasMicPermission &&
                (voiceState.isWakeWordArmed || voiceState.micMode == MicMode.WAKE_CHECKING)
            val wakeNeedsAction = !settings.wakeWordEnabled || !hasMicPermission
            EngineStatusPill(
                label = when {
                    wakeArmed -> "HEY JARVIS"
                    !hasMicPermission -> "ENABLE HEY JARVIS"
                    !settings.wakeWordEnabled -> "WAKE OFF"
                    effectiveOnline -> "ONLINE"
                    else -> "OFFLINE"
                },
                isOnline = wakeArmed || (!wakeNeedsAction && effectiveOnline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .testTag("home_wake_status_pill")
                    .clickable(enabled = wakeNeedsAction, onClick = onWakePillClick),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenCommandHub,
                    modifier = Modifier.testTag("home_hub_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Open Command Hub",
                        tint = palette.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onOpenApps,
                    modifier = Modifier.testTag("home_apps_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = stringResource(R.string.cd_open_apps),
                        tint = palette.inkMuted,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.55f))

        // Luminous floating silk plasma orb
        JarvisNeuralOrb(
            isListening = voiceState.isListening,
            isSpeaking = voiceState.isSpeaking,
            isThinking = isThinking,
            amplitude = voiceState.rmsAmplitude,
            orbSize = 236.dp,
            onClick = onOrbClick,
        )

        Spacer(modifier = Modifier.weight(0.38f))

        // Muted silver-blue greeting ("Hello Robin")
        Text(
            text = "Hello ${settings.userName}",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 20.sp,
                letterSpacing = 0.2.sp,
            ),
            color = MistBlue.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Bold crisp white headline ("How can I help\nyou today?")
        Text(
            text = "How can I help\nyou today?",
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                lineHeight = 44.sp,
                letterSpacing = (-0.8).sp,
            ),
            color = Color(0xFFF6F9FF),
            textAlign = TextAlign.Center,
        )

        if (voiceState.isListening || voiceState.isSpeaking || isThinking || voiceState.wakeWordDetectedPulse) {
            Spacer(modifier = Modifier.height(18.dp))
            LiveWaveformBars(
                active = true,
                amplitude = if (voiceState.isListening) voiceState.rmsAmplitude else 0.55f,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    voiceState.micMode == MicMode.REPLYING_WAKE || voiceState.wakeWordDetectedPulse ->
                        settings.wakeGreeting.ifBlank { "Yes boss" }
                    voiceState.isListening && voiceState.partialTranscript.isNotBlank() ->
                        "\"${voiceState.partialTranscript}\""
                    voiceState.isListening -> "I'm listening…"
                    isThinking -> "Thinking…"
                    else -> "Speaking…"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primary,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }

        Spacer(modifier = Modifier.weight(0.85f))

        // Signature frosted glowing "Ask anything..." pill bar matching active HUD theme
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.askGradTop.copy(alpha = 0.42f),
                            palette.askGradMid.copy(alpha = 0.55f),
                            palette.askGradBot.copy(alpha = 0.40f),
                        ),
                    ),
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.46f),
                            palette.primary.copy(alpha = 0.28f),
                        ),
                    ),
                    shape = RoundedCornerShape(32.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                    append("Ask ")
                                }
                                withStyle(SpanStyle(color = Color(0xFFD3E4FF).copy(alpha = 0.85f), fontWeight = FontWeight.Normal)) {
                                    append("anything...")
                                }
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = IceWhite,
                            fontSize = 17.sp,
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val text = inputText.trim()
                                if (text.isNotEmpty()) {
                                    inputText = ""
                                    onSubmitPrompt(text)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_ask_input"),
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                if (inputText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            val text = inputText.trim()
                            inputText = ""
                            onSubmitPrompt(text)
                        },
                        modifier = Modifier.testTag("home_send_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.92f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = Color(0xFF0A245C),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("home_mic_button")
                            .clickable(onClick = onOrbClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = stringResource(R.string.cd_voice_mic),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }

        // Leave clean space above the bottom navigation dock
        Spacer(modifier = Modifier.height(92.dp))
    }
}
