package com.example.bloom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// 6. MODALE BOUTON "STATISTIQUES"
// =========================================================================


@Composable
internal fun WeeklyAnatomyAndMacrosDialog(
    weekLoggedMealDays: List<List<Meal>>,
    targets: DailyTargets,
    latestWeight: Double,
    focusedMetric: FocusedMetric,
    onSelectMetric: (FocusedMetric) -> Unit,
    onDismiss: () -> Unit
) {

    val weekAvgKcal = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0
        else (weekLoggedMealDays.sumOf { d -> d.sumOf { it.kcal } }.toDouble() / weekLoggedMealDays.size).roundToInt()
    }
    val weekAvgProt = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0.0
        else (weekLoggedMealDays.sumOf { d -> d.sumOf { it.prot } } / weekLoggedMealDays.size).round1Dec()
    }
    val weekAvgCarbs = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0.0
        else (weekLoggedMealDays.sumOf { d -> d.sumOf { it.carbs } } / weekLoggedMealDays.size).round1Dec()
    }
    val weekAvgFat = remember(weekLoggedMealDays) {
        if (weekLoggedMealDays.isEmpty()) 0.0
        else (weekLoggedMealDays.sumOf { d -> d.sumOf { it.fat } } / weekLoggedMealDays.size).round1Dec()
    }


    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "BILAN DE LA SEMAINE",
                        color = AppColors.KcalGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Moyennes",
                        color = AppColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer", tint = AppColors.TextSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    title = "Moy. Kcal",
                    value = if (weekAvgKcal > 0) "$weekAvgKcal" else "—",
                    subtitle = if (targets.kcal > 0) "/ ${targets.kcal} kcal" else "Pas d'objectif",
                    accentColor = AppColors.KcalGreen,
                    isSelected = focusedMetric == FocusedMetric.KCAL,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMetric(FocusedMetric.KCAL) }
                )
                val protRatio = if (latestWeight > 0.0 && weekAvgProt > 0.0) {
                    "${formatCleanNumber((weekAvgProt / latestWeight).round1Dec())} g/kg"
                } else if (targets.prot > 0) "/ ${targets.prot}g" else "Pas d'objectif"
                SummaryMetricTile(
                    title = "Moy. Prot",
                    value = if (weekAvgProt > 0.0) "${formatCleanNumber(weekAvgProt)}g" else "—",
                    subtitle = protRatio,
                    accentColor = AppColors.ProtOrange,
                    isSelected = focusedMetric == FocusedMetric.PROT,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMetric(FocusedMetric.PROT) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMetricTile(
                    title = "Moy. Glucides",
                    value = if (weekAvgCarbs > 0.0) "${formatCleanNumber(weekAvgCarbs)}g" else "—",
                    subtitle = if (targets.carbs > 0) "/ ${targets.carbs}g" else "Pas d'objectif",
                    accentColor = AppColors.CarbsBlue,
                    isSelected = focusedMetric == FocusedMetric.CARBS,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMetric(FocusedMetric.CARBS) }
                )
                SummaryMetricTile(
                    title = "Moy. Lipides",
                    value = if (weekAvgFat > 0.0) "${formatCleanNumber(weekAvgFat)}g" else "—",
                    subtitle = if (targets.fat > 0) "/ ${targets.fat}g" else "Pas d'objectif",
                    accentColor = AppColors.FatPurple,
                    isSelected = focusedMetric == FocusedMetric.FAT,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMetric(FocusedMetric.FAT) }
                )
            }

        }
    }
}

// =========================================================================
// 7. MODALE DÉTAIL D'UN JOUR
// =========================================================================

@Composable
internal fun DayCombinedDetailDialog(
    dateIso: String,
    dayMeals: List<Meal>,
    targets: DailyTargets,
    currentWeightKg: Double,
    onDeleteMeal: (Meal) -> Unit = {},
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(2000L)
            copiedFeedback = false
        }
    }

    val dateTitle = remember(dateIso) {
        runCatching {
            LocalDate.parse(dateIso)
                .format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE))
                .replaceFirstChar { it.uppercase() }
        }.getOrDefault(dateIso)
    }

    val totalKcal = dayMeals.sumOf { it.kcal }
    val totalProt = dayMeals.sumOf { it.prot }.round1Dec()
    val totalCarbs = dayMeals.sumOf { it.carbs }.round1Dec()
    val totalFat = dayMeals.sumOf { it.fat }.round1Dec()

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BILAN DU JOUR",
                        color = AppColors.CarbsBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = dateTitle,
                        color = AppColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer", tint = AppColors.TextSecondary)
                }
            }


            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NUTRITION ($totalKcal kcal)",
                    color = AppColors.KcalGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (copiedFeedback) AppColors.KcalGreen.copy(alpha = 0.2f) else AppColors.SurfaceLight)
                        .border(1.dp, if (copiedFeedback) AppColors.KcalGreen else AppColors.Border, RoundedCornerShape(8.dp))
                        .clickable {
                            val txt = formatNutritionDayForAiFeedback(
                                dateIso = dateIso,
                                dayMeals = dayMeals,
                                targets = targets,
                                currentWeightKg = currentWeightKg
                            )
                            clipboardManager.setText(AnnotatedString(txt))
                            copiedFeedback = true
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copier",
                        tint = if (copiedFeedback) AppColors.KcalGreen else AppColors.TextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (copiedFeedback) "Copié !" else "Copier bilan",
                        color = if (copiedFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMacroPill("Prot", "${formatCleanNumber(totalProt)}g", AppColors.ProtOrange, Modifier.weight(1f))
                MiniMacroPill("Gluc", "${formatCleanNumber(totalCarbs)}g", AppColors.CarbsBlue, Modifier.weight(1f))
                MiniMacroPill("Lip", "${formatCleanNumber(totalFat)}g", AppColors.FatPurple, Modifier.weight(1f))
            }

            if (dayMeals.isEmpty()) {
                Text(
                    text = "Aucun repas enregistré ce jour-là.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(dayMeals, key = { it.id }) { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppColors.SurfaceLight)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${m.name} (${m.timeLabel})",
                                    color = AppColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatCleanNumber(m.prot)}P • ${formatCleanNumber(m.carbs)}G • ${formatCleanNumber(m.fat)}L",
                                    color = AppColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "${m.kcal} kcal",
                                color = AppColors.KcalGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }

}

@Composable
internal fun MiniMacroPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = AppColors.TextSecondary, fontSize = 10.sp)
        Text(text = value, color = color, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}
