package com.example.bloom

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.material.icons.filled.QrCodeScanner
import java.util.UUID
import kotlin.math.abs

// =========================================================================
// 2. ÉCRAN REPAS (Macros Flottantes + Moment Auto + Import { } + Sélecteur)
// =========================================================================
internal enum class MealComposerTab { DIRECT_MACROS, INGREDIENTS }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddMealSheetScreen(
    favorites: List<Meal>,
    todayMeals: List<Meal> = emptyList(),
    targets: DailyTargets = DailyTargets(),
    initialFavorite: Meal? = null,
    isEditingLoggedMeal: Boolean = false,
    ingredientsCatalog: List<IngredientRef> = emptyList(),
    onUpdateIngredientsCatalog: (List<IngredientRef>) -> Unit = {},
    onAddMealToDay: (Meal, Boolean) -> Unit,
    onSaveOnlyAsFavorite: (Meal) -> Unit,
    onUpdateExistingFavorite: (Meal) -> Unit = {},
    onDeleteFavorite: (Meal) -> Unit,
    onCancel: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val mealMoments = listOf("Petit-déj", "Midi", "Collation", "Soir")
    val isEditingFavorite = initialFavorite != null && !isEditingLoggedMeal

    var selectedMoment by remember {
        mutableStateOf(
            initialFavorite?.timeLabel?.takeIf { it in mealMoments } ?: detectDefaultMealMoment()
        )
    }
    var nameInput by remember { mutableStateOf(initialFavorite?.name ?: "") }
    var protInput by remember {
        mutableStateOf(initialFavorite?.baseProt?.takeIf { it > 0.0 }?.let { formatCleanNumber(it) } ?: "")
    }
    var carbsInput by remember {
        mutableStateOf(initialFavorite?.baseCarbs?.takeIf { it > 0.0 }?.let { formatCleanNumber(it) } ?: "")
    }
    var fatInput by remember {
        mutableStateOf(initialFavorite?.baseFat?.takeIf { it > 0.0 }?.let { formatCleanNumber(it) } ?: "")
    }
    var kcalInput by remember {
        mutableStateOf(initialFavorite?.baseKcal?.takeIf { it > 0 }?.toString() ?: "")
    }

    var addedIngredients by remember { mutableStateOf(initialFavorite?.ingredients ?: emptyList()) }
    var activeTab by remember {
        mutableStateOf(
            if (initialFavorite != null && initialFavorite.ingredients.isNotEmpty()) MealComposerTab.INGREDIENTS
            else MealComposerTab.DIRECT_MACROS
        )
    }

    var saveAsFavoriteToggle by remember { mutableStateOf(false) }
    var favOnlyMode by remember { mutableStateOf(false) }
    var confirmDeleteFav by remember { mutableStateOf(false) }

    var inspectedIngredient by remember { mutableStateOf<IngredientRef?>(null) }
    var ingredientToEdit by remember { mutableStateOf<IngredientRef?>(null) }
    var showIngredientModal by remember { mutableStateOf(false) }
    var showIngredientPickerDialog by remember { mutableStateOf(false) }
    var showMealCodeEditor by remember { mutableStateOf(false) }

    var pendingNewIngredientsQueue by remember { mutableStateOf(emptyList<PendingIngredientImport>()) }
    var pendingNewIngredientsTotal by remember { mutableIntStateOf(0) }

    LaunchedEffect(confirmDeleteFav) {
        if (confirmDeleteFav) {
            delay(3000)
            confirmDeleteFav = false
        }
    }

    val baseKcal = kcalInput.toIntOrNull() ?: 0
    val baseProt = protInput.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0
    val baseCarbs = carbsInput.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0
    val baseFat = fatInput.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0

    val ingKcal = addedIngredients.sumOf { it.calculatedKcal }
    val ingProt = addedIngredients.sumOf { it.calculatedProt }.round1Dec()
    val ingCarbs = addedIngredients.sumOf { it.calculatedCarbs }.round1Dec()
    val ingFat = addedIngredients.sumOf { it.calculatedFat }.round1Dec()

    val finalKcal = baseKcal + ingKcal
    val finalProt = (baseProt + ingProt).round1Dec()
    val finalCarbs = (baseCarbs + ingCarbs).round1Dec()
    val finalFat = (baseFat + ingFat).round1Dec()

    val otherMealsToday = remember(todayMeals, isEditingLoggedMeal, initialFavorite) {
        if (isEditingLoggedMeal && initialFavorite != null) {
            todayMeals.filterNot { it.id == initialFavorite.id }
        } else {
            todayMeals
        }
    }
    val remKcal = targets.kcal - (otherMealsToday.sumOf { it.kcal } + finalKcal)
    val remProt = (targets.prot - (otherMealsToday.sumOf { it.prot } + finalProt)).round1Dec()
    val remCarbs = (targets.carbs - (otherMealsToday.sumOf { it.carbs } + finalCarbs)).round1Dec()
    val remFat = (targets.fat - (otherMealsToday.sumOf { it.fat } + finalFat)).round1Dec()

    fun buildCurrentMeal(customId: Long = generateUniqueMealId()): Meal {
        return Meal(
            id = customId,
            name = nameInput.ifBlank { selectedMoment },
            timeLabel = selectedMoment,
            kcal = finalKcal,
            prot = finalProt,
            carbs = finalCarbs,
            fat = finalFat,
            baseKcal = baseKcal,
            baseProt = baseProt,
            baseCarbs = baseCarbs,
            baseFat = baseFat,
            ingredients = addedIngredients
        )
    }

    fun applyParsedMealToScreen(imported: ParsedMealImport) {
        val hasMealFields = imported.name.isNotBlank() ||
                imported.baseKcal > 0 || imported.baseProt > 0.0 || imported.baseCarbs > 0.0 || imported.baseFat > 0.0 ||
                imported.existingIngredients.isNotEmpty() ||
                imported.pendingNewIngredients.any { (it.quantityForMeal ?: 0.0) > 0.0 }

        if (hasMealFields) {
            selectedMoment = imported.moment
            nameInput = imported.name.ifBlank { imported.moment }
            kcalInput = if (imported.baseKcal > 0) imported.baseKcal.toString() else ""
            protInput = if (imported.baseProt > 0.0) formatCleanNumber(imported.baseProt) else ""
            carbsInput = if (imported.baseCarbs > 0.0) formatCleanNumber(imported.baseCarbs) else ""
            fatInput = if (imported.baseFat > 0.0) formatCleanNumber(imported.baseFat) else ""
            saveAsFavoriteToggle = imported.saveAsFavorite
            favOnlyMode = imported.favOnlyMode
            addedIngredients = imported.existingIngredients

            val hasOnlyIngredients = (imported.existingIngredients.isNotEmpty() ||
                    imported.pendingNewIngredients.any { (it.quantityForMeal ?: 0.0) > 0.0 }) &&
                    imported.baseKcal == 0 && imported.baseProt == 0.0 && imported.baseCarbs == 0.0 && imported.baseFat == 0.0

            activeTab = if (hasOnlyIngredients) MealComposerTab.INGREDIENTS else MealComposerTab.DIRECT_MACROS
        }

        if (imported.pendingNewIngredients.isNotEmpty()) {
            pendingNewIngredientsTotal = imported.pendingNewIngredients.size
            pendingNewIngredientsQueue = imported.pendingNewIngredients
        }
    }

    val isMealFormUntouched = initialFavorite == null &&
            nameInput.isBlank() &&
            kcalInput.isEmpty() &&
            protInput.isEmpty() &&
            carbsInput.isEmpty() &&
            fatInput.isEmpty() &&
            addedIngredients.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onCancel() }
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Retour", tint = AppColors.TextPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isEditingLoggedMeal -> "Modifier"
                        isEditingFavorite -> "Favori"
                        else -> "Repas"
                    },
                    color = AppColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppColors.SurfaceLight)
                        .border(1.dp, AppColors.KcalGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .combinedClickable(
                            onClick = {
                                val clipText = clipboardManager.getText()?.text?.trim() ?: ""
                                if (isMealFormUntouched && clipText.isNotBlank() && clipText != lastAutoPastedMealClipboard) {
                                    val autoParsed = MealImportParser.parse(clipText, ingredientsCatalog)
                                    if (autoParsed != null) {
                                        lastAutoPastedMealClipboard = clipText
                                        applyParsedMealToScreen(autoParsed)
                                    } else {
                                        showMealCodeEditor = true
                                    }
                                } else {
                                    showMealCodeEditor = true
                                }
                            },
                            onLongClick = { showMealCodeEditor = true }
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("{ }", color = AppColors.KcalGreen, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }

                if (initialFavorite != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (confirmDeleteFav) AppColors.DangerRed else AppColors.Surface)
                            .border(1.dp, if (confirmDeleteFav) AppColors.DangerRed else AppColors.Border, RoundedCornerShape(10.dp))
                            .clickable {
                                if (confirmDeleteFav) {
                                    onDeleteFavorite(initialFavorite)
                                    onCancel()
                                } else {
                                    confirmDeleteFav = true
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Supprimer",
                            tint = if (confirmDeleteFav) Color.White else AppColors.DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (confirmDeleteFav) "Confirmer ?" else "Supprimer",
                            color = if (confirmDeleteFav) Color.White else AppColors.DangerRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = "+ Favori seul",
                        color = AppColors.ProtOrange,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSaveOnlyAsFavorite(buildCurrentMeal())
                                onCancel()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(AppColors.Surface)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (nameInput.isEmpty()) {
                            Text(
                                text = "Nom du repas ($selectedMoment)",
                                color = AppColors.TextSecondary.copy(alpha = 0.45f),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        BasicTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            textStyle = TextStyle(fontFamily = BloomFontFamily, 
                                color = AppColors.TextPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            singleLine = true,
                            cursorBrush = SolidColor(AppColors.KcalGreen),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        mealMoments.forEach { moment ->
                            val isSelected = selectedMoment == moment
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) AppColors.KcalGreen else AppColors.SurfaceLight)
                                    .clickable {
                                        val previousMoment = selectedMoment
                                        selectedMoment = moment
                                        if (nameInput == previousMoment) {
                                            nameInput = moment
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = moment,
                                    color = if (isSelected) Color.Black else AppColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = AppColors.Border)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$finalKcal",
                                color = AppColors.KcalGreen,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "kcal",
                                color = AppColors.TextSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            CockpitMacroStat("PROT", "${formatCleanNumber(finalProt)}g", AppColors.ProtOrange)
                            CockpitMacroStat("GLUC", "${formatCleanNumber(finalCarbs)}g", AppColors.CarbsBlue)
                            CockpitMacroStat("LIP", "${formatCleanNumber(finalFat)}g", AppColors.FatPurple)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.SurfaceLight)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (targets.isEmpty) "TOTAL JOUR" else "RESTE JOUR",
                            color = AppColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp
                        )

                        if (targets.isEmpty) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Sans objectif : on affiche simplement le total de la journée avec ce repas
                            RemainingChip(value = "${abs(remKcal)} kcal", color = AppColors.KcalGreen)
                            RemainingChip(value = "${formatCleanNumber(abs(remProt))}P", color = AppColors.ProtOrange)
                            RemainingChip(value = "${formatCleanNumber(abs(remCarbs))}G", color = AppColors.CarbsBlue)
                            RemainingChip(value = "${formatCleanNumber(abs(remFat))}L", color = AppColors.FatPurple)
                        } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            RemainingChip(
                                value = if (remKcal >= 0) "$remKcal kcal" else "+${abs(remKcal)} kcal",
                                color = if (remKcal >= 0) AppColors.KcalGreen else AppColors.DangerRed
                            )
                            RemainingChip(
                                value = if (remProt >= 0.0) "${formatCleanNumber(remProt)}P" else "+${formatCleanNumber(abs(remProt))}P",
                                color = if (remProt >= 0.0) AppColors.ProtOrange else AppColors.DangerRed
                            )
                            RemainingChip(
                                value = if (remCarbs >= 0.0) "${formatCleanNumber(remCarbs)}G" else "+${formatCleanNumber(abs(remCarbs))}G",
                                color = if (remCarbs >= 0.0) AppColors.CarbsBlue else AppColors.DangerRed
                            )
                            RemainingChip(
                                value = if (remFat >= 0.0) "${formatCleanNumber(remFat)}L" else "+${formatCleanNumber(abs(remFat))}L",
                                color = if (remFat >= 0.0) AppColors.FatPurple else AppColors.DangerRed
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AppColors.Surface)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    val isDirect = activeTab == MealComposerTab.DIRECT_MACROS
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDirect) AppColors.SurfaceLight else Color.Transparent)
                            .clickable { activeTab = MealComposerTab.DIRECT_MACROS },
                        contentAlignment = Alignment.Center
                    ) {
                        val suffix = if (baseKcal > 0) " ($baseKcal)" else ""
                        Text(
                            text = "Macros$suffix",
                            color = if (isDirect) AppColors.TextPrimary else AppColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!isDirect) AppColors.SurfaceLight else Color.Transparent)
                            .clickable { activeTab = MealComposerTab.INGREDIENTS },
                        contentAlignment = Alignment.Center
                    ) {
                        val badge = if (addedIngredients.isNotEmpty()) " (${addedIngredients.size})" else ""
                        Text(
                            text = "Ingrédients$badge",
                            color = if (!isDirect) AppColors.ProtOrange else AppColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (activeTab == MealComposerTab.DIRECT_MACROS) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoMacroInputCard(
                                title = "Calories",
                                unit = "kcal",
                                value = kcalInput,
                                accentColor = AppColors.KcalGreen,
                                isDecimal = false,
                                modifier = Modifier.weight(1f),
                                onValueChange = { kcalInput = it.filter { c -> c.isDigit() } }
                            )
                            BentoMacroInputCard(
                                title = "Protéines",
                                unit = "g",
                                value = protInput,
                                accentColor = AppColors.ProtOrange,
                                isDecimal = true,
                                modifier = Modifier.weight(1f),
                                onValueChange = { protInput = filterDecimalMacroInput(it) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BentoMacroInputCard(
                                title = "Glucides",
                                unit = "g",
                                value = carbsInput,
                                accentColor = AppColors.CarbsBlue,
                                isDecimal = true,
                                modifier = Modifier.weight(1f),
                                onValueChange = { carbsInput = filterDecimalMacroInput(it) }
                            )
                            BentoMacroInputCard(
                                title = "Lipides",
                                unit = "g",
                                value = fatInput,
                                accentColor = AppColors.FatPurple,
                                isDecimal = true,
                                modifier = Modifier.weight(1f),
                                onValueChange = { fatInput = filterDecimalMacroInput(it) }
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.Surface)
                                .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                                .clickable { showIngredientPickerDialog = true }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Chercher",
                                tint = AppColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Chercher ou choisir plusieurs aliments...",
                                color = AppColors.TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AppColors.ProtOrange.copy(alpha = 0.18f))
                                .border(1.dp, AppColors.ProtOrange, RoundedCornerShape(12.dp))
                                .clickable {
                                    ingredientToEdit = null
                                    showIngredientModal = true
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+ Créer",
                                color = AppColors.ProtOrange,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                item {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .blockPagerHorizontalSwipe(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ingredientsCatalog, key = { it.id }) { ing ->
                            val defaultQty = when (ing.unit) {
                                "ml" -> 200.0
                                "g" -> 30.0
                                else -> 1.0
                            }
                            val isAlreadyInMeal = addedIngredients.any { it.ingredient.id == ing.id }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isAlreadyInMeal) AppColors.ProtOrange.copy(alpha = 0.14f) else AppColors.Surface)
                                    .border(
                                        1.dp,
                                        if (isAlreadyInMeal) AppColors.ProtOrange else AppColors.Border,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            addedIngredients = mergeIngredientEntries(
                                                existing = addedIngredients,
                                                incoming = listOf(MealIngredientEntry(ingredient = ing, quantity = defaultQty))
                                            )
                                        },
                                        onDoubleClick = { inspectedIngredient = ing },
                                        onLongClick = {
                                            ingredientToEdit = ing
                                            showIngredientModal = true
                                        }
                                    )
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+ ${ing.name}",
                                    color = if (isAlreadyInMeal) AppColors.ProtOrange else AppColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                items(addedIngredients, key = { it.id }) { entry ->
                    IngredientQuantityRow(
                        entry = entry,
                        onQuantityChange = { newQty ->
                            addedIngredients = addedIngredients.map {
                                if (it.id == entry.id) it.copy(quantity = newQty) else it
                            }
                        },
                        onRemove = {
                            addedIngredients = addedIngredients.filterNot { it.id == entry.id }
                        }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditingFavorite && initialFavorite != null) {
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(AppColors.SurfaceLight)
                            .border(1.5.dp, AppColors.ProtOrange, RoundedCornerShape(14.dp))
                            .clickable {
                                val updated = buildCurrentMeal(customId = initialFavorite.id)
                                onUpdateExistingFavorite(updated)
                                onAddMealToDay(updated.copy(id = generateUniqueMealId()), false)
                            }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Ajouter au jour",
                            color = AppColors.ProtOrange,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Button(
                        onClick = {
                            onUpdateExistingFavorite(buildCurrentMeal(customId = initialFavorite.id))
                            onCancel()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sauver favori ($finalKcal kcal)",
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (saveAsFavoriteToggle) AppColors.ProtOrange.copy(alpha = 0.2f) else AppColors.SurfaceLight)
                            .border(
                                1.5.dp,
                                if (saveAsFavoriteToggle) AppColors.ProtOrange else AppColors.Border,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                saveAsFavoriteToggle = !saveAsFavoriteToggle
                                if (!saveAsFavoriteToggle) favOnlyMode = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Favori",
                            tint = if (saveAsFavoriteToggle) AppColors.ProtOrange else AppColors.TextSecondary
                        )
                    }

                    val addMealHapticView = LocalView.current
                    Button(
                        onClick = {
                            Haptics.confirm(addMealHapticView)
                            if (favOnlyMode && !isEditingLoggedMeal) {
                                onSaveOnlyAsFavorite(buildCurrentMeal())
                                onCancel()
                            } else {
                                onAddMealToDay(buildCurrentMeal(), saveAsFavoriteToggle)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (favOnlyMode && !isEditingLoggedMeal) AppColors.ProtOrange else AppColors.KcalGreen
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isEditingLoggedMeal -> "Enregistrer ($finalKcal kcal)"
                                favOnlyMode -> "Sauver favori seul ($finalKcal kcal)"
                                else -> "Ajouter ($finalKcal kcal)"
                            },
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }

    if (showIngredientPickerDialog) {
        IngredientPickerDialog(
            ingredientsCatalog = ingredientsCatalog,
            onDismiss = { showIngredientPickerDialog = false },
            onCreateNewIngredient = {
                showIngredientPickerDialog = false
                ingredientToEdit = null
                showIngredientModal = true
            },
            onInspectIngredient = { ing ->
                inspectedIngredient = ing
            },
            onIngredientsSelected = { selectedEntries ->
                addedIngredients = mergeIngredientEntries(addedIngredients, selectedEntries)
            }
        )
    }

    if (showMealCodeEditor) {
        MealCodeEditorDialog(
            currentName = nameInput,
            currentMoment = selectedMoment,
            baseKcal = baseKcal,
            baseProt = baseProt,
            baseCarbs = baseCarbs,
            baseFat = baseFat,
            saveAsFavorite = saveAsFavoriteToggle,
            favOnlyMode = favOnlyMode,
            currentIngredients = addedIngredients,
            ingredientsCatalog = ingredientsCatalog,
            onDismiss = { showMealCodeEditor = false },
            onApplyMealImport = { imported ->
                applyParsedMealToScreen(imported)
            }
        )
    }

    inspectedIngredient?.let { ing ->
        Dialog(onDismissRequest = { inspectedIngredient = null }) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "POUR ${formatCleanNumber(ing.referenceAmount)} ${ing.unit.uppercase()}",
                            color = AppColors.ProtOrange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = ing.name,
                            color = AppColors.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AppColors.SurfaceLight)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${ing.kcal} kcal",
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
                    DetailMacroBox("Protéines", "${formatCleanNumber(ing.prot)}g", AppColors.ProtOrange, Modifier.weight(1f))
                    DetailMacroBox("Glucides", "${formatCleanNumber(ing.carbs)}g", AppColors.CarbsBlue, Modifier.weight(1f))
                    DetailMacroBox("Lipides", "${formatCleanNumber(ing.fat)}g", AppColors.FatPurple, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val target = ing
                            inspectedIngredient = null
                            ingredientToEdit = target
                            showIngredientModal = true
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.ProtOrange)
                    ) {
                        Text("Éditer", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { inspectedIngredient = null },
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

    val currentPendingImport = pendingNewIngredientsQueue.firstOrNull()
    if (showIngredientModal || currentPendingImport != null) {
        val isFromQueue = currentPendingImport != null
        val editingIng = if (isFromQueue) null else ingredientToEdit
        val seedIng = currentPendingImport?.ingredient ?: editingIng

        var ingName by remember(seedIng) { mutableStateOf(seedIng?.name ?: "") }
        var ingUnit by remember(seedIng) { mutableStateOf(seedIng?.unit ?: "g") }
        var ingKcalRef by remember(seedIng) { mutableStateOf(seedIng?.kcal?.toString() ?: "") }
        var ingProtRef by remember(seedIng) { mutableStateOf(seedIng?.prot?.let { formatCleanNumber(it) } ?: "") }
        var ingCarbsRef by remember(seedIng) { mutableStateOf(seedIng?.carbs?.let { formatCleanNumber(it) } ?: "") }
        var ingFatRef by remember(seedIng) { mutableStateOf(seedIng?.fat?.let { formatCleanNumber(it) } ?: "") }

        // Scan code-barres -> Open Food Facts
        val scanContext = LocalContext.current
        val scanScope = rememberCoroutineScope()
        var scanStatus by remember(seedIng) { mutableStateOf<String?>(null) }
        var scanBusy by remember(seedIng) { mutableStateOf(false) }
        var scanFound by remember(seedIng) { mutableStateOf(false) }
        val launchBarcodeScan: () -> Unit = {
            scanStatus = null
            scanFound = false
            BarcodeFoodLookup.startScan(
                context = scanContext,
                onResult = { code ->
                    if (code != null) {
                        scanBusy = true
                        scanStatus = "Recherche du produit…"
                        scanScope.launch {
                            when (val r = BarcodeFoodLookup.lookup(code)) {
                                is BarcodeLookupResult.Found -> {
                                    val f = r.food
                                    ingName = f.name
                                    ingUnit = f.unit
                                    ingKcalRef = f.kcal.toString()
                                    ingProtRef = formatCleanNumber(f.prot)
                                    ingCarbsRef = formatCleanNumber(f.carbs)
                                    ingFatRef = formatCleanNumber(f.fat)
                                    scanFound = true
                                    scanStatus = "Trouvé ! Vérifie les valeurs (pour 100 ${f.unit})."
                                }
                                is BarcodeLookupResult.NotFound -> {
                                    scanStatus = "Produit inconnu d'Open Food Facts. Saisis-le à la main."
                                }
                                is BarcodeLookupResult.Error -> {
                                    scanStatus = r.message
                                }
                            }
                            scanBusy = false
                        }
                    }
                },
                onError = { msg -> scanStatus = msg },
                onStatus = { msg -> scanStatus = msg.ifBlank { null } }
            )
        }

        val units = listOf("g" to 100.0, "ml" to 100.0, "unité" to 1.0)
        val currentRefAmount = units.firstOrNull { it.first == ingUnit }?.second ?: 100.0
        val currentQueueIndex = (pendingNewIngredientsTotal - pendingNewIngredientsQueue.size + 1).coerceAtLeast(1)

        AlertDialog(
            onDismissRequest = {
                if (isFromQueue) {
                    pendingNewIngredientsQueue = pendingNewIngredientsQueue.drop(1)
                } else {
                    showIngredientModal = false
                    ingredientToEdit = null
                }
            },
            containerColor = AppColors.Surface,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        if (isFromQueue) {
                            Text(
                                text = "IMPORTATION ($currentQueueIndex/$pendingNewIngredientsTotal)",
                                color = AppColors.ProtOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Text(
                            text = when {
                                isFromQueue -> "Valider le nouvel aliment"
                                editingIng != null -> "Modifier l'aliment"
                                else -> "Nouvel aliment"
                            },
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    if (editingIng == null) {
                        // Scan code-barres : petite icône discrète à côté du titre
                        IconButton(
                            onClick = { if (!scanBusy) launchBarcodeScan() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            if (scanBusy) {
                                CircularProgressIndicator(color = AppColors.TextSecondary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scanner un code-barres", tint = AppColors.TextSecondary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    if (editingIng != null) {
                        IconButton(
                            onClick = {
                                onUpdateIngredientsCatalog(ingredientsCatalog.filterNot { it.id == editingIng.id })
                                addedIngredients = addedIngredients.filterNot { it.ingredient.id == editingIng.id }
                                showIngredientModal = false
                                ingredientToEdit = null
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Supprimer", tint = AppColors.DangerRed)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    scanStatus?.let { msg ->
                        Text(
                            text = msg,
                            color = if (scanFound) AppColors.KcalGreen else AppColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    StyledMacroField(
                        label = "Nom",
                        placeholder = "Nom",
                        value = ingName,
                        unit = "",
                        accentColor = AppColors.TextPrimary,
                        isNumeric = false,
                        onValueChange = { ingName = it }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        units.forEach { (u, ref) ->
                            val selected = ingUnit == u
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) AppColors.ProtOrange else AppColors.SurfaceLight)
                                    .clickable { ingUnit = u }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${ref.toInt()}$u",
                                    color = if (selected) Color.Black else AppColors.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StyledMacroField("Kcal", "0", ingKcalRef, "kcal", AppColors.KcalGreen, Modifier.weight(1f)) { ingKcalRef = it.filter { c -> c.isDigit() } }
                        StyledMacroField("Prot", "0", ingProtRef, "g", AppColors.ProtOrange, Modifier.weight(1f), isDecimal = true) { ingProtRef = filterDecimalMacroInput(it) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StyledMacroField("Gluc", "0", ingCarbsRef, "g", AppColors.CarbsBlue, Modifier.weight(1f), isDecimal = true) { ingCarbsRef = filterDecimalMacroInput(it) }
                        StyledMacroField("Lip", "0", ingFatRef, "g", AppColors.FatPurple, Modifier.weight(1f), isDecimal = true) { ingFatRef = filterDecimalMacroInput(it) }
                    }

                    if (isFromQueue && currentPendingImport?.quantityForMeal != null && currentPendingImport.quantityForMeal > 0.0) {
                        Text(
                            text = "Sera aussi ajouté à ce repas : ${formatCleanNumber(currentPendingImport.quantityForMeal)} $ingUnit",
                            color = AppColors.KcalGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (ingName.isNotBlank()) {
                            val savedIng = IngredientRef(
                                id = seedIng?.id ?: UUID.randomUUID().toString(),
                                name = ingName.trim(),
                                unit = ingUnit,
                                referenceAmount = currentRefAmount,
                                kcal = ingKcalRef.toIntOrNull() ?: 0,
                                prot = ingProtRef.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0,
                                carbs = ingCarbsRef.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0,
                                fat = ingFatRef.replace(',', '.').toDoubleOrNull()?.round1Dec() ?: 0.0
                            )
                            if (isFromQueue) {
                                val updatedCat = listOf(savedIng) + ingredientsCatalog.filterNot { it.id == savedIng.id }
                                onUpdateIngredientsCatalog(updatedCat)
                                val mealQty = currentPendingImport?.quantityForMeal
                                if (mealQty != null && mealQty > 0.0) {
                                    addedIngredients = mergeIngredientEntries(
                                        existing = addedIngredients,
                                        incoming = listOf(MealIngredientEntry(ingredient = savedIng, quantity = mealQty))
                                    )
                                }
                                pendingNewIngredientsQueue = pendingNewIngredientsQueue.drop(1)
                            } else if (editingIng != null) {
                                onUpdateIngredientsCatalog(
                                    ingredientsCatalog.map { if (it.id == editingIng.id) savedIng else it }
                                )
                                addedIngredients = addedIngredients.map {
                                    if (it.ingredient.id == editingIng.id) it.copy(ingredient = savedIng) else it
                                }
                                showIngredientModal = false
                                ingredientToEdit = null
                            } else {
                                onUpdateIngredientsCatalog(listOf(savedIng) + ingredientsCatalog)
                                val defaultQty = if (ingUnit == "ml") 200.0 else if (ingUnit == "g") 30.0 else 1.0
                                addedIngredients = mergeIngredientEntries(
                                    existing = addedIngredients,
                                    incoming = listOf(MealIngredientEntry(ingredient = savedIng, quantity = defaultQty))
                                )
                                showIngredientModal = false
                                ingredientToEdit = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen)
                ) {
                    Text(
                        text = when {
                            isFromQueue -> "Valider & Ajouter"
                            editingIng != null -> "Enregistrer"
                            else -> "Ajouter"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (isFromQueue) {
                            pendingNewIngredientsQueue = pendingNewIngredientsQueue.drop(1)
                        } else {
                            showIngredientModal = false
                            ingredientToEdit = null
                        }
                    }
                ) {
                    Text(
                        text = if (isFromQueue) "Ignorer" else "Annuler",
                        color = AppColors.TextSecondary
                    )
                }
            }
        )
    }
}

@Composable
internal fun RemainingChip(value: String, color: Color) {
    Text(
        text = value,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold
    )
}

@Composable
internal fun CockpitMacroStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(text = label, color = color, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        Text(text = value, color = AppColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
internal fun BentoMacroInputCard(
    title: String,
    unit: String,
    value: String,
    accentColor: Color,
    isDecimal: Boolean = false,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(AppColors.Surface)
            .border(
                width = 1.5.dp,
                color = if (value.isNotEmpty()) accentColor else AppColors.Border,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = accentColor, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Text(text = unit, color = AppColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (value.isEmpty()) {
                Text(
                    text = "0",
                    color = AppColors.TextSecondary.copy(alpha = 0.35f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(fontFamily = BloomFontFamily, 
                    color = AppColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
                ),
                singleLine = true,
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun IngredientQuantityRow(
    entry: MealIngredientEntry,
    onQuantityChange: (Double) -> Unit,
    onRemove: () -> Unit
) {
    var qtyText by remember(entry.id) { mutableStateOf(formatCleanNumber(entry.quantity)) }
    LaunchedEffect(entry.quantity) {
        val currentParsed = qtyText.replace(',', '.').toDoubleOrNull()
        if (currentParsed != entry.quantity) {
            qtyText = formatCleanNumber(entry.quantity)
        }
    }

    val step = when (entry.ingredient.unit) {
        "ml" -> 25.0
        "g" -> 5.0
        else -> 1.0
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.ingredient.name,
                color = AppColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "+${entry.calculatedKcal} kcal • ${formatCleanNumber(entry.calculatedProt)}P ${formatCleanNumber(entry.calculatedCarbs)}G ${formatCleanNumber(entry.calculatedFat)}L",
                color = AppColors.ProtOrange,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppColors.SurfaceLight)
                    .clickable {
                        val next = (entry.quantity - step).coerceAtLeast(0.0).round1Dec()
                        qtyText = formatCleanNumber(next)
                        onQuantityChange(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = AppColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Row(
                modifier = Modifier
                    .width(76.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppColors.Background)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(9.dp))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = qtyText,
                    onValueChange = { input ->
                        val filtered = filterDecimalMacroInput(input)
                        qtyText = filtered
                        val parsed = filtered.replace(',', '.').toDoubleOrNull() ?: 0.0
                        onQuantityChange(parsed)
                    },
                    textStyle = TextStyle(fontFamily = BloomFontFamily, 
                        color = AppColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    cursorBrush = SolidColor(AppColors.ProtOrange),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = entry.ingredient.unit,
                    color = AppColors.TextSecondary,
                    fontSize = 10.sp
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(AppColors.SurfaceLight)
                    .clickable {
                        val next = (entry.quantity + step).round1Dec()
                        qtyText = formatCleanNumber(next)
                        onQuantityChange(next)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = AppColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Text(
                text = "✕",
                color = AppColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onRemove() }
                    .padding(6.dp)
            )
        }
    }
}
