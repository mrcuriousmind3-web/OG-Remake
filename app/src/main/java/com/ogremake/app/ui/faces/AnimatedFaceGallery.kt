package com.ogremake.app.ui.faces

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class AnimatedFaceStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val isAnimated: Boolean,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    GRAVITY_VORTEX("anim_gravity", "Gravity Vortex", "Orbital Halo", true, 0xFF00E5C3, 0xFF38BDF8),
    AURORA_SILK("anim_aurora", "Aurora Silk", "Flowing Ribbons", true, 0xFF2EC4B6, 0xFFA855F7),
    PRISM_KALEIDOSCOPE("anim_prism", "OG Kaleidoscope", "Rotating Shards", true, 0xFF66D6D2, 0xFFF26D7A),
    CYBER_MATRIX("anim_matrix", "Matrix Rain", "Digital Stream", true, 0xFF00FF9C, 0xFF00A8FF),
    NEBULA_COSMOS("anim_nebula", "Cosmic Nebula", "Drifting Stars", true, 0xFF8161DA, 0xFFFF476F),
    PULSE_WAVE("anim_pulse", "Pulse Live", "Neon ECG Wave", true, 0xFFF26D7A, 0xFFFF8A5B),
    SOLAR_CORONA("anim_solar", "Solar Corona", "Eclipse Flare", true, 0xFFFFB703, 0xFFFF476F),
    VAPOR_GRID("anim_vapor", "Vapor Grid", "Synth Horizon", true, 0xFFFF4D9D, 0xFF00E5FF),
    QUANTUM_RADAR("anim_radar", "Quantum Sonar", "Sweep Scanner", true, 0xFF00E5C3, 0xFF0EA5E9),
    LIQUID_LAVA("anim_liquid", "Glass Lava", "Morphing Orbs", true, 0xFFEC4899, 0xFF6366F1),
    WARP_STARS("anim_warp", "Hyperspace", "Starlight Warp", true, 0xFFE2E8F0, 0xFF38BDF8),
    HEX_CYBERNET("anim_hex", "Cyber Hex", "Pulse Cells", true, 0xFF34D399, 0xFF8B5CF6),
    CARBON_STEALTH("static_carbon", "Carbon Matte", "Minimal Stealth", false, 0xFF334155, 0xFF00E5C3),
    FROST_MINIMAL("static_frost", "Arctic Glass", "Soft Frosted", false, 0xFFCBD5E1, 0xFF60A5FA)
}

@Composable
fun rememberGalleryAnimationPhase(): Float {
    val transition = rememberInfiniteTransition(label = "face_gallery_anim")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "face_phase"
    )
    return phase
}

@Composable
fun AnimatedWatchFaceBackground(
    style: AnimatedFaceStyle,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawAnimatedFaceFrame(style = style, phase = if (style.isAnimated) phase else 0f)
    }
}

private fun DrawScope.drawAnimatedFaceFrame(style: AnimatedFaceStyle, phase: Float) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val angle = phase * 360f
    val rad = phase * 2f * PI.toFloat()
    val pCol = Color(style.primaryHex)
    val sCol = Color(style.secondaryHex)

    when (style) {
        AnimatedFaceStyle.GRAVITY_VORTEX -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF030816), Color(0xFF09142B), Color(0xFF02040A))))
            drawCircle(
                Brush.radialGradient(listOf(pCol.copy(alpha = 0.48f), sCol.copy(alpha = 0.16f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.62f),
                center = Offset(cx, cy),
                radius = w * 0.62f
            )
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                for (r in 1..4) {
                    val radius = w * (0.14f + r * 0.085f)
                    drawCircle(
                        brush = Brush.sweepGradient(listOf(pCol, sCol, Color.Transparent, pCol)),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (3.5f - r * 0.4f).coerceAtLeast(1.2f))
                    )
                }
            }
            for (i in 0 until 14) {
                val theta = rad + i * 0.45f
                val dist = w * (0.20f + ((i * 7) % 10) * 0.03f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.45f + 0.4f * sin(rad + i).toFloat()),
                    radius = if (i % 3 == 0) 2.6f else 1.5f,
                    center = Offset(cx + cos(theta) * dist, cy + sin(theta) * dist * 1.15f)
                )
            }
        }

        AnimatedFaceStyle.AURORA_SILK -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF040A18), Color(0xFF071B2E), Color(0xFF03060E))))
            for (band in 0..2) {
                val shift = sin(rad + band * 1.4f) * h * 0.12f
                val path = Path().apply {
                    moveTo(0f, h * (0.35f + band * 0.14f) + shift)
                    cubicTo(
                        w * 0.3f, h * (0.20f + band * 0.12f) - shift,
                        w * 0.7f, h * (0.62f + band * 0.08f) + shift,
                        w, h * (0.38f + band * 0.12f) - shift
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                val bandColor = when (band) {
                    0 -> pCol.copy(alpha = 0.36f)
                    1 -> sCol.copy(alpha = 0.30f)
                    else -> Color(0xFF38BDF8).copy(alpha = 0.24f)
                }
                drawPath(path, Brush.verticalGradient(listOf(bandColor, Color.Transparent)))
            }
        }

        AnimatedFaceStyle.PRISM_KALEIDOSCOPE -> {
            drawRect(Color(0xFF080A18))
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                val petals = 8
                for (i in 0 until petals) {
                    rotate(degrees = i * (360f / petals), pivot = Offset(cx, cy)) {
                        val path = Path().apply {
                            moveTo(cx, cy)
                            lineTo(cx - w * 0.15f, cy - h * 0.34f)
                            lineTo(cx + w * 0.15f, cy - h * 0.34f)
                            close()
                        }
                        val col = if (i % 2 == 0) pCol else sCol
                        drawPath(path, Brush.verticalGradient(listOf(col.copy(alpha = 0.55f), col.copy(alpha = 0.08f))))
                    }
                }
            }
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.2f),
                center = Offset(cx, cy),
                radius = w * 0.2f
            )
        }

        AnimatedFaceStyle.CYBER_MATRIX -> {
            drawRect(Color(0xFF020705))
            val cols = 12
            val colW = w / cols
            for (c in 0 until cols) {
                val speed = (c % 3) + 1
                val offset = ((phase * speed + c * 0.19f) % 1f) * h
                val x = c * colW + colW * 0.5f
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, pCol.copy(alpha = 0.85f), Color.White.copy(alpha = 0.9f)),
                        startY = offset - h * 0.42f,
                        endY = offset
                    ),
                    start = Offset(x, offset - h * 0.42f),
                    end = Offset(x, offset),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
        }

        AnimatedFaceStyle.NEBULA_COSMOS -> {
            drawRect(Brush.linearGradient(listOf(Color(0xFF0B0520), Color(0xFF140B3B), Color(0xFF050210))))
            val driftX = cos(rad) * w * 0.18f
            val driftY = sin(rad) * h * 0.14f
            drawCircle(
                Brush.radialGradient(listOf(sCol.copy(alpha = 0.48f), Color.Transparent), center = Offset(cx + driftX, cy - driftY), radius = w * 0.55f),
                center = Offset(cx + driftX, cy - driftY),
                radius = w * 0.55f
            )
            drawCircle(
                Brush.radialGradient(listOf(pCol.copy(alpha = 0.42f), Color.Transparent), center = Offset(cx - driftX, cy + driftY), radius = w * 0.5f),
                center = Offset(cx - driftX, cy + driftY),
                radius = w * 0.5f
            )
            for (i in 0 until 20) {
                val sx = ((i * 53) % 100) / 100f * w
                val sy = ((i * 79) % 100) / 100f * h
                val twinkle = 0.35f + 0.65f * ((sin(rad * 2f + i) + 1f) * 0.5f)
                drawCircle(Color.White.copy(alpha = twinkle), radius = if (i % 4 == 0) 2.2f else 1.2f, center = Offset(sx, sy))
            }
        }

        AnimatedFaceStyle.PULSE_WAVE -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF160710), Color(0xFF0A0409))))
            val beat = 0.7f + 0.3f * sin(rad * 2f)
            drawCircle(
                Brush.radialGradient(listOf(pCol.copy(alpha = 0.38f * beat), Color.Transparent), center = Offset(cx, cy), radius = w * 0.65f),
                center = Offset(cx, cy),
                radius = w * 0.65f
            )
            val path = Path().apply {
                moveTo(0f, cy)
                val segs = 36
                for (i in 1..segs) {
                    val t = i.toFloat() / segs
                    val x = t * w
                    val shiftT = (t + phase) % 1f
                    val spike = if (shiftT in 0.42f..0.48f) -h * 0.20f else if (shiftT in 0.48f..0.54f) h * 0.14f else sin(shiftT * 12f) * h * 0.03f
                    lineTo(x, cy + spike)
                }
            }
            drawPath(path, pCol, style = Stroke(width = 4f, cap = StrokeCap.Round))
        }

        AnimatedFaceStyle.SOLAR_CORONA -> {
            drawRect(Color(0xFF090502))
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(listOf(pCol, sCol, Color(0xFFFFE066), pCol)),
                    radius = w * 0.34f,
                    center = Offset(cx, cy)
                )
            }
            drawCircle(Color(0xFF090502), radius = w * 0.25f, center = Offset(cx, cy))
            drawCircle(
                Brush.radialGradient(listOf(pCol.copy(alpha = 0.42f), Color.Transparent), center = Offset(cx, cy), radius = w * 0.56f),
                center = Offset(cx, cy),
                radius = w * 0.56f
            )
        }

        AnimatedFaceStyle.VAPOR_GRID -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF140529), Color(0xFF280B47), Color(0xFF090314))))
            val horizon = h * 0.56f
            drawCircle(
                Brush.verticalGradient(listOf(Color(0xFFFFD166), pCol, Color.Transparent)),
                radius = w * 0.28f,
                center = Offset(cx, horizon - w * 0.05f)
            )
            // Moving horizontal grid lines
            for (r in 0..7) {
                val p = ((r / 8f) + phase) % 1f
                val y = horizon + p * p * (h - horizon)
                drawLine(sCol.copy(alpha = 0.2f + p * 0.65f), Offset(0f, y), Offset(w, y), strokeWidth = 1.6f)
            }
            // Perspective vertical lines
            for (c in -4..4) {
                drawLine(pCol.copy(alpha = 0.45f), Offset(cx + c * w * 0.05f, horizon), Offset(cx + c * w * 0.25f, h), strokeWidth = 1.4f)
            }
        }

        AnimatedFaceStyle.QUANTUM_RADAR -> {
            drawRect(Color(0xFF030D14))
            for (i in 1..4) {
                drawCircle(pCol.copy(alpha = 0.28f), radius = w * 0.11f * i, center = Offset(cx, cy), style = Stroke(1.5f))
            }
            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, pCol.copy(alpha = 0.52f), Color.Transparent)),
                    startAngle = 0f,
                    sweepAngle = 70f,
                    useCenter = true,
                    topLeft = Offset(cx - w * 0.44f, cy - w * 0.44f),
                    size = Size(w * 0.88f, w * 0.88f)
                )
            }
            drawCircle(sCol, radius = 4f, center = Offset(cx + w * 0.18f, cy - h * 0.12f))
        }

        AnimatedFaceStyle.LIQUID_LAVA -> {
            drawRect(Color(0xFF0D091D))
            val o1 = Offset(cx + cos(rad) * w * 0.22f, cy + sin(rad) * h * 0.22f)
            val o2 = Offset(cx - sin(rad) * w * 0.24f, cy - cos(rad) * h * 0.18f)
            drawCircle(Brush.radialGradient(listOf(pCol.copy(alpha = 0.72f), Color.Transparent), center = o1, radius = w * 0.48f), radius = w * 0.48f, center = o1)
            drawCircle(Brush.radialGradient(listOf(sCol.copy(alpha = 0.72f), Color.Transparent), center = o2, radius = w * 0.52f), radius = w * 0.52f, center = o2)
        }

        AnimatedFaceStyle.WARP_STARS -> {
            drawRect(Color(0xFF030612))
            for (i in 0 until 24) {
                val theta = (i / 24f) * 2f * PI.toFloat()
                val progress = ((phase + i * 0.17f) % 1f)
                val rStart = w * 0.06f + progress * w * 0.35f
                val rEnd = rStart + w * (0.05f + progress * 0.16f)
                drawLine(
                    color = if (i % 3 == 0) sCol.copy(alpha = progress) else Color.White.copy(alpha = progress),
                    start = Offset(cx + cos(theta) * rStart, cy + sin(theta) * rStart * 1.15f),
                    end = Offset(cx + cos(theta) * rEnd, cy + sin(theta) * rEnd * 1.15f),
                    strokeWidth = 1.5f + progress * 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }

        AnimatedFaceStyle.HEX_CYBERNET -> {
            drawRect(Color(0xFF060B16))
            val pulse = 0.35f + 0.45f * sin(rad)
            val cols = 5
            val rows = 6
            val stepX = w / cols
            val stepY = h / rows
            for (row in 0..rows) {
                for (col in 0..cols) {
                    val px = col * stepX + (if (row % 2 == 1) stepX * 0.5f else 0f)
                    val py = row * stepY
                    val colCell = if ((row + col) % 2 == 0) pCol else sCol
                    drawCircle(
                        color = colCell.copy(alpha = (pulse * 0.55f).coerceIn(0.15f, 0.7f)),
                        radius = stepX * 0.32f,
                        center = Offset(px, py),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }

        AnimatedFaceStyle.CARBON_STEALTH -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0D1117), Color(0xFF1A2230), Color(0xFF090D12))))
            for (y in 0..24) {
                val fy = (y / 24f) * h
                drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, fy), Offset(w, fy + 16f), strokeWidth = 2f)
            }
            drawCircle(sCol.copy(alpha = 0.25f), radius = w * 0.42f, center = Offset(cx, cy), style = Stroke(2f))
        }

        AnimatedFaceStyle.FROST_MINIMAL -> {
            drawRect(Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF0F172A))))
            drawCircle(
                Brush.radialGradient(listOf(sCol.copy(alpha = 0.35f), Color.Transparent), center = Offset(cx, h * 0.28f), radius = w * 0.65f),
                center = Offset(cx, h * 0.28f),
                radius = w * 0.65f
            )
        }
    }
}

/**
 * Renders any AnimatedFaceStyle frame into a software ARGB_8888 Bitmap so it can be encoded
 * into RGB565/RLE and uploaded directly to the OG Gravity watch face storage.
 */
fun renderFaceStyleToBitmap(style: AnimatedFaceStyle, width: Int, height: Int, phase: Float = 0.28f): Bitmap {
    val w = width.coerceAtLeast(120)
    val h = height.coerceAtLeast(120)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val cx = w / 2f
    val cy = h / 2f
    val pArgb = Color(style.primaryHex).toArgb()
    val sArgb = Color(style.secondaryHex).toArgb()

    val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    bgPaint.shader = LinearGradient(
        0f, 0f, w.toFloat(), h.toFloat(),
        intArrayOf(0xFF050A18.toInt(), blendArgb(0xFF0B1428.toInt(), pArgb, 0.35f), 0xFF03050C.toInt()),
        null,
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val glowPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
    glowPaint.shader = RadialGradient(
        cx, cy, w * 0.62f,
        intArrayOf(withAlpha(pArgb, 165), withAlpha(sArgb, 70), 0x00000000),
        null,
        Shader.TileMode.CLAMP
    )
    canvas.drawCircle(cx, cy, w * 0.62f, glowPaint)

    val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        this.style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
    }

    when (style) {
        AnimatedFaceStyle.GRAVITY_VORTEX, AnimatedFaceStyle.SOLAR_CORONA, AnimatedFaceStyle.QUANTUM_RADAR -> {
            for (i in 1..4) {
                strokePaint.color = if (i % 2 == 0) pArgb else sArgb
                strokePaint.strokeWidth = 4f
                canvas.drawCircle(cx, cy, w * (0.14f + i * 0.08f), strokePaint)
            }
        }
        AnimatedFaceStyle.PRISM_KALEIDOSCOPE -> {
            val fillPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
            for (i in 0 until 8) {
                canvas.save()
                canvas.rotate(i * 45f + phase * 180f, cx, cy)
                val path = AndroidPath().apply {
                    moveTo(cx, cy)
                    lineTo(cx - w * 0.14f, cy - h * 0.36f)
                    lineTo(cx + w * 0.14f, cy - h * 0.36f)
                    close()
                }
                fillPaint.color = withAlpha(if (i % 2 == 0) pArgb else sArgb, 140)
                canvas.drawPath(path, fillPaint)
                canvas.restore()
            }
        }
        AnimatedFaceStyle.PULSE_WAVE -> {
            strokePaint.color = pArgb
            strokePaint.strokeWidth = 5f
            val path = AndroidPath().apply {
                moveTo(0f, cy)
                lineTo(w * 0.30f, cy)
                lineTo(w * 0.38f, cy - h * 0.22f)
                lineTo(w * 0.46f, cy + h * 0.16f)
                lineTo(w * 0.54f, cy - h * 0.10f)
                lineTo(w * 0.62f, cy)
                lineTo(w.toFloat(), cy)
            }
            canvas.drawPath(path, strokePaint)
        }
        AnimatedFaceStyle.CYBER_MATRIX -> {
            strokePaint.strokeWidth = 3f
            for (c in 0 until 12) {
                val x = (c + 0.5f) * (w / 12f)
                val topY = ((c * 37) % 100) / 100f * h * 0.55f
                strokePaint.color = if (c % 2 == 0) pArgb else sArgb
                canvas.drawLine(x, topY, x, topY + h * 0.38f, strokePaint)
            }
        }
        else -> {
            val orbPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
            orbPaint.shader = RadialGradient(
                cx - w * 0.15f, cy - h * 0.12f, w * 0.45f,
                intArrayOf(withAlpha(sArgb, 175), 0x00000000),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx - w * 0.15f, cy - h * 0.12f, w * 0.45f, orbPaint)
        }
    }
    return bmp
}

private fun withAlpha(argb: Int, alpha: Int): Int = (alpha.coerceIn(0, 255) shl 24) or (argb and 0x00FFFFFF)

private fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
    val r = (((c1 ushr 16) and 0xFF) * (1f - ratio) + ((c2 ushr 16) and 0xFF) * ratio).toInt()
    val g = (((c1 ushr 8) and 0xFF) * (1f - ratio) + ((c2 ushr 8) and 0xFF) * ratio).toInt()
    val b = ((c1 and 0xFF) * (1f - ratio) + (c2 and 0xFF) * ratio).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
