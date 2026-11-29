package com.santhoshveer.buzzit.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExpressiveStatusProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 8.dp,
    contentDescriptionText: String = "Status progress"
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "status_bar_progress"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo(animatedProgress, 0f..1f)
            }
    ) {
        val strokeWidth = size.height.coerceAtLeast(4.dp.toPx())
        val centerY = size.height / 2f
        val padX = strokeWidth / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)

        drawLine(
            color = trackColor,
            start = Offset(padX, centerY),
            end = Offset(size.width - padX, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        if (animatedProgress > 0.005f) {
            val endX = padX + usableWidth * animatedProgress
            drawLine(
                color = activeColor,
                start = Offset(padX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ExpressiveWavyLoadingBar(
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 10.dp,
    contentDescriptionText: String = "Loading"
) {
    val transition = rememberInfiniteTransition(label = "m3_wavy_loading")

    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loading_sweep"
    )

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    ) {
        val strokeWidth = (size.height * 0.34f).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f
        val amplitude = (size.height - strokeWidth) * 0.36f
        val wavelength = 24.dp.toPx().coerceAtLeast(16f)
        val padX = strokeWidth / 2f
        val usableWidth = (size.width - strokeWidth).coerceAtLeast(1f)

        drawLine(
            color = trackColor,
            start = Offset(padX, centerY),
            end = Offset(size.width - padX, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val startFrac = ((sweep - 0.38f) * 1.4f).coerceIn(0f, 1f)
        val endFrac = (sweep * 1.4f).coerceIn(0f, 1f)
        val startX = padX + usableWidth * startFrac
        val endX = padX + usableWidth * endFrac
        if (endX - startX <= 1f) return@Canvas

        wavePath.reset()
        val segments = ((endX - startX) / 4f).toInt().coerceIn(8, 120)
        val step = (endX - startX) / segments
        for (i in 0..segments) {
            val x = startX + i * step
            val angle = ((x / wavelength) * 2.0 * PI).toFloat() - wavePhase
            val y = centerY + amplitude * sin(angle)
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
        }
        drawPath(
            path = wavePath,
            color = activeColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ExpressiveLoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentDescriptionText: String = "Loading"
) {
    val transition = rememberInfiniteTransition(label = "m3_expressive_spinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_rotation"
    )
    val sweep by transition.animateFloat(
        initialValue = 70f,
        targetValue = 250f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spinner_sweep"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics {
                this.contentDescription = contentDescriptionText
                this.progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    ) {
        val stroke = (this.size.minDimension * 0.14f).coerceAtLeast(2.5.dp.toPx())
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)

        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )

        rotate(degrees = rotation) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val rad = Math.toRadians((-90.0 + sweep))
            val radius = (this.size.minDimension - stroke) / 2f
            val cx = center.x + (radius * cos(rad)).toFloat()
            val cy = center.y + (radius * sin(rad)).toFloat()
            drawCircle(
                color = color,
                radius = stroke * 0.58f,
                center = Offset(cx, cy)
            )
        }
    }
}
