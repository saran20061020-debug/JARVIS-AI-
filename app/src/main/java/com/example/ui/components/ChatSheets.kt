package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AiMode
import com.example.ui.theme.CyanBorder
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassNavy
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBlue
import com.example.ui.theme.SlateBlue
import com.example.ui.theme.VoidBlack

data class AiToolPreset(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val promptPrefix: String,
)

val DEFAULT_AI_TOOLS: List<AiToolPreset> = listOf(
    AiToolPreset("summarize", "Summarize", Icons.Rounded.Summarize, "Summarize this clearly in key bullet points:\n"),
    AiToolPreset("rewrite", "Fix & Rewrite", Icons.Rounded.EditNote, "Fix grammar and rewrite this more clearly:\n"),
    AiToolPreset("translate", "Translate", Icons.Rounded.Translate, "Translate this to English (or specify target language):\n"),
    AiToolPreset("email", "Draft Email", Icons.Rounded.Email, "Write a polite, concise email about: "),
    AiToolPreset("brainstorm", "Brainstorm", Icons.Rounded.Lightbulb, "Brainstorm 7 creative ideas for: "),
    AiToolPreset("code", "Code Helper", Icons.Rounded.Code, "Help me write or debug code for: "),
    AiToolPreset("study", "Explain Simply", Icons.Rounded.School, "Explain this simply with an example: "),
    AiToolPreset("compare", "Compare", Icons.Rounded.CompareArrows, "Compare pros and cons of: "),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiToolsSheet(
    currentMode: AiMode,
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onSelectWebSearch: () -> Unit,
    onSelectTool: (AiToolPreset) -> Unit,
    onSelectMode: (AiMode) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassNavy,
        contentColor = IceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = "AI Tools & Attachments",
                style = MaterialTheme.typography.headlineSmall,
                color = IceWhite,
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = {
                        onDismiss()
                        onPickPhoto()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedNavy,
                    border = BorderStroke(1.dp, CyanBorder.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("tools_attach_photo_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Attach Photo", style = MaterialTheme.typography.labelLarge, color = IceWhite)
                    }
                }
                Surface(
                    onClick = {
                        onDismiss()
                        onSelectWebSearch()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedNavy,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("tools_web_search_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color(0xFF9CD4FF),
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Web Search", style = MaterialTheme.typography.labelLarge, color = IceWhite)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "QUICK PROMPTS",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(228.dp),
            ) {
                items(DEFAULT_AI_TOOLS, key = { it.id }) { tool ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0C162C))
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onSelectTool(tool)
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("ai_tool_${tool.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = IceWhite,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = Color(0xFF1A2949))
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "RESPONSE MODE",
                style = MaterialTheme.typography.labelMedium,
                color = MistBlue,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiMode.entries.forEach { mode ->
                    val selected = mode == currentMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ElectricCyan.copy(alpha = 0.16f) else ElevatedNavy)
                            .border(1.dp, if (selected) ElectricCyan else GlassBorder, RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMode(mode)
                                onDismiss()
                            }
                            .testTag("sheet_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ElectricCyan else MistBlue,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModePickerSheet(
    currentMode: AiMode,
    onDismiss: () -> Unit,
    onSelectMode: (AiMode) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassNavy,
        contentColor = IceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Choose AI Mode",
                style = MaterialTheme.typography.headlineSmall,
                color = IceWhite,
            )
            Text(
                text = "Switch between speed and deeper step-by-step reasoning.",
                style = MaterialTheme.typography.bodySmall,
                color = MistBlue,
            )
            Spacer(modifier = Modifier.height(4.dp))

            AiMode.entries.forEach { mode ->
                val selected = mode == currentMode
                val icon = when (mode) {
                    AiMode.FAST -> Icons.Rounded.Speed
                    AiMode.SMART -> Icons.Rounded.AutoAwesome
                    AiMode.THINK -> Icons.Rounded.Psychology
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) Color(0xFF15284E) else Color(0xFF0C152B))
                        .border(1.dp, if (selected) ElectricCyan else GlassBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            onSelectMode(mode)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("mode_option_${mode.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) ElectricCyan else MistBlue,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = mode.label, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Text(text = mode.subtitle, style = MaterialTheme.typography.bodySmall, color = SlateBlue)
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditPromptDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Edit & Resend", color = IceWhite) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Your message") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_prompt_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = draft.trim()
                    if (cleaned.isNotEmpty()) {
                        onConfirm(cleaned)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                modifier = Modifier.testTag("edit_prompt_send_button"),
            ) { Text("Send") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MistBlue) }
        },
    )
}

@Composable
fun RenameSessionDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var draft by remember(initialTitle) { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Rename Chat", color = IceWhite) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_chat_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = draft.trim()
                    if (cleaned.isNotEmpty()) {
                        onConfirm(cleaned)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = VoidBlack),
                modifier = Modifier.testTag("rename_chat_save_button"),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MistBlue) }
        },
    )
}
