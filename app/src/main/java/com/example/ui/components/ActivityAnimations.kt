package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.ActivityType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Activity-specific micro-animations rendered natively on Compose Canvas.
 * Powers the expanded Dynamic Pulse capsule and Smart Notification Lab previews.
 */
@Composable
fun ActivityAmbientAnimation(
    activityType: ActivityType,
    modifier: Modifier = Modifier
) {
    val accent = Color(activityType.accentColorArgb)
    val transition = rememberInfiniteTransition(label = "activity_ambient_${activityType.id}")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val breath by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val minDim = minOf(w, h)

        when (activityType) {
            ActivityType.WATER -> {
                // Dual-layer liquid ripple wave inside glowing circular basin
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = minDim * 0.55f
                    ),
                    radius = minDim * 0.48f,
                    center = Offset(cx, cy)
                )
                val wavePath = Path().apply {
                    val baseY = h * 0.58f
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    val steps = 28
                    for (i in 0..steps) {
                        val x = w * (i.toFloat() / steps)
                        val y = baseY + sin(phase + i * 0.35f) * (h * 0.09f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(wavePath, color = accent.copy(alpha = 0.38f))

                val wavePath2 = Path().apply {
                    val baseY = h * 0.64f
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    val steps = 28
                    for (i in 0..steps) {
                        val x = w * (i.toFloat() / steps)
                        val y = baseY + cos(phase * 1.2f + i * 0.4f) * (h * 0.07f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(wavePath2, color = accent.copy(alpha = 0.65f))

                // Rising droplet bubbles
                for (b in 0..2) {
                    val progress = ((phase / (2f * PI.toFloat())) + b * 0.33f) % 1f
                    val bx = cx + sin(phase + b * 2f) * (w * 0.16f)
                    val by = h * (0.85f - progress * 0.65f)
                    drawCircle(
                        color = accent.copy(alpha = (1f - progress) * 0.75f),
                        radius = minDim * (0.045f + (1f - progress) * 0.025f),
                        center = Offset(bx, by)
                    )
                }
            }

            ActivityType.MEDITATION -> {
                // Harmonic expanding breathing aura rings
                for (i in 0..2) {
                    val ringScale = (0.28f + i * 0.22f) * (0.72f + breath * 0.32f)
                    drawCircle(
                        color = accent.copy(alpha = (0.45f - i * 0.12f).coerceAtLeast(0.08f)),
                        radius = minDim * ringScale * 0.55f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5f)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.75f), accent.copy(alpha = 0.05f)),
                        center = Offset(cx, cy),
                        radius = minDim * 0.34f * (0.75f + breath * 0.28f)
                    ),
                    radius = minDim * 0.34f * (0.75f + breath * 0.28f),
                    center = Offset(cx, cy)
                )
            }

            ActivityType.SLEEP -> {
                // Orbital lunar crescent and drifting twilight particles
                drawCircle(
                    color = accent.copy(alpha = 0.18f),
                    radius = minDim * 0.42f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2f)
                )
                drawArc(
                    color = accent,
                    startAngle = -60f + (phase * 18f),
                    sweepAngle = 215f,
                    useCenter = false,
                    topLeft = Offset(cx - minDim * 0.26f, cy - minDim * 0.26f),
                    size = Size(minDim * 0.52f, minDim * 0.52f),
                    style = Stroke(width = minDim * 0.09f, cap = StrokeCap.Round)
                )
                for (s in 0..4) {
                    val angle = phase * 0.5f + s * 1.25f
                    val r = minDim * (0.34f + (s % 2) * 0.09f)
                    val twinkle = (0.4f + 0.6f * sin(phase * 2f + s)).coerceIn(0.15f, 1f)
                    drawCircle(
                        color = accent.copy(alpha = twinkle),
                        radius = minDim * 0.032f,
                        center = Offset(cx + cos(angle) * r, cy + sin(angle) * r)
                    )
                }
            }

            ActivityType.WALKING, ActivityType.EXERCISE -> {
                // Kinetic stride & pulse waveform bars
                val barCount = 7
                val barW = w / (barCount * 1.9f)
                val gap = (w - barCount * barW) / (barCount + 1)
                for (i in 0 until barCount) {
                    val wave = (sin(phase * 1.8f + i * 0.75f) + 1f) / 2f
                    val barH = h * (0.24f + wave * 0.58f)
                    val left = gap + i * (barW + gap)
                    val top = (h - barH) / 2f
                    drawRoundRect(
                        color = accent.copy(alpha = 0.45f + wave * 0.55f),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            ActivityType.SCREEN_BREAK -> {
                // Optical eye-rest focus aperture
                drawOval(
                    color = accent.copy(alpha = 0.25f),
                    topLeft = Offset(w * 0.12f, cy - h * (0.14f + breath * 0.18f)),
                    size = Size(w * 0.76f, h * (0.28f + breath * 0.36f)),
                    style = Stroke(width = 3f)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.8f),
                    radius = minDim * (0.14f + breath * 0.08f),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f),
                    radius = minDim * 0.045f,
                    center = Offset(cx - minDim * 0.04f, cy - minDim * 0.04f)
                )
            }

            ActivityType.READING, ActivityType.JOURNALING -> {
                // Luminous rhythmic text/page arcs
                for (line in 0..3) {
                    val y = h * (0.26f + line * 0.16f)
                    val pulse = (sin(phase + line * 0.8f) + 1f) / 2f
                    val lineWidth = w * (0.44f + pulse * 0.34f)
                    drawLine(
                        color = accent.copy(alpha = 0.35f + pulse * 0.55f),
                        start = Offset(w * 0.14f, y),
                        end = Offset(w * 0.14f + lineWidth, y),
                        strokeWidth = minDim * 0.07f,
                        cap = StrokeCap.Round
                    )
                }
            }

            ActivityType.STRETCHING -> {
                // Flowing posture mobility sine ribbon
                val ribbon = Path().apply {
                    val steps = 24
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = w * (0.1f + t * 0.8f)
                        val y = cy + sin(phase + t * 4.5f) * (h * 0.24f)
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(
                    path = ribbon,
                    color = accent,
                    style = Stroke(width = minDim * 0.09f, cap = StrokeCap.Round)
                )
            }

            ActivityType.SUNLIGHT -> {
                // Rotating solar corona rays
                val rayCount = 8
                for (r in 0 until rayCount) {
                    val angle = phase * 0.35f + r * (2f * PI.toFloat() / rayCount)
                    val startR = minDim * 0.26f
                    val endR = minDim * (0.38f + breath * 0.08f)
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(cx + cos(angle) * startR, cy + sin(angle) * startR),
                        end = Offset(cx + cos(angle) * endR, cy + sin(angle) * endR),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = accent,
                    radius = minDim * 0.18f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
