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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// =========================================================================
// 11. ICÔNES DU TABLEAU DE BORD
// =========================================================================

@Composable
internal fun DashboardStatsLineIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 2.dp.toPx()

        drawLine(
            color = color,
            start = Offset(w * 0.14f, h * 0.14f),
            end = Offset(w * 0.14f, h * 0.86f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.14f, h * 0.86f),
            end = Offset(w * 0.86f, h * 0.86f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val trendPath = Path().apply {
            moveTo(w * 0.24f, h * 0.70f)
            lineTo(w * 0.46f, h * 0.46f)
            lineTo(w * 0.62f, h * 0.58f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(
            path = trendPath,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun DashboardDumbbellMiniIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val cy = h * 0.5f
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)

        drawLine(color, Offset(w * 0.28f, cy), Offset(w * 0.72f, cy), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.16f, cy - h * 0.28f), Size(w * 0.12f, h * 0.56f), CornerRadius(2.dp.toPx()), style = stroke)
        drawRoundRect(color, Offset(w * 0.72f, cy - h * 0.28f), Size(w * 0.12f, h * 0.56f), CornerRadius(2.dp.toPx()), style = stroke)
        drawRoundRect(color, Offset(w * 0.05f, cy - h * 0.18f), Size(w * 0.09f, h * 0.36f), CornerRadius(1.5.dp.toPx()), style = stroke)
        drawRoundRect(color, Offset(w * 0.86f, cy - h * 0.18f), Size(w * 0.09f, h * 0.36f), CornerRadius(1.5.dp.toPx()), style = stroke)
    }
}

@Composable
internal fun DashboardScaleMeasureIcon(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.12f),
            size = Size(w * 0.76f, h * 0.76f),
            cornerRadius = CornerRadius(5.dp.toPx()),
            style = stroke
        )
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.26f),
            size = Size(w * 0.44f, h * 0.36f),
            style = stroke
        )
        drawLine(
            color = color,
            start = Offset(w * 0.50f, h * 0.44f),
            end = Offset(w * 0.60f, h * 0.31f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
