package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CloudEmerald
import com.example.ui.theme.CyanBorder
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassNavy
import com.example.ui.theme.MistBlue
import com.example.ui.theme.OfflineAmber
import com.example.ui.theme.VoidBlack

import com.example.ui.theme.LocalJarvisPalette

enum class BackdropStyle {
    HOME_HORIZON,
    CHAT_CORNER,
    SUBTLE,
}

@Composable
fun CosmicBackground(
    style: BackdropStyle = BackdropStyle.HOME_HORIZON,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalJarvisPalette.current
    val deepBlack = palette.bgVoid
    val cobaltHorizon = palette.bgHorizon
    val royalTopRight = palette.bgTopRight
    val deepSapphire = palette.bgDeep

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(deepBlack)
            .drawBehind {
                when (style) {
                    BackdropStyle.HOME_HORIZON -> {
                        // Subtle atmospheric glow behind the centered orb
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    deepSapphire.copy(alpha = 0.55f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.28f),
                                radius = size.minDimension * 0.72f,
                            ),
                        )
                        // Horizon glow rising from the bottom behind "Ask anything..."
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    cobaltHorizon.copy(alpha = 0.68f),
                                    deepSapphire.copy(alpha = 0.42f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.90f),
                                radius = size.width * 0.98f,
                            ),
                        )
                    }
                    BackdropStyle.CHAT_CORNER -> {
                        // Sweeping corner glow from top-right
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    royalTopRight.copy(alpha = 0.78f),
                                    deepSapphire.copy(alpha = 0.35f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.92f, size.height * 0.08f),
                                radius = size.minDimension * 0.95f,
                            ),
                        )
                    }
                    BackdropStyle.SUBTLE -> {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    deepSapphire.copy(alpha = 0.45f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.8f, size.height * 0.1f),
                                radius = size.minDimension * 0.85f,
                            ),
                        )
                    }
                }
            },
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    borderColor: Color = LocalJarvisPalette.current.border.copy(alpha = 0.85f),
    backgroundColor: Color = LocalJarvisPalette.current.panel.copy(alpha = 0.92f),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(BorderStroke(1.dp, borderColor), shape),
        content = content,
    )
}

@Composable
fun EngineStatusPill(
    label: String,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJarvisPalette.current
    val dotColor = if (isOnline) palette.primary else OfflineAmber
    val borderColor = if (isOnline) palette.borderAccent.copy(alpha = 0.55f) else OfflineAmber.copy(alpha = 0.5f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = palette.hudCarbon.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnline) palette.inkPrimary else OfflineAmber,
            )
        }
    }
}

@Composable
fun MessageSourceBadge(source: String) {
    val (label, color) = when (source.uppercase()) {
        "CLOUD" -> "CLOUD" to ElectricCyan
        "WEB" -> "WEB" to Color(0xFF60A5FA)
        "OFFLINE" -> "OFFLINE" to OfflineAmber
        "ERROR" -> "ERROR" to ErrorCoral
        else -> return
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.14f))
            .border(0.75.dp, color.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GlassNavy,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MistBlue,
        shape = RoundedCornerShape(20.dp),
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text = message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = VoidBlack,
                ),
                modifier = Modifier.testTag("confirm_launch_button"),
            ) {
                Text(text = confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_launch_button"),
            ) {
                Text(text = cancelLabel, color = MistBlue)
            }
        },
    )
}
