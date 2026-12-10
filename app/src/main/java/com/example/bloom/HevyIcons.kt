package com.example.bloom

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HevyPinOutlineIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.30f, h * 0.15f), Offset(w * 0.70f, h * 0.15f), strokeWidth = 1.6.dp.toPx())
        drawLine(color, Offset(w * 0.35f, h * 0.15f), Offset(w * 0.30f, h * 0.55f), strokeWidth = 1.6.dp.toPx())
        drawLine(color, Offset(w * 0.65f, h * 0.15f), Offset(w * 0.70f, h * 0.55f), strokeWidth = 1.6.dp.toPx())
        drawLine(color, Offset(w * 0.22f, h * 0.55f), Offset(w * 0.78f, h * 0.55f), strokeWidth = 1.6.dp.toPx())
        drawLine(color, Offset(w * 0.50f, h * 0.55f), Offset(w * 0.50f, h * 0.90f), strokeWidth = 1.6.dp.toPx())
    }
}

@Composable
fun HevyClipboardPinIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        drawRoundRect(color, Offset(w * 0.18f, h * 0.16f), Size(w * 0.56f, h * 0.72f), CornerRadius(3.dp.toPx()), Stroke(width = 1.5.dp.toPx()))
        drawRoundRect(color, Offset(w * 0.34f, h * 0.08f), Size(w * 0.24f, h * 0.12f), CornerRadius(2.dp.toPx()), Stroke(width = 1.5.dp.toPx()))
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.74f, h * 0.72f))
    }
}

@Composable
fun HevyRpeGaugeIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val w = size.width; val h = size.height
        drawArc(color, startAngle = 180f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.1f, h * 0.2f), size = Size(w * 0.8f, h * 0.8f), style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
        val cx = w * 0.5f; val cy = h * 0.62f
        val rad = Math.toRadians(-35.0)
        drawLine(
            color = color,
            start = Offset(cx, cy),
            end = Offset(cx + (w * 0.28f * cos(rad)).toFloat(), cy + (h * 0.28f * sin(rad)).toFloat()),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
fun HevyStopwatchMiniIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val w = size.width; val h = size.height
        drawCircle(color, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.55f), style = Stroke(width = 1.5.dp.toPx()))
        drawLine(color, Offset(w * 0.36f, h * 0.08f), Offset(w * 0.64f, h * 0.08f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.55f), Offset(w * 0.66f, h * 0.40f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
fun HevyClockIcon(color: Color = Color.White) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)

        drawCircle(color = color, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.54f), style = stroke)
        drawLine(color = color, start = Offset(w * 0.5f, h * 0.54f), end = Offset(w * 0.5f, h * 0.34f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.5f, h * 0.54f), end = Offset(w * 0.65f, h * 0.54f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.16f, h * 0.22f), end = Offset(w * 0.30f, h * 0.12f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.84f, h * 0.22f), end = Offset(w * 0.70f, h * 0.12f), strokeWidth = 1.9.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
fun HevyDumbbellOutlineIcon(
    color: Color = Color(0xFF8E8E93)
) {
    Canvas(modifier = Modifier.size(48.dp)) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)

        drawLine(
            color = color,
            start = Offset(w * 0.30f, cy),
            end = Offset(w * 0.70f, cy),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        val innerW = w * 0.11f
        val innerH = h * 0.55f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.19f, cy - innerH / 2),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.70f, cy - innerH / 2),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = stroke
        )

        val outerW = w * 0.09f
        val outerH = h * 0.36f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.10f, cy - outerH / 2),
            size = Size(outerW, outerH),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = stroke
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.81f, cy - outerH / 2),
            size = Size(outerW, outerH),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = stroke
        )
    }
}
