package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskEntity
import com.example.ui.components.GlassCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TasksScreen(
    notes: List<NoteEntity>,
    reminders: List<ReminderEntity>,
    tasks: List<TaskEntity>,
    onAddNote: (title: String, body: String, category: String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onAddReminder: (title: String, triggerAtMillis: Long) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onAddTask: (title: String, priority: String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) } // 0=Notes, 1=Reminders, 2=Tasks
    var showAddDialog by remember { mutableStateOf(false) }
    val currentLocale = LocalLocale.current.platformLocale

    Box(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Personal Manager",
                        style = MaterialTheme.typography.headlineLarge,
                        color = IceWhite,
                    )
                    Text(
                        text = "Notes, reminders & daily schedules",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistBlue,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(OfflineAmber.copy(alpha = 0.14f))
                        .border(1.dp, OfflineAmber.copy(alpha = 0.48f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "OFFLINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = OfflineAmber,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Segmented tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GlassNavy)
                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SectionTab("Notes (${notes.size})", selectedSection == 0, "tab_notes", Modifier.weight(1f)) {
                    selectedSection = 0
                }
                SectionTab("Reminders (${reminders.size})", selectedSection == 1, "tab_reminders", Modifier.weight(1f)) {
                    selectedSection = 1
                }
                SectionTab("To-Do (${tasks.size})", selectedSection == 2, "tab_tasks", Modifier.weight(1f)) {
                    selectedSection = 2
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (selectedSection) {
                0 -> {
                    if (notes.isEmpty()) {
                        EmptySection(
                            icon = Icons.Rounded.Description,
                            title = "No notes saved yet",
                            subtitle = "Tap + or say \"Take a note: ...\" to save notes offline.",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 164.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(notes, key = { it.id }) { note ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = note.category.uppercase(currentLocale),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricCyan,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = note.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = IceWhite,
                                            )
                                            if (note.body.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = note.body,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MistBlue,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = formatStamp(note.updatedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateBlue,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteNote(note.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_item),
                                                tint = SlateBlue,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (reminders.isEmpty()) {
                        EmptySection(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "No reminders scheduled",
                            subtitle = "Tap + or say \"Remind me to stretch in 15 minutes\".",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 164.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(reminders, key = { it.id }) { rem ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    borderColor = if (rem.isCompleted) GlassBorder else CyanBorder.copy(alpha = 0.6f),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = { onToggleReminder(rem) }) {
                                            Icon(
                                                imageVector = if (rem.isCompleted) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.RadioButtonUnchecked
                                                },
                                                contentDescription = "Toggle reminder",
                                                tint = if (rem.isCompleted) CloudEmerald else ElectricCyan,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rem.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (rem.isCompleted) SlateBlue else IceWhite,
                                                textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else null,
                                            )
                                            Text(
                                                text = formatStamp(rem.triggerAtMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (rem.isCompleted) SlateBlue else OfflineAmber,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_item),
                                                tint = SlateBlue,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (tasks.isEmpty()) {
                        EmptySection(
                            icon = Icons.Rounded.TaskAlt,
                            title = "Your to-do list is clear",
                            subtitle = "Tap + or say \"Add task: prepare presentation\".",
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 164.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(tasks, key = { it.id }) { task ->
                                val priorityColor = when (task.priority) {
                                    "HIGH" -> ErrorCoral
                                    "LOW" -> CloudEmerald
                                    else -> ElectricCyan
                                }
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = { onToggleTask(task) }) {
                                            Icon(
                                                imageVector = if (task.isDone) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.RadioButtonUnchecked
                                                },
                                                contentDescription = "Toggle task",
                                                tint = if (task.isDone) CloudEmerald else priorityColor,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (task.isDone) SlateBlue else IceWhite,
                                                textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                                            )
                                            Text(
                                                text = "${task.priority} PRIORITY",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = priorityColor.copy(alpha = if (task.isDone) 0.45f else 0.9f),
                                            )
                                        }
                                        IconButton(onClick = { onDeleteTask(task.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete_item),
                                                tint = SlateBlue,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = ElectricCyan,
            contentColor = VoidBlack,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 104.dp)
                .testTag("tasks_add_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_item),
            )
        }
    }

    if (showAddDialog) {
        when (selectedSection) {
            0 -> AddNoteDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, body, category ->
                    showAddDialog = false
                    onAddNote(title, body, category)
                },
            )
            1 -> AddReminderDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, triggerAt ->
                    showAddDialog = false
                    onAddReminder(title, triggerAt)
                },
            )
            else -> AddTaskDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, priority ->
                    showAddDialog = false
                    onAddTask(title, priority)
                },
            )
        }
    }
}

@Composable
private fun SectionTab(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ElectricCyan.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) CyanBorder else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(14.dp),
            )
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ElectricCyan else MistBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptySection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp, start = 24.dp, end = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ElevatedNavy)
                    .border(1.dp, GlassBorder, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = title, style = MaterialTheme.typography.titleLarge, color = IceWhite)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = SlateBlue)
        }
    }
}

@Composable
private fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        shape = RoundedCornerShape(24.dp),
        title = { Text("New Offline Note", color = IceWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Note details") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Work", "Idea").forEach { cat ->
                        Surface(
                            onClick = { category = cat },
                            shape = RoundedCornerShape(50),
                            color = if (category == cat) ElectricCyan.copy(alpha = 0.2f) else ElevatedNavy,
                            border = BorderStroke(1.dp, if (category == cat) ElectricCyan else GlassBorder),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(cat, color = if (category == cat) ElectricCyan else MistBlue)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, body, category) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MistBlue) }
        },
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(15) }
    val options = listOf(5 to "5m", 15 to "15m", 60 to "1h", 1440 to "1d")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Schedule Reminder", color = IceWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What should I remind you?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Remind me in:", style = MaterialTheme.typography.labelLarge, color = MistBlue)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (mins, label) ->
                        val selected = delayMinutes == mins
                        Surface(
                            onClick = { delayMinutes = mins },
                            shape = RoundedCornerShape(50),
                            color = if (selected) ElectricCyan.copy(alpha = 0.2f) else ElevatedNavy,
                            border = BorderStroke(1.dp, if (selected) ElectricCyan else GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = if (selected) ElectricCyan else MistBlue)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val triggerAt = System.currentTimeMillis() + (delayMinutes * 60_000L)
                    onSave(title, triggerAt)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
            ) { Text("Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MistBlue) }
        },
    )
}

@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("NORMAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        shape = RoundedCornerShape(24.dp),
        title = { Text("New To-Do Task", color = IceWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("HIGH", "NORMAL", "LOW").forEach { level ->
                        val selected = priority == level
                        Surface(
                            onClick = { priority = level },
                            shape = RoundedCornerShape(50),
                            color = if (selected) ElectricCyan.copy(alpha = 0.2f) else ElevatedNavy,
                            border = BorderStroke(1.dp, if (selected) ElectricCyan else GlassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    level,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) ElectricCyan else MistBlue,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, priority) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MistBlue) }
        },
    )
}

private fun formatStamp(millis: Long): String =
    SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault()).format(Date(millis))
