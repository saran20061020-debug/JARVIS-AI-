package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.DeviceDiagnostics
import com.example.ai.JarvisScene
import com.example.ai.SceneUndoSnapshot
import com.example.data.local.AuditLogEntity
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.HudTheme
import com.example.ui.theme.CloudEmerald
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.IceWhite
import com.example.ui.theme.LocalJarvisPalette
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.VoidBlack
import com.example.ui.theme.paletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HudCarbon: Color @Composable get() = LocalJarvisPalette.current.hudCarbon
private val HudPanel: Color @Composable get() = LocalJarvisPalette.current.hudPanel
private val HudCyan: Color @Composable get() = LocalJarvisPalette.current.primary
private val HudGold: Color @Composable get() = LocalJarvisPalette.current.accentAlt
private val HudBorder: Color @Composable get() = LocalJarvisPalette.current.borderAccent.copy(alpha = 0.45f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandHubSheet(
    settings: AssistantSettings,
    diagnostics: DeviceDiagnostics,
    torchOn: Boolean,
    memories: List<MemoryEntity>,
    auditLogs: List<AuditLogEntity>,
    lastSceneUndo: SceneUndoSnapshot?,
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onToggleTorch: () -> Unit,
    onControlMusic: (String) -> Unit,
    onOpenSystemSetting: (action: String, label: String) -> Unit,
    onRunBriefing: () -> Unit,
    onPreviewScene: (JarvisScene) -> Unit,
    onUndoScene: () -> Unit,
    onAddMemory: (content: String, category: String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onSelectHudTheme: (HudTheme) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HudCarbon,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(horizontal = 18.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(HudCyan),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "JARVIS COMMAND HUB",
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = HudCyan,
                        )
                        Text(
                            text = "${settings.privacyMode.label} • Guardrails: ${settings.guardrailMode.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue,
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshDiagnostics,
                    modifier = Modifier.testTag("hub_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh diagnostics",
                        tint = HudCyan,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3-tab HUD switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(HudPanel)
                    .border(1.dp, HudBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HubTabButton(
                    label = "HUD",
                    icon = Icons.Rounded.Tune,
                    selected = activeTab == 0,
                    tag = "hub_tab_hud",
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = 0 },
                )
                HubTabButton(
                    label = "Memory (${memories.size})",
                    icon = Icons.Rounded.Psychology,
                    selected = activeTab == 1,
                    tag = "hub_tab_memory",
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = 1 },
                )
                HubTabButton(
                    label = "Audit",
                    icon = Icons.Rounded.History,
                    selected = activeTab == 2,
                    tag = "hub_tab_audit",
                    modifier = Modifier.weight(1f),
                    onClick = { activeTab = 2 },
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (activeTab) {
                0 -> HudBentoTab(
                    settings = settings,
                    diagnostics = diagnostics,
                    torchOn = torchOn,
                    lastSceneUndo = lastSceneUndo,
                    onToggleTorch = onToggleTorch,
                    onControlMusic = onControlMusic,
                    onOpenSystemSetting = onOpenSystemSetting,
                    onRunBriefing = {
                        onDismiss()
                        onRunBriefing()
                    },
                    onPreviewScene = onPreviewScene,
                    onUndoScene = onUndoScene,
                    onSelectHudTheme = onSelectHudTheme,
                )
                1 -> SmartMemoryTab(
                    memories = memories,
                    onAddMemory = onAddMemory,
                    onDeleteMemory = onDeleteMemory,
                )
                else -> AuditLogTab(logs = auditLogs)
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun HubTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) HudCyan.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) HudCyan.copy(alpha = 0.7f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .testTag(tag)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) HudCyan else MistBlue,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) HudCyan else MistBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HudBentoTab(
    settings: AssistantSettings,
    diagnostics: DeviceDiagnostics,
    torchOn: Boolean,
    lastSceneUndo: SceneUndoSnapshot?,
    onToggleTorch: () -> Unit,
    onControlMusic: (String) -> Unit,
    onOpenSystemSetting: (String, String) -> Unit,
    onRunBriefing: () -> Unit,
    onPreviewScene: (JarvisScene) -> Unit,
    onUndoScene: () -> Unit,
    onSelectHudTheme: (HudTheme) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. System Diagnostics Bento Pane
        HudCard(borderColor = HudCyan.copy(alpha = 0.45f)) {
            Text(
                text = "SYSTEM DIAGNOSTICS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = HudCyan,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(
                    title = "BATTERY",
                    value = if (diagnostics.batteryPercent >= 0) "${diagnostics.batteryPercent}%" else "N/A",
                    sub = "${"%.1f".format(Locale.US, diagnostics.batteryTempC)}°C${if (diagnostics.isCharging) " ⚡" else ""}",
                    accent = if (diagnostics.batteryPercent in 0..20) HudGold else HudCyan,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    title = "RAM FREE",
                    value = "${diagnostics.freeRamMb}",
                    sub = "of ${diagnostics.totalRamMb} MB",
                    accent = HudCyan,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    title = "STORAGE",
                    value = "%.1f".format(Locale.US, diagnostics.freeStorageGb),
                    sub = "GB free",
                    accent = HudGold,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HudStatusChip(
                    icon = Icons.Rounded.Shield,
                    text = "Guardrails: ${settings.guardrailMode.label}",
                    accent = HudCyan,
                )
                HudStatusChip(
                    icon = Icons.Rounded.Memory,
                    text = settings.privacyMode.label,
                    accent = HudGold,
                )
            }
        }

        // 1b. Quick HUD Theme Switcher
        HudCard(borderColor = HudCyan.copy(alpha = 0.45f)) {
            Text(
                text = "HUD THEME",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = HudCyan,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HudTheme.entries.forEach { theme ->
                    val swatch = paletteFor(theme)
                    val selected = settings.hudTheme == theme
                    val shortName = when (theme) {
                        HudTheme.STARK_BLUE -> "Stark"
                        HudTheme.IRON_MAN -> "Iron Man"
                        HudTheme.STEALTH_BLACK -> "Stealth"
                        HudTheme.MATRIX_GREEN -> "Matrix"
                    }
                    Surface(
                        onClick = { onSelectHudTheme(theme) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) swatch.primary.copy(alpha = 0.16f) else HudCarbon.copy(alpha = 0.72f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) swatch.primary else HudBorder,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hub_theme_${theme.name.lowercase()}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(swatch.primary),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(swatch.secondary),
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = shortName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (selected) swatch.primary else MistBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 2. Daily Context-Aware Briefing Banner
        Surface(
            onClick = onRunBriefing,
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, HudGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hub_briefing_button"),
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                HudGold.copy(alpha = 0.16f),
                                HudCyan.copy(alpha = 0.10f),
                            ),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = HudGold,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Context-Aware Daily Briefing",
                            style = MaterialTheme.typography.titleSmall,
                            color = IceWhite,
                        )
                        Text(
                            text = "Synthesizes tasks, reminders, battery & memories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Run briefing",
                    tint = HudGold,
                )
            }
        }

        // 3. Quick Phone Controls Bento Pane
        HudCard(borderColor = HudBorder) {
            Text(
                text = "QUICK PHONE CONTROLS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = HudCyan,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Flashlight toggle
                Surface(
                    onClick = onToggleTorch,
                    shape = RoundedCornerShape(12.dp),
                    color = if (torchOn) HudGold.copy(alpha = 0.20f) else Color(0xFF0C121D),
                    border = BorderStroke(
                        1.dp,
                        if (torchOn) HudGold else HudBorder,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("hub_torch_toggle"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Icon(
                            imageVector = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            contentDescription = "Toggle flashlight",
                            tint = if (torchOn) HudGold else MistBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (torchOn) "Torch ON" else "Torch OFF",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (torchOn) HudGold else IceWhite,
                        )
                    }
                }

                // Media controls cluster
                Row(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0C121D))
                        .border(1.dp, HudBorder, RoundedCornerShape(12.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(
                        onClick = { onControlMusic("prev") },
                        modifier = Modifier.testTag("hub_media_prev"),
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = MistBlue)
                    }
                    IconButton(
                        onClick = { onControlMusic("play_pause") },
                        modifier = Modifier.testTag("hub_media_play_pause"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play or pause music", tint = HudCyan)
                    }
                    IconButton(
                        onClick = { onControlMusic("next") },
                        modifier = Modifier.testTag("hub_media_next"),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = MistBlue)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // System Settings shortcut pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingShortcutPill(
                    label = "Wi-Fi",
                    icon = Icons.Rounded.Wifi,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenSystemSetting(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings") },
                )
                SettingShortcutPill(
                    label = "BT",
                    icon = Icons.Rounded.Bluetooth,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings") },
                )
                SettingShortcutPill(
                    label = "Sound",
                    icon = Icons.Rounded.VolumeUp,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenSystemSetting(Settings.ACTION_SOUND_SETTINGS, "Sound Settings") },
                )
                SettingShortcutPill(
                    label = "Power",
                    icon = if (diagnostics.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenSystemSetting(Settings.ACTION_BATTERY_SAVER_SETTINGS, "Battery Settings") },
                )
            }
        }

        // 4. Reversible Action Plans / Scenes Bento Pane
        HudCard(borderColor = HudBorder) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "REVERSIBLE SCENES",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                    color = HudGold,
                )
                if (lastSceneUndo != null) {
                    Surface(
                        onClick = onUndoScene,
                        shape = RoundedCornerShape(50),
                        color = HudGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, HudGold),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hub_undo_scene_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo last scene",
                                tint = HudGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Undo ${lastSceneUndo.sceneLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = HudGold,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SceneCard(
                    scene = JarvisScene.MORNING,
                    icon = Icons.Rounded.WbSunny,
                    accent = HudGold,
                    modifier = Modifier.weight(1f),
                    onClick = { onPreviewScene(JarvisScene.MORNING) },
                )
                SceneCard(
                    scene = JarvisScene.FOCUS,
                    icon = Icons.Rounded.WorkOutline,
                    accent = HudCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onPreviewScene(JarvisScene.FOCUS) },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SceneCard(
                    scene = JarvisScene.AWAY,
                    icon = Icons.Rounded.Lock,
                    accent = CloudEmerald,
                    modifier = Modifier.weight(1f),
                    onClick = { onPreviewScene(JarvisScene.AWAY) },
                )
                SceneCard(
                    scene = JarvisScene.SLEEP,
                    icon = Icons.Rounded.Bedtime,
                    accent = Color(0xFF9E8CFF),
                    modifier = Modifier.weight(1f),
                    onClick = { onPreviewScene(JarvisScene.SLEEP) },
                )
            }
        }
    }
}

@Composable
private fun SmartMemoryTab(
    memories: List<MemoryEntity>,
    onAddMemory: (content: String, category: String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
) {
    var draft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Stored facts are isolated in an opaque data block to protect against prompt injection.",
            style = MaterialTheme.typography.bodySmall,
            color = MistBlue,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("e.g., I prefer concise bullet answers", color = SlateBlue) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("hub_memory_input"),
            )
            Surface(
                onClick = {
                    val cleaned = draft.trim()
                    if (cleaned.isNotEmpty()) {
                        onAddMemory(cleaned, "Preference")
                        draft = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                color = HudCyan,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("hub_memory_add_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "Save memory", tint = VoidBlack)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (memories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No smart memories saved yet.\nTry saying \"Remember that I prefer morning meetings\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateBlue,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(memories, key = { it.id }) { mem ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(HudPanel)
                            .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IceWhite,
                            )
                            Text(
                                text = mem.category.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = HudCyan,
                            )
                        }
                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete memory",
                                tint = SlateBlue,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditLogTab(logs: List<AuditLogEntity>) {
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Append-only log of guardrails, scenes, smart memory, briefing & tool executions.",
            style = MaterialTheme.typography.bodySmall,
            color = MistBlue,
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No audit entries recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateBlue,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(logs, key = { it.id }) { entry ->
                    val statusColor = when (entry.status.uppercase(Locale.US)) {
                        "BLOCKED", "FAILED" -> ErrorCoral
                        "WARNED", "REDACTED", "UNDONE" -> HudGold
                        else -> CloudEmerald
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(HudPanel)
                            .border(1.dp, HudBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.action,
                                style = MaterialTheme.typography.bodySmall,
                                color = IceWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${entry.category} • ${formatter.format(Date(entry.timestamp))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateBlue,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(statusColor.copy(alpha = 0.14f))
                                .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = entry.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudCard(
    borderColor: Color,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(HudPanel)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B101A))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.labelSmall, color = SlateBlue)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = MistBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HudStatusChip(
    icon: ImageVector,
    text: String,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = accent)
    }
}

@Composable
private fun SettingShortcutPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0C121D),
        border = BorderStroke(1.dp, HudBorder),
        modifier = modifier.height(48.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(icon, contentDescription = label, tint = HudCyan, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistBlue, maxLines = 1)
        }
    }
}

@Composable
private fun SceneCard(
    scene: JarvisScene,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0C121D),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = modifier
            .height(68.dp)
            .testTag("hub_scene_${scene.id}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = scene.label, style = MaterialTheme.typography.titleSmall, color = IceWhite)
                Text(
                    text = scene.targetPrivacyMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ScenePreviewDialog(
    scene: JarvisScene,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudPanel,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Run ${scene.label} Scene?",
                color = IceWhite,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = scene.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
                HorizontalDivider(color = HudBorder)
                scene.steps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = MaterialTheme.typography.bodySmall,
                        color = IceWhite,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Reversible: tap Undo inside the Command Hub to restore prior privacy & torch state.",
                    style = MaterialTheme.typography.labelSmall,
                    color = HudGold,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = VoidBlack),
                modifier = Modifier.testTag("scene_confirm_button"),
            ) {
                Text("Run Plan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("scene_cancel_button"),
            ) {
                Text("Cancel", color = MistBlue)
            }
        },
    )
}
