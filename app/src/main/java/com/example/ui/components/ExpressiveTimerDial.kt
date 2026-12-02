package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExpressiveTimerDial(
    formattedTime: String,
    progress: Float,
    isRunning: Boolean,
    hasStarted: Boolean,
    isFocusMode: Boolean,
    statusLabel: String,
    totalCycles: Int,
    completedCycles: Int,
    accentColor: Color,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    onAddMinute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "timer_progress",
    )

    val waveAmplitudeFactor by animateFloatAsState(
        targetValue = if (isRunning) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "wave_amplitude",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val innerSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .semantics {
                contentDescription = "$formattedTime, $statusLabel"
            },
        contentAlignment = Alignment.Center,
    ) {
        val compactDial = maxWidth < 260.dp
        val timeFontSize = if (compactDial) 52.sp else 70.sp
        val timeLineHeight = if (compactDial) 58.sp else 76.sp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeWidth = (minDim * 0.044f).coerceIn(10.dp.toPx(), 16.dp.toPx())
            val maxWavePx = (minDim * 0.011f).coerceIn(2.dp.toPx(), 3.6.dp.toPx())
            val radius = (minDim / 2f) - strokeWidth - maxWavePx - 4.dp.toPx()

            // Soft tonal inner disc for quiet M3 Expressive depth
            drawCircle(
                color = innerSurfaceColor,
                radius = radius - strokeWidth * 0.65f,
                center = center,
            )

            // Full-circle tonal track
            drawCircle(
                color = trackColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokeWidth),
            )

            val sweepDeg = animatedProgress * 360f
            if (sweepDeg > 0.4f) {
                val wavePx = maxWavePx * waveAmplitudeFactor
                if (wavePx < 0.15f) {
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                        ),
                    )
                } else {
                    val path = Path()
                    val steps = (sweepDeg * 1.4f).toInt().coerceIn(32, 360)
                    val startRad = -PI / 2.0
                    val sweepRad = sweepDeg * PI / 180.0
                    val waveFrequency = 12.0

                    for (i in 0..steps) {
                        val t = i.toDouble() / steps.toDouble()
                        val angle = startRad + sweepRad * t
                        // Taper wave smoothly at both ends so caps sit centered on track
                        val edgeTaper = sin(t * PI).coerceIn(0.0, 1.0)
                        val waveOffset = sin(angle * waveFrequency + wavePhase) * wavePx * edgeTaper
                        val r = radius + waveOffset
                        val x = center.x + (r * cos(angle)).toFloat()
                        val y = center.y + (r * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }

                    drawPath(
                        path = path,
                        color = accentColor,
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                modifier = Modifier.testTag("timer_status_label"),
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = timeFontSize,
                    lineHeight = timeLineHeight,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.testTag("timer_display_text"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            CycleIndicatorDots(
                totalCycles = totalCycles,
                completedCycles = completedCycles,
                isRunning = isRunning,
                isFocusMode = isFocusMode,
                accentColor = accentColor,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Fixed-height slot keeps the timer digits vertically centered without jumping
            Box(
                modifier = Modifier.height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = hasStarted,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f),
                ) {
                    Surface(
                        onClick = onAddMinute,
                        shape = CircleShape,
                        color = accentContainerColor,
                        contentColor = onAccentContainerColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_minute_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_add_minute),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleIndicatorDots(
    totalCycles: Int,
    completedCycles: Int,
    isRunning: Boolean,
    isFocusMode: Boolean,
    accentColor: Color,
) {
    val count = totalCycles.coerceIn(2, 6)
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("cycle_indicator_row"),
    ) {
        repeat(count) { index ->
            val isCompleted = index < completedCycles
            val isCurrent = isFocusMode && index == completedCycles && isRunning
            val targetWidth by animateDpAsState(
                targetValue = when {
                    isCurrent -> 20.dp
                    isCompleted -> 12.dp
                    else -> 6.dp
                },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "cycle_dot_width_$index",
            )
            val dotColor = when {
                isCompleted || isCurrent -> accentColor
                else -> inactiveColor
            }
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(targetWidth)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
    }
}
