package com.example.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.ActivityType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders crisp anti-aliased Bitmap frames matching D4YLO's activity-specific
 * inner box animations so live Android RemoteViews notifications display
 * expressive, evolving visuals without requiring overlay permissions.
 */
object NotificationVisualRenderer {

    fun renderFrame(
        activityType: ActivityType,
        frameIndex: Int,
        sizePx: Int = 144
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = sizePx.toFloat()
        val h = sizePx.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val accent = activityType.accentColorArgb.toInt()
        val phase = (frameIndex % 4) * (PI.toFloat() / 2f)
        val breath = when (frameIndex % 4) {
            0 -> 0.45f
            1 -> 0.85f
            2 -> 1.0f
            else -> 0.65f
        }

        // Dark rounded obsidian tile backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(255, 14, 20, 34)
        }
        val bgRect = RectF(2f, 2f, w - 2f, h - 2f)
        canvas.drawRoundRect(bgRect, w * 0.28f, h * 0.28f, bgPaint)

        // Subtle accent radial glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, w * 0.52f,
                withAlpha(accent, 70),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(bgRect, w * 0.28f, h * 0.28f, glowPaint)

        // Clip inner drawing cleanly
        val clipPath = Path().apply {
            addRoundRect(bgRect, w * 0.28f, h * 0.28f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        when (activityType) {
            ActivityType.WATER -> {
                val backWave = Path().apply {
                    val baseY = h * 0.56f
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    for (i in 0..24) {
                        val x = w * (i / 24f)
                        val y = baseY + sin(phase + i * 0.45f) * (h * 0.09f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                canvas.drawPath(backWave, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 110) })

                val frontWave = Path().apply {
                    val baseY = h * 0.63f
                    moveTo(0f, h)
                    lineTo(0f, baseY)
                    for (i in 0..24) {
                        val x = w * (i / 24f)
                        val y = baseY + cos(phase * 1.2f + i * 0.45f) * (h * 0.07f)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                canvas.drawPath(frontWave, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 195) })

                val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 220) }
                for (b in 0..2) {
                    val prog = (((frameIndex % 4) * 0.25f) + b * 0.33f) % 1f
                    val bx = cx + sin(phase + b * 2.1f) * (w * 0.18f)
                    val by = h * (0.82f - prog * 0.56f)
                    canvas.drawCircle(bx, by, w * (0.045f + (1f - prog) * 0.025f), bubblePaint)
                }
            }

            ActivityType.MEDITATION -> {
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.032f
                }
                for (i in 0..2) {
                    ringPaint.color = withAlpha(accent, (165 - i * 40).coerceAtLeast(45))
                    val r = w * (0.17f + i * 0.11f) * (0.78f + breath * 0.26f)
                    canvas.drawCircle(cx, cy, r, ringPaint)
                }
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accent, 210)
                }
                canvas.drawCircle(cx, cy, w * (0.14f + breath * 0.07f), corePaint)
            }

            ActivityType.SLEEP -> {
                val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.10f
                    strokeCap = Paint.Cap.ROUND
                    color = accent
                }
                val inset = w * 0.25f
                canvas.drawArc(
                    RectF(inset, inset, w - inset, h - inset),
                    -55f + frameIndex * 18f,
                    215f,
                    false,
                    arcPaint
                )
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 220) }
                for (s in 0..3) {
                    val a = phase * 0.5f + s * 1.45f
                    val r = w * 0.36f
                    canvas.drawCircle(cx + cos(a) * r, cy + sin(a) * r, w * 0.035f, starPaint)
                }
            }

            ActivityType.WALKING, ActivityType.EXERCISE -> {
                val barCount = 5
                val barW = w * 0.10f
                val gap = (w * 0.72f - barCount * barW) / (barCount - 1)
                val startX = w * 0.14f
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until barCount) {
                    val wave = (sin(phase + i * 0.9f) + 1f) / 2f
                    val barH = h * (0.26f + wave * 0.48f)
                    val left = startX + i * (barW + gap)
                    val top = (h - barH) / 2f
                    barPaint.color = withAlpha(accent, (125 + (wave * 130).toInt()).coerceIn(100, 255))
                    canvas.drawRoundRect(
                        RectF(left, top, left + barW, top + barH),
                        barW / 2f,
                        barW / 2f,
                        barPaint
                    )
                }
            }

            ActivityType.SCREEN_BREAK -> {
                val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = w * 0.04f
                    color = withAlpha(accent, 150)
                }
                val halfH = h * (0.14f + breath * 0.16f)
                canvas.drawOval(RectF(w * 0.14f, cy - halfH, w * 0.86f, cy + halfH), eyePaint)
                canvas.drawCircle(
                    cx,
                    cy,
                    w * (0.12f + breath * 0.06f),
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                )
            }

            ActivityType.READING, ActivityType.JOURNALING -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = w * 0.075f
                    strokeCap = Paint.Cap.ROUND
                }
                for (line in 0..3) {
                    val y = h * (0.26f + line * 0.16f)
                    val p = (sin(phase + line * 0.9f) + 1f) / 2f
                    linePaint.color = withAlpha(accent, (115 + (p * 140).toInt()).coerceIn(100, 255))
                    canvas.drawLine(w * 0.18f, y, w * (0.48f + p * 0.32f), y, linePaint)
                }
            }

            ActivityType.STRETCHING -> {
                val ribbon = Path()
                for (i in 0..20) {
                    val t = i / 20f
                    val x = w * (0.14f + t * 0.72f)
                    val y = cy + sin(phase + t * 4.2f) * (h * 0.22f)
                    if (i == 0) ribbon.moveTo(x, y) else ribbon.lineTo(x, y)
                }
                canvas.drawPath(
                    ribbon,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = w * 0.09f
                        strokeCap = Paint.Cap.ROUND
                        color = accent
                    }
                )
            }

            ActivityType.SUNLIGHT -> {
                val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = w * 0.045f
                    strokeCap = Paint.Cap.ROUND
                    color = accent
                }
                for (r in 0..7) {
                    val a = phase * 0.35f + r * (PI.toFloat() / 4f)
                    val r1 = w * 0.25f
                    val r2 = w * (0.35f + breath * 0.07f)
                    canvas.drawLine(
                        cx + cos(a) * r1,
                        cy + sin(a) * r1,
                        cx + cos(a) * r2,
                        cy + sin(a) * r2,
                        rayPaint
                    )
                }
                canvas.drawCircle(cx, cy, w * 0.17f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            }
        }

        canvas.restore()

        // Thin glowing border around tile
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = withAlpha(accent, 110)
        }
        canvas.drawRoundRect(bgRect, w * 0.28f, h * 0.28f, borderPaint)

        return bitmap
    }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(argb), Color.green(argb), Color.blue(argb))
}
