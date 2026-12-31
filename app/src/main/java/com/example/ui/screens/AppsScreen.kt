package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.PendingAction
import com.example.ai.SupportedApp
import com.example.ui.components.GlassCard
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CloudEmerald
import com.example.ui.theme.CyanBorder
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.VoidBlack

@Composable
fun AppsScreen(
    appConnectsEnabled: Boolean,
    connectedApps: Set<String>,
    onToggleAppConnects: (Boolean) -> Unit,
    onLaunchRequest: (PendingAction) -> Unit,
    onToggleConnectApp: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("apps_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = ElectricCyan,
                )
            }
            Column {
                Text(
                    text = "Connected Apps",
                    style = MaterialTheme.typography.headlineLarge,
                    color = IceWhite,
                )
                Text(
                    text = if (appConnectsEnabled) {
                        "${connectedApps.size} of ${SupportedApp.entries.size} connected • tap to launch"
                    } else {
                        "App connects turned off"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistBlue,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (appConnectsEnabled) CyanBorder.copy(alpha = 0.5f) else GlassBorder,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Allow App Connects",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                    )
                    Text(
                        text = if (appConnectsEnabled) {
                            "Voice & quick launch enabled"
                        } else {
                            "Off • External apps stay disconnected"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateBlue,
                    )
                }
                Switch(
                    checked = appConnectsEnabled,
                    onCheckedChange = onToggleAppConnects,
                    modifier = Modifier.testTag("apps_master_connect_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = ElectricCyan,
                        uncheckedThumbColor = MistBlue,
                        uncheckedTrackColor = ElevatedNavy,
                        uncheckedBorderColor = GlassBorder,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 110.dp),
        ) {
            items(SupportedApp.entries, key = { it.id }) { app ->
                val isConnected = appConnectsEnabled && app.id in connectedApps
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag("launch_app_${app.id}")
                        .clickable(enabled = appConnectsEnabled) {
                            if (app.id in connectedApps) {
                                onLaunchRequest(PendingAction.OpenApp(app))
                            } else {
                                onToggleConnectApp(app.id, true)
                            }
                        },
                    borderColor = if (isConnected) CyanBorder.copy(alpha = 0.6f) else GlassBorder,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                ElectricCyan.copy(alpha = if (isConnected) 0.22f else 0.08f),
                                                SapphireBlue.copy(alpha = 0.16f),
                                                AuroraViolet.copy(alpha = 0.14f),
                                            ),
                                        ),
                                    )
                                    .border(1.dp, CyanBorder.copy(alpha = if (isConnected) 0.55f else 0.25f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = appIconFor(app),
                                    contentDescription = app.label,
                                    tint = if (isConnected) ElectricCyan else SlateBlue,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isConnected) CloudEmerald.copy(alpha = 0.16f)
                                        else SlateBlue.copy(alpha = 0.16f),
                                    )
                                    .clickable(enabled = appConnectsEnabled) {
                                        onToggleConnectApp(app.id, app.id !in connectedApps)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("toggle_app_badge_${app.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isConnected) "ON" else "OFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isConnected) CloudEmerald else SlateBlue,
                                )
                            }
                        }
                        Column {
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isConnected) IceWhite else MistBlue,
                            )
                            Text(
                                text = when {
                                    !appConnectsEnabled -> "Disabled"
                                    isConnected -> app.subtitle
                                    else -> "Tap to connect"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateBlue,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun appIconFor(app: SupportedApp): ImageVector = when (app) {
    SupportedApp.PHONE -> Icons.Rounded.Phone
    SupportedApp.MESSAGES -> Icons.Rounded.Sms
    SupportedApp.CAMERA -> Icons.Rounded.CameraAlt
    SupportedApp.CLOCK -> Icons.Rounded.Alarm
    SupportedApp.CALENDAR -> Icons.Rounded.CalendarMonth
    SupportedApp.BROWSER -> Icons.Rounded.Public
    SupportedApp.MAPS -> Icons.Rounded.Map
    SupportedApp.CALCULATOR -> Icons.Rounded.Calculate
    SupportedApp.MUSIC -> Icons.Rounded.MusicNote
    SupportedApp.SETTINGS -> Icons.Rounded.Settings
}
