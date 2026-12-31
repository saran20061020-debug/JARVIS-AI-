package com.example.ai

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.prefs.QuickContact
import java.net.URLEncoder
import java.util.Locale

enum class SupportedApp(
    val id: String,
    val label: String,
    val subtitle: String,
    val keywords: List<String>,
) {
    PHONE("phone", "Phone", "Open dialer", listOf("phone", "dialer")),
    MESSAGES("messages", "Messages", "Open SMS app", listOf("messages", "sms", "text")),
    CAMERA("camera", "Camera", "Take a photo", listOf("camera", "photo")),
    CLOCK("clock", "Clock", "Alarms & timers", listOf("clock", "alarm", "timer")),
    CALENDAR("calendar", "Calendar", "Schedules & events", listOf("calendar", "schedule")),
    BROWSER("browser", "Browser", "Web browser", listOf("browser", "chrome", "web", "internet")),
    MAPS("maps", "Maps", "Navigation & places", listOf("maps", "map", "navigation")),
    CALCULATOR("calculator", "Calculator", "Quick math", listOf("calculator", "calc")),
    MUSIC("music", "Music", "Audio player", listOf("music", "songs", "spotify")),
    SETTINGS("settings", "Settings", "Device settings", listOf("settings", "device settings")),
}

sealed interface PendingAction {
    data class OpenApp(val app: SupportedApp) : PendingAction
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : PendingAction
    data class SetTimer(val seconds: Int, val label: String) : PendingAction
    data class WebSearch(val query: String) : PendingAction
    data class CallNumber(
        val name: String,
        val phoneNumber: String,
        val directCall: Boolean,
    ) : PendingAction
    data class WhatsAppChat(val name: String, val phoneNumber: String) : PendingAction
    data class PlayMusic(
        val query: String,
        val provider: MusicProvider = MusicProvider.ANY,
    ) : PendingAction
    data class OpenDeviceSetting(val label: String, val settingsAction: String) : PendingAction
    data class OpenExternalApp(
        val label: String,
        val packageName: String? = null,
        val fallbackUrl: String? = null,
    ) : PendingAction
}

enum class MusicProvider(val label: String, val packageName: String?) {
    ANY("music app", null),
    YOUTUBE("YouTube", "com.google.android.youtube"),
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("Spotify", "com.spotify.music"),
}

object AppLauncher {
    fun hasCallPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun lookupContact(
        context: Context,
        query: String,
        savedContacts: List<QuickContact>,
        useDeviceContacts: Boolean,
    ): Pair<String, String>? {
        val target = query.trim().lowercase(Locale.US)
        if (target.isEmpty()) return null

        // 1. Saved quick contacts first
        savedContacts.firstOrNull {
            it.name.lowercase(Locale.US).contains(target) || target.contains(it.name.lowercase(Locale.US))
        }?.let { return it.name to it.phoneNumber }

        // 2. Device Contacts lookup when enabled and permission granted
        if (useDeviceContacts && hasContactsPermission(context)) {
            runCatching {
                val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                )
                val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("%$query%")
                context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0) ?: query
                        val number = cursor.getString(1)?.replace(Regex("[^+0-9]"), "").orEmpty()
                        if (number.isNotBlank()) return name to number
                    }
                }
            }
        }
        return null
    }

    private data class KnownAppShortcut(
        val label: String,
        val packageName: String,
        val fallbackUrl: String,
    )

    private val KNOWN_APPS: Map<String, KnownAppShortcut> = mapOf(
        "youtube" to KnownAppShortcut("YouTube", "com.google.android.youtube", "https://www.youtube.com"),
        "you tube" to KnownAppShortcut("YouTube", "com.google.android.youtube", "https://www.youtube.com"),
        "yt" to KnownAppShortcut("YouTube", "com.google.android.youtube", "https://www.youtube.com"),
        "youtube music" to KnownAppShortcut("YouTube Music", "com.google.android.apps.youtube.music", "https://music.youtube.com"),
        "whatsapp" to KnownAppShortcut("WhatsApp", "com.whatsapp", "https://web.whatsapp.com"),
        "instagram" to KnownAppShortcut("Instagram", "com.instagram.android", "https://www.instagram.com"),
        "gmail" to KnownAppShortcut("Gmail", "com.google.android.gm", "https://mail.google.com"),
        "spotify" to KnownAppShortcut("Spotify", "com.spotify.music", "https://open.spotify.com"),
        "twitter" to KnownAppShortcut("X", "com.twitter.android", "https://x.com"),
        "facebook" to KnownAppShortcut("Facebook", "com.facebook.katana", "https://www.facebook.com"),
        "netflix" to KnownAppShortcut("Netflix", "com.netflix.mediaclient", "https://www.netflix.com"),
        "reddit" to KnownAppShortcut("Reddit", "com.reddit.frontpage", "https://www.reddit.com"),
        "linkedin" to KnownAppShortcut("LinkedIn", "com.linkedin.android", "https://www.linkedin.com"),
        "amazon" to KnownAppShortcut("Amazon", "com.amazon.mShop.android.shopping", "https://www.amazon.com"),
        "telegram" to KnownAppShortcut("Telegram", "org.telegram.messenger", "https://web.telegram.org"),
        "github" to KnownAppShortcut("GitHub", "com.github.android", "https://github.com"),
    )

    fun resolveExternalApp(context: Context, rawQuery: String): PendingAction.OpenExternalApp? {
        val cleaned = rawQuery.trim()
            .lowercase(Locale.US)
            .replace(Regex("^(?:the\\s+)?(?:app\\s+)?"), "")
            .replace(Regex("\\s+(?:app|please|now|for me)$"), "")
            .trim()
        if (cleaned.isEmpty()) return null

        val pm = context.packageManager

        // 1. Fast path for popular apps (prefers native app, falls back to web URL).
        KNOWN_APPS[cleaned]?.let { known ->
            val installedPkg = if (pm.getLaunchIntentForPackage(known.packageName) != null) {
                known.packageName
            } else {
                null
            }
            return PendingAction.OpenExternalApp(
                label = known.label,
                packageName = installedPkg,
                fallbackUrl = known.fallbackUrl,
            )
        }

        // 2. Match any installed launcher app by display label.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        val scored = activities.mapNotNull { info ->
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
            val pkg = info.activityInfo?.packageName.orEmpty()
            if (label.isEmpty() || pkg.isEmpty() || pkg == context.packageName) return@mapNotNull null
            val lowerLabel = label.lowercase(Locale.US)
            val score = when {
                lowerLabel == cleaned -> 3
                lowerLabel.startsWith(cleaned) -> 2
                lowerLabel.contains(cleaned) && cleaned.length >= 3 -> 1
                else -> 0
            }
            if (score > 0) Triple(score, label, pkg) else null
        }.maxByOrNull { it.first }

        if (scored != null) {
            return PendingAction.OpenExternalApp(
                label = scored.second,
                packageName = scored.third,
            )
        }

        return null
    }

    fun buildIntent(context: Context, action: PendingAction): Intent {
        return when (action) {
            is PendingAction.OpenApp -> when (action.app) {
                SupportedApp.PHONE -> Intent(Intent.ACTION_DIAL)
                SupportedApp.MESSAGES -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
                SupportedApp.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                SupportedApp.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
                SupportedApp.CALENDAR -> Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_CALENDAR)
                }
                SupportedApp.BROWSER -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
                SupportedApp.MAPS -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
                SupportedApp.CALCULATOR -> Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_CALCULATOR)
                }
                SupportedApp.MUSIC -> Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_MUSIC)
                }
                SupportedApp.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            }
            is PendingAction.SetAlarm -> Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            }
            is PendingAction.SetTimer -> Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            }
            is PendingAction.WebSearch -> {
                val encoded = URLEncoder.encode(action.query, "UTF-8")
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
            }
            is PendingAction.CallNumber -> {
                val sanitized = action.phoneNumber.replace(Regex("[^+0-9*#]"), "")
                val intentAction = if (action.directCall && hasCallPermission(context)) {
                    Intent.ACTION_CALL
                } else {
                    Intent.ACTION_DIAL
                }
                Intent(intentAction, Uri.parse("tel:$sanitized"))
            }
            is PendingAction.WhatsAppChat -> {
                val digits = action.phoneNumber.filter { it.isDigit() }
                Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=$digits"))
            }
            is PendingAction.PlayMusic -> buildPlayMusicIntent(context, action.query, action.provider)
            is PendingAction.OpenDeviceSetting -> Intent(action.settingsAction)
            is PendingAction.OpenExternalApp -> {
                val launchIntent = action.packageName?.let { pkg ->
                    context.packageManager.getLaunchIntentForPackage(pkg)
                }
                when {
                    launchIntent != null -> launchIntent
                    !action.fallbackUrl.isNullOrBlank() -> Intent(Intent.ACTION_VIEW, Uri.parse(action.fallbackUrl))
                    else -> throw ActivityNotFoundException("App ${action.label} not found.")
                }
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun buildPlayMusicIntent(
        context: Context,
        query: String,
        provider: MusicProvider,
    ): Intent {
        val pm = context.packageManager
        val encoded = URLEncoder.encode(query, "UTF-8")

        fun mediaSearchIntent(targetPkg: String?): Intent =
            Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra(android.app.SearchManager.QUERY, query)
                putExtra(MediaStore.EXTRA_MEDIA_TITLE, query)
                if (targetPkg != null) setPackage(targetPkg)
            }

        fun canHandle(intent: Intent): Boolean =
            runCatching { intent.resolveActivity(pm) != null }.getOrDefault(false)

        return when (provider) {
            MusicProvider.YOUTUBE -> {
                val mediaIntent = mediaSearchIntent(MusicProvider.YOUTUBE.packageName)
                if (canHandle(mediaIntent)) {
                    mediaIntent
                } else {
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
                    if (pm.getLaunchIntentForPackage("com.google.android.youtube") != null) {
                        web.setPackage("com.google.android.youtube")
                    }
                    web
                }
            }
            MusicProvider.YOUTUBE_MUSIC -> {
                val mediaIntent = mediaSearchIntent(MusicProvider.YOUTUBE_MUSIC.packageName)
                if (canHandle(mediaIntent)) {
                    mediaIntent
                } else {
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=$encoded"))
                    if (pm.getLaunchIntentForPackage("com.google.android.apps.youtube.music") != null) {
                        web.setPackage("com.google.android.apps.youtube.music")
                    }
                    web
                }
            }
            MusicProvider.SPOTIFY -> {
                val mediaIntent = mediaSearchIntent(MusicProvider.SPOTIFY.packageName)
                if (canHandle(mediaIntent)) {
                    mediaIntent
                } else if (pm.getLaunchIntentForPackage("com.spotify.music") != null) {
                    Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded")).apply {
                        setPackage("com.spotify.music")
                    }
                } else {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$encoded"))
                }
            }
            MusicProvider.ANY -> {
                // Prefer targeted apps that reliably auto-play from search, then generic handler, then web fallback.
                val ytMusic = mediaSearchIntent(MusicProvider.YOUTUBE_MUSIC.packageName)
                val spotify = mediaSearchIntent(MusicProvider.SPOTIFY.packageName)
                val yt = mediaSearchIntent(MusicProvider.YOUTUBE.packageName)
                val generic = mediaSearchIntent(null)
                when {
                    canHandle(ytMusic) -> ytMusic
                    canHandle(spotify) -> spotify
                    canHandle(yt) -> yt
                    canHandle(generic) -> generic
                    else -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
                }
            }
        }
    }

    fun execute(context: Context, action: PendingAction): Result<String> {
        return try {
            val intent = buildIntent(context, action)
            context.startActivity(intent)
            Result.success(
                when (action) {
                    is PendingAction.OpenApp -> "Opened ${action.app.label}."
                    is PendingAction.SetAlarm -> "Alarm ready in Clock app."
                    is PendingAction.SetTimer -> "Timer ready in Clock app."
                    is PendingAction.WebSearch -> "Opened web search for \"${action.query}\"."
                    is PendingAction.CallNumber -> {
                        if (action.directCall && hasCallPermission(context)) {
                            "Calling ${action.name} directly…"
                        } else {
                            "Opened dialer for ${action.name}."
                        }
                    }
                    is PendingAction.WhatsAppChat -> "Opened WhatsApp for ${action.name}."
                    is PendingAction.PlayMusic -> {
                        if (action.provider == MusicProvider.ANY) {
                            "Playing \"${action.query}\"…"
                        } else {
                            "Playing \"${action.query}\" on ${action.provider.label}…"
                        }
                    }
                    is PendingAction.OpenDeviceSetting -> "Opened ${action.label}."
                    is PendingAction.OpenExternalApp -> "Opened ${action.label}."
                }
            )
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No compatible app is installed for this action."))
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Phone call permission is required for direct calling."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun describe(context: Context, action: PendingAction): Pair<String, String> = when (action) {
        is PendingAction.OpenApp -> "Open ${action.app.label}?" to "JARVIS wants to launch ${action.app.label} (${action.app.subtitle})."
        is PendingAction.SetAlarm -> {
            val formatted = "%02d:%02d".format(action.hour, action.minute)
            "Set alarm for $formatted?" to "Open the Clock app to confirm alarm \"${action.label}\"."
        }
        is PendingAction.SetTimer -> {
            val mins = action.seconds / 60
            val secs = action.seconds % 60
            val label = if (mins > 0) "${mins}m ${if (secs > 0) "${secs}s" else ""}".trim() else "${secs}s"
            "Set $label timer?" to "Open the Clock app to start the timer."
        }
        is PendingAction.WebSearch -> "Search the web?" to "Open browser search results for \"${action.query}\"."
        is PendingAction.CallNumber -> {
            val mode = if (action.directCall && hasCallPermission(context)) {
                "place a direct call to"
            } else {
                "open the dialer for"
            }
            "Call ${action.name}?" to "JARVIS wants to $mode ${action.phoneNumber}."
        }
        is PendingAction.WhatsAppChat -> "Open WhatsApp for ${action.name}?" to "Launch WhatsApp chat/call for ${action.phoneNumber}."
        is PendingAction.PlayMusic -> "Play \"${action.query}\"?" to "Open ${action.provider.label} to play \"${action.query}\"."
        is PendingAction.OpenDeviceSetting -> "Open ${action.label}?" to "Launch Android ${action.label}."
        is PendingAction.OpenExternalApp -> "Open ${action.label}?" to "JARVIS wants to launch ${action.label}."
    }
}
