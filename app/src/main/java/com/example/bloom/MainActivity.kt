package com.example.bloom

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NutritionSubScreen { DASHBOARD, ADD_MEAL }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sauvegarde automatique hebdomadaire dans Téléchargements/Bloom Nutrition (3 copies max)
        val appCtx = applicationContext
        Thread { AutoBackupManager.runIfDue(appCtx) }.start()

        enableEdgeToEdge()
        setContent {
            MaterialTheme(typography = BloomTypography) {
                NutritionAppRoot()
            }
        }
    }
}

@Composable
fun NutritionAppRoot() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val tabsOrder = remember { listOf(MainTab.NUTRITION, MainTab.GRAPHE) }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabsOrder.size })
    val selectedTab = tabsOrder[pagerState.currentPage]

    var nutriSubScreen by remember { mutableStateOf(NutritionSubScreen.DASHBOARD) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var showNutritionSettings by remember { mutableStateOf(false) }

    var meals by remember { mutableStateOf(AppStorageManager.loadMeals(context)) }
    var favorites by remember { mutableStateOf(AppStorageManager.loadFavorites(context)) }
    var ingredientsCatalog by remember { mutableStateOf(AppStorageManager.loadIngredientsCatalog(context)) }
    var favoriteToPreload by remember { mutableStateOf<Meal?>(null) }
    var mealToEdit by remember { mutableStateOf<Meal?>(null) }

    var nutritionSettings by remember {
        mutableStateOf(
            AppStorageManager.loadNutritionSettings(context).also { loaded ->
                AppColors.currentPalette = AvailableThemes.getOrElse(loaded.themeIndex) { AvailableThemes.first() }
            }
        )
    }
    var weightHistory by remember { mutableStateOf(AppStorageManager.loadWeightHistory(context)) }

    fun reloadAllDataFromStorage() {
        meals = AppStorageManager.loadMeals(context)
        favorites = AppStorageManager.loadFavorites(context)
        ingredientsCatalog = AppStorageManager.loadIngredientsCatalog(context)
        val reloadedNutri = AppStorageManager.loadNutritionSettings(context)
        AppColors.currentPalette = AvailableThemes.getOrElse(reloadedNutri.themeIndex) { AvailableThemes.first() }
        nutritionSettings = reloadedNutri
        weightHistory = AppStorageManager.loadWeightHistory(context)
    }

    var nutritionDayOffset by remember { mutableIntStateOf(0) }
    val todayDate = LocalDate.now()
    val todayIso = todayDate.toString()

    val activeNutritionDate = remember(todayDate, nutritionDayOffset) {
        todayDate.plusDays(nutritionDayOffset.toLong())
    }
    val activeNutritionDateIso = remember(activeNutritionDate) {
        activeNutritionDate.toString()
    }
    val activeNutritionDateText = remember(activeNutritionDate) {
        activeNutritionDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE))
    }

    fun recordWeightEntry(dateIso: String, weightKg: Double) {
        if (weightKg <= 0.0) return
        val existingIdx = weightHistory.indexOfFirst { it.dateIso == dateIso }
        weightHistory = if (existingIdx != -1) {
            weightHistory.toMutableList().apply {
                set(existingIdx, get(existingIdx).copy(weightKg = weightKg.round1Dec()))
            }
        } else {
            (weightHistory + WeightEntry(dateIso = dateIso, weightKg = weightKg.round1Dec())).sortedBy { it.dateIso }
        }
        if (dateIso >= (weightHistory.maxOfOrNull { it.dateIso } ?: dateIso)) {
            nutritionSettings = nutritionSettings.copy(weightKg = weightKg.round1Dec())
        }
    }

    val isOnSubScreen = selectedTab == MainTab.NUTRITION && nutriSubScreen != NutritionSubScreen.DASHBOARD

    BackHandler(enabled = isOnSubScreen || selectedTab != MainTab.NUTRITION) {
        if (isOnSubScreen) {
            favoriteToPreload = null
            mealToEdit = null
            nutriSubScreen = NutritionSubScreen.DASHBOARD
        } else {
            coroutineScope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    LaunchedEffect(meals) { AppStorageManager.saveMeals(context, meals) }
    LaunchedEffect(favorites) { AppStorageManager.saveFavorites(context, favorites) }
    LaunchedEffect(ingredientsCatalog) { AppStorageManager.saveIngredientsCatalog(context, ingredientsCatalog) }
    LaunchedEffect(nutritionSettings) {
        AppColors.currentPalette = AvailableThemes.getOrElse(nutritionSettings.themeIndex) { AvailableThemes.first() }
        AppStorageManager.saveNutritionSettings(context, nutritionSettings)
    }
    LaunchedEffect(weightHistory) {
        AppStorageManager.saveWeightHistory(context, weightHistory)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().background(AppColors.Background),
        containerColor = AppColors.Background,
        bottomBar = {
            if (!isOnSubScreen) {
                DomeBottomNavigation(
                    selectedTab = selectedTab,
                    continuousPagePosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                    onSelectTab = { tab ->
                        nutriSubScreen = NutritionSubScreen.DASHBOARD
                        val targetIdx = tabsOrder.indexOf(tab).coerceAtLeast(0)
                        coroutineScope.launch { pagerState.animateScrollToPage(targetIdx) }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isOnSubScreen,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                when (tabsOrder[pageIndex]) {
                    MainTab.NUTRITION -> {
                        val activeDayMeals = remember(meals, activeNutritionDateIso) {
                            meals.filter { it.dateIso == activeNutritionDateIso }
                        }
                        val currentHour = LocalTime.now().hour
                        val canGoYesterday = currentHour in 0 until 10
                        val canGoTomorrow = currentHour >= 20

                        AnimatedContent(
                            targetState = nutriSubScreen,
                            transitionSpec = {
                                if (targetState != NutritionSubScreen.DASHBOARD) {
                                    (slideInHorizontally { it / 2 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                                } else {
                                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 2 } + fadeOut())
                                }
                            },
                            label = "nutriNav"
                        ) { subScreen ->
                            when (subScreen) {
                                NutritionSubScreen.DASHBOARD -> {
                                    NutritionDashboard(
                                        meals = activeDayMeals,
                                        targets = nutritionSettings.targets,
                                        dateText = activeNutritionDateText,
                                        dayOffset = nutritionDayOffset,
                                        canSwitchToYesterday = canGoYesterday,
                                        canSwitchToTomorrow = canGoTomorrow,
                                        onChangeDayOffset = { newOffset -> nutritionDayOffset = newOffset },
                                        favorites = favorites,
                                        onAddMealClick = {
                                            favoriteToPreload = null
                                            mealToEdit = null
                                            nutriSubScreen = NutritionSubScreen.ADD_MEAL
                                        },
                                        onOpenSettingsClick = { showNutritionSettings = true },
                                        onQuickAddFavorite = { favMeal: Meal ->
                                            meals = listOf(
                                                favMeal.copy(
                                                    id = generateUniqueMealId(),
                                                    dateIso = activeNutritionDateIso,
                                                    timeLabel = favMeal.timeLabel.ifBlank { "Rapide" }
                                                )
                                            ) + meals
                                        },
                                        onEditFavorite = { favMeal: Meal ->
                                            mealToEdit = null
                                            favoriteToPreload = favMeal
                                            nutriSubScreen = NutritionSubScreen.ADD_MEAL
                                        },
                                        onEditLoggedMeal = { loggedMeal: Meal ->
                                            favoriteToPreload = null
                                            mealToEdit = loggedMeal
                                            nutriSubScreen = NutritionSubScreen.ADD_MEAL
                                        },
                                        onDeleteMeal = { mealToRemove: Meal ->
                                            meals = meals.filterNot { it.id == mealToRemove.id }
                                        }
                                    )
                                }
                                NutritionSubScreen.ADD_MEAL -> {
                                    val editingLogged = mealToEdit != null
                                    AddMealSheetScreen(
                                        favorites = favorites,
                                        todayMeals = activeDayMeals,
                                        targets = nutritionSettings.targets,
                                        initialFavorite = mealToEdit ?: favoriteToPreload,
                                        isEditingLoggedMeal = editingLogged,
                                        ingredientsCatalog = ingredientsCatalog,
                                        onUpdateIngredientsCatalog = { updatedCatalog ->
                                            ingredientsCatalog = updatedCatalog
                                            // Les jours passés gardent leurs valeurs : seuls aujourd'hui et la suite suivent l'ingrédient modifié.
                                            val todayIsoNow = LocalDate.now().toString()
                                            meals = meals.map { if (it.dateIso >= todayIsoNow) it.syncWithCatalog(updatedCatalog) else it }
                                            favorites = favorites.map { it.syncWithCatalog(updatedCatalog) }
                                        },
                                        onAddMealToDay = { newMeal: Meal, addToFav: Boolean ->
                                            if (editingLogged && mealToEdit != null) {
                                                meals = meals.map {
                                                    if (it.id == mealToEdit!!.id) newMeal.copy(id = mealToEdit!!.id, dateIso = mealToEdit!!.dateIso)
                                                    else it
                                                }
                                            } else {
                                                meals = listOf(newMeal.copy(id = generateUniqueMealId(), dateIso = activeNutritionDateIso)) + meals
                                            }
                                            if (addToFav) {
                                                favorites = favorites + newMeal.copy(id = generateUniqueMealId())
                                            }
                                            favoriteToPreload = null
                                            mealToEdit = null
                                            nutriSubScreen = NutritionSubScreen.DASHBOARD
                                        },
                                        onSaveOnlyAsFavorite = { favMeal: Meal ->
                                            favorites = favorites + favMeal.copy(id = generateUniqueMealId())
                                        },
                                        onUpdateExistingFavorite = { updatedFav: Meal ->
                                            favorites = favorites.map { if (it.id == updatedFav.id) updatedFav else it }
                                        },
                                        onDeleteFavorite = { favToRemove: Meal ->
                                            if (editingLogged) {
                                                meals = meals.filterNot { it.id == favToRemove.id }
                                            } else {
                                                favorites = favorites.filterNot { it.id == favToRemove.id }
                                            }
                                        },
                                        onCancel = {
                                            favoriteToPreload = null
                                            mealToEdit = null
                                            nutriSubScreen = NutritionSubScreen.DASHBOARD
                                        }
                                    )
                                }
                            }
                        }
                    }

                    MainTab.GRAPHE -> {
                        GraphsAndStatsScreen(
                            meals = meals,
                            nutritionSettings = nutritionSettings,
                            weightHistory = weightHistory,
                            onLogWeight = { dateIso, wKg -> recordWeightEntry(dateIso, wKg) },
                            onDeleteWeightEntry = { idToDelete ->
                                val updated = weightHistory.filterNot { it.id == idToDelete }
                                weightHistory = updated
                                updated.lastOrNull()?.let { last ->
                                    nutritionSettings = nutritionSettings.copy(weightKg = last.weightKg)
                                }
                            },
                            onDeleteMeal = { mealToRemove ->
                                meals = meals.filterNot { it.id == mealToRemove.id }
                            },
                            onOpenSettings = { showSettingsScreen = true }
                        )
                    }
                }
            }
        }
    }

    if (showNutritionSettings) {
        NutritionSettingsDialog(
            currentSettings = nutritionSettings,
            onSaveSettings = { updated -> nutritionSettings = updated },
            onDismiss = { showNutritionSettings = false }
        )
    }

    if (showSettingsScreen) {
        AppGlobalSettingsDialog(
            currentThemeIndex = nutritionSettings.themeIndex,
            onSelectTheme = { newThemeIdx ->
                AppColors.currentPalette = AvailableThemes.getOrElse(newThemeIdx) { AvailableThemes.first() }
                nutritionSettings = nutritionSettings.copy(themeIndex = newThemeIdx)
            },
            onReloadAllFromStorage = { reloadAllDataFromStorage() },
            onDismiss = { showSettingsScreen = false }
        )
    }
}
