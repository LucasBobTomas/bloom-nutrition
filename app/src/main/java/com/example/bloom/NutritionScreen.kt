package com.example.bloom

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.abs

internal var lastAutoPastedMealClipboard: String? = null

fun Modifier.blockPagerHorizontalSwipe(): Modifier = this.nestedScroll(
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            return Offset(available.x, 0f)
        }
    }
)

internal fun detectDefaultMealMoment(): String {
    val now = LocalTime.now()
    val totalMinutes = now.hour * 60 + now.minute
    return when {
        totalMinutes in (5 * 60) until (11 * 60) -> "Petit-déj"
        totalMinutes in (11 * 60) until (15 * 60) -> "Midi"
        totalMinutes in (15 * 60) until (18 * 60 + 30) -> "Collation"
        else -> "Soir"
    }
}

internal fun mergeIngredientEntries(
    existing: List<MealIngredientEntry>,
    incoming: List<MealIngredientEntry>
): List<MealIngredientEntry> {
    val mutable = existing.toMutableList()
    incoming.forEach { newEntry ->
        val idx = mutable.indexOfFirst { it.ingredient.id == newEntry.ingredient.id }
        if (idx != -1) {
            val current = mutable[idx]
            mutable[idx] = current.copy(quantity = (current.quantity + newEntry.quantity).round1Dec())
        } else {
            mutable.add(newEntry)
        }
    }
    return mutable
}

internal fun filterDecimalMacroInput(input: String): String {
    return buildString {
        var hasSep = false
        for (ch in input) {
            if (ch.isDigit()) {
                append(ch)
            } else if ((ch == '.' || ch == ',') && !hasSep) {
                append(ch)
                hasSep = true
            }
        }
    }
}

// =========================================================================
// 1. TABLEAU DE BORD NUTRITION
// =========================================================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NutritionDashboard(
    meals: List<Meal>,
    targets: DailyTargets,
    dateText: String,
    dayOffset: Int = 0,
    canSwitchToYesterday: Boolean = false,
    canSwitchToTomorrow: Boolean = false,
    onChangeDayOffset: (Int) -> Unit = {},
    favorites: List<Meal>,
    onAddMealClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    onQuickAddFavorite: (Meal) -> Unit,
    onEditFavorite: (Meal) -> Unit = {},
    onEditLoggedMeal: (Meal) -> Unit = {},
    onDeleteMeal: (Meal) -> Unit
) {
    var focusedMetric by remember { mutableStateOf(FocusedMetric.KCAL) }
    var inspectedMeal by remember { mutableStateOf<Pair<Meal, Boolean>?>(null) }

    val totalKcal = meals.sumOf { it.kcal }
    val totalProt = meals.sumOf { it.prot }.round1Dec()
    val totalCarbs = meals.sumOf { it.carbs }.round1Dec()
    val totalFat = meals.sumOf { it.fat }.round1Dec()

    val (ringCurrent, ringTarget, ringUnit, ringColor, ringTitle) = when (focusedMetric) {
        FocusedMetric.KCAL -> MetricDisplay(totalKcal.toDouble(), targets.kcal, "kcal", AppColors.KcalGreen, "Calories")
        FocusedMetric.PROT -> MetricDisplay(totalProt, targets.prot, "g", AppColors.ProtOrange, "Protéines")
        FocusedMetric.CARBS -> MetricDisplay(totalCarbs, targets.carbs, "g", AppColors.CarbsBlue, "Glucides")
        FocusedMetric.FAT -> MetricDisplay(totalFat, targets.fat, "g", AppColors.FatPurple, "Lipides")
    }

    val canToggleDate = (dayOffset != 0) || canSwitchToYesterday || canSwitchToTomorrow

    fun triggerDateToggle() {
        when {
            dayOffset != 0 -> onChangeDayOffset(0)
            canSwitchToYesterday -> onChangeDayOffset(-1)
            canSwitchToTomorrow -> onChangeDayOffset(1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "NUTRITION",
                    color = AppColors.KcalGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = canToggleDate) { triggerDateToggle() }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = dateText,
                        color = AppColors.TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (dayOffset == -1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.ProtOrange.copy(alpha = 0.2f))
                                .border(1.dp, AppColors.ProtOrange, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Hier",
                                color = AppColors.ProtOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    } else if (dayOffset == 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AppColors.KcalGreen.copy(alpha = 0.2f))
                                .border(1.dp, AppColors.KcalGreen, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Demain",
                                color = AppColors.KcalGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (canToggleDate) {
                        val showLeftArrow = (dayOffset == 0 && canSwitchToYesterday) || (dayOffset == 1)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(AppColors.SurfaceLight)
                                .border(1.dp, AppColors.Border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showLeftArrow) Icons.Default.KeyboardArrowLeft else Icons.Default.KeyboardArrowRight,
                                contentDescription = "Changer de jour",
                                tint = AppColors.KcalGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                    .clickable { onOpenSettingsClick() },
                contentAlignment = Alignment.Center
            ) {
                SettingsGlyph()
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(22.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                AnimatedDynamicRing(
                    consumed = ringCurrent,
                    target = ringTarget,
                    unitLabel = ringUnit,
                    ringColor = ringColor,
                    onClick = { focusedMetric = FocusedMetric.KCAL }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = ringTitle.uppercase(),
                        color = ringColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    val hasRingTarget = ringTarget > 0
                    StatMiniBlock(
                        "Objectif",
                        if (hasRingTarget) "$ringTarget $ringUnit" else "Aucun",
                        AppColors.TextSecondary
                    )
                    StatMiniBlock(
                        label = "Consommé",
                        value = "${formatCleanNumber(ringCurrent)} $ringUnit",
                        color = if (hasRingTarget && ringCurrent > ringTarget) AppColors.DangerRed else ringColor
                    )

                    if (hasRingTarget) {
                        val diff = (ringTarget - ringCurrent).round1Dec()
                        StatMiniBlock(
                            label = if (diff >= 0.0) "Restant" else "Dépassement",
                            value = "${formatCleanNumber(abs(diff))} $ringUnit",
                            color = if (diff >= 0.0) AppColors.TextPrimary else AppColors.DangerRed
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = AppColors.Border, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MacroProgressCard(
                    title = "Protéines",
                    current = totalProt,
                    target = targets.prot,
                    color = AppColors.ProtOrange,
                    isFocused = focusedMetric == FocusedMetric.PROT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusedMetric = if (focusedMetric == FocusedMetric.PROT) FocusedMetric.KCAL else FocusedMetric.PROT
                    }
                )
                MacroProgressCard(
                    title = "Glucides",
                    current = totalCarbs,
                    target = targets.carbs,
                    color = AppColors.CarbsBlue,
                    isFocused = focusedMetric == FocusedMetric.CARBS,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusedMetric = if (focusedMetric == FocusedMetric.CARBS) FocusedMetric.KCAL else FocusedMetric.CARBS
                    }
                )
                MacroProgressCard(
                    title = "Lipides",
                    current = totalFat,
                    target = targets.fat,
                    color = AppColors.FatPurple,
                    isFocused = focusedMetric == FocusedMetric.FAT,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusedMetric = if (focusedMetric == FocusedMetric.FAT) FocusedMetric.KCAL else FocusedMetric.FAT
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (favorites.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .blockPagerHorizontalSwipe(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(favorites, key = { it.id }) { fav ->
                    val (badgeText, badgeColor) = when (focusedMetric) {
                        FocusedMetric.KCAL -> "${fav.kcal} kcal" to AppColors.KcalGreen
                        FocusedMetric.PROT -> "${formatCleanNumber(fav.prot)}g P" to AppColors.ProtOrange
                        FocusedMetric.CARBS -> "${formatCleanNumber(fav.carbs)}g G" to AppColors.CarbsBlue
                        FocusedMetric.FAT -> "${formatCleanNumber(fav.fat)}g L" to AppColors.FatPurple
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.SurfaceLight)
                            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = { onQuickAddFavorite(fav) },
                                onDoubleClick = { inspectedMeal = fav to true },
                                onLongClick = { onEditFavorite(fav) }
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "+ ${fav.name}",
                            color = AppColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Text(
            text = when (dayOffset) {
                -1 -> "Repas d'hier (${meals.size})"
                1 -> "Repas de demain (${meals.size})"
                else -> "Repas (${meals.size})"
            },
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(AppColors.Surface.copy(alpha = 0.45f))
                .border(1.dp, AppColors.Border, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(10.dp)
        ) {
            if (meals.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = when (dayOffset) {
                            -1 -> "Aucun repas enregistré hier"
                            1 -> "Aucun repas prévu pour demain"
                            else -> "Aucun repas"
                        },
                        color = AppColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(meals, key = { it.id }) { meal ->
                        ExpandedMealLogCard(
                            meal = meal,
                            focusedMetric = focusedMetric,
                            onDoubleClick = { inspectedMeal = meal to false },
                            onLongClick = { onEditLoggedMeal(meal) },
                            onDelete = { onDeleteMeal(meal) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 8.dp)
                    .shadow(elevation = 12.dp, shape = RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.KcalGreen)
                    .clickable { onAddMealClick() }
                    .padding(horizontal = 22.dp, vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ Repas",
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
        }
    }

    inspectedMeal?.let { (meal, isFav) ->
        Dialog(onDismissRequest = { inspectedMeal = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = meal.name,
                        color = AppColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.SurfaceLight)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${meal.kcal} kcal",
                            color = AppColors.KcalGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMacroBox("Protéines", "${formatCleanNumber(meal.prot)}g", AppColors.ProtOrange, Modifier.weight(1f))
                    DetailMacroBox("Glucides", "${formatCleanNumber(meal.carbs)}g", AppColors.CarbsBlue, Modifier.weight(1f))
                    DetailMacroBox("Lipides", "${formatCleanNumber(meal.fat)}g", AppColors.FatPurple, Modifier.weight(1f))
                }

                if (meal.ingredients.isNotEmpty()) {
                    HorizontalDivider(color = AppColors.Border)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        meal.ingredients.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.SurfaceLight)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.ingredient.name,
                                        color = AppColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${formatCleanNumber(entry.calculatedProt)}P • ${formatCleanNumber(entry.calculatedCarbs)}G • ${formatCleanNumber(entry.calculatedFat)}L",
                                        color = AppColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${formatCleanNumber(entry.quantity)} ${entry.ingredient.unit}",
                                        color = AppColors.ProtOrange,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${entry.calculatedKcal} kcal",
                                        color = AppColors.KcalGreen,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (meal.baseKcal > 0 || meal.baseProt > 0.0 || meal.baseCarbs > 0.0 || meal.baseFat > 0.0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.SurfaceLight)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Base", color = AppColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text("${formatCleanNumber(meal.baseProt)}P • ${formatCleanNumber(meal.baseCarbs)}G • ${formatCleanNumber(meal.baseFat)}L", color = AppColors.TextSecondary, fontSize = 11.sp)
                                }
                                Text("${meal.baseKcal} kcal", color = AppColors.KcalGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val target = meal
                            inspectedMeal = null
                            if (isFav) onEditFavorite(target) else onEditLoggedMeal(target)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.ProtOrange)
                    ) {
                        Text("Éditer", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { inspectedMeal = null },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen)
                    ) {
                        Text("Fermer", color = Color.Black, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailMacroBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = label, color = AppColors.TextSecondary, fontSize = 11.sp)
        Text(text = value, color = color, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

internal data class MetricDisplay(
    val current: Double,
    val target: Int,
    val unit: String,
    val color: Color,
    val title: String
)

@Composable
fun AnimatedDynamicRing(
    consumed: Double,
    target: Int,
    unitLabel: String,
    ringColor: Color,
    onClick: () -> Unit
) {
    val rawProgress = if (target > 0) consumed.toFloat() / target.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "ringProgress"
    )
    val animatedColor by animateColorAsState(
        targetValue = if (target > 0 && consumed > target) AppColors.DangerRed else ringColor,
        label = "ringColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(132.dp)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val strokeWidth = 11.dp.toPx()
            drawArc(
                color = AppColors.SurfaceLight,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth)
            )
            drawArc(
                color = animatedColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatCleanNumber(consumed),
                color = if (target > 0 && consumed > target) AppColors.DangerRed else AppColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (target > 0) "/ $target $unitLabel" else unitLabel,
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun StatMiniBlock(label: String, value: String, color: Color) {
    Column {
        Text(text = label, color = AppColors.TextSecondary, fontSize = 11.sp)
        Text(text = value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MacroProgressCard(
    title: String,
    current: Double,
    target: Int,
    color: Color,
    isFocused: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isOverTarget = target > 0 && current > target
    val effectiveColor by animateColorAsState(
        targetValue = if (isOverTarget) AppColors.DangerRed else color,
        label = "macroOverColor"
    )

    val ratio = if (target > 0) (current.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "macroBar"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isFocused) effectiveColor.copy(alpha = 0.16f) else AppColors.SurfaceLight)
            .border(
                width = if (isFocused || isOverTarget) 1.5.dp else 1.dp,
                color = when {
                    isFocused -> effectiveColor
                    isOverTarget -> AppColors.DangerRed.copy(alpha = 0.6f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            color = if (isFocused || isOverTarget) effectiveColor else AppColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${formatCleanNumber(current)}g",
                color = if (isOverTarget) AppColors.DangerRed else AppColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(2.dp))
            if (target > 0) {
                Text(
                    text = "/${target}g",
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(AppColors.Background)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(effectiveColor)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpandedMealLogCard(
    meal: Meal,
    focusedMetric: FocusedMetric,
    onDoubleClick: () -> Unit = {},
    onLongClick: () -> Unit = {},
    onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(confirmDelete) {
        if (confirmDelete) {
            delay(3000)
            confirmDelete = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = {},
                onDoubleClick = { onDoubleClick() },
                onLongClick = { onLongClick() }
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hauteur fixe sur 1 ligne : titre avec défilement horizontal + badge moment toujours intact
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .blockPagerHorizontalSwipe()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = meal.name,
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (meal.timeLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AppColors.SurfaceLight)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = meal.timeLabel,
                            color = AppColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${meal.kcal} kcal",
                    color = AppColors.KcalGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )

                Box(
                    modifier = Modifier
                        .animateContentSize()
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (confirmDelete) AppColors.DangerRed else AppColors.SurfaceLight)
                        .clickable {
                            if (confirmDelete) onDelete() else confirmDelete = true
                        }
                        .padding(horizontal = if (confirmDelete) 10.dp else 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (confirmDelete) "Suppr ? ✕" else "✕",
                        color = if (confirmDelete) Color.White else AppColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpandedMacroBox("Protéines", "${formatCleanNumber(meal.prot)}g", AppColors.ProtOrange, focusedMetric == FocusedMetric.PROT, Modifier.weight(1f))
            ExpandedMacroBox("Glucides", "${formatCleanNumber(meal.carbs)}g", AppColors.CarbsBlue, focusedMetric == FocusedMetric.CARBS, Modifier.weight(1f))
            ExpandedMacroBox("Lipides", "${formatCleanNumber(meal.fat)}g", AppColors.FatPurple, focusedMetric == FocusedMetric.FAT, Modifier.weight(1f))
        }
    }
}

@Composable
fun ExpandedMacroBox(
    label: String,
    value: String,
    color: Color,
    isHighlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = if (isHighlighted) 0.25f else 0.10f))
            .border(
                width = 1.dp,
                color = if (isHighlighted) color else color.copy(alpha = 0.25f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = AppColors.TextSecondary, fontSize = 11.sp, maxLines = 1, softWrap = false)
        Text(text = value, color = color, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
    }
}
