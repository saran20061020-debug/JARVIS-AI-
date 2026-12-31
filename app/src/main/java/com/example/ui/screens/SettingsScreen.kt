package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.VoiceState
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.GuardrailMode
import com.example.data.prefs.HudTheme
import com.example.data.prefs.PrivacyMode
import com.example.data.prefs.QuickContact
import com.example.data.prefs.VoiceTone
import com.example.ui.components.GlassCard
import com.example.ui.components.GoogleAccountCard
import com.example.ui.components.GoogleAccountUiState
import com.example.ui.theme.CloudEmerald
import com.example.ui.theme.LocalJarvisPalette
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.paletteFor

private val ElectricCyan: Color @Composable get() = LocalJarvisPalette.current.primary
private val CyanBorder: Color @Composable get() = LocalJarvisPalette.current.borderAccent
private val SapphireBlue: Color @Composable get() = LocalJarvisPalette.current.secondary
private val AuroraViolet: Color @Composable get() = LocalJarvisPalette.current.tertiary
private val GlassNavy: Color @Composable get() = LocalJarvisPalette.current.panel
private val ElevatedNavy: Color @Composable get() = LocalJarvisPalette.current.panelHigh
private val GlassBorder: Color @Composable get() = LocalJarvisPalette.current.border
private val IceWhite: Color @Composable get() = LocalJarvisPalette.current.inkPrimary
private val MistBlue: Color @Composable get() = LocalJarvisPalette.current.inkMuted
private val VoidBlack: Color @Composable get() = LocalJarvisPalette.current.bgVoid

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    voiceState: VoiceState,
    accountState: GoogleAccountUiState,
    isOnline: Boolean,
    hasMicPermission: Boolean,
    hasCallPermission: Boolean,
    hasContactsPermission: Boolean,
    onSignInGoogle: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onRestoreCloud: () -> Unit,
    onClearLocalData: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onSignOutGoogle: (clearLocalCache: Boolean) -> Unit,
    onUpdateSettings: ((AssistantSettings) -> AssistantSettings) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleBackgroundWake: (Boolean) -> Unit,
    onToggleAppConnects: (Boolean) -> Unit,
    onToggleConnectApp: (String, Boolean) -> Unit,
    onToggleDirectCall: (Boolean) -> Unit,
    onToggleContactsAccess: (Boolean) -> Unit,
    onAddQuickContact: (name: String, phone: String) -> Unit,
    onDeleteQuickContact: (String) -> Unit,
    onCallQuickContact: (QuickContact) -> Unit,
    onTestVoice: () -> Unit,
    onSetGuardrailMode: (GuardrailMode) -> Unit = {},
    onSetPrivacyMode: (PrivacyMode) -> Unit = {},
    onOpenCommandHubTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showNameDialog by remember { mutableStateOf(false) }
    var showGreetingDialog by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .widthIn(max = 600.dp),
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Assistant Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = IceWhite,
        )
        Text(
            text = "Direct call access, natural human voice & AI preferences",
            style = MaterialTheme.typography.bodySmall,
            color = MistBlue,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Google Account & Data Security card
        GoogleAccountCard(
            accountState = accountState,
            onSignInClick = onSignInGoogle,
            onToggleAutoSync = onToggleAutoSync,
            onBackupNow = onBackupNow,
            onRestoreCloud = onRestoreCloud,
            onClearLocalData = onClearLocalData,
            onDeleteCloudData = onDeleteCloudData,
            onSignOut = onSignOutGoogle,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Adapt & Learn glowing ring gauge
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = CyanBorder.copy(alpha = 0.65f),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AdaptLearnGauge(percent = settings.personalizationPercent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ADAPT & LEARN",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "User: ${settings.userName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                    )
                    Text(
                        text = if (isOnline && !settings.offlineOnlyMode) {
                            "Router: Cloud AI + Offline"
                        } else {
                            "Router: Offline Engine"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        onClick = { showNameDialog = true },
                        shape = RoundedCornerShape(50),
                        color = ElectricCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CyanBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_edit_name_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Edit Name",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // HUD Theme Customizer card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = CyanBorder.copy(alpha = 0.65f),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "HUD THEME",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                        )
                    }
                    Text(
                        text = settings.hudTheme.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MistBlue,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Customize the arc orb, backdrop glow, dock & HUD accents",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
                Spacer(modifier = Modifier.height(12.dp))
                HudTheme.entries.chunked(2).forEachIndexed { rowIdx, rowThemes ->
                    if (rowIdx > 0) Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowThemes.forEach { theme ->
                            val swatch = paletteFor(theme)
                            val selected = settings.hudTheme == theme
                            Surface(
                                onClick = { onUpdateSettings { it.copy(hudTheme = theme) } },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) swatch.primary.copy(alpha = 0.14f) else swatch.bgVoid.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) swatch.primary else GlassBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 64.dp)
                                    .testTag("settings_theme_${theme.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch.primary)
                                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch.secondary)
                                                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "${theme.label} selected",
                                                tint = swatch.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = theme.label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) swatch.primary else IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = theme.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistBlue,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // NEW: Connect & Direct Call settings card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = CyanBorder.copy(alpha = 0.65f),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = CloudEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CONNECT & DIRECT CALL",
                            style = MaterialTheme.typography.labelMedium,
                            color = CloudEmerald,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                ToggleRow(
                    title = "Direct Call Mode",
                    subtitle = if (settings.directCallEnabled && hasCallPermission) {
                        "Connected • Say \"Call Mom\" to place calls directly"
                    } else {
                        "Allow JARVIS to place phone calls directly (falls back to dialer)"
                    },
                    checked = settings.directCallEnabled && hasCallPermission,
                    accent = CloudEmerald,
                    tag = "settings_direct_call_switch",
                    onCheckedChange = onToggleDirectCall,
                )

                Spacer(modifier = Modifier.height(6.dp))

                ToggleRow(
                    title = "Connect Phone Contacts",
                    subtitle = if (settings.contactsAccessEnabled && hasContactsPermission) {
                        "Connected • Lookup saved contacts by name"
                    } else {
                        "Let JARVIS find contacts when calling by name"
                    },
                    checked = settings.contactsAccessEnabled && hasContactsPermission,
                    accent = ElectricCyan,
                    tag = "settings_contacts_switch",
                    onCheckedChange = onToggleContactsAccess,
                )

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color(0xFF1A2949))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quick Call Contacts",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                        )
                    }
                    Surface(
                        onClick = { showAddContactDialog = true },
                        shape = RoundedCornerShape(50),
                        color = ElectricCyan.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CyanBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_add_contact_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (settings.quickContacts.isEmpty()) {
                    Text(
                        text = "No quick contacts saved yet. Add a contact to call directly by voice or one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateBlue,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        settings.quickContacts.forEach { contact ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0C152B))
                                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = IceWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateBlue,
                                    )
                                }
                                IconButton(
                                    onClick = { onCallQuickContact(contact) },
                                    modifier = Modifier.testTag("quick_call_${contact.name}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Call ${contact.name}",
                                        tint = CloudEmerald,
                                    )
                                }
                                IconButton(onClick = { onDeleteQuickContact(contact.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${contact.name}",
                                        tint = SlateBlue,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // CONNECT APPS card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (settings.appConnectsEnabled) {
                CyanBorder.copy(alpha = 0.55f)
            } else {
                GlassBorder
            },
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "CONNECT APPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (settings.appConnectsEnabled) ElectricCyan else SlateBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow(
                    title = "Enable App Connects",
                    subtitle = if (settings.appConnectsEnabled) {
                        "${settings.connectedApps.size} of ${com.example.ai.SupportedApp.entries.size} connected for voice & quick launch"
                    } else {
                        "Off • JARVIS won't connect or open other apps"
                    },
                    checked = settings.appConnectsEnabled,
                    accent = ElectricCyan,
                    tag = "settings_app_connects_switch",
                    onCheckedChange = onToggleAppConnects,
                )
                if (settings.appConnectsEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0xFF1A2949))
                    Spacer(modifier = Modifier.height(8.dp))
                    com.example.ai.SupportedApp.entries.forEach { app ->
                        val connected = app.id in settings.connectedApps
                        ToggleRow(
                            title = app.label,
                            subtitle = app.subtitle,
                            checked = connected,
                            accent = ElectricCyan,
                            tag = "connect_app_${app.id}",
                            onCheckedChange = { onToggleConnectApp(app.id, it) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // UPGRADED: Voice & Tone with Normal Human Male Voice selector
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VOICE & TONE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                        )
                    }
                    Surface(
                        onClick = onTestVoice,
                        shape = RoundedCornerShape(50),
                        color = SapphireBlue.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, SapphireBlue.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_test_voice_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = IceWhite,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Preview", style = MaterialTheme.typography.labelLarge, color = IceWhite)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Active voice: ${voiceState.activeVoiceLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceTone.entries.forEach { tone ->
                        val selected = settings.voiceTone == tone
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) ElectricCyan.copy(alpha = 0.16f) else ElevatedNavy,
                                )
                                .border(
                                    1.dp,
                                    if (selected) ElectricCyan else GlassBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    onUpdateSettings {
                                        it.copy(voiceTone = tone, preferredVoiceName = "")
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) ElectricCyan else MistBlue,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (voiceState.availableVoices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Installed device voices",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateBlue,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        voiceState.availableVoices.forEach { option ->
                            val selected = settings.preferredVoiceName == option.id
                            Surface(
                                onClick = {
                                    onUpdateSettings { it.copy(preferredVoiceName = option.id) }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) ElectricCyan.copy(alpha = 0.18f) else ElevatedNavy,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ElectricCyan else GlassBorder,
                                ),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ElectricCyan else MistBlue,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFF1A2949))
                Spacer(modifier = Modifier.height(10.dp))

                val isVoiceCustomized = kotlin.math.abs(settings.voicePitch - 1.0f) > 0.01f ||
                    kotlin.math.abs(settings.voiceSpeechRate - 1.0f) > 0.01f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "PITCH & SPEED",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateBlue,
                    )
                    if (isVoiceCustomized) {
                        TextButton(
                            onClick = {
                                onUpdateSettings {
                                    it.copy(voicePitch = 1.0f, voiceSpeechRate = 1.0f)
                                }
                            },
                            modifier = Modifier.testTag("settings_voice_reset_button"),
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                VoiceTuningSlider(
                    label = "Speech Pitch",
                    value = settings.voicePitch,
                    valueRange = 0.5f..1.5f,
                    displayValue = String.format(java.util.Locale.US, "%.2f×", settings.voicePitch),
                    tag = "settings_voice_pitch_slider",
                    onValueChange = { v -> onUpdateSettings { it.copy(voicePitch = v) } },
                )
                VoiceTuningSlider(
                    label = "Speech Speed",
                    value = settings.voiceSpeechRate,
                    valueRange = 0.5f..1.75f,
                    displayValue = String.format(java.util.Locale.US, "%.2f×", settings.voiceSpeechRate),
                    tag = "settings_voice_rate_slider",
                    onValueChange = { v -> onUpdateSettings { it.copy(voiceSpeechRate = v) } },
                )

                Spacer(modifier = Modifier.height(10.dp))
                ToggleRow(
                    title = "\"Hey Jarvis\" Wake Word",
                    subtitle = when {
                        voiceState.isListening ->
                            "Mic active • Listening for your command"
                        settings.wakeWordEnabled && hasMicPermission && voiceState.isWakeWordArmed ->
                            "Silent standby • Replies \"${settings.wakeGreeting}\" then listens"
                        settings.wakeWordEnabled && hasMicPermission ->
                            "Enabled • Replies \"${settings.wakeGreeting}\" then listens once"
                        else -> "Off • Tap orb to speak, or enable for \"Hey Jarvis\""
                    },
                    checked = settings.wakeWordEnabled && hasMicPermission,
                    accent = CloudEmerald,
                    tag = "settings_wake_word_switch",
                    onCheckedChange = onToggleWakeWord,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0C152B))
                        .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                        .clickable { showGreetingDialog = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("settings_wake_greeting_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wake Greeting Reply",
                            style = MaterialTheme.typography.bodyLarge,
                            color = IceWhite,
                        )
                        Text(
                            text = "Replies \"${settings.wakeGreeting}\" when you say \"Hey Jarvis\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateBlue,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit wake greeting",
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Run Wake Engine in Background",
                    subtitle = if (settings.backgroundWakeEnabled && hasMicPermission) {
                        "Active • Persistent notification with Turn Off button"
                    } else {
                        "Keep \"Hey Jarvis\" ready when app is minimized"
                    },
                    checked = settings.backgroundWakeEnabled && hasMicPermission,
                    accent = ElectricCyan,
                    tag = "settings_background_wake_switch",
                    onCheckedChange = onToggleBackgroundWake,
                )
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Spoken AI Replies (TTS)",
                    subtitle = "Automatically answer in your chosen voice",
                    checked = settings.ttsEnabled,
                    tag = "settings_tts_switch",
                ) { checked ->
                    onUpdateSettings { it.copy(ttsEnabled = checked) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Offline Only Mode",
                    subtitle = "Force local engine without Cloud AI calls",
                    checked = settings.offlineOnlyMode,
                    accent = OfflineAmber,
                    tag = "settings_offline_switch",
                ) { checked ->
                    onUpdateSettings { it.copy(offlineOnlyMode = checked) }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Personality Traits sliders
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "PERSONALITY TRAITS",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                )
                Spacer(modifier = Modifier.height(10.dp))
                TraitSlider("Friendly", settings.friendlyLevel) { v ->
                    onUpdateSettings { it.copy(friendlyLevel = v) }
                }
                TraitSlider("Formal", settings.formalLevel) { v ->
                    onUpdateSettings { it.copy(formalLevel = v) }
                }
                TraitSlider("Creative", settings.creativeLevel) { v ->
                    onUpdateSettings { it.copy(creativeLevel = v) }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Interests & Daily Routine
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "INTERESTS & ROUTINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                )
                Spacer(modifier = Modifier.height(10.dp))
                ToggleRow(
                    title = "Technology & Software",
                    subtitle = "Bias cloud explanations toward tech fluency",
                    checked = settings.interestTech,
                    tag = "settings_interest_tech",
                ) { v -> onUpdateSettings { it.copy(interestTech = v) } }
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Productivity & Focus",
                    subtitle = "Actionable, structured answers",
                    checked = settings.interestProductivity,
                    tag = "settings_interest_prod",
                ) { v -> onUpdateSettings { it.copy(interestProductivity = v) } }
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Daily Routine Optimization",
                    subtitle = "Proactive habit and scheduling tips",
                    checked = settings.dailyRoutineOptimization,
                    tag = "settings_routine_opt",
                ) { v -> onUpdateSettings { it.copy(dailyRoutineOptimization = v) } }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Security, Guardrails & Privacy Mode card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = CyanBorder.copy(alpha = 0.65f),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SECURITY, GUARDRAILS & PRIVACY",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Guardrails Mode (${settings.guardrailMode.subtitle})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GuardrailMode.entries.forEach { mode ->
                        val selected = settings.guardrailMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) ElectricCyan.copy(alpha = 0.16f) else ElevatedNavy,
                                )
                                .border(
                                    1.dp,
                                    if (selected) ElectricCyan else GlassBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .testTag("settings_guardrail_${mode.name.lowercase()}")
                                .clickable { onSetGuardrailMode(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ElectricCyan else MistBlue,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Privacy Mode (${settings.privacyMode.subtitle})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrivacyMode.entries.forEach { mode ->
                        val selected = settings.privacyMode == mode
                        val accent = if (mode == PrivacyMode.STRICT_LOCAL) OfflineAmber else ElectricCyan
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.16f) else ElevatedNavy,
                                )
                                .border(
                                    1.dp,
                                    if (selected) accent else GlassBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .testTag("settings_privacy_${mode.name.lowercase()}")
                                .clickable { onSetPrivacyMode(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) accent else MistBlue,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = { onOpenCommandHubTab(1) },
                        shape = RoundedCornerShape(12.dp),
                        color = ElevatedNavy,
                        border = BorderStroke(1.dp, CyanBorder.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_open_memory_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.Psychology, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Smart Memory", style = MaterialTheme.typography.labelLarge, color = IceWhite)
                        }
                    }
                    Surface(
                        onClick = { onOpenCommandHubTab(2) },
                        shape = RoundedCornerShape(12.dp),
                        color = ElevatedNavy,
                        border = BorderStroke(1.dp, CyanBorder.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_open_audit_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Audit Log", style = MaterialTheme.typography.labelLarge, color = IceWhite)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Smart Home (Optional Local Home Assistant Scene Automation)
        var haUrlDraft by remember(settings.homeAssistantUrl) { mutableStateOf(settings.homeAssistantUrl) }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        tint = OfflineAmber,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SMART HOME (HOME ASSISTANT)",
                        style = MaterialTheme.typography.labelMedium,
                        color = OfflineAmber,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow(
                    title = "Enable Home Assistant Scenes",
                    subtitle = "Trigger Morning, Focus, Away & Sleep scenes on your local server",
                    checked = settings.homeAssistantEnabled,
                    accent = OfflineAmber,
                    tag = "settings_ha_enabled_switch",
                ) { enabled ->
                    onUpdateSettings { it.copy(homeAssistantEnabled = enabled) }
                }
                if (settings.homeAssistantEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = haUrlDraft,
                        onValueChange = { haUrlDraft = it },
                        label = { Text("Server URL (e.g., http://homeassistant.local:8123)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_ha_url_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onUpdateSettings { it.copy(homeAssistantUrl = haUrlDraft.trim()) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OfflineAmber, contentColor = VoidBlack),
                        modifier = Modifier.testTag("settings_ha_save_button"),
                    ) {
                        Text("Save URL")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(98.dp))
    }

    if (showNameDialog) {
        var draft by remember { mutableStateOf(settings.userName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("What should JARVIS call you?", color = IceWhite) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNameDialog = false
                        onUpdateSettings { it.copy(userName = draft) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }

    if (showGreetingDialog) {
        var draft by remember { mutableStateOf(settings.wakeGreeting) }
        AlertDialog(
            onDismissRequest = { showGreetingDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Wake Greeting Reply", color = IceWhite) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Reply when you say \"Hey Jarvis\"") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_wake_greeting_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGreetingDialog = false
                        onUpdateSettings {
                            it.copy(wakeGreeting = draft.trim().ifEmpty { "Yes boss" })
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                    modifier = Modifier.testTag("settings_wake_greeting_save_button"),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGreetingDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }

    if (showAddContactDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddContactDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Add Quick Call Contact", color = IceWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name (e.g., Mom)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddContactDialog = false
                        onAddQuickContact(name, phone)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddContactDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }
}

@Composable
private fun AdaptLearnGauge(percent: Int) {
    val sweep = (percent / 100f) * 360f
    val trackColor = ElevatedNavy
    val sweepColors = listOf(ElectricCyan, SapphireBlue, AuroraViolet, ElectricCyan)
    Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 7.dp.toPx()
            val inset = strokeWidth / 2f
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(sweepColors),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "$percent%", style = MaterialTheme.typography.titleLarge, color = IceWhite)
            Text(text = "SYNC", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        }
    }
}

@Composable
private fun TraitSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = ElevatedNavy,
            ),
        )
    }
}

@Composable
private fun VoiceTuningSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    tag: String,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = ElectricCyan,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = ElevatedNavy,
            ),
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    accent: Color = ElectricCyan,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SlateBlue)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = accent,
                uncheckedThumbColor = MistBlue,
                uncheckedTrackColor = ElevatedNavy,
                uncheckedBorderColor = GlassBorder,
            ),
        )
    }
}
