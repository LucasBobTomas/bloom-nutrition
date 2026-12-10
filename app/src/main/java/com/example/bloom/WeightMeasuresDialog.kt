package com.example.bloom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// 8. FENÊTRE PLEIN ÉCRAN "MESURES"
// =========================================================================

@Composable
fun WeightMeasuresFullScreenDialog(
    weightHistory: List<WeightEntry>,
    currentWeightFallback: Double,
    onLogWeight: (String, Double) -> Unit,
    onDeleteWeightEntry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val todayIso = remember { LocalDate.now().toString() }
    var selectedRange by remember { mutableStateOf(WeightChartRange.THREE_MONTHS) }
    var showRangeDropdown by remember { mutableStateOf(false) }
    var showAddWeightModal by remember { mutableStateOf(false) }

    val sortedWeights = remember(weightHistory) { weightHistory.sortedBy { it.dateIso } }
    val filteredWeights = remember(sortedWeights, selectedRange) {
        if (selectedRange == WeightChartRange.ALL_TIME) {
            sortedWeights
        } else {
            val cutoffIso = LocalDate.now().minusDays(selectedRange.daysLimit).toString()
            sortedWeights.filter { it.dateIso >= cutoffIso }
        }
    }

    var selectedPointIndex by remember(filteredWeights) {
        mutableIntStateOf((filteredWeights.size - 1).coerceAtLeast(0))
    }

    val inspectedEntry = filteredWeights.getOrNull(selectedPointIndex) ?: sortedWeights.lastOrNull()
    val headlineWeight = inspectedEntry?.weightKg ?: currentWeightFallback
    val headlineDate = inspectedEntry?.dateIso?.let { iso ->
        runCatching {
            LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE))
        }.getOrDefault(iso)
    } ?: ""

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.Background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = AppColors.TextPrimary)
                }
                Text(
                    text = "Mesures • Poids",
                    color = AppColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.ProtOrange)
                        .clickable { showAddWeightModal = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "+ Pesée",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 18.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (headlineWeight > 0.0) "${formatCleanNumber(headlineWeight)} kg" else "— kg",
                                color = AppColors.TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (headlineDate.isNotEmpty()) {
                                Text(
                                    text = headlineDate,
                                    color = AppColors.CarbsBlue,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showRangeDropdown = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(selectedRange.label, color = AppColors.CarbsBlue, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Période",
                                    tint = AppColors.CarbsBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showRangeDropdown,
                                onDismissRequest = { showRangeDropdown = false },
                                shape = RoundedCornerShape(14.dp),
                                containerColor = AppColors.Surface,
                                border = BorderStroke(1.dp, AppColors.Border)
                            ) {
                                WeightChartRange.entries.forEach { range ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = range.label,
                                                color = if (selectedRange == range) AppColors.CarbsBlue else AppColors.TextPrimary
                                            )
                                        },
                                        onClick = {
                                            selectedRange = range
                                            showRangeDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    PointByPointWeightChart(
                        entries = filteredWeights,
                        selectedIndex = selectedPointIndex,
                        lineColor = AppColors.CarbsBlue,
                        onSelectPoint = { idx -> selectedPointIndex = idx }
                    )
                }

                item {
                    HorizontalDivider(color = AppColors.Border)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "HISTORIQUE DES PESÉES (${sortedWeights.size})",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                }

                if (sortedWeights.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(AppColors.Surface)
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Aucune pesée enregistrée.", color = AppColors.TextSecondary, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(sortedWeights.asReversed(), key = { it.id }) { entry ->
                        val formattedDate = runCatching {
                            LocalDate.parse(entry.dateIso)
                                .format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE))
                                .replaceFirstChar { it.uppercase() }
                        }.getOrDefault(entry.dateIso)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AppColors.Surface)
                                .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(formattedDate, color = AppColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "${formatCleanNumber(entry.weightKg)} kg",
                                    color = AppColors.CarbsBlue,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (sortedWeights.size > 1) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Supprimer",
                                        tint = AppColors.DangerRed,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onDeleteWeightEntry(entry.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAddWeightModal) {
            var newWeightInput by remember {
                mutableStateOf(if (headlineWeight > 0.0) formatCleanNumber(headlineWeight) else "")
            }

            AlertDialog(
                onDismissRequest = { showAddWeightModal = false },
                containerColor = AppColors.Surface,
                title = {
                    Text("Nouvelle pesée", color = AppColors.TextPrimary, fontWeight = FontWeight.Bold)
                },
                text = {
                    StyledMacroField(
                        label = "Poids du jour",
                        placeholder = "65.0",
                        value = newWeightInput,
                        unit = "kg",
                        accentColor = AppColors.ProtOrange,
                        isDecimal = true,
                        onValueChange = { newWeightInput = it }
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val parsed = newWeightInput.replace(',', '.').toDoubleOrNull()
                            if (parsed != null && parsed > 25.0) {
                                onLogWeight(todayIso, parsed.round1Dec())
                                showAddWeightModal = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.ProtOrange)
                    ) {
                        Text("Enregistrer", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddWeightModal = false }) {
                        Text("Annuler", color = AppColors.TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
internal fun PointByPointWeightChart(
    entries: List<WeightEntry>,
    selectedIndex: Int,
    lineColor: Color,
    onSelectPoint: (Int) -> Unit
) {
    if (entries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Surface),
            contentAlignment = Alignment.Center
        ) {
            Text("Ajoute une pesée pour tracer ta courbe point par point.", color = AppColors.TextSecondary, fontSize = 13.sp)
        }
        return
    }

    val values = entries.map { it.weightKg }
    val rawMin = values.minOrNull() ?: 60.0
    val rawMax = values.maxOrNull() ?: 70.0
    val minVal = (rawMin - 1.0).round1Dec()
    val maxVal = (if (rawMax <= rawMin) rawMin + 2.0 else rawMax + 1.0).round1Dec()

    val axisLabels = remember(entries) {
        val n = entries.size
        val indices = if (n <= 5) (0 until n).toList()
        else (0 until 5).map { i -> ((i * (n - 1)).toFloat() / 4f).roundToInt() }.distinct()
        indices.map { idx ->
            runCatching {
                LocalDate.parse(entries[idx].dateIso).format(DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE))
            }.getOrDefault(entries[idx].dateIso)
        }
    }

    val gridColor = AppColors.Border

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(end = 10.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            Text("${formatCleanNumber(maxVal)} kg", color = AppColors.TextSecondary, fontSize = 11.sp)
            Text("${formatCleanNumber(((minVal + maxVal) / 2.0).round1Dec())} kg", color = AppColors.TextSecondary, fontSize = 11.sp)
            Text("${formatCleanNumber(minVal)} kg", color = AppColors.TextSecondary, fontSize = 11.sp)
        }

        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(entries) {
                        detectTapGestures { tapOffset ->
                            if (entries.size > 1 && size.width > 0) {
                                val stepX = size.width.toFloat() / (entries.size - 1).toFloat()
                                val idx = (tapOffset.x / stepX).roundToInt().coerceIn(0, entries.lastIndex)
                                onSelectPoint(idx)
                            } else if (entries.size == 1) {
                                onSelectPoint(0)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val padV = 10.dp.toPx()
                val usableH = (h - padV * 2).coerceAtLeast(1f)

                drawLine(gridColor, Offset(0f, 0f), Offset(0f, h), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, padV), Offset(w, padV), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, h - padV), Offset(w, h - padV), strokeWidth = 1.dp.toPx())

                val stepX = if (values.size > 1) w / (values.size - 1).toFloat() else w / 2f
                val points = values.mapIndexed { idx, v ->
                    val ratio = ((v - minVal) / (maxVal - minVal)).toFloat().coerceIn(0f, 1f)
                    val x = if (values.size > 1) idx * stepX else w / 2f
                    val y = (h - padV) - (ratio * usableH)
                    Offset(x, y)
                }

                if (points.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(points.first().x, h - padV)
                        points.forEach { lineTo(it.x, it.y) }
                        lineTo(points.last().x, h - padV)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent),
                            startY = 0f,
                            endY = h
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            lineTo(points[i].x, points[i].y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedIndex
                    if (isSelected) {
                        drawCircle(color = Color.White, radius = 6.5.dp.toPx(), center = pt)
                    }
                    drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (axisLabels.size > 1) Arrangement.SpaceBetween else Arrangement.Center
            ) {
                axisLabels.forEach { lbl ->
                    Text(lbl, color = AppColors.TextSecondary, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}
