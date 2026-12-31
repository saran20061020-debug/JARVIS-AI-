package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

enum class VoiceTone(val label: String, val pitch: Float, val rate: Float) {
    NATURAL_MALE("Human Male", 0.97f, 0.97f),
    WARM_FEMALE("Warm Female", 1.04f, 0.99f),
    CRISP_NEUTRAL("Balanced", 1.00f, 1.00f),
}

enum class AiMode(val label: String, val subtitle: String) {
    FAST("Fast", "Instant replies for quick questions"),
    SMART("Smart", "Balanced everyday assistant"),
    THINK("Think", "Deeper reasoning for math, code & analysis"),
}

enum class GuardrailMode(val label: String, val subtitle: String) {
    WARN("Warn", "Flag detected secrets or PII while keeping text"),
    REDACT("Redact", "Mask secrets & PII automatically before sending"),
    BLOCK("Block", "Stop requests containing secrets or PII"),
}

enum class PrivacyMode(val label: String, val subtitle: String) {
    RELAXED("Relaxed", "Full cloud & voice features enabled"),
    GUARDED("Guarded", "Balanced protection with guardrails & audit logs"),
    STRICT_LOCAL("Strict Local", "Force on-device engine only — zero cloud egress"),
}

enum class HudTheme(val label: String, val subtitle: String) {
    STARK_BLUE("Stark Blue", "Arc reactor cyan & midnight blue"),
    IRON_MAN("Iron Man", "Mark LXXXV gold & hot-rod red"),
    STEALTH_BLACK("Stealth Black", "Tactical matte carbon & silver"),
    MATRIX_GREEN("Matrix Green", "Phosphor emerald terminal glow"),
}

data class QuickContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
)

val DEFAULT_CONNECTED_APPS: Set<String> = setOf(
    "phone", "messages", "camera", "clock", "calendar",
    "browser", "maps", "calculator", "music", "settings",
)

data class AssistantSettings(
    val userName: String = "Robin",
    val friendlyLevel: Float = 0.72f,
    val formalLevel: Float = 0.45f,
    val creativeLevel: Float = 0.65f,
    val voiceTone: VoiceTone = VoiceTone.NATURAL_MALE,
    val aiMode: AiMode = AiMode.SMART,
    val preferredVoiceName: String = "",
    val voicePitch: Float = 1.0f,
    val voiceSpeechRate: Float = 1.0f,
    val ttsEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val wakeGreeting: String = "Yes boss",
    val backgroundWakeEnabled: Boolean = false,
    val offlineOnlyMode: Boolean = false,
    val directCallEnabled: Boolean = false,
    val contactsAccessEnabled: Boolean = false,
    val appConnectsEnabled: Boolean = true,
    val connectedApps: Set<String> = DEFAULT_CONNECTED_APPS,
    val quickContacts: List<QuickContact> = emptyList(),
    val interestTech: Boolean = true,
    val interestProductivity: Boolean = true,
    val interestWellness: Boolean = false,
    val dailyRoutineOptimization: Boolean = true,
    val autoCloudSync: Boolean = true,
    val lastBackupMillis: Long = 0L,
    val guardrailMode: GuardrailMode = GuardrailMode.WARN,
    val privacyMode: PrivacyMode = PrivacyMode.GUARDED,
    val homeAssistantUrl: String = "",
    val homeAssistantEnabled: Boolean = false,
    val hudTheme: HudTheme = HudTheme.STARK_BLUE,
) {
    val personalizationPercent: Int
        get() {
            var score = 40
            if (userName.isNotBlank()) score += 10
            if (directCallEnabled) score += 10
            if (wakeWordEnabled) score += 10
            if (contactsAccessEnabled) score += 10
            if (interestTech) score += 10
            if (interestProductivity) score += 10
            if (dailyRoutineOptimization) score += 10
            return score.coerceIn(0, 100)
        }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val FRIENDLY = floatPreferencesKey("friendly_level")
        val FORMAL = floatPreferencesKey("formal_level")
        val CREATIVE = floatPreferencesKey("creative_level")
        val VOICE_TONE = stringPreferencesKey("voice_tone")
        val AI_MODE = stringPreferencesKey("ai_mode")
        val PREFERRED_VOICE = stringPreferencesKey("preferred_voice_name")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_SPEECH_RATE = floatPreferencesKey("voice_speech_rate")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val WAKE_GREETING = stringPreferencesKey("wake_greeting")
        val BACKGROUND_WAKE = booleanPreferencesKey("background_wake_enabled")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only")
        val DIRECT_CALL = booleanPreferencesKey("direct_call_enabled")
        val CONTACTS_ACCESS = booleanPreferencesKey("contacts_access_enabled")
        val APP_CONNECTS_ENABLED = booleanPreferencesKey("app_connects_enabled")
        val CONNECTED_APPS = stringPreferencesKey("connected_apps_csv")
        val QUICK_CONTACTS = stringPreferencesKey("quick_contacts_json")
        val INTEREST_TECH = booleanPreferencesKey("interest_tech")
        val INTEREST_PROD = booleanPreferencesKey("interest_productivity")
        val INTEREST_WELLNESS = booleanPreferencesKey("interest_wellness")
        val ROUTINE_OPT = booleanPreferencesKey("daily_routine_opt")
        val AUTO_CLOUD_SYNC = booleanPreferencesKey("auto_cloud_sync")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val GUARDRAIL_MODE = stringPreferencesKey("guardrail_mode")
        val PRIVACY_MODE = stringPreferencesKey("privacy_mode")
        val HA_URL = stringPreferencesKey("home_assistant_url")
        val HA_ENABLED = booleanPreferencesKey("home_assistant_enabled")
        val HUD_THEME = stringPreferencesKey("hud_theme")
    }

    private fun readFromPrefs(prefs: Preferences): AssistantSettings {
        val toneName = prefs[Keys.VOICE_TONE] ?: VoiceTone.NATURAL_MALE.name
        val tone = VoiceTone.entries.firstOrNull { it.name == toneName } ?: VoiceTone.NATURAL_MALE
        val modeName = prefs[Keys.AI_MODE] ?: AiMode.SMART.name
        val aiMode = AiMode.entries.firstOrNull { it.name == modeName } ?: AiMode.SMART
        return AssistantSettings(
            userName = prefs[Keys.USER_NAME] ?: "Robin",
            friendlyLevel = prefs[Keys.FRIENDLY] ?: 0.72f,
            formalLevel = prefs[Keys.FORMAL] ?: 0.45f,
            creativeLevel = prefs[Keys.CREATIVE] ?: 0.65f,
            voiceTone = tone,
            aiMode = aiMode,
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE] ?: "",
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.5f, 1.5f),
            voiceSpeechRate = (prefs[Keys.VOICE_SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 1.75f),
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: true,
            wakeGreeting = prefs[Keys.WAKE_GREETING]?.takeIf { it.isNotBlank() } ?: "Yes boss",
            backgroundWakeEnabled = prefs[Keys.BACKGROUND_WAKE] ?: false,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY] ?: false,
            directCallEnabled = prefs[Keys.DIRECT_CALL] ?: false,
            contactsAccessEnabled = prefs[Keys.CONTACTS_ACCESS] ?: false,
            appConnectsEnabled = prefs[Keys.APP_CONNECTS_ENABLED] ?: true,
            connectedApps = decodeApps(prefs[Keys.CONNECTED_APPS]),
            quickContacts = decodeContacts(prefs[Keys.QUICK_CONTACTS]),
            interestTech = prefs[Keys.INTEREST_TECH] ?: true,
            interestProductivity = prefs[Keys.INTEREST_PROD] ?: true,
            interestWellness = prefs[Keys.INTEREST_WELLNESS] ?: false,
            dailyRoutineOptimization = prefs[Keys.ROUTINE_OPT] ?: true,
            autoCloudSync = prefs[Keys.AUTO_CLOUD_SYNC] ?: true,
            lastBackupMillis = prefs[Keys.LAST_BACKUP_MILLIS] ?: 0L,
            guardrailMode = GuardrailMode.entries.firstOrNull { it.name == prefs[Keys.GUARDRAIL_MODE] }
                ?: GuardrailMode.WARN,
            privacyMode = PrivacyMode.entries.firstOrNull { it.name == prefs[Keys.PRIVACY_MODE] }
                ?: PrivacyMode.GUARDED,
            homeAssistantUrl = prefs[Keys.HA_URL] ?: "",
            homeAssistantEnabled = prefs[Keys.HA_ENABLED] ?: false,
            hudTheme = HudTheme.entries.firstOrNull { it.name == prefs[Keys.HUD_THEME] }
                ?: HudTheme.STARK_BLUE,
        )
    }

    val settings: Flow<AssistantSettings> = context.jarvisDataStore.data.map(::readFromPrefs)

    suspend fun update(transform: (AssistantSettings) -> AssistantSettings) {
        context.jarvisDataStore.edit { prefs ->
            val current = readFromPrefs(prefs)
            val next = transform(current)
            prefs[Keys.USER_NAME] = next.userName.trim().ifEmpty { "Robin" }
            prefs[Keys.FRIENDLY] = next.friendlyLevel.coerceIn(0f, 1f)
            prefs[Keys.FORMAL] = next.formalLevel.coerceIn(0f, 1f)
            prefs[Keys.CREATIVE] = next.creativeLevel.coerceIn(0f, 1f)
            prefs[Keys.VOICE_TONE] = next.voiceTone.name
            prefs[Keys.AI_MODE] = next.aiMode.name
            prefs[Keys.PREFERRED_VOICE] = next.preferredVoiceName
            prefs[Keys.VOICE_PITCH] = next.voicePitch.coerceIn(0.5f, 1.5f)
            prefs[Keys.VOICE_SPEECH_RATE] = next.voiceSpeechRate.coerceIn(0.5f, 1.75f)
            prefs[Keys.TTS_ENABLED] = next.ttsEnabled
            prefs[Keys.WAKE_WORD] = next.wakeWordEnabled
            prefs[Keys.WAKE_GREETING] = next.wakeGreeting.trim().ifEmpty { "Yes boss" }
            prefs[Keys.BACKGROUND_WAKE] = next.backgroundWakeEnabled
            prefs[Keys.OFFLINE_ONLY] = next.offlineOnlyMode
            prefs[Keys.DIRECT_CALL] = next.directCallEnabled
            prefs[Keys.CONTACTS_ACCESS] = next.contactsAccessEnabled
            prefs[Keys.APP_CONNECTS_ENABLED] = next.appConnectsEnabled
            prefs[Keys.CONNECTED_APPS] = next.connectedApps.joinToString(",")
            prefs[Keys.QUICK_CONTACTS] = encodeContacts(next.quickContacts)
            prefs[Keys.INTEREST_TECH] = next.interestTech
            prefs[Keys.INTEREST_PROD] = next.interestProductivity
            prefs[Keys.INTEREST_WELLNESS] = next.interestWellness
            prefs[Keys.ROUTINE_OPT] = next.dailyRoutineOptimization
            prefs[Keys.AUTO_CLOUD_SYNC] = next.autoCloudSync
            prefs[Keys.LAST_BACKUP_MILLIS] = next.lastBackupMillis
            prefs[Keys.GUARDRAIL_MODE] = next.guardrailMode.name
            prefs[Keys.PRIVACY_MODE] = next.privacyMode.name
            prefs[Keys.HA_URL] = next.homeAssistantUrl.trim()
            prefs[Keys.HA_ENABLED] = next.homeAssistantEnabled
            prefs[Keys.HUD_THEME] = next.hudTheme.name
        }
    }

    suspend fun clearAll() {
        context.jarvisDataStore.edit { it.clear() }
    }

    private fun encodeContacts(list: List<QuickContact>): String {
        val arr = JSONArray()
        list.forEach { contact ->
            val obj = JSONObject()
                .put("id", contact.id)
                .put("name", contact.name)
                .put("phone", contact.phoneNumber)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeContacts(raw: String?): List<QuickContact> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        QuickContact(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            phoneNumber = obj.optString("phone"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeApps(raw: String?): Set<String> {
        if (raw == null) return DEFAULT_CONNECTED_APPS
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}
