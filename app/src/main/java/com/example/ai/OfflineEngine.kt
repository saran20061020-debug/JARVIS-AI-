package com.example.ai

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.Settings
import com.example.data.prefs.AssistantSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

sealed interface OfflineResult {
    data class Reply(
        val text: String,
        val pendingAction: PendingAction? = null,
        val executeImmediately: Boolean = false,
        val createNote: Pair<String, String>? = null,
        val createReminder: Pair<String, Long>? = null,
        val createTask: String? = null,
        val createMemory: String? = null,
        val requestBriefing: Boolean = false,
        val requestScene: JarvisScene? = null,
    ) : OfflineResult

    data class NeedsCloud(val webSearchQuery: String? = null) : OfflineResult
}

object OfflineEngine {
    private val CALL_REGEX = Regex(
        "^(?:call|dial|phone|ring)\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val MATH_REGEX = Regex(
        "^(?:what is|calculate|compute|solve)?\\s*(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/xX×÷])\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\??$",
        RegexOption.IGNORE_CASE,
    )
    private val PERCENT_REGEX = Regex(
        "(?:what is\\s+)?(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*(\\d+(?:\\.\\d+)?)",
        RegexOption.IGNORE_CASE,
    )
    private val ALARM_REGEX = Regex(
        "alarm.*?(?:for|at)\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?",
        RegexOption.IGNORE_CASE,
    )
    private val TIMER_REGEX = Regex(
        "timer.*?(?:for)\\s+(\\d+)\\s*(second|sec|minute|min|hour|hr)s?",
        RegexOption.IGNORE_CASE,
    )
    private val REMIND_IN_REGEX = Regex(
        "remind\\s+(?:me\\s+)?(?:to\\s+)?(.+?)\\s+in\\s+(\\d+)\\s*(minute|min|hour|hr|second|sec)s?",
        RegexOption.IGNORE_CASE,
    )
    private val NOTE_REGEX = Regex(
        "^(?:take a note|save note|create note|new note|note)\\s*[:\\-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val TASK_REGEX = Regex(
        "^(?:add task|create task|new task|add to[- ]do|todo)\\s*[:\\-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val SEARCH_REGEX = Regex(
        "^(?:search(?: the web)?(?: for)?|google|look up|find online)\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val WAKE_GREETING_REGEX = Regex(
        "^(?:hey|hi|ok|okay)\\s+jarvis[!.,?]*$|^jarvis[!.,?]*$",
        RegexOption.IGNORE_CASE,
    )
    private val WHATSAPP_REGEX = Regex(
        "^(?:whatsapp(?:\\s+call|\\s+video\\s+call|\\s+message|\\s+chat)?|video\\s+call)\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val OPEN_AND_PLAY_REGEX = Regex(
        "^(?:open|launch|start)\\s+(youtube\\s+music|yt\\s+music|youtube|yt|spotify|music(?:\\s+app|\\s+player)?)(?:\\s+and|\\s+then|\\s+to)?\\s+play\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val PLAY_QUERY_REGEX = Regex(
        "^play\\s+(.+?)(?:\\s+(?:on|in|using|via|from)\\s+(youtube\\s+music|yt\\s+music|youtube|yt|spotify|music(?:\\s+app|\\s+player)?))?$",
        RegexOption.IGNORE_CASE,
    )

    private fun parseMusicProvider(raw: String?): MusicProvider {
        val norm = raw?.trim()?.lowercase(Locale.US).orEmpty()
        return when {
            norm.contains("youtube music") || norm.contains("yt music") -> MusicProvider.YOUTUBE_MUSIC
            norm.contains("youtube") || norm == "yt" -> MusicProvider.YOUTUBE
            norm.contains("spotify") -> MusicProvider.SPOTIFY
            else -> MusicProvider.ANY
        }
    }
    private val MEMORY_REGEX = Regex(
        "^(?:remember(?:\\s+that)?|save\\s+to\\s+memory)\\s*[:\\-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE,
    )

    fun process(
        context: Context,
        rawInput: String,
        settings: AssistantSettings,
        isOnline: Boolean,
    ): OfflineResult {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.US)
        val userName = settings.userName

        // Wake greeting ("Hey Jarvis", "Jarvis") works instantly online and offline
        if (WAKE_GREETING_REGEX.matches(text)) {
            return OfflineResult.Reply(
                text = settings.wakeGreeting.ifBlank { "Yes boss" },
            )
        }

        // Daily context-aware briefing
        if (Regex("\\b(daily briefing|morning briefing|brief me|my briefing|today'?s briefing)\\b").containsMatchIn(lower)) {
            return OfflineResult.Reply(
                text = "Preparing your context-aware briefing.",
                requestBriefing = true,
            )
        }

        // Reversible scenes (Morning, Focus, Away, Sleep)
        when {
            Regex("\\b(morning mode|morning scene|start morning)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Ready to run the Morning scene. Review the steps to confirm.",
                    requestScene = JarvisScene.MORNING,
                )
            Regex("\\b(focus mode|focus scene|deep work mode)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Ready to run the Focus scene. Review the steps to confirm.",
                    requestScene = JarvisScene.FOCUS,
                )
            Regex("\\b(away mode|away scene|leaving home)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Ready to run the Away scene. Review the steps to confirm.",
                    requestScene = JarvisScene.AWAY,
                )
            Regex("\\b(sleep mode|sleep scene|bedtime mode|goodnight mode)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Ready to run the Sleep scene. Review the steps to confirm.",
                    requestScene = JarvisScene.SLEEP,
                )
        }

        // Flashlight / torch controls
        if (Regex("\\b(turn on (?:the )?(?:flashlight|torch|flash)|(?:flashlight|torch) on|enable (?:flashlight|torch))\\b").containsMatchIn(lower)) {
            val result = DeviceController.setTorch(context, enabled = true)
            return OfflineResult.Reply(
                text = result.getOrElse { it.localizedMessage ?: "Flashlight unavailable on this device." },
            )
        }
        if (Regex("\\b(turn off (?:the )?(?:flashlight|torch|flash)|(?:flashlight|torch) off|disable (?:flashlight|torch))\\b").containsMatchIn(lower)) {
            val result = DeviceController.setTorch(context, enabled = false)
            return OfflineResult.Reply(
                text = result.getOrElse { it.localizedMessage ?: "Flashlight unavailable on this device." },
            )
        }
        if (Regex("\\b(toggle (?:the )?(?:flashlight|torch)|flashlight|torch)\\b").containsMatchIn(lower) && lower.split(" ").size <= 4) {
            val result = DeviceController.toggleTorch(context)
            return OfflineResult.Reply(
                text = result.getOrElse { it.localizedMessage ?: "Flashlight unavailable on this device." },
            )
        }

        // Music playback controls & YouTube Music search
        when {
            Regex("^(?:pause|resume|play|stop)(?:\\s+(?:the\\s+)?music|\\s+song|\\s+playback)?$").matches(lower) -> {
                val res = DeviceController.playPauseMusic(context)
                return OfflineResult.Reply(res.getOrElse { it.localizedMessage ?: "Unable to control music playback." })
            }
            Regex("\\b(next song|next track|skip song|skip track)\\b").containsMatchIn(lower) -> {
                val res = DeviceController.nextTrack(context)
                return OfflineResult.Reply(res.getOrElse { it.localizedMessage ?: "Unable to skip track." })
            }
            Regex("\\b(previous song|previous track|prev song|prev track|last song)\\b").containsMatchIn(lower) -> {
                val res = DeviceController.previousTrack(context)
                return OfflineResult.Reply(res.getOrElse { it.localizedMessage ?: "Unable to go to previous track." })
            }
        }
        OPEN_AND_PLAY_REGEX.find(text)?.let { match ->
            var provider = parseMusicProvider(match.groupValues[1])
            var query = match.groupValues[2]
                .replace(Regex("\\s+(?:please|now|for me)$", RegexOption.IGNORE_CASE), "")
                .trim()
            val trailingProvider = Regex(
                "\\s+(?:on|in|using|via|from)\\s+(youtube\\s+music|yt\\s+music|youtube|yt|spotify|music(?:\\s+app|\\s+player)?)$",
                RegexOption.IGNORE_CASE,
            ).find(query)
            if (trailingProvider != null) {
                provider = parseMusicProvider(trailingProvider.groupValues[1])
                query = query.removeRange(trailingProvider.range).trim()
            }
            if (query.isNotEmpty()) {
                val targetLabel = if (provider == MusicProvider.ANY) "your music app" else provider.label
                return OfflineResult.Reply(
                    text = "Playing \"$query\" on $targetLabel.",
                    pendingAction = PendingAction.PlayMusic(query, provider),
                    executeImmediately = true,
                )
            }
        }
        PLAY_QUERY_REGEX.find(text)?.let { match ->
            val query = match.groupValues[1]
                .replace(Regex("\\s+(?:please|now|for me)$", RegexOption.IGNORE_CASE), "")
                .trim()
            val provider = parseMusicProvider(match.groupValues.getOrNull(2))
            if (query.isNotEmpty() && query.lowercase(Locale.US) !in setOf("music", "song", "songs", "audio", "playback")) {
                val targetLabel = if (provider == MusicProvider.ANY) "your music app" else provider.label
                return OfflineResult.Reply(
                    text = "Playing \"$query\" on $targetLabel.",
                    pendingAction = PendingAction.PlayMusic(query, provider),
                    executeImmediately = true,
                )
            }
        }

        // Device system settings shortcuts
        when {
            Regex("\\b(wi[- ]?fi settings|open wi[- ]?fi)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Opening Wi-Fi settings.",
                    pendingAction = PendingAction.OpenDeviceSetting("Wi-Fi Settings", Settings.ACTION_WIFI_SETTINGS),
                    executeImmediately = true,
                )
            Regex("\\b(bluetooth settings|open bluetooth)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Opening Bluetooth settings.",
                    pendingAction = PendingAction.OpenDeviceSetting("Bluetooth Settings", Settings.ACTION_BLUETOOTH_SETTINGS),
                    executeImmediately = true,
                )
            Regex("\\b(sound settings|volume settings|audio settings)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Opening Sound settings.",
                    pendingAction = PendingAction.OpenDeviceSetting("Sound Settings", Settings.ACTION_SOUND_SETTINGS),
                    executeImmediately = true,
                )
            Regex("\\b(display settings|brightness settings|screen settings)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Opening Display settings.",
                    pendingAction = PendingAction.OpenDeviceSetting("Display Settings", Settings.ACTION_DISPLAY_SETTINGS),
                    executeImmediately = true,
                )
            Regex("\\b(battery settings|power settings)\\b").containsMatchIn(lower) ->
                return OfflineResult.Reply(
                    text = "Opening Battery settings.",
                    pendingAction = PendingAction.OpenDeviceSetting("Battery Settings", Settings.ACTION_BATTERY_SAVER_SETTINGS),
                    executeImmediately = true,
                )
        }

        // Smart Memory storage ("Remember that ...")
        MEMORY_REGEX.find(text)?.let { match ->
            val fact = match.groupValues[1].trim()
            if (fact.isNotEmpty() && !lower.startsWith("remind ")) {
                return OfflineResult.Reply(
                    text = "Saved to Smart Memory: \"$fact\".",
                    createMemory = fact,
                )
            }
        }

        // WhatsApp chat / call command
        WHATSAPP_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].trim()
            val digitsOnly = target.replace(Regex("[^+0-9]"), "")
            if (digitsOnly.length >= 7 && target.none { it.isLetter() }) {
                return OfflineResult.Reply(
                    text = "Ready to open WhatsApp for $digitsOnly.",
                    pendingAction = PendingAction.WhatsAppChat(digitsOnly, digitsOnly),
                )
            }
            val contact = AppLauncher.lookupContact(
                context = context,
                query = target,
                savedContacts = settings.quickContacts,
                useDeviceContacts = settings.contactsAccessEnabled,
            )
            if (contact != null) {
                val (name, number) = contact
                return OfflineResult.Reply(
                    text = "Ready to open WhatsApp for $name.",
                    pendingAction = PendingAction.WhatsAppChat(name, number),
                )
            }
            return OfflineResult.Reply(
                text = "I couldn't find \"$target\" for WhatsApp. Add them under Quick Call Contacts or enable Contacts Access.",
            )
        }

        // 0. Direct phone call command ("Call Mom", "Call 555-1234", "Dial Alex")
        CALL_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].trim()
            val digitsOnly = target.replace(Regex("[^+0-9*#]"), "")
            val isDirectAllowed = settings.directCallEnabled && AppLauncher.hasCallPermission(context)

            if (digitsOnly.length >= 3 && digitsOnly.count { it.isDigit() } >= target.count { it.isDigit() } && target.none { it.isLetter() }) {
                return OfflineResult.Reply(
                    text = if (isDirectAllowed) "Calling $digitsOnly directly now." else "Opening the dialer for $digitsOnly.",
                    pendingAction = PendingAction.CallNumber(digitsOnly, digitsOnly, directCall = isDirectAllowed),
                    executeImmediately = isDirectAllowed,
                )
            }

            val contact = AppLauncher.lookupContact(
                context = context,
                query = target,
                savedContacts = settings.quickContacts,
                useDeviceContacts = settings.contactsAccessEnabled,
            )
            if (contact != null) {
                val (name, number) = contact
                return OfflineResult.Reply(
                    text = if (isDirectAllowed) "Calling $name directly now." else "Opening the dialer for $name ($number).",
                    pendingAction = PendingAction.CallNumber(name, number, directCall = isDirectAllowed),
                    executeImmediately = isDirectAllowed,
                )
            }

            return OfflineResult.Reply(
                text = "I couldn't find \"$target\". Add them under Connect & Call in Settings or enable Contacts Access.",
            )
        }

        // 1. Offline note creation
        NOTE_REGEX.find(text)?.let { match ->
            val body = match.groupValues[1].trim()
            if (body.isNotEmpty()) {
                val title = body.split(" ").take(5).joinToString(" ").replaceFirstChar { it.uppercase() }
                return OfflineResult.Reply(
                    text = "Got it, $userName. I saved that note offline under \"$title\".",
                    createNote = title to body,
                )
            }
        }

        // 2. Offline reminder creation
        REMIND_IN_REGEX.find(text)?.let { match ->
            val title = match.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            val amount = match.groupValues[2].toLongOrNull() ?: 5L
            val unit = match.groupValues[3].lowercase(Locale.US)
            val millisDelta = when {
                unit.startsWith("h") -> amount * 3_600_000L
                unit.startsWith("s") -> amount * 1_000L
                else -> amount * 60_000L
            }
            val triggerAt = System.currentTimeMillis() + millisDelta
            val formattedTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(triggerAt))
            return OfflineResult.Reply(
                text = "Reminder saved offline: \"$title\" at $formattedTime.",
                createReminder = title to triggerAt,
            )
        }

        if (lower.startsWith("remind me to ") || lower.startsWith("remind me ")) {
            val cleaned = text.replace(Regex("^remind\\s+me\\s+(?:to\\s+)?", RegexOption.IGNORE_CASE), "").trim()
            if (cleaned.isNotEmpty()) {
                val triggerAt = System.currentTimeMillis() + 3_600_000L
                val formattedTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(triggerAt))
                return OfflineResult.Reply(
                    text = "Saved offline reminder \"$cleaned\" for $formattedTime.",
                    createReminder = cleaned.replaceFirstChar { it.uppercase() } to triggerAt,
                )
            }
        }

        // 3. Offline task creation
        TASK_REGEX.find(text)?.let { match ->
            val title = match.groupValues[1].trim().replaceFirstChar { it.uppercase() }
            if (title.isNotEmpty()) {
                return OfflineResult.Reply(
                    text = "Added \"$title\" to your offline to-do list.",
                    createTask = title,
                )
            }
        }

        // 4. Alarm & Timer intents
        ALARM_REGEX.find(text)?.let { match ->
            var hour = match.groupValues[1].toIntOrNull() ?: 7
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val amPm = match.groupValues[3].lowercase(Locale.US)
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            hour = hour.coerceIn(0, 23)
            val safeMin = minute.coerceIn(0, 59)
            return OfflineResult.Reply(
                text = "Ready to set an alarm for %02d:%02d. Confirm to open Clock.".format(hour, safeMin),
                pendingAction = PendingAction.SetAlarm(hour, safeMin, "JARVIS Alarm"),
            )
        }

        TIMER_REGEX.find(text)?.let { match ->
            val value = match.groupValues[1].toIntOrNull() ?: 1
            val unit = match.groupValues[2].lowercase(Locale.US)
            val seconds = when {
                unit.startsWith("h") -> value * 3600
                unit.startsWith("m") -> value * 60
                else -> value
            }
            return OfflineResult.Reply(
                text = "Ready to start a $value $unit timer. Confirm to open Clock.",
                pendingAction = PendingAction.SetTimer(seconds, "JARVIS Timer"),
            )
        }

        // 5. App launcher intents — launch immediately without asking confirmation
        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.startsWith("start ")) {
            val targetName = text
                .replace(Regex("^(?:open|launch|start)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+(?:app|please|now|for me)$", RegexOption.IGNORE_CASE), "")
                .trim()

            // First try popular external & installed launcher apps (e.g., YouTube, WhatsApp, Instagram, etc.)
            // so "open youtube" or any installed app launches immediately.
            val externalApp = AppLauncher.resolveExternalApp(context, targetName)
            val matchedApp = SupportedApp.entries.firstOrNull { app ->
                app.keywords.any { kw -> lower.contains(kw) }
            }

            if (externalApp != null && (matchedApp == null || targetName.lowercase(Locale.US) in setOf("youtube", "you tube", "yt", "youtube music", "whatsapp", "instagram", "spotify", "gmail", "netflix", "reddit", "twitter", "facebook", "linkedin", "amazon", "telegram", "github"))) {
                return OfflineResult.Reply(
                    text = "Opening ${externalApp.label}.",
                    pendingAction = externalApp,
                    executeImmediately = true,
                )
            }

            if (matchedApp != null) {
                if (!settings.appConnectsEnabled) {
                    return OfflineResult.Reply(
                        text = "App connects are turned off. Enable App Connects in Assistant settings to open ${matchedApp.label}.",
                    )
                }
                if (matchedApp.id !in settings.connectedApps) {
                    return OfflineResult.Reply(
                        text = "${matchedApp.label} is not connected yet. Turn it on under Connect Apps in Assistant settings.",
                    )
                }
                return OfflineResult.Reply(
                    text = "Opening ${matchedApp.label}.",
                    pendingAction = PendingAction.OpenApp(matchedApp),
                    executeImmediately = true,
                )
            }
        }

        // 6. Time & date
        if (Regex("\\b(what time|current time|time now|the time)\\b").containsMatchIn(lower)) {
            val now = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            return OfflineResult.Reply("It is currently $now.")
        }
        if (Regex("\\b(what day|today'?s date|current date|what date)\\b").containsMatchIn(lower)) {
            val today = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
            return OfflineResult.Reply("Today is $today.")
        }

        // 7. Battery & connectivity status
        if (lower.contains("battery")) {
            return OfflineResult.Reply(readBatteryStatus(context))
        }
        if (lower.contains("online") || lower.contains("internet") || lower.contains("network status")) {
            val status = if (isOnline) {
                "Online and connected. Cloud AI router is active."
            } else {
                "Currently offline. Local engine is active for calls, notes, reminders, math, and device commands."
            }
            return OfflineResult.Reply(status)
        }

        // 8. Offline math calculator
        PERCENT_REGEX.find(text)?.let { match ->
            val pct = match.groupValues[1].toDoubleOrNull()
            val total = match.groupValues[2].toDoubleOrNull()
            if (pct != null && total != null) {
                val res = (pct / 100.0) * total
                return OfflineResult.Reply("$pct% of $total is ${formatNumber(res)}.")
            }
        }

        MATH_REGEX.find(text)?.let { match ->
            val a = match.groupValues[1].toDoubleOrNull()
            val op = match.groupValues[2]
            val b = match.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op.lowercase(Locale.US)) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "x", "×" -> a * b
                    "/", "÷" -> if (b != 0.0) a / b else null
                    else -> null
                }
                return if (res != null) {
                    OfflineResult.Reply("The answer is ${formatNumber(res)}.")
                } else {
                    OfflineResult.Reply("Cannot divide by zero.")
                }
            }
        }

        // 9. Web search detection
        SEARCH_REGEX.find(text)?.let { match ->
            val query = match.groupValues[1].trim()
            if (query.isNotEmpty()) {
                return OfflineResult.NeedsCloud(webSearchQuery = query)
            }
        }

        // 10. Quick offline greetings when offline
        if (!isOnline) {
            return when {
                lower in listOf("hi", "hello", "hey") -> {
                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    val part = when {
                        hour < 12 -> "morning"
                        hour < 17 -> "afternoon"
                        else -> "evening"
                    }
                    OfflineResult.Reply(
                        "Good $part, $userName. I'm in offline mode. I can place calls, check time or battery, do math, save notes, reminders, and tasks, or open apps."
                    )
                }
                lower.contains("help") || lower.contains("what can you do") -> {
                    OfflineResult.Reply(
                        "Try: \"call Mom\", \"take a note: ...\", \"remind me to ... in 10 minutes\", \"add task ...\", \"set alarm for 7:30 am\", or \"open camera\"."
                    )
                }
                else -> OfflineResult.Reply(
                    "Offline Mode is active. Connect to the internet or disable Offline Only mode in Settings for Cloud AI chat."
                )
            }
        }

        return OfflineResult.NeedsCloud()
    }

    private fun readBatteryStatus(context: Context): String {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (level < 0 || scale <= 0) {
            return "Unable to read battery level on this device."
        }
        val pct = (level * 100f / scale).toInt()
        val stateText = if (charging) "and charging" else "on battery"
        return "Battery is at $pct% $stateText."
    }

    private fun formatNumber(value: Double): String {
        return if (abs(value - value.toLong()) < 1e-9) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }
}
