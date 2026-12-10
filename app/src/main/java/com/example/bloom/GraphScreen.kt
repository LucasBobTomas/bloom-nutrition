package com.example.bloom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private const val TOTAL_WEEK_PAGES = 520
private const val CURRENT_WEEK_PAGE = 519
internal val FrenchDayShortLabels = listOf("L", "M", "Me", "J", "V", "S", "D")

enum class HevyGraphPeriod(val label: String, val daysCount: Int) {
    ONE_WEEK("1 semaine", 7),
    ONE_MONTH("1 mois", 30),
    THREE_MONTHS("3 derniers mois", 90),
    ALL_TIME("Depuis le début", -1)
}

enum class WeightChartRange(val label: String, val daysLimit: Long) {
    ONE_MONTH("1 mois", 30L),
    THREE_MONTHS("3 derniers mois", 90L),
    ONE_YEAR("1 an", 365L),
    ALL_TIME("Depuis le début", Long.MAX_VALUE)
}

// =========================================================================
// 2. FORMATAGE EXPORT BILAN NUTRITIONNEL D'UNE JOURNÉE
// =========================================================================

fun formatNutritionDayForAiFeedback(
    dateIso: String,
    dayMeals: List<Meal>,
    targets: DailyTargets,
    currentWeightKg: Double
): String {
    val formattedDate = runCatching {
        LocalDate.parse(dateIso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE))
    }.getOrDefault(dateIso)

    val totalKcal = dayMeals.sumOf { it.kcal }
    val totalProt = dayMeals.sumOf { it.prot }.round1Dec()
    val totalCarbs = dayMeals.sumOf { it.carbs }.round1Dec()
    val totalFat = dayMeals.sumOf { it.fat }.round1Dec()

    val sb = StringBuilder()
    val weightSuffix = if (currentWeightKg > 0.0) " | Poids : ${formatCleanNumber(currentWeightKg)} kg" else ""
    sb.appendLine("BILAN NUTRITION : $formattedDate$weightSuffix")
    sb.appendLine("Total : $totalKcal / ${targets.kcal} kcal | Prot : ${formatCleanNumber(totalProt)} / ${targets.prot}g | Gluc : ${formatCleanNumber(totalCarbs)} / ${targets.carbs}g | Lip : ${formatCleanNumber(totalFat)} / ${targets.fat}g")
    sb.appendLine()

    if (dayMeals.isEmpty()) {
        sb.appendLine("Aucun repas enregistré.")
    } else {
        dayMeals.forEach { m ->
            sb.appendLine("- ${m.name} (${m.timeLabel}) : ${m.kcal} kcal (${formatCleanNumber(m.prot)}P / ${formatCleanNumber(m.carbs)}G / ${formatCleanNumber(m.fat)}L)")
            m.ingredients.forEach { entry ->
                sb.appendLine("   • ${entry.ingredient.name} : ${formatCleanNumber(entry.quantity)}${entry.ingredient.unit} -> ${entry.calculatedKcal} kcal (${formatCleanNumber(entry.calculatedProt)}P, ${formatCleanNumber(entry.calculatedCarbs)}G, ${formatCleanNumber(entry.calculatedFat)}L)")
            }
        }
    }
    return sb.toString().trim()
}

// =========================================================================
// 3. ÉCRAN PRINCIPAL GRAPHES
// =========================================================================

@Composable
fun GraphsAndStatsScreen(
    meals: List<Meal>,
    nutritionSettings: NutritionSettingsState,
    weightHistory: List<WeightEntry>,
    onLogWeight: (String, Double) -> Unit,
    onDeleteWeightEntry: (String) -> Unit,
    onDeleteMeal: (Meal) -> Unit,
    onOpenSettings: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { today.toString() }

    val calendarPagerState = rememberPagerState(
        initialPage = CURRENT_WEEK_PAGE,
        pageCount = { TOTAL_WEEK_PAGES }
    )
    val calendarWeekOffset = calendarPagerState.currentPage - CURRENT_WEEK_PAGE

    var chartWeekOffset by remember { mutableIntStateOf(0) }
    var selectedGraphPeriod by remember { mutableStateOf(HevyGraphPeriod.ONE_WEEK) }
    var showPeriodDropdown by remember { mutableStateOf(false) }

    var focusedMetric by remember { mutableStateOf(FocusedMetric.KCAL) }

    var selectedDayForModal by remember { mutableStateOf(null as String?) }
    var showWeeklyStatsModal by remember { mutableStateOf(false) }
    var showMeasuresScreen by remember { mutableStateOf(false) }

    val mealsByDate = remember(meals) { meals.groupBy { it.dateIso } }

    val (metricUnit, metricColor, metricTarget) = when (focusedMetric) {
        FocusedMetric.KCAL -> Triple("kcal", AppColors.KcalGreen, nutritionSettings.targets.kcal.toDouble())
        FocusedMetric.PROT -> Triple("g", AppColors.ProtOrange, nutritionSettings.targets.prot.toDouble())
        FocusedMetric.CARBS -> Triple("g", AppColors.CarbsBlue, nutritionSettings.targets.carbs.toDouble())
        FocusedMetric.FAT -> Triple("g", AppColors.FatPurple, nutritionSettings.targets.fat.toDouble())
    }

    val calendarWeekMonday = remember(today, calendarWeekOffset) {
        today.plusWeeks(calendarWeekOffset.toLong())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    val chartWeekMonday = remember(today, chartWeekOffset) {
        today.plusWeeks(chartWeekOffset.toLong())
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val chartAnchorEndDate = remember(today, chartWeekMonday, chartWeekOffset) {
        if (chartWeekOffset == 0) today else chartWeekMonday.plusDays(6)
    }

    val chartDaysList = remember(selectedGraphPeriod, chartAnchorEndDate, chartWeekMonday, meals, today) {
        when (selectedGraphPeriod) {
            HevyGraphPeriod.ONE_WEEK -> (0..6).map { chartWeekMonday.plusDays(it.toLong()) }
            HevyGraphPeriod.ONE_MONTH -> (29 downTo 0).map { chartAnchorEndDate.minusDays(it.toLong()) }
            HevyGraphPeriod.THREE_MONTHS -> (89 downTo 0).map { chartAnchorEndDate.minusDays(it.toLong()) }
            HevyGraphPeriod.ALL_TIME -> {
                val earliestIso = meals.minOfOrNull { it.dateIso }
                val earliestDate = earliestIso?.let {
                    runCatching { LocalDate.parse(it) }.getOrNull()
                } ?: today.minusDays(6)
                val spanDays = ChronoUnit.DAYS.between(earliestDate, today).toInt().coerceIn(6, 365)
                (spanDays downTo 0).map { today.minusDays(it.toLong()) }
            }
        }
    }

    val chartPoints = remember(chartDaysList, mealsByDate, focusedMetric) {
        chartDaysList.map { d ->
            val iso = d.toString()
            val list = mealsByDate[iso] ?: emptyList()
            val value = when (focusedMetric) {
                FocusedMetric.KCAL -> list.sumOf { it.kcal }.toDouble()
                FocusedMetric.PROT -> list.sumOf { it.prot }.round1Dec()
                FocusedMetric.CARBS -> list.sumOf { it.carbs }.round1Dec()
                FocusedMetric.FAT -> list.sumOf { it.fat }.round1Dec()
            }
            val label = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE))
            NutritionChartPoint(dateIso = iso, label = label, value = value)
        }
    }

    val averageValueOnPeriod = remember(chartPoints) {
        val loggedDays = chartPoints.filter { it.value > 0.0 }
        if (loggedDays.isEmpty()) 0.0 else (loggedDays.sumOf { it.value } / loggedDays.size).round1Dec()
    }

    val latestWeight = remember(weightHistory, nutritionSettings.weightKg) {
        weightHistory.maxByOrNull { it.dateIso }?.weightKg ?: nutritionSettings.weightKg
    }

    val currentWeekMonday = remember(today) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDatesIso = remember(currentWeekMonday) {
        (0..6).map { currentWeekMonday.plusDays(it.toLong()).toString() }.toSet()
    }
    val weekLoggedMealDays = remember(weekDatesIso, mealsByDate) {
        weekDatesIso.mapNotNull { iso -> mealsByDate[iso]?.takeIf { it.isNotEmpty() } }
    }
    val weekAvgKcal = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0
        else (weekLoggedMealDays.sumOf { dayList -> dayList.sumOf { it.kcal } }.toDouble() / weekLoggedMealDays.size).roundToInt()
    }
    val weekAvgProt = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0.0
        else (weekLoggedMealDays.sumOf { dayList -> dayList.sumOf { it.prot } } / weekLoggedMealDays.size).round1Dec()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STATISTIQUES",
                        color = AppColors.CarbsBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Graphes",
                        color = AppColors.TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.Surface)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    SettingsGlyph()
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sunday = calendarWeekMonday.plusDays(6)
                    val headerTitle = if (calendarWeekOffset == 0) {
                        "Cette semaine"
                    } else {
                        val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.FRANCE)
                        "${calendarWeekMonday.format(fmt)} - ${sunday.format(fmt)}"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val prev = (calendarPagerState.currentPage - 1).coerceAtLeast(0)
                                coroutineScope.launch { calendarPagerState.animateScrollToPage(prev) }
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Précédent", tint = AppColors.TextPrimary)
                        }

                        Text(
                            text = headerTitle,
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                coroutineScope.launch { calendarPagerState.animateScrollToPage(CURRENT_WEEK_PAGE) }
                            }
                        )

                        val canGoForward = calendarPagerState.currentPage < CURRENT_WEEK_PAGE
                        IconButton(
                            onClick = {
                                if (canGoForward) {
                                    coroutineScope.launch {
                                        calendarPagerState.animateScrollToPage(calendarPagerState.currentPage + 1)
                                    }
                                }
                            },
                            enabled = canGoForward,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowRight,
                                contentDescription = "Suivant",
                                tint = if (canGoForward) AppColors.TextPrimary else AppColors.TextSecondary.copy(alpha = 0.25f)
                            )
                        }
                    }

                }

                HorizontalPager(
                    state = calendarPagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .blockPagerHorizontalSwipe()
                ) { page ->
                    val pageWeekOffset = page - CURRENT_WEEK_PAGE
                    val pageMonday = today.plusWeeks(pageWeekOffset.toLong())
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (0..6).forEach { idx ->
                            val date = pageMonday.plusDays(idx.toLong())
                            val iso = date.toString()
                            val dayMeals = mealsByDate[iso] ?: emptyList()

                            val metricValue = when (focusedMetric) {
                                FocusedMetric.KCAL -> dayMeals.sumOf { it.kcal }.toDouble()
                                FocusedMetric.PROT -> dayMeals.sumOf { it.prot }.round1Dec()
                                FocusedMetric.CARBS -> dayMeals.sumOf { it.carbs }.round1Dec()
                                FocusedMetric.FAT -> dayMeals.sumOf { it.fat }.round1Dec()
                            }

                            LiftAiCalendarDayItem(
                                dayShortName = FrenchDayShortLabels[idx],
                                dayOfMonth = date.dayOfMonth,
                                metricValue = metricValue,
                                focusedMetric = focusedMetric,
                                metricColor = metricColor,
                                workoutHighlightColor = AppColors.ProtOrange,
                                hasWorkout = false,
                                isToday = iso == todayIso,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedDayForModal = iso }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.55f))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val protPerKg = if (latestWeight > 0.0 && weekAvgProt > 0.0) {
                (weekAvgProt / latestWeight).round1Dec()
            } else 0.0

            val kcalDelta = if (weekAvgKcal > 0 && nutritionSettings.targets.kcal > 0) weekAvgKcal - nutritionSettings.targets.kcal else 0
            val deltaSign = if (kcalDelta > 0) "+" else ""

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    title = "Moy. Calories",
                    value = if (weekAvgKcal > 0) "$weekAvgKcal kcal" else "—",
                    subtitle = if (weekAvgKcal > 0 && nutritionSettings.targets.kcal > 0) "Écart : $deltaSign$kcalDelta" else if (nutritionSettings.targets.kcal > 0) "/ ${nutritionSettings.targets.kcal} kcal" else "Pas d'objectif",
                    accentColor = AppColors.KcalGreen,
                    isSelected = focusedMetric == FocusedMetric.KCAL,
                    modifier = Modifier.weight(1f),
                    onClick = { focusedMetric = FocusedMetric.KCAL }
                )
                SummaryMetricTile(
                    title = "Moy. Protéines",
                    value = if (weekAvgProt > 0.0) "${formatCleanNumber(weekAvgProt)}g" else "—",
                    subtitle = if (protPerKg > 0.0) "${formatCleanNumber(protPerKg)} g/kg" else if (nutritionSettings.targets.prot > 0) "/ ${nutritionSettings.targets.prot}g" else "Pas d'objectif",
                    accentColor = AppColors.ProtOrange,
                    isSelected = focusedMetric == FocusedMetric.PROT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusedMetric = if (focusedMetric == FocusedMetric.PROT) FocusedMetric.KCAL else FocusedMetric.PROT
                    }
                )
                SummaryMetricTile(
                    title = "Poids",
                    value = if (latestWeight > 0.0) "${formatCleanNumber(latestWeight)} kg" else "—",
                    subtitle = "Voir la courbe",
                    accentColor = AppColors.CarbsBlue,
                    isSelected = false,
                    modifier = Modifier.weight(1f),
                    onClick = { showMeasuresScreen = true }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${formatCleanNumber(averageValueOnPeriod)} $metricUnit",
                            color = AppColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "en moyenne",
                            color = AppColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (selectedGraphPeriod != HevyGraphPeriod.ALL_TIME) {
                            IconButton(
                                onClick = { chartWeekOffset-- },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowLeft,
                                    contentDescription = "Reculer",
                                    tint = AppColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showPeriodDropdown = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedGraphPeriod.label,
                                    color = metricColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Choisir période",
                                    tint = metricColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showPeriodDropdown,
                                onDismissRequest = { showPeriodDropdown = false },
                                shape = RoundedCornerShape(14.dp),
                                containerColor = AppColors.Surface,
                                border = BorderStroke(1.dp, AppColors.Border)
                            ) {
                                HevyGraphPeriod.entries.forEach { period ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = period.label,
                                                color = if (selectedGraphPeriod == period) metricColor else AppColors.TextPrimary,
                                                fontWeight = if (selectedGraphPeriod == period) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedGraphPeriod = period
                                            chartWeekOffset = 0
                                            showPeriodDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedGraphPeriod != HevyGraphPeriod.ALL_TIME) {
                            val canGoForwardChart = chartWeekOffset < 0
                            IconButton(
                                onClick = { if (canGoForwardChart) chartWeekOffset++ },
                                enabled = canGoForwardChart,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowRight,
                                    contentDescription = "Avancer",
                                    tint = if (canGoForwardChart) AppColors.TextSecondary else AppColors.TextSecondary.copy(alpha = 0.2f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                HevyStyleNutritionChart(
                    points = chartPoints,
                    target = metricTarget,
                    unit = metricUnit,
                    barColor = metricColor,
                    onTapPoint = { clickedIso -> selectedDayForModal = clickedIso },
                    onSwipeWeek = { deltaWeek ->
                        if (selectedGraphPeriod != HevyGraphPeriod.ALL_TIME) {
                            chartWeekOffset = (chartWeekOffset + deltaWeek).coerceAtMost(0)
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.weight(1.45f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardActionButton(
                title = "Statistiques",
                modifier = Modifier.weight(1f),
                onClick = { showWeeklyStatsModal = true }
            ) { DashboardStatsLineIcon(color = AppColors.KcalGreen) }

            DashboardActionButton(
                title = "Pesées",
                modifier = Modifier.weight(1f),
                onClick = { showMeasuresScreen = true }
            ) { DashboardScaleMeasureIcon(color = AppColors.CarbsBlue) }
        }
    }

    selectedDayForModal?.let { dayIso ->
        DayCombinedDetailDialog(
            dateIso = dayIso,
            dayMeals = mealsByDate[dayIso] ?: emptyList(),
            targets = nutritionSettings.targets,
            currentWeightKg = latestWeight,
            onDeleteMeal = onDeleteMeal,
            onDismiss = { selectedDayForModal = null }
        )
    }

    if (showWeeklyStatsModal) {
        WeeklyAnatomyAndMacrosDialog(
            weekLoggedMealDays = weekLoggedMealDays,
            targets = nutritionSettings.targets,
            latestWeight = latestWeight,
            focusedMetric = focusedMetric,
            onSelectMetric = { chosen ->
                focusedMetric = chosen
                showWeeklyStatsModal = false
            },
            onDismiss = { showWeeklyStatsModal = false }
        )
    }

    if (showMeasuresScreen) {
        WeightMeasuresFullScreenDialog(
            weightHistory = weightHistory,
            currentWeightFallback = latestWeight,
            onLogWeight = onLogWeight,
            onDeleteWeightEntry = onDeleteWeightEntry,
            onDismiss = { showMeasuresScreen = false }
        )
    }
}

@Composable
internal fun DashboardActionButton(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon()
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = title,
            color = AppColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun SummaryMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) accentColor.copy(alpha = 0.15f) else AppColors.Surface)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) accentColor else AppColors.Border,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            color = if (isSelected) accentColor else AppColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            color = accentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            color = AppColors.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// =========================================================================
// 4. BULLE DE JOUR DU CALENDRIER
// =========================================================================

@Composable
internal fun LiftAiCalendarDayItem(
    dayShortName: String,
    dayOfMonth: Int,
    metricValue: Double,
    focusedMetric: FocusedMetric,
    metricColor: Color,
    workoutHighlightColor: Color,
    hasWorkout: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val valueText = if (metricValue > 0.0) {
        when (focusedMetric) {
            FocusedMetric.KCAL -> "${metricValue.roundToInt()}"
            else -> "${formatCleanNumber(metricValue)}g"
        }
    } else "—"

    val capsuleBg = if (isToday) AppColors.SurfaceLight else Color.Transparent
    val capsuleBorder = if (isToday) AppColors.Border else Color.Transparent

    val circleBg = when {
        hasWorkout -> workoutHighlightColor.copy(alpha = 0.25f)
        metricValue > 0.0 -> metricColor.copy(alpha = 0.14f)
        else -> AppColors.Background
    }

    val circleBorderColor = when {
        hasWorkout -> workoutHighlightColor
        isToday -> AppColors.TextPrimary
        metricValue > 0.0 -> metricColor.copy(alpha = 0.55f)
        else -> AppColors.Border
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(capsuleBg)
            .border(1.dp, capsuleBorder, RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = dayShortName,
            color = if (isToday) metricColor else AppColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 11.sp
        )

        Text(
            text = "$dayOfMonth",
            color = if (isToday) AppColors.TextPrimary else AppColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
            lineHeight = 13.sp
        )

        Spacer(modifier = Modifier.height(1.dp))

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(circleBg)
                .border(
                    width = if (hasWorkout || isToday) 1.6.dp else 1.dp,
                    color = circleBorderColor,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valueText,
                color = when {
                    metricValue > 0.0 -> metricColor
                    hasWorkout -> workoutHighlightColor
                    else -> AppColors.TextSecondary.copy(alpha = 0.45f)
                },
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

// =========================================================================
// 5. GRAPHIQUE NUTRITION STYLE HEVY
// =========================================================================

internal data class NutritionChartPoint(
    val dateIso: String,
    val label: String,
    val value: Double
)

@Composable
internal fun HevyStyleNutritionChart(
    points: List<NutritionChartPoint>,
    target: Double,
    unit: String,
    barColor: Color,
    onTapPoint: (String) -> Unit,
    onSwipeWeek: (Int) -> Unit = {}
) {
    val safeTarget = target.coerceAtLeast(if (unit == "kcal") 1500.0 else 40.0)
    val maxData = points.maxOfOrNull { it.value } ?: 0.0

    val chartMax = maxOf(safeTarget * 1.15, maxData * 1.08)
    val targetRatio = (safeTarget / chartMax).toFloat().coerceIn(0.15f, 0.92f)
    val halfTargetRatio = targetRatio / 2f

    val quotaInt = safeTarget.roundToInt()
    val halfQuotaInt = (safeTarget / 2.0).roundToInt()

    val axisLabels = remember(points) {
        val n = points.size
        if (n <= 7) {
            points.map { it.label }
        } else {
            (0 until 5)
                .map { i -> ((i * (n - 1)).toFloat() / 4f).roundToInt() }
                .distinct()
                .map { idx -> points[idx].label }
        }
    }

    val gridColor = AppColors.Border
    val dangerColor = AppColors.DangerRed
    val plotHeight = 140.dp

    var accumulatedDragX by remember { mutableFloatStateOf(0f) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .blockPagerHorizontalSwipe()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDragX = 0f },
                    onDragEnd = {
                        if (accumulatedDragX > 85f) {
                            onSwipeWeek(-1)
                        } else if (accumulatedDragX < -85f) {
                            onSwipeWeek(1)
                        }
                        accumulatedDragX = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDragX += dragAmount
                    }
                )
            },
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .height(plotHeight)
                .padding(end = 10.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            val targetYDp = plotHeight * (1f - targetRatio)
            val halfYDp = plotHeight * (1f - halfTargetRatio)

            Text(
                text = "$quotaInt $unit",
                color = if (target > 0.0) barColor else AppColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.offset(y = (targetYDp - 8.dp).coerceAtLeast(0.dp))
            )

            Text(
                text = "$halfQuotaInt $unit",
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.offset(y = (halfYDp - 8.dp).coerceAtLeast(0.dp))
            )

            Text(
                text = "0 $unit",
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(plotHeight)
                    .pointerInput(points) {
                        detectTapGestures { tapOffset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slotW = size.width.toFloat() / points.size
                                val idx = (tapOffset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                                onTapPoint(points[idx].dateIso)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val targetY = h * (1f - targetRatio)
                val halfTargetY = h * (1f - halfTargetRatio)

                drawLine(gridColor, Offset(0f, 0f), Offset(0f, h), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, halfTargetY), Offset(w, halfTargetY), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())

                if (target > 0.0) {
                    drawLine(
                        color = barColor.copy(alpha = 0.75f),
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                if (points.isNotEmpty()) {
                    val slotW = w / points.size
                    val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 24.dp.toPx())

                    points.forEachIndexed { idx, pt ->
                        if (pt.value > 0.0) {
                            val ratio = (pt.value / chartMax).toFloat().coerceIn(0f, 1f)
                            val barH = (ratio * h).coerceAtLeast(3.dp.toPx())
                            val left = idx * slotW + (slotW - barW) / 2f
                            val isOver = target > 0.0 && pt.value > target

                            drawRoundRect(
                                color = if (isOver) dangerColor else barColor,
                                topLeft = Offset(left, h - barH),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                axisLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        color = AppColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
