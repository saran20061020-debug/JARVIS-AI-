package com.example.ai

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.prefs.VoiceTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val id: String,
    val label: String,
    val isMaleLikely: Boolean,
    val isHighQuality: Boolean,
)

enum class MicMode {
    OFF,
    WAKE_STANDBY,   // Silent AudioRecord energy gate ONLY — SpeechRecognizer stays OFF
    WAKE_CHECKING,  // Single short SpeechRecognizer verification after sustained speech energy
    REPLYING_WAKE,  // Speaking "Yes boss" — all mics OFF
    COMMAND_ACTIVE, // Active command microphone — ONLY mode where UI mic lights ON
    SPEAKING_REPLY, // Speaking assistant answer — all mics OFF
}

data class VoiceState(
    val micMode: MicMode = MicMode.OFF,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val isWakeWordArmed: Boolean = false,
    val wakeWordDetectedPulse: Boolean = false,
    val partialTranscript: String = "",
    val rmsAmplitude: Float = 0f,
    val errorMessage: String? = null,
    val activeVoiceLabel: String = "Human Male (Auto)",
    val availableVoices: List<VoiceOption> = emptyList(),
)

private const val COMMAND_SESSION_WINDOW_MS = 25_000L

private val CANCEL_COMMAND_PHRASES = setOf(
    "stop", "cancel", "never mind", "nevermind", "nothing", "dismiss",
)

private val WAKE_PHRASE_REGEX = Regex(
    "\\b(?:hey|hi|ok|okay|hay|he|a)\\s+(?:jarvis|jarviss|jarvish|jervis|jarves|jarvas|javis|charvis|darvis|garvis|jar\\s+vis|jar-vis|service|travis)\\b[,.!?\\s]*(.*)|" +
        "\\b(?:jarvis|jarviss|jarvish|jervis|jarves|jarvas|javis|charvis|jar\\s+vis|jar-vis)\\b[,.!?\\s]*(.*)",
    RegexOption.IGNORE_CASE,
)

private val MALE_HINTS = listOf(
    "male", "en-us-x-tpd", "en-us-x-iom", "en-us-x-iob", "en-us-x-iol",
    "en-gb-x-rjs", "en-gb-x-gbd", "en-gb-x-gbb", "en-in-x-enc", "en-in-x-ene",
    "en-au-x-aub", "en-au-x-aud", "david", "daniel", "arthur", "oliver",
    "guy", "george", "james", "ryan", "mark", "christopher", "andrew",
    "thomas", "matthew", "alex", "tom", "aaron", "fred", "reed",
)

private val FEMALE_HINTS = listOf(
    "female", "en-us-x-sfg", "en-us-x-tpc", "en-us-x-iog", "en-us-x-tpf",
    "en-gb-x-gba", "en-gb-x-gbc", "en-gb-x-fis", "en-in-x-ena", "en-in-x-end",
    "samantha", "victoria", "karen", "zira", "aria", "jenny", "tessa", "fiona",
    "moira", "veena", "allison", "ava", "susan",
)

class VoiceManager(
    private val context: Context,
    private val onWakeWordTriggered: () -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val openCommandAfterWake: Boolean = true,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var wakeGate: WakeAudioGate? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var installedVoices: List<Voice> = emptyList()

    private var currentTone: VoiceTone = VoiceTone.NATURAL_MALE
    private var currentPreferredVoice: String = ""
    private var currentPitchMultiplier: Float = 1.0f
    private var currentSpeechRateMultiplier: Float = 1.0f
    private var wakeGreeting: String = "Yes boss"

    private var mode: MicMode = MicMode.OFF
    private var wakeWordEnabled = false
    private var appInForeground = false
    private var wakeGateUnavailable = false
    private var wakeGateScheduled = false
    private var wakeMissCount = 0
    private var wakeErrorCount = 0
    private var preferAudioSourcePipe = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    private var pendingWakePcm: ByteArray? = null
    private var activeAudioPipeRead: ParcelFileDescriptor? = null
    private var commandSessionDeadlineMs = 0L
    private var commandPartialBackup = ""
    private var pendingAfterSpeechAction: (() -> Unit)? = null
    private var activeUtteranceId: String? = null

    private val wakeGateStartRunnable = Runnable {
        wakeGateScheduled = false
        if (canEnterWakeStandby()) {
            startSilentWakeGate()
        }
    }

    private val wakeCheckStartRunnable = Runnable {
        if (wakeWordEnabled && appInForeground && mode == MicMode.WAKE_CHECKING) {
            beginWakePhraseCheck(pendingWakePcm)
        }
    }

    private val wakeCheckTimeoutRunnable = Runnable {
        if (mode == MicMode.WAKE_CHECKING) {
            destroyRecognizer()
            setMode(MicMode.OFF)
            scheduleWakeGateAfterMiss()
        }
    }

    private val commandStartRunnable = Runnable {
        if (mode == MicMode.COMMAND_ACTIVE) {
            beginCommandRecognitionInternal()
        }
    }

    private val commandSessionTimeoutRunnable = Runnable {
        if (mode == MicMode.COMMAND_ACTIVE) {
            val backup = commandPartialBackup.trim()
            destroyRecognizer()
            setMode(MicMode.OFF)
            commandPartialBackup = ""
            if (backup.isNotEmpty()) {
                _state.value = _state.value.copy(partialTranscript = backup, errorMessage = null)
                dispatchCommandAndCloseMic(backup)
            } else {
                _state.value = _state.value.copy(errorMessage = "No command heard — mic turned off.")
                scheduleWakeGate(3500L)
            }
        }
    }

    private val speechTimeoutRunnable = Runnable {
        val action = pendingAfterSpeechAction
        if (action != null) {
            pendingAfterSpeechAction = null
            activeUtteranceId = null
            _state.value = _state.value.copy(isSpeaking = false)
            action()
        }
    }

    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    init {
        initTts()
    }

    fun setVoiceProfile(
        tone: VoiceTone,
        preferredVoiceName: String,
        pitchMultiplier: Float = currentPitchMultiplier,
        speechRateMultiplier: Float = currentSpeechRateMultiplier,
    ) {
        currentTone = tone
        currentPreferredVoice = preferredVoiceName
        currentPitchMultiplier = pitchMultiplier.coerceIn(0.5f, 1.5f)
        currentSpeechRateMultiplier = speechRateMultiplier.coerceIn(0.5f, 1.75f)
        val engine = tts
        if (ttsReady && engine != null) {
            mainHandler.post {
                applyBestVoice(engine, tone, preferredVoiceName)
            }
        }
    }

    fun setWakeGreeting(greeting: String) {
        wakeGreeting = greeting.trim().ifEmpty { "Yes boss" }
    }

    private fun canEnterWakeStandby(): Boolean =
        wakeWordEnabled && appInForeground && !wakeGateUnavailable && mode == MicMode.OFF

    fun configureWakeWord(enabled: Boolean, inForeground: Boolean) {
        val wasEnabled = wakeWordEnabled
        wakeWordEnabled = enabled
        appInForeground = inForeground
        if (enabled && !wasEnabled) {
            wakeGateUnavailable = false
            wakeMissCount = 0
            wakeErrorCount = 0
        }
        mainHandler.post {
            if (!enabled || !inForeground) {
                cancelWakeTimers()
                stopWakeGate()
                if (mode == MicMode.WAKE_STANDBY || mode == MicMode.WAKE_CHECKING) {
                    destroyRecognizer()
                    setMode(MicMode.OFF)
                }
            } else if (canEnterWakeStandby()) {
                scheduleWakeGate(250L)
            }
        }
    }

    private fun setMode(newMode: MicMode) {
        mode = newMode
        _state.value = _state.value.copy(
            micMode = newMode,
            // UI microphone indicator is ON strictly during active command capture!
            isListening = newMode == MicMode.COMMAND_ACTIVE,
            isWakeWordArmed = newMode == MicMode.WAKE_STANDBY,
            isSpeaking = newMode == MicMode.REPLYING_WAKE || newMode == MicMode.SPEAKING_REPLY,
            rmsAmplitude = if (newMode == MicMode.COMMAND_ACTIVE) _state.value.rmsAmplitude else 0f,
        )
    }

    private fun cancelWakeTimers() {
        mainHandler.removeCallbacks(wakeGateStartRunnable)
        mainHandler.removeCallbacks(wakeCheckStartRunnable)
        mainHandler.removeCallbacks(wakeCheckTimeoutRunnable)
        wakeGateScheduled = false
    }

    private fun cancelCommandTimers() {
        mainHandler.removeCallbacks(commandStartRunnable)
        mainHandler.removeCallbacks(commandSessionTimeoutRunnable)
    }

    private fun cancelSpeechCallbacks() {
        mainHandler.removeCallbacks(speechTimeoutRunnable)
        pendingAfterSpeechAction = null
        activeUtteranceId = null
    }

    private fun stopWakeGate() {
        val gate = wakeGate
        wakeGate = null
        gate?.stop()
    }

    private fun closeActiveAudioPipe() {
        val pipe = activeAudioPipeRead
        activeAudioPipeRead = null
        runCatching { pipe?.close() }
    }

    private fun destroyRecognizer() {
        pendingWakePcm = null
        closeActiveAudioPipe()
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private fun scheduleWakeGate(delayMs: Long) {
        if (!canEnterWakeStandby() || wakeGateScheduled) return
        wakeGateScheduled = true
        mainHandler.removeCallbacks(wakeGateStartRunnable)
        mainHandler.postDelayed(wakeGateStartRunnable, delayMs)
    }

    private fun scheduleWakeGateAfterMiss() {
        wakeMissCount = (wakeMissCount + 1).coerceAtMost(3)
        val cooldownMs = when (wakeMissCount) {
            1 -> 600L
            2 -> 900L
            else -> 1200L
        }
        scheduleWakeGate(cooldownMs)
    }

    private fun startSilentWakeGate() {
        if (!canEnterWakeStandby()) return
        destroyRecognizer()
        stopWakeGate()
        setMode(MicMode.WAKE_STANDBY)

        val gate = WakeAudioGate(
            context = context,
            onUtteranceCaptured = { pcmBytes ->
                mainHandler.post {
                    if (!wakeWordEnabled || !appInForeground || mode != MicMode.WAKE_STANDBY) {
                        return@post
                    }
                    wakeGate = null
                    pendingWakePcm = pcmBytes
                    setMode(MicMode.WAKE_CHECKING)
                    // Hand off immediately — AudioRecord is already stopped & released
                    mainHandler.removeCallbacks(wakeCheckStartRunnable)
                    mainHandler.postDelayed(wakeCheckStartRunnable, 40L)
                }
            },
            onUnavailable = {
                mainHandler.post {
                    wakeGate = null
                    wakeGateUnavailable = true
                    if (mode == MicMode.WAKE_STANDBY) {
                        setMode(MicMode.OFF)
                    }
                    _state.value = _state.value.copy(
                        errorMessage = "Hands-free wake listening isn't available on this device. Tap the orb or mic to talk.",
                    )
                }
            },
        )
        wakeGate = gate
        gate.start()
    }

    /**
     * Runs ONE short SpeechRecognizer check using the exact pre-rolled audio captured by WakeAudioGate
     * (via EXTRA_AUDIO_SOURCE pipe on API 33+, or fast live mic fallback on older devices).
     * Never loops on silence — returns straight to the silent AudioRecord gate if not "Hey Jarvis".
     */
    private fun beginWakePhraseCheck(capturedPcm: ByteArray?) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            pendingWakePcm = null
            setMode(MicMode.OFF)
            scheduleWakeGate(2500L)
            return
        }
        val usePipe = preferAudioSourcePipe &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            capturedPcm != null && capturedPcm.isNotEmpty()
        destroyRecognizer()

        runCatching {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        if (mode != MicMode.WAKE_CHECKING) return
                        mainHandler.removeCallbacks(wakeCheckTimeoutRunnable)
                        destroyRecognizer()
                        setMode(MicMode.OFF)
                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            wakeWordEnabled = false
                            _state.value = _state.value.copy(
                                errorMessage = "Microphone permission is required for \"Hey Jarvis\".",
                            )
                            return
                        }
                        val isHardError = error != SpeechRecognizer.ERROR_NO_MATCH &&
                            error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                        if (isHardError) {
                            // If EXTRA_AUDIO_SOURCE pipe isn't supported by this OEM recognizer, fall back cleanly
                            if (usePipe && (error == SpeechRecognizer.ERROR_AUDIO || error == SpeechRecognizer.ERROR_CLIENT)) {
                                preferAudioSourcePipe = false
                                scheduleWakeGate(400L)
                                return
                            }
                            wakeErrorCount = (wakeErrorCount + 1).coerceAtMost(5)
                            // Retry with bounded backoff instead of silently killing "Hey Jarvis" forever
                            val backoffMs = (2_500L * wakeErrorCount).coerceAtMost(12_000L)
                            scheduleWakeGate(backoffMs)
                        } else {
                            wakeErrorCount = 0
                            scheduleWakeGateAfterMiss()
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (mode != MicMode.WAKE_CHECKING) return
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (text.isNotBlank()) {
                            handleWakeCandidate(text, isFinal = false)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        if (mode != MicMode.WAKE_CHECKING) return
                        mainHandler.removeCallbacks(wakeCheckTimeoutRunnable)
                        wakeErrorCount = 0
                        val candidates = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        val matched = candidates.any { handleWakeCandidate(it, isFinal = true) }
                        if (!matched && mode == MicMode.WAKE_CHECKING) {
                            destroyRecognizer()
                            setMode(MicMode.OFF)
                            scheduleWakeGateAfterMiss()
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)

                if (usePipe && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && capturedPcm != null) {
                    val pipe = ParcelFileDescriptor.createPipe()
                    val readFd = pipe[0]
                    val writeFd = pipe[1]
                    activeAudioPipeRead = readFd
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readFd)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, WakeAudioGate.SAMPLE_RATE_HZ)

                    Thread {
                        runCatching {
                            ParcelFileDescriptor.AutoCloseOutputStream(writeFd).use { out ->
                                var offset = 0
                                val chunkSize = 4096
                                while (offset < capturedPcm.size) {
                                    val len = minOf(chunkSize, capturedPcm.size - offset)
                                    out.write(capturedPcm, offset, len)
                                    offset += len
                                }
                                out.flush()
                            }
                        }
                    }.apply {
                        name = "JarvisWakePcmPipe"
                        isDaemon = true
                        start()
                    }
                }
            }
            mainHandler.removeCallbacks(wakeCheckTimeoutRunnable)
            mainHandler.postDelayed(wakeCheckTimeoutRunnable, 5500L)
            recognizer?.startListening(intent)
        }.onFailure {
            if (usePipe) {
                preferAudioSourcePipe = false
            }
            mainHandler.removeCallbacks(wakeCheckTimeoutRunnable)
            destroyRecognizer()
            setMode(MicMode.OFF)
            scheduleWakeGateAfterMiss()
        }
    }

    private fun handleWakeCandidate(raw: String, isFinal: Boolean): Boolean {
        val match = WAKE_PHRASE_REGEX.find(raw) ?: return false
        val trailing = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()

        if (!isFinal && trailing.isNotEmpty()) return false

        // Turn OFF wake check immediately so it never overlaps with "Yes boss" speech
        wakeMissCount = 0
        wakeErrorCount = 0
        cancelWakeTimers()
        stopWakeGate()
        destroyRecognizer()

        val greeting = wakeGreeting.ifBlank { "Yes boss" }

        _state.value = _state.value.copy(
            wakeWordDetectedPulse = true,
            partialTranscript = if (trailing.isNotEmpty()) trailing else greeting,
            errorMessage = null,
        )
        mainHandler.postDelayed({
            _state.value = _state.value.copy(wakeWordDetectedPulse = false)
        }, 1600L)

        if (trailing.isNotEmpty()) {
            onWakeWordTriggered()
            speakInternal(
                text = greeting,
                targetMode = MicMode.REPLYING_WAKE,
                tone = currentTone,
                preferredVoiceName = currentPreferredVoice,
            ) {
                setMode(MicMode.OFF)
                onFinalTranscript(trailing)
            }
        } else if (openCommandAfterWake) {
            onWakeWordTriggered()
            // Reply "Yes boss" FIRST, then turn ON active command mic strictly ONCE
            speakInternal(
                text = greeting,
                targetMode = MicMode.REPLYING_WAKE,
                tone = currentTone,
                preferredVoiceName = currentPreferredVoice,
            ) {
                startListeningInternal()
            }
        } else {
            // Background service handoff: speak "Yes boss", keep service mic OFF, then let MainActivity open mic once
            speakInternal(
                text = greeting,
                targetMode = MicMode.REPLYING_WAKE,
                tone = currentTone,
                preferredVoiceName = currentPreferredVoice,
            ) {
                setMode(MicMode.OFF)
                onWakeWordTriggered()
            }
        }
        return true
    }

    fun startListening() {
        mainHandler.post {
            if (mode == MicMode.COMMAND_ACTIVE) return@post
            wakeMissCount = 0
            wakeErrorCount = 0
            cancelWakeTimers()
            cancelCommandTimers()
            cancelSpeechCallbacks()
            stopWakeGate()
            runCatching { tts?.stop() }
            destroyRecognizer()
            startListeningInternal()
        }
    }

    private fun startListeningInternal() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            setMode(MicMode.OFF)
            _state.value = _state.value.copy(
                errorMessage = "Voice recognition is unavailable on this device.",
            )
            return
        }
        // Mark COMMAND_ACTIVE immediately to close any race with configureWakeWord()
        commandPartialBackup = ""
        commandSessionDeadlineMs = SystemClock.elapsedRealtime() + COMMAND_SESSION_WINDOW_MS
        setMode(MicMode.COMMAND_ACTIVE)
        _state.value = _state.value.copy(partialTranscript = "", errorMessage = null)

        cancelCommandTimers()
        mainHandler.postDelayed(commandSessionTimeoutRunnable, COMMAND_SESSION_WINDOW_MS)
        mainHandler.postDelayed(commandStartRunnable, 200L)
    }

    private fun continueListeningForCommand() {
        if (mode != MicMode.COMMAND_ACTIVE) return
        val remainingMs = commandSessionDeadlineMs - SystemClock.elapsedRealtime()
        if (remainingMs <= 1200L) {
            mainHandler.removeCallbacks(commandSessionTimeoutRunnable)
            destroyRecognizer()
            setMode(MicMode.OFF)
            commandPartialBackup = ""
            _state.value = _state.value.copy(errorMessage = "No command heard — mic turned off.")
            scheduleWakeGate(3500L)
            return
        }
        destroyRecognizer()
        mainHandler.removeCallbacks(commandStartRunnable)
        mainHandler.postDelayed(commandStartRunnable, 180L)
    }

    private fun dispatchCommandAndCloseMic(rawSpoken: String) {
        val cleaned = rawSpoken.trim()
        val lower = cleaned.lowercase(Locale.US)

        // Cancel phrases turn the mic straight off without sending a prompt
        if (lower in CANCEL_COMMAND_PHRASES) {
            _state.value = _state.value.copy(partialTranscript = "", errorMessage = "Cancelled — mic turned off.")
            scheduleWakeGate(3500L)
            return
        }

        // If user repeated "Hey Jarvis" while already listening, strip it or keep listening patiently
        val wakeMatch = WAKE_PHRASE_REGEX.find(cleaned)
        val finalCommand = if (wakeMatch != null) {
            wakeMatch.groupValues[1].ifBlank { wakeMatch.groupValues[2] }.trim()
        } else {
            cleaned
        }

        if (finalCommand.isEmpty()) {
            // User said "Hey Jarvis" while mic was active -> reply "Yes boss", then keep listening patiently
            val greeting = wakeGreeting.ifBlank { "Yes boss" }
            commandPartialBackup = ""
            onWakeWordTriggered()
            _state.value = _state.value.copy(
                wakeWordDetectedPulse = true,
                partialTranscript = greeting,
                errorMessage = null,
            )
            mainHandler.postDelayed({
                _state.value = _state.value.copy(wakeWordDetectedPulse = false)
            }, 1600L)
            speakInternal(
                text = greeting,
                targetMode = MicMode.REPLYING_WAKE,
                tone = currentTone,
                preferredVoiceName = currentPreferredVoice,
            ) {
                startListeningInternal()
            }
            return
        }

        // Command received: mic is already OFF — hand command off cleanly
        commandPartialBackup = ""
        onFinalTranscript(finalCommand)
        scheduleWakeGate(4500L)
    }

    private fun beginCommandRecognitionInternal() {
        if (mode != MicMode.COMMAND_ACTIVE) return
        stopWakeGate()
        destroyRecognizer()

        runCatching {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        if (mode != MicMode.COMMAND_ACTIVE) return
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _state.value = _state.value.copy(rmsAmplitude = normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        if (mode != MicMode.COMMAND_ACTIVE) return
                        _state.value = _state.value.copy(rmsAmplitude = 0f)
                    }

                    override fun onError(error: Int) {
                        if (mode != MicMode.COMMAND_ACTIVE) return
                        // Keep the mic ON patiently like Google Assistant until user says a command (up to 25s)
                        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            val backup = commandPartialBackup.trim()
                            if (backup.isNotEmpty()) {
                                cancelCommandTimers()
                                destroyRecognizer()
                                setMode(MicMode.OFF)
                                _state.value = _state.value.copy(partialTranscript = backup, errorMessage = null)
                                dispatchCommandAndCloseMic(backup)
                            } else {
                                continueListeningForCommand()
                            }
                            return
                        }

                        cancelCommandTimers()
                        destroyRecognizer()
                        setMode(MicMode.OFF)
                        commandPartialBackup = ""
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
                            else -> "Voice stopped (code $error)."
                        }
                        _state.value = _state.value.copy(errorMessage = msg)
                        scheduleWakeGate(3500L)
                    }

                    override fun onResults(results: Bundle?) {
                        if (mode != MicMode.COMMAND_ACTIVE) return
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull().orEmpty().trim()
                            .ifEmpty { commandPartialBackup.trim() }

                        if (spoken.isEmpty()) {
                            // Still waiting for user's command — keep listening seamlessly
                            continueListeningForCommand()
                            return
                        }

                        // Got the command -> immediately turn OFF active mic!
                        cancelCommandTimers()
                        destroyRecognizer()
                        setMode(MicMode.OFF)
                        _state.value = _state.value.copy(
                            partialTranscript = spoken,
                            errorMessage = null,
                        )
                        dispatchCommandAndCloseMic(spoken)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        if (mode != MicMode.COMMAND_ACTIVE) return
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        if (partial.isNotEmpty()) {
                            commandPartialBackup = partial
                            _state.value = _state.value.copy(partialTranscript = partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                // Patient Google-style pause tolerance so user can finish speaking naturally
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_200L)
            }
            recognizer?.startListening(intent)
        }.onFailure { err ->
            cancelCommandTimers()
            destroyRecognizer()
            setMode(MicMode.OFF)
            commandPartialBackup = ""
            _state.value = _state.value.copy(
                errorMessage = err.localizedMessage ?: "Could not start voice input.",
            )
            scheduleWakeGate(3500L)
        }
    }

    fun stopListening() {
        mainHandler.post {
            cancelCommandTimers()
            cancelWakeTimers()
            commandPartialBackup = ""
            destroyRecognizer()
            setMode(MicMode.OFF)
            scheduleWakeGate(6000L)
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun speak(
        text: String,
        tone: VoiceTone,
        preferredVoiceName: String = "",
        pitchMultiplier: Float = currentPitchMultiplier,
        speechRateMultiplier: Float = currentSpeechRateMultiplier,
    ) {
        currentTone = tone
        currentPreferredVoice = preferredVoiceName
        currentPitchMultiplier = pitchMultiplier.coerceIn(0.5f, 1.5f)
        currentSpeechRateMultiplier = speechRateMultiplier.coerceIn(0.5f, 1.75f)
        speakInternal(
            text = text,
            targetMode = MicMode.SPEAKING_REPLY,
            tone = tone,
            preferredVoiceName = preferredVoiceName,
            onDone = {
                setMode(MicMode.OFF)
                // Generous cooldown so speaker reverb never re-triggers "Hey Jarvis"
                scheduleWakeGate(4000L)
            },
        )
    }

    private fun speakInternal(
        text: String,
        targetMode: MicMode,
        tone: VoiceTone,
        preferredVoiceName: String,
        onDone: () -> Unit,
    ) {
        val clean = text
            .replace(Regex("[*_#`]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
        if (!ttsReady || clean.isEmpty()) {
            mainHandler.post(onDone)
            return
        }

        mainHandler.post {
            cancelWakeTimers()
            cancelSpeechCallbacks()
            stopWakeGate()
            destroyRecognizer()
            setMode(targetMode)

            val engine = tts ?: run {
                onDone()
                return@post
            }
            applyBestVoice(engine, tone, preferredVoiceName)
            val utteranceId = UUID.randomUUID().toString()
            activeUtteranceId = utteranceId
            pendingAfterSpeechAction = onDone

            val timeoutMs = if (targetMode == MicMode.REPLYING_WAKE) 2800L else 12_000L
            mainHandler.postDelayed(speechTimeoutRunnable, timeoutMs)

            val launchDelay = if (targetMode == MicMode.REPLYING_WAKE) 180L else 0L
            val speakTask = Runnable {
                if (activeUtteranceId != utteranceId) return@Runnable
                val queued = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (queued != TextToSpeech.SUCCESS) {
                    cancelSpeechCallbacks()
                    onDone()
                }
            }
            if (launchDelay > 0L) {
                mainHandler.postDelayed(speakTask, launchDelay)
            } else {
                speakTask.run()
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            cancelSpeechCallbacks()
            runCatching { tts?.stop() }
            if (mode == MicMode.SPEAKING_REPLY || mode == MicMode.REPLYING_WAKE) {
                setMode(MicMode.OFF)
                scheduleWakeGate(1800L)
            }
        }
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    val engine = tts ?: return@TextToSpeech
                    engine.language = Locale.getDefault()
                    discoverVoices(engine)
                    applyBestVoice(engine, currentTone, currentPreferredVoice)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == activeUtteranceId) {
                                mainHandler.post {
                                    val action = pendingAfterSpeechAction
                                    cancelSpeechCallbacks()
                                    action?.invoke()
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (utteranceId == activeUtteranceId) {
                                mainHandler.post {
                                    val action = pendingAfterSpeechAction
                                    cancelSpeechCallbacks()
                                    action?.invoke()
                                }
                            }
                        }
                    })
                }
            }
        }
    }

    private fun discoverVoices(engine: TextToSpeech) {
        val currentLang = Locale.getDefault().language.lowercase(Locale.US)
        val all = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val filtered = all.filter { v ->
            val lang = v.locale?.language?.lowercase(Locale.US).orEmpty()
            lang == currentLang || lang == "en"
        }.ifEmpty { all }

        installedVoices = filtered.sortedByDescending { scoreVoice(it, preferMale = true) }

        val options = installedVoices.take(8).mapIndexed { index, v ->
            val isMale = isMaleVoice(v)
            val isHigh = v.quality >= Voice.QUALITY_HIGH || !v.isNetworkConnectionRequired
            val region = v.locale?.displayCountry?.takeIf { it.isNotBlank() }
                ?: v.locale?.language.orEmpty().uppercase(Locale.US)
            val kind = when {
                isMale -> "Male"
                isFemaleVoice(v) -> "Female"
                else -> "Natural"
            }
            val qualityTag = if (v.quality >= Voice.QUALITY_HIGH) "HD" else "Std"
            VoiceOption(
                id = v.name,
                label = "$kind $region ${index + 1} ($qualityTag)",
                isMaleLikely = isMale,
                isHighQuality = isHigh,
            )
        }
        mainHandler.post {
            _state.value = _state.value.copy(availableVoices = options)
        }
    }

    private fun isMaleVoice(voice: Voice): Boolean {
        val name = voice.name.lowercase(Locale.US)
        if (FEMALE_HINTS.any { name.contains(it) }) return false
        return MALE_HINTS.any { name.contains(it) }
    }

    private fun isFemaleVoice(voice: Voice): Boolean {
        val name = voice.name.lowercase(Locale.US)
        return FEMALE_HINTS.any { name.contains(it) }
    }

    private fun scoreVoice(voice: Voice, preferMale: Boolean): Int {
        var score = 0
        val name = voice.name.lowercase(Locale.US)
        val locale = voice.locale
        if (locale?.language == Locale.getDefault().language) score += 20
        if (locale?.country == Locale.getDefault().country) score += 10
        if (voice.quality >= Voice.QUALITY_VERY_HIGH) score += 30
        else if (voice.quality >= Voice.QUALITY_HIGH) score += 22
        else if (voice.quality >= Voice.QUALITY_NORMAL) score += 10
        if (!voice.isNetworkConnectionRequired) score += 12
        if (name.contains("neural") || name.contains("natural") || name.contains("wavenet") || name.contains("studio")) score += 18
        if (name.contains("legacy")) score -= 25

        val male = isMaleVoice(voice)
        val female = isFemaleVoice(voice)
        if (preferMale) {
            if (male) score += 45
            if (female) score -= 35
        } else {
            if (female) score += 45
            if (male) score -= 35
        }
        return score
    }

    private fun applyBestVoice(engine: TextToSpeech, tone: VoiceTone, preferredVoiceName: String) {
        if (installedVoices.isEmpty()) discoverVoices(engine)
        val explicit = if (preferredVoiceName.isNotBlank()) {
            installedVoices.firstOrNull { it.name == preferredVoiceName }
        } else {
            null
        }
        val chosen = explicit ?: when (tone) {
            VoiceTone.NATURAL_MALE -> installedVoices.maxByOrNull { scoreVoice(it, preferMale = true) }
            VoiceTone.WARM_FEMALE -> installedVoices.maxByOrNull { scoreVoice(it, preferMale = false) }
            VoiceTone.CRISP_NEUTRAL -> installedVoices.maxByOrNull { it.quality }
        }

        if (chosen != null) {
            runCatching { engine.voice = chosen }
            val humanPitch = when {
                tone == VoiceTone.NATURAL_MALE && isMaleVoice(chosen) -> 0.99f
                tone == VoiceTone.NATURAL_MALE -> 0.88f
                tone == VoiceTone.WARM_FEMALE && isFemaleVoice(chosen) -> 1.00f
                else -> tone.pitch
            }
            engine.setPitch((humanPitch * currentPitchMultiplier).coerceIn(0.5f, 2.0f))
            engine.setSpeechRate((tone.rate * currentSpeechRateMultiplier).coerceIn(0.5f, 2.0f))

            val friendlyLabel = _state.value.availableVoices.firstOrNull { it.id == chosen.name }?.label
                ?: if (tone == VoiceTone.NATURAL_MALE) "Human Male (Auto)" else tone.label
            mainHandler.post {
                _state.value = _state.value.copy(activeVoiceLabel = friendlyLabel)
            }
        } else {
            engine.setPitch((tone.pitch * currentPitchMultiplier).coerceIn(0.5f, 2.0f))
            engine.setSpeechRate((tone.rate * currentSpeechRateMultiplier).coerceIn(0.5f, 2.0f))
            mainHandler.post {
                _state.value = _state.value.copy(activeVoiceLabel = "${tone.label} (System)")
            }
        }
    }

    fun release() {
        mainHandler.post {
            wakeWordEnabled = false
            appInForeground = false
            cancelWakeTimers()
            cancelCommandTimers()
            cancelSpeechCallbacks()
            commandPartialBackup = ""
            stopWakeGate()
            destroyRecognizer()
            runCatching {
                tts?.stop()
                tts?.shutdown()
            }
            tts = null
            ttsReady = false
            setMode(MicMode.OFF)
        }
    }
}
