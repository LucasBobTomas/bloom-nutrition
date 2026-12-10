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
import androidx.compose.ui.window.Dialog

// =========================================================================
// PARAMÈTRES NUTRITION (section de la page Paramètres)
// =========================================================================

@Composable
fun NutritionSettingsDialog(
    currentSettings: NutritionSettingsState,
    onSaveSettings: (NutritionSettingsState) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        NutritionProfileSection(
            currentSettings = currentSettings,
            onSaveSettings = {
                onSaveSettings(it)
                onDismiss()
            }
        )
    }
}

@Composable
private fun NutritionProfileSection(
    currentSettings: NutritionSettingsState,
    onSaveSettings: (NutritionSettingsState) -> Unit
) {
    fun initial(v: Int) = if (v > 0) v.toString() else ""
    var kcalTarget by remember(currentSettings) { mutableStateOf(initial(currentSettings.targets.kcal)) }
    var protTarget by remember(currentSettings) { mutableStateOf(initial(currentSettings.targets.prot)) }
    var carbsTarget by remember(currentSettings) { mutableStateOf(initial(currentSettings.targets.carbs)) }
    var fatTarget by remember(currentSettings) { mutableStateOf(initial(currentSettings.targets.fat)) }

    var savedFeedback by remember { mutableStateOf(false) }
    LaunchedEffect(savedFeedback) {
        if (savedFeedback) {
            kotlinx.coroutines.delay(2000L)
            savedFeedback = false
        }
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
            text = "Objectifs du jour",
            color = AppColors.TextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Laisse vide ce que tu ne veux pas suivre : la barre correspondante ne bougera pas.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp
        )

        StyledMacroField(
            label = "Calories",
            placeholder = "0",
            value = kcalTarget,
            unit = "kcal",
            accentColor = AppColors.KcalGreen,
            onValueChange = { kcalTarget = it.filter { c -> c.isDigit() } }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StyledMacroField(
                label = "Protéines",
                placeholder = "0",
                value = protTarget,
                unit = "g",
                accentColor = AppColors.ProtOrange,
                modifier = Modifier.weight(1f),
                onValueChange = { protTarget = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Glucides",
                placeholder = "0",
                value = carbsTarget,
                unit = "g",
                accentColor = AppColors.CarbsBlue,
                modifier = Modifier.weight(1f),
                onValueChange = { carbsTarget = it.filter { c -> c.isDigit() } }
            )
            StyledMacroField(
                label = "Lipides",
                placeholder = "0",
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
                            kcal = kcalTarget.toIntOrNull() ?: 0,
                            prot = protTarget.toIntOrNull() ?: 0,
                            carbs = carbsTarget.toIntOrNull() ?: 0,
                            fat = fatTarget.toIntOrNull() ?: 0
                        ),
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
