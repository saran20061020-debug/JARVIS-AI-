package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
import com.example.ui.theme.VoidBlack
import java.text.DateFormat
import java.util.Date

data class GoogleAccountUiState(
    val isSignedIn: Boolean = false,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val autoCloudSync: Boolean = true,
    val lastBackupMillis: Long = 0L,
    val isSyncing: Boolean = false,
    val statusText: String? = null,
)

@Composable
fun GoogleAccountCard(
    accountState: GoogleAccountUiState,
    onSignInClick: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onBackupNow: () -> Unit,
    onRestoreCloud: () -> Unit,
    onClearLocalData: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onSignOut: (clearLocalCache: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showClearLocalDialog by remember { mutableStateOf(false) }
    var showDeleteCloudDialog by remember { mutableStateOf(false) }
    var clearLocalOnSignOut by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = if (accountState.isSignedIn) {
            CloudEmerald.copy(alpha = 0.55f)
        } else {
            CyanBorder.copy(alpha = 0.55f)
        },
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (accountState.isSignedIn) CloudEmerald else ElectricCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GOOGLE ACCOUNT & SECURITY",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (accountState.isSignedIn) CloudEmerald else ElectricCyan,
                    )
                }
                if (accountState.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = ElectricCyan,
                        strokeWidth = 2.dp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (accountState.isSignedIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!accountState.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = accountState.photoUrl,
                            contentDescription = "Google profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, CloudEmerald.copy(alpha = 0.7f), CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CloudEmerald.copy(alpha = 0.16f))
                                .border(1.dp, CloudEmerald.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Google account",
                                tint = CloudEmerald,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = accountState.displayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = accountState.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val backupLabel = if (accountState.lastBackupMillis > 0L) {
                            val formatted = DateFormat.getDateTimeInstance(
                                DateFormat.SHORT,
                                DateFormat.SHORT,
                            ).format(Date(accountState.lastBackupMillis))
                            "Protected • Last backup $formatted"
                        } else {
                            "Protected • Ready to back up"
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = null,
                                tint = CloudEmerald,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = backupLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = CloudEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Auto cloud sync toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Automatic Cloud Sync",
                            style = MaterialTheme.typography.bodyLarge,
                            color = IceWhite,
                        )
                        Text(
                            text = "Save notes, tasks, reminders & settings privately to your account",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateBlue,
                        )
                    }
                    Switch(
                        checked = accountState.autoCloudSync,
                        onCheckedChange = onToggleAutoSync,
                        modifier = Modifier.testTag("settings_auto_sync_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = VoidBlack,
                            checkedTrackColor = CloudEmerald,
                            uncheckedThumbColor = MistBlue,
                            uncheckedTrackColor = ElevatedNavy,
                            uncheckedBorderColor = GlassBorder,
                        ),
                    )
                }

                if (!accountState.statusText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = accountState.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onBackupNow,
                        enabled = !accountState.isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan.copy(alpha = 0.16f),
                            contentColor = ElectricCyan,
                        ),
                        border = BorderStroke(1.dp, CyanBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_backup_now_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back Up", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onRestoreCloud,
                        enabled = !accountState.isSyncing,
                        border = BorderStroke(1.dp, GlassBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_restore_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = MistBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore", style = MaterialTheme.typography.labelLarge, color = MistBlue)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color(0xFF1A2949))
                Spacer(modifier = Modifier.height(10.dp))

                // Security actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = { showDeleteCloudDialog = true },
                        enabled = !accountState.isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        color = ErrorCoral.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_delete_cloud_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = ErrorCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Delete Cloud",
                                style = MaterialTheme.typography.labelMedium,
                                color = ErrorCoral,
                            )
                        }
                    }
                    Surface(
                        onClick = { showSignOutDialog = true },
                        enabled = !accountState.isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        color = ElevatedNavy,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_sign_out_button"),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = IceWhite,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sign Out",
                                style = MaterialTheme.typography.labelMedium,
                                color = IceWhite,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(OfflineAmber.copy(alpha = 0.14f))
                            .border(1.dp, OfflineAmber.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Not signed in",
                            tint = OfflineAmber,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local-Only Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = IceWhite,
                        )
                        Text(
                            text = "Connect Google to safely back up and protect your records across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistBlue,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onSignInClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = VoidBlack,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_connect_google_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Connect Google Account", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Always available local cache wipe button
            Surface(
                onClick = { showClearLocalDialog = true },
                shape = RoundedCornerShape(12.dp),
                color = ElevatedNavy.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_clear_local_button"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MistBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Clear Local Device Data",
                        style = MaterialTheme.typography.labelLarge,
                        color = MistBlue,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Quick call numbers stay strictly on-device. OS auto-backup is disabled for privacy.",
                style = MaterialTheme.typography.labelSmall,
                color = SlateBlue,
            )
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Sign Out of Google?", color = IceWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your private cloud backup stays protected under your Google account.",
                        color = MistBlue,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = clearLocalOnSignOut,
                            onCheckedChange = { clearLocalOnSignOut = it },
                            colors = CheckboxDefaults.colors(checkedColor = ElectricCyan),
                        )
                        Text(
                            text = "Also wipe local notes, chats & contacts on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = IceWhite,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clear = clearLocalOnSignOut
                        clearLocalOnSignOut = false
                        showSignOutDialog = false
                        onSignOut(clear)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                ) { Text("Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }

    if (showClearLocalDialog) {
        AlertDialog(
            onDismissRequest = { showClearLocalDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Clear All Local Data?", color = IceWhite) },
            text = {
                Text(
                    text = "This permanently removes chats, notes, reminders, tasks, quick contacts, and settings from this device. Your Google cloud backup is unaffected.",
                    color = MistBlue,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearLocalDialog = false
                        onClearLocalData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCoral, contentColor = IceWhite),
                ) { Text("Clear Local") }
            },
            dismissButton = {
                TextButton(onClick = { showClearLocalDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }

    if (showDeleteCloudDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteCloudDialog = false },
            containerColor = GlassNavy,
            shape = RoundedCornerShape(20.dp),
            title = { Text("Delete Cloud Backup?", color = IceWhite) },
            text = {
                Text(
                    text = "This permanently deletes all synced notes, reminders, tasks, and profile preferences stored under your Google account. Local data remains on this device.",
                    color = MistBlue,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteCloudDialog = false
                        onDeleteCloudData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCoral, contentColor = IceWhite),
                ) { Text("Delete Cloud") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCloudDialog = false }) { Text("Cancel", color = MistBlue) }
            },
        )
    }
}
