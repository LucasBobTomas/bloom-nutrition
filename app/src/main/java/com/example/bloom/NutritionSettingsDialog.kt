package com.example.bloom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =========================================================================
// PARAMÈTRES NUTRITION (section de la page Paramètres)
// =========================================================================

@Composable
fun NutritionProfileSection(
    currentSettings: NutritionSettingsState,
    onSaveSettings: (NutritionSettingsState) -> Unit
) {
    var isMale by remember(currentSettings) { mutableStateOf(currentSettings.isGenderMale) }
    var ageInput by remember(currentSettings) {
        mutableStateOf(if (currentSettings.age > 0) currentSettings.age.toString() else "")
    }
    var heightInput by remember(currentSettings) {
        mutableStateOf(if (currentSettings.heightCm > 0) currentSettings.heightCm.toString() else "")
    }
    var weightInput by remember(currentSettings) {
        mutableStateOf(if (currentSettings.weightKg > 0.0) formatCleanNumber(currentSettings.weightKg) else "")
    }
    var activityLevel by remember(currentSettings) { mutableIntStateOf(currentSettings.activityLevel) }
    var goalType by remember(currentSettings) { mutableIntStateOf(currentSettings.goalType) }

    var kcalTarget by remember(currentSettings) { mutableStateOf(currentSettings.targets.kcal.toString()) }
    var protTarget by remember(currentSettings) { mutableStateOf(currentSettings.targets.prot.toString()) }
    var carbsTarget by remember(currentSettings) { mutableStateOf(currentSettings.targets.carbs.toString()) }
    var fatTarget by remember(currentSettings) { mutableStateOf(currentSettings.targets.fat.toString()) }

    var savedFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(savedFeedback) {
        if (savedFeedback) {
            kotlinx.coroutines.delay(2000L)
            savedFeedback = false
        }
    }

    fun recalculateTargets() {
        val recommended = calculateRecommendedTargets(
            isMale = isMale,
            age = ageInput.toIntOrNull() ?: 21,
            heightCm = heightInput.toIntOrNull() ?: 174,
            weightKg = weightInput.replace(',', '.').toDoubleOrNull() ?: 65.0,
            activityLevel = activityLevel,
            goalType = goalType
        )
        kcalTarget = recommended.kcal.toString()
        protTarget = recommended.prot.toString()
        carbsTarget = recommended.carbs.toString()
        fatTarget = recommended.fat.toString()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Nutrition",
            color = AppColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        SettingsSectionLabel("PROFIL", AppColors.ProtOrange)
        SettingsChoiceRow(
            options = listOf(true to "Homme", false to "Femme"),
            selected = isMale,
            accentColor = AppColors.KcalGreen,
            onSelect = { isMale = it }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StyledMacroField(
                label = "Âge",
                placeholder = "21",
                value = ageInput,
                unit = "ans",
                accentColor = AppColors.TextPrimary,
                modifier = Modifier.weight(1f),
                onValueChange = { ageInput = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Taille",
                placeholder = "174",
                value = heightInput,
                unit = "cm",
                accentColor = AppColors.KcalGreen,
                modifier = Modifier.weight(1f),
                onValueChange = { heightInput = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Poids",
                placeholder = "65",
                value = weightInput,
                unit = "kg",
                accentColor = AppColors.ProtOrange,
                modifier = Modifier.weight(1f),
                isDecimal = true,
                onValueChange = { weightInput = filterDecimalMacroInput(it) }
            )
        }

        SettingsSectionLabel("ACTIVITÉ SPORTIVE", AppColors.CarbsBlue)
        SettingsChoiceRow(
            options = listOf(0 to "1-2x / sem", 1 to "3-4x / sem", 2 to "5+ / sem"),
            selected = activityLevel,
            accentColor = AppColors.CarbsBlue,
            onSelect = { activityLevel = it }
        )

        SettingsSectionLabel("OBJECTIF", AppColors.ProtOrange)
        SettingsChoiceRow(
            options = listOf(-1 to "Sèche (-20%)", 0 to "Maintien", 1 to "Masse (+10%)"),
            selected = goalType,
            accentColor = AppColors.ProtOrange,
            onSelect = { goalType = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsSectionLabel("OBJECTIFS JOURNALIERS", AppColors.KcalGreen)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.SurfaceLight)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(8.dp))
                    .clickable { recalculateTargets() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Recalculer",
                    color = AppColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = "« Recalculer » propose des objectifs à partir du profil, de l'activité et de l'objectif. Tu peux ensuite les ajuster à la main.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp
        )

        StyledMacroField(
            label = "Calories",
            placeholder = "2000",
            value = kcalTarget,
            unit = "kcal",
            accentColor = AppColors.KcalGreen,
            onValueChange = { kcalTarget = it.filter { c -> c.isDigit() } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StyledMacroField(
                label = "Protéines",
                placeholder = "140",
                value = protTarget,
                unit = "g",
                accentColor = AppColors.ProtOrange,
                modifier = Modifier.weight(1f),
                onValueChange = { protTarget = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Glucides",
                placeholder = "200",
                value = carbsTarget,
                unit = "g",
                accentColor = AppColors.CarbsBlue,
                modifier = Modifier.weight(1f),
                onValueChange = { carbsTarget = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Lipides",
                placeholder = "65",
                value = fatTarget,
                unit = "g",
                accentColor = AppColors.FatPurple,
                modifier = Modifier.weight(1f),
                onValueChange = { fatTarget = it.filter { c -> c.isDigit() } }
            )
        }

        Button(
            onClick = {
                onSaveSettings(
                    currentSettings.copy(
                        targets = DailyTargets(
                            kcal = kcalTarget.toIntOrNull() ?: currentSettings.targets.kcal,
                            prot = protTarget.toIntOrNull() ?: currentSettings.targets.prot,
                            carbs = carbsTarget.toIntOrNull() ?: currentSettings.targets.carbs,
                            fat = fatTarget.toIntOrNull() ?: currentSettings.targets.fat
                        ),
                        weightKg = (weightInput.replace(',', '.').toDoubleOrNull() ?: 0.0).round1Dec(),
                        heightCm = heightInput.toIntOrNull() ?: 0,
                        age = ageInput.toIntOrNull() ?: currentSettings.age,
                        isGenderMale = isMale,
                        activityLevel = activityLevel,
                        goalType = goalType,
                        isOnboarded = true
                    )
                )
                savedFeedback = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = if (savedFeedback) "Enregistré" else "Enregistrer",
                color = Color.Black,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.2.sp
    )
}

@Composable
private fun <T> SettingsChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    accentColor: Color,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accentColor else AppColors.SurfaceLight)
                    .border(1.dp, if (isSelected) accentColor else AppColors.Border, RoundedCornerShape(10.dp))
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) Color.Black else AppColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun StyledMacroField(
    label: String,
    placeholder: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = true,
    isDecimal: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.SurfaceLight)
                .border(
                    width = 1.5.dp,
                    color = if (value.isNotEmpty()) accentColor else AppColors.Border,
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = AppColors.TextSecondary.copy(alpha = 0.5f),
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = TextStyle(fontFamily = BloomFontFamily, 
                        color = AppColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = when {
                            isDecimal -> KeyboardType.Decimal
                            isNumeric -> KeyboardType.Number
                            else -> KeyboardType.Text
                        }
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
