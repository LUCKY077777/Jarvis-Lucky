package com.lucky.jarvis.ui.animations

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisGreen
import com.example.ui.theme.JarvisPurple
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextMuted
import com.lucky.jarvis.domain.model.AssistantOrbState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreOrb(
    orbState: AssistantOrbState,
    audioLevel: Float,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 228.dp,
) {
    val primaryColor by animateColorAsState(
        targetValue = when (orbState) {
            AssistantOrbState.IDLE -> JarvisCyan
            AssistantOrbState.LISTENING -> JarvisElectricBlue
            AssistantOrbState.PROCESSING -> JarvisPurple
            AssistantOrbState.EXECUTING -> JarvisCyan
            AssistantOrbState.SUCCESS -> JarvisGreen
            AssistantOrbState.ERROR -> JarvisRed
            AssistantOrbState.PAUSED -> JarvisTextMuted
        },
        animationSpec = tween(300),
        label = "orbPrimaryColor",
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (orbState) {
            AssistantOrbState.IDLE -> JarvisElectricBlue
            AssistantOrbState.LISTENING -> JarvisCyan
            AssistantOrbState.PROCESSING -> JarvisCyan
            AssistantOrbState.EXECUTING -> JarvisPurple
            AssistantOrbState.SUCCESS -> JarvisCyan
            AssistantOrbState.ERROR -> JarvisPurple
            AssistantOrbState.PAUSED -> JarvisTextMuted.copy(alpha = 0.5f)
        },
        animationSpec = tween(300),
        label = "orbSecondaryColor",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvisOrbInfinite")

    val rotationOuter by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    AssistantOrbState.PROCESSING, AssistantOrbState.EXECUTING -> 2600
                    AssistantOrbState.LISTENING -> 4200
                    else -> 10000
                },
                easing = LinearEasing,
            ),
        ),
        label = "outerRotation",
    )

    val rotationInner by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    AssistantOrbState.PROCESSING -> 1800
                    AssistantOrbState.EXECUTING -> 2200
                    else -> 7000
                },
                easing = LinearEasing,
            ),
        ),
        label = "innerRotation",
    )

    val pulseBreath by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

    val audioScaleAnim = remember { Animatable(0f) }
    LaunchedEffect(audioLevel) {
        audioScaleAnim.animateTo(audioLevel.coerceIn(0f, 1f), animationSpec = tween(80))
    }

    val effectiveBreath = if (reducedMotion) 1f else pulseBreath
    val effectiveOuterAngle = if (reducedMotion) 0f else rotationOuter
    val effectiveInnerAngle = if (reducedMotion) 45f else rotationInner
    val reactiveBoost = if (orbState == AssistantOrbState.LISTENING) audioScaleAnim.value * 0.16f else 0f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(orbSize)
            .testTag("jarvis_core_orb")
            .semantics {
                contentDescription = "JARVIS Core Orb, status ${orbState.name.lowercase()}. Tap to activate listening."
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = orbSize / 2, color = primaryColor),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f) * 0.72f * (effectiveBreath + reactiveBoost)

            // Ambient radial glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.34f),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension / 2f,
                ),
                center = center,
                radius = size.minDimension / 2f,
            )

            // Outer segmented HUD ring
            val outerRingRadius = baseRadius * 1.18f
            val arcAngles = listOf(0f to 68f, 95f to 52f, 180f to 75f, 280f to 50f)
            arcAngles.forEach { (start, sweep) ->
                drawArc(
                    color = primaryColor.copy(alpha = 0.85f),
                    startAngle = start + effectiveOuterAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - outerRingRadius, center.y - outerRingRadius),
                    size = Size(outerRingRadius * 2f, outerRingRadius * 2f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Counter-rotating mid energy ring
            val midRingRadius = baseRadius * 0.96f
            val innerArcs = listOf(20f to 95f, 145f to 85f, 260f to 70f)
            innerArcs.forEach { (start, sweep) ->
                drawArc(
                    color = secondaryColor.copy(alpha = 0.78f),
                    startAngle = start + effectiveInnerAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - midRingRadius, center.y - midRingRadius),
                    size = Size(midRingRadius * 2f, midRingRadius * 2f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Audio-reactive orbital particles (optimized 12-point ring for low-end devices)
            if (!reducedMotion) {
                val particleOrbit = baseRadius * (1.06f + reactiveBoost * 0.5f)
                for (i in 0 until 12) {
                    val rad = ((i * 30f + effectiveOuterAngle * 0.6f) * PI / 180.0)
                    val px = center.x + (particleOrbit * cos(rad)).toFloat()
                    val py = center.y + (particleOrbit * sin(rad)).toFloat()
                    val dotRadius = if (i % 3 == 0) 3.dp.toPx() else 1.8.dp.toPx()
                    drawCircle(
                        color = if (i % 2 == 0) primaryColor else secondaryColor,
                        radius = dotRadius,
                        center = Offset(px, py),
                    )
                }
            }

            // Inner glowing arc reactor core
            val coreRadius = baseRadius * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        primaryColor.copy(alpha = 0.85f),
                        secondaryColor.copy(alpha = 0.35f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = coreRadius,
                ),
                center = center,
                radius = coreRadius,
            )

            drawCircle(
                color = primaryColor,
                radius = coreRadius * 0.68f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
fun AudioWaveformView(
    bars: List<Float>,
    isActive: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
    ) {
        val count = bars.size.coerceAtLeast(1)
        val totalW = size.width
        val slotW = totalW / count
        val barW = (slotW * 0.56f).coerceAtLeast(3.dp.toPx())
        val maxH = size.height * 0.88f
        val midY = size.height / 2f

        bars.forEachIndexed { idx, rawLevel ->
            val level = if (isActive) rawLevel.coerceIn(0.08f, 1f) else 0.08f
            val h = maxH * level
            val x = idx * slotW + (slotW - barW) / 2f
            drawRoundRect(
                color = if (isActive) accentColor.copy(alpha = 0.55f + 0.45f * level) else accentColor.copy(alpha = 0.25f),
                topLeft = Offset(x, midY - h / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
