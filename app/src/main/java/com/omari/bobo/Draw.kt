package com.omari.bobo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Body = Color(0xFF8E7CFF)
private val BodyLight = Color(0xFFC9BFFF)
private val BodyDark = Color(0xFF6C58E0)
private val Belly = Color(0xFFE9E4FF)
private val Ink = Color(0xFF3A2A66)
private val MouthIn = Color(0xFF5A1F3D)

fun DrawScope.drawWorld(p: Pet) {
    val w = size.width
    val h = size.height
    val g = p.ground

    // الجدار
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFFFFF3E0), Color(0xFFFFD6C0)), 0f, g),
        size = Size(w, g)
    )
    drawCircle(Color(0x55FFE08A), w * 0.18f, Offset(w * 0.85f, h * 0.12f))
    // الأرضية
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFFD7B38C), Color(0xFFB98C62)), g, h),
        topLeft = Offset(0f, g), size = Size(w, h - g)
    )
    drawRect(Color(0x33000000), Offset(0f, g), Size(w, h * 0.006f))

    // الظل
    val height = max(0f, g - (p.y + p.ry))
    val f = 1f / (1f + height / (p.S * 3f))
    drawOval(
        Color.Black.copy(alpha = 0.25f * f),
        Offset(p.x - p.rx * 1.1f * f, g - p.S * 0.05f),
        Size(p.rx * 2.2f * f, p.S * 0.22f)
    )

    drawPet(p)
    drawParticles(p)

    // تعتيم أثناء النوم
    if (p.dim > 0.01f) drawRect(Color.Black.copy(alpha = p.dim), size = size)
}

private fun heartPath(cx: Float, cy: Float, s: Float) = Path().apply {
    moveTo(cx, cy + s * 0.9f)
    cubicTo(cx - s * 1.6f, cy - s * 0.1f, cx - s * 0.8f, cy - s * 1.3f, cx, cy - s * 0.4f)
    cubicTo(cx + s * 0.8f, cy - s * 1.3f, cx + s * 1.6f, cy - s * 0.1f, cx, cy + s * 0.9f)
    close()
}

private fun DrawScope.drawParticles(p: Pet) {
    for (q in p.particles) {
        val a = (q.life / q.maxLife).coerceIn(0f, 1f)
        when (q.kind) {
            1 -> drawPath(heartPath(q.x, q.y, q.size), Color(0xFFFF4D79).copy(alpha = a))
            2 -> {
                val s = q.size
                val z = Path().apply {
                    moveTo(q.x, q.y); lineTo(q.x + s, q.y)
                    lineTo(q.x, q.y + s); lineTo(q.x + s, q.y + s)
                }
                drawPath(z, Color.White.copy(alpha = a), style = Stroke(s * 0.25f, cap = StrokeCap.Round))
            }
            3 -> drawCircle(Color.White.copy(alpha = a * 0.7f), q.size * (1.5f - a * 0.5f), Offset(q.x, q.y))
        }
    }
}

private fun DrawScope.drawPet(p: Pet) {
    val S = p.S
    val rx = p.rx
    val ry = p.ry
    val cx = p.x
    val cy = p.y
    val pivot = Offset(cx, cy - ry * 0.9f)

    rotate(degrees = p.tilt * (180f / PI.toFloat()), pivot = pivot) {
        // الهوائي
        val ax = cx
        val ay = cy - ry * 0.95f
        val aLen = S * 0.7f
        val tip = Offset(ax + sin(p.ant) * aLen, ay - cos(p.ant) * aLen)
        drawLine(Ink, Offset(ax, ay), tip, S * 0.07f, StrokeCap.Round)
        drawCircle(Color(0xFFFFC857), S * 0.14f, tip)

        // القدمان
        val sw = if (p.held) sin(p.time * 7f) * S * 0.1f else 0f
        for (sgn in floatArrayOf(-1f, 1f)) {
            drawOval(
                BodyDark,
                Offset(cx + sgn * rx * 0.45f - S * 0.2f + sw * sgn, cy + ry * 0.88f - S * 0.1f),
                Size(S * 0.4f, S * 0.24f)
            )
        }

        // اليدان
        val armLen = S * 0.6f
        val happy = p.mood == Mood.HAPPY || p.mood == Mood.LOVE
        for (sgn in floatArrayOf(-1f, 1f)) {
            val shoulder = Offset(cx + sgn * rx * 0.92f, cy + ry * 0.05f)
            val wave = if (happy) sin(p.time * 12f + (if (sgn > 0) 0f else 1.5f)) * 0.3f else 0f
            val ang = (20f + 140f * p.armUp) * (PI.toFloat() / 180f) + wave
            val end = Offset(shoulder.x + sgn * sin(ang) * armLen, shoulder.y + cos(ang) * armLen)
            drawLine(BodyDark, shoulder, end, S * 0.22f, StrokeCap.Round)
        }

        // الجسم والبطن
        drawOval(
            Brush.radialGradient(
                listOf(BodyLight, Body),
                center = Offset(cx - rx * 0.3f, cy - ry * 0.35f),
                radius = max(rx, ry) * 1.5f
            ),
            Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f)
        )
        drawOval(Belly, Offset(cx - rx * 0.55f, cy + ry * 0.05f), Size(rx * 1.1f, ry * 0.8f))

        // العينان
        val eyeY = cy - ry * 0.18f
        val ex = rx * 0.42f
        val er = S * 0.2f
        val closed = if (p.mood == Mood.SLEEP) 1f else p.blinkAmount
        for (sgn in floatArrayOf(-1f, 1f)) {
            val ecx = cx + sgn * ex
            when (p.mood) {
                Mood.LOVE -> drawPath(heartPath(ecx, eyeY, er * 0.9f), Color(0xFFFF4D79))
                Mood.HAPPY -> drawArc(
                    Ink, 200f, 140f, false,
                    Offset(ecx - er, eyeY - er * 0.6f), Size(er * 2f, er * 1.6f),
                    style = Stroke(S * 0.07f, cap = StrokeCap.Round)
                )
                Mood.SLEEP -> drawArc(
                    Ink, 20f, 140f, false,
                    Offset(ecx - er, eyeY - er * 0.8f), Size(er * 2f, er * 1.6f),
                    style = Stroke(S * 0.07f, cap = StrokeCap.Round)
                )
                Mood.DIZZY -> {
                    val d = er * 0.8f
                    drawLine(Ink, Offset(ecx - d, eyeY - d), Offset(ecx + d, eyeY + d), S * 0.07f, StrokeCap.Round)
                    drawLine(Ink, Offset(ecx - d, eyeY + d), Offset(ecx + d, eyeY - d), S * 0.07f, StrokeCap.Round)
                }
                else -> {
                    val big = if (p.mood == Mood.SCARED || p.mood == Mood.SURPRISED) 1.25f else 1f
                    val open = 1f - closed * 0.95f
                    val eh = er * big * open
                    drawOval(Color.White, Offset(ecx - er * big, eyeY - eh), Size(er * 2f * big, eh * 2f))
                    if (open > 0.2f) {
                        val pr = er * 0.55f * (if (p.mood == Mood.SCARED) 0.7f else 1f) * open.coerceAtLeast(0.3f)
                        val pp = Offset(ecx + p.eyeX * er * 0.4f, eyeY + p.eyeY * er * 0.4f)
                        drawCircle(Ink, pr, pp)
                        drawCircle(Color.White, pr * 0.3f, Offset(pp.x - pr * 0.3f, pp.y - pr * 0.3f))
                    }
                }
            }
        }

        // الخدّان
        val cheek = S * 0.13f * (if (happy) 1.3f else 1f)
        for (sgn in floatArrayOf(-1f, 1f)) {
            drawCircle(Color(0x66FF6FA0), cheek, Offset(cx + sgn * rx * 0.68f, cy + ry * 0.12f))
        }

        // الفم
        val my = cy + ry * 0.2f
        when (p.mood) {
            Mood.HAPPY, Mood.LOVE -> {
                drawArc(
                    MouthIn, 0f, 180f, true,
                    Offset(cx - S * 0.24f, my - S * 0.12f), Size(S * 0.48f, S * 0.4f)
                )
                drawCircle(Color(0xFFFF7A9E), S * 0.09f, Offset(cx, my + S * 0.2f))
            }
            Mood.SCARED -> drawOval(MouthIn, Offset(cx - S * 0.12f, my - S * 0.04f), Size(S * 0.24f, S * 0.32f))
            Mood.SURPRISED -> drawOval(MouthIn, Offset(cx - S * 0.08f, my - S * 0.02f), Size(S * 0.16f, S * 0.22f))
            Mood.DIZZY -> {
                val m = Path().apply {
                    moveTo(cx - S * 0.15f, my + S * 0.05f)
                    quadraticTo(cx - S * 0.075f, my - S * 0.05f, cx, my + S * 0.05f)
                    quadraticTo(cx + S * 0.075f, my + S * 0.15f, cx + S * 0.15f, my + S * 0.05f)
                }
                drawPath(m, Ink, style = Stroke(S * 0.06f, cap = StrokeCap.Round))
            }
            Mood.SLEEP -> drawCircle(Ink, S * (0.05f + 0.02f * sin(p.time * 1.6f)), Offset(cx, my + S * 0.05f))
            Mood.IDLE -> drawArc(
                Ink, 20f, 140f, false,
                Offset(cx - S * 0.14f, my - S * 0.1f), Size(S * 0.28f, S * 0.2f),
                style = Stroke(S * 0.06f, cap = StrokeCap.Round)
            )
        }

        // نجوم الدوخة
        if (p.mood == Mood.DIZZY) {
            for (i in 0..2) {
                val a = p.time * 5f + i * 2.09f
                drawCircle(
                    Color(0xFFFFD43B), S * 0.07f,
                    Offset(cx + cos(a) * rx * 0.7f, cy - ry * 1.15f + sin(a) * S * 0.15f)
                )
            }
        }
    }
}
