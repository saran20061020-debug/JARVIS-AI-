package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import androidx.compose.ui.graphics.BlendMode
import com.example.ui.theme.LocalJarvisPalette
import com.example.ui.theme.SapphireBlue
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun JarvisNeuralOrb(
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    amplitude: Float,
    orbSize: Dp = 216.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJarvisPalette.current
    val transition = rememberInfiniteTransition(label = "orb_serene_anim")
    val gentleSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening || isThinking) 9000 else 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gentle_spin",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1100 else 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    val reactiveScale by animateFloatAsState(
        targetValue = when {
            isListening -> 1.04f + (amplitude * 0.10f)
            isSpeaking -> 1.03f
            isThinking -> 0.99f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
        label = "reactive_scale",
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_jarvis_orb)
    } else {
        null
    }

    Box(
        modifier = modifier
            .size(orbSize)
            .testTag("jarvis_neural_orb")
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.cd_voice_mic),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Luminous halo matching active HUD theme
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension / 2f
            val haloColor = when {
                isListening -> palette.tertiary
                isSpeaking -> palette.primary
                else -> palette.secondary
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        haloColor.copy(alpha = if (isListening) 0.44f else 0.30f),
                        palette.bgDeep.copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * breathe.coerceAtMost(1.04f),
                ),
                radius = baseRadius,
                center = center,
            )

            // Whisper-thin luminous glass rim only when idle, brighter while listening
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        palette.orbRimA.copy(alpha = if (isListening) 0.92f else 0.46f),
                        palette.secondary.copy(alpha = if (isListening) 0.78f else 0.18f),
                        palette.orbRimB.copy(alpha = if (isListening) 0.88f else 0.25f),
                        palette.orbRimA.copy(alpha = if (isListening) 0.92f else 0.46f),
                    ),
                    center = center,
                ),
                radius = baseRadius * 0.78f * reactiveScale,
                center = center,
                style = Stroke(width = if (isListening) 2.dp.toPx() else 1.2.dp.toPx()),
            )
        }

        // Pure floating silk plasma orb
        Box(
            modifier = Modifier
                .size(orbSize * 0.76f)
                .scale(reactiveScale * breathe)
                .clip(CircleShape)
                .background(Color(0xFF02040A)),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = R.drawable.img_jarvis_orb,
                    contentDescription = stringResource(R.string.cd_jarvis_orb),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Soft vignette edge melt + subtle theme tint overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (palette.orbTint != Color.Transparent) {
                    drawRect(
                        color = palette.orbTint.copy(alpha = 0.42f),
                        blendMode = BlendMode.Color,
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.66f to Color.Transparent,
                        1.0f to palette.bgVoid.copy(alpha = 0.78f),
                    ),
                )
                rotate(degrees = gentleSpin) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color.Transparent,
                                palette.primary.copy(alpha = if (isListening) 0.24f else 0.10f),
                                Color.Transparent,
                            ),
                        ),
                    )
                }
            }

            if (isListening || isSpeaking || isThinking) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF02040A).copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = when {
                            isListening -> Icons.Rounded.Mic
                            isSpeaking -> Icons.Rounded.Stop
                            else -> Icons.Rounded.GraphicEq
                        },
                        contentDescription = stringResource(
                            when {
                                isListening -> R.string.cd_voice_mic
                                isSpeaking -> R.string.cd_stop_speaking
                                else -> R.string.voice_processing
                            }
                        ),
                        tint = if (isListening) palette.primary else palette.inkPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LiveWaveformBars(
    active: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 14,
    accentColor: Color = LocalJarvisPalette.current.primary,
) {
    val palette = LocalJarvisPalette.current
    val transition = rememberInfiniteTransition(label = "wave_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Row(
        modifier = modifier.height(26.dp),
        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until barCount) {
            val factor = (sin(phase + i * 0.58f) * 0.5f + 0.5f)
            val centerWeight = 1f - (kotlin.math.abs(i - (barCount - 1) / 2f) / (barCount / 2f)) * 0.55f
            val heightFraction = if (active) {
                (0.22f + (0.45f + amplitude * 0.55f) * factor * centerWeight).coerceIn(0.20f, 1f)
            } else {
                (0.18f + 0.14f * centerWeight).coerceIn(0.15f, 0.36f)
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(24.dp * heightFraction)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(
                            colors = if (active) {
                                listOf(accentColor, palette.tertiary.copy(alpha = 0.85f))
                            } else {
                                listOf(accentColor.copy(alpha = 0.4f), palette.secondary.copy(alpha = 0.2f))
                            },
                        ),
                    ),
            )
        }
    }
}
