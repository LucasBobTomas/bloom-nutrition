package com.example.bloom

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

fun Double.round1Dec(): Double = (this * 10.0).roundToInt() / 10.0

fun formatCleanNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}

private val uniqueMealIdGenerator = AtomicLong(System.currentTimeMillis())

fun generateUniqueMealId(): Long {
    while (true) {
        val current = uniqueMealIdGenerator.get()
        val next = maxOf(System.currentTimeMillis(), current + 1L)
        if (uniqueMealIdGenerator.compareAndSet(current, next)) {
            return next
        }
    }
}

// --- SYSTÈME DE THÈMES DYNAMIQUES & STYLES PERSONNALISÉS MULTIPLES ---
data class ThemePalette(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val background: Color,
    val surface: Color,
    val surfaceLight: Color,
    val border: Color,
    val domeBg: Color,
    val kcalColor: Color,
    val protColor: Color,
    val carbsColor: Color,
    val fatColor: Color,
    val workoutColor: Color = Color(0xFF1A8CFF),
    val muscleColor: Color = Color(0xFF1A8CFF),
    val isCustom: Boolean = false
)

val BasePresetThemes = listOf(
    // Les 3 premiers reprennent l'esprit d'Arctic Titanium (fonds sombres sobres, couleurs douces).
    // L'ordre compte : le thème choisi est enregistré par sa position, Arctic doit rester 4e.
    ThemePalette(
        id = "preset_graphite",
        name = "Carbon Graphite",
        background = Color(0xFF151515),
        surface = Color(0xFF1F1F1F),
        surfaceLight = Color(0xFF2A2A2A),
        border = Color(0xFF3A3A3A),
        domeBg = Color(0xFF1A1A1A),
        kcalColor = Color(0xFFA3E635),
        protColor = Color(0xFFFB923C),
        carbsColor = Color(0xFF60A5FA),
        fatColor = Color(0xFFC084FC),
        workoutColor = Color(0xFF60A5FA),
        muscleColor = Color(0xFFFB923C),
        isCustom = false
    ),
    ThemePalette(
        id = "preset_nordic_night",
        name = "Nordic Midnight",
        background = Color(0xFF0F1420),
        surface = Color(0xFF18202F),
        surfaceLight = Color(0xFF222C3E),
        border = Color(0xFF334058),
        domeBg = Color(0xFF131A27),
        kcalColor = Color(0xFF818CF8),
        protColor = Color(0xFF2DD4BF),
        carbsColor = Color(0xFFFACC15),
        fatColor = Color(0xFFFB7185),
        workoutColor = Color(0xFF818CF8),
        muscleColor = Color(0xFF2DD4BF),
        isCustom = false
    ),
    ThemePalette(
        id = "preset_sand",
        name = "Desert Sand",
        background = Color(0xFF1A1714),
        surface = Color(0xFF24201C),
        surfaceLight = Color(0xFF2F2A25),
        border = Color(0xFF453D35),
        domeBg = Color(0xFF1F1B18),
        kcalColor = Color(0xFFF59E0B),
        protColor = Color(0xFF4ADE80),
        carbsColor = Color(0xFF38BDF8),
        fatColor = Color(0xFFF472B6),
        workoutColor = Color(0xFFF59E0B),
        muscleColor = Color(0xFF4ADE80),
        isCustom = false
    ),
    ThemePalette(
        id = "preset_arctic",
        name = "Arctic Titanium",
        background = Color(0xFF14181D),
        surface = Color(0xFF1E242B),
        surfaceLight = Color(0xFF28303A),
        border = Color(0xFF394452),
        domeBg = Color(0xFF181D24),
        kcalColor = Color(0xFF38BDF8),
        protColor = Color(0xFF34D399),
        carbsColor = Color(0xFFFBBF24),
        fatColor = Color(0xFFF472B6),
        workoutColor = Color(0xFF38BDF8),
        muscleColor = Color(0xFF34D399),
        isCustom = false
    )
)

/**
 * Thèmes ajoutés ensuite. Ils sont rangés APRÈS les thèmes perso dans AvailableThemes :
 * ainsi la position déjà enregistrée d'un thème prédéfini ou perso ne bouge pas.
 * Pour en ajouter d'autres, les mettre à la fin de cette liste.
 */
val ExtraPresetThemes = listOf(
    ThemePalette(
        id = "preset_midnight_sapphire",
        name = "Midnight Sapphire",
        background = Color(0xFF0B1020),
        surface = Color(0xFF141B30),
        surfaceLight = Color(0xFF1E2742),
        border = Color(0xFF2E3A5C),
        domeBg = Color(0xFF10162A),
        kcalColor = Color(0xFF60A5FA),
        protColor = Color(0xFFF472B6),
        carbsColor = Color(0xFFFCD34D),
        fatColor = Color(0xFFA78BFA),
        workoutColor = Color(0xFF60A5FA),
        muscleColor = Color(0xFFF472B6)
    ),
    ThemePalette(
        id = "preset_volcanic_ember",
        name = "Volcanic Ember",
        background = Color(0xFF1A0F0D),
        surface = Color(0xFF261714),
        surfaceLight = Color(0xFF33201C),
        border = Color(0xFF4A2E28),
        domeBg = Color(0xFF20130F),
        kcalColor = Color(0xFFF97316),
        protColor = Color(0xFFFACC15),
        carbsColor = Color(0xFF38BDF8),
        fatColor = Color(0xFFFB7185),
        workoutColor = Color(0xFFF97316),
        muscleColor = Color(0xFFFACC15)
    ),
    ThemePalette(
        id = "preset_forest_moss",
        name = "Forest Moss",
        background = Color(0xFF0E1511),
        surface = Color(0xFF16201A),
        surfaceLight = Color(0xFF202D25),
        border = Color(0xFF314337),
        domeBg = Color(0xFF121B15),
        kcalColor = Color(0xFF4ADE80),
        protColor = Color(0xFFFB923C),
        carbsColor = Color(0xFF7DD3FC),
        fatColor = Color(0xFFE879F9),
        workoutColor = Color(0xFF4ADE80),
        muscleColor = Color(0xFFFB923C)
    ),
    ThemePalette(
        id = "preset_royal_amethyst",
        name = "Royal Amethyst",
        background = Color(0xFF140F1F),
        surface = Color(0xFF1E172E),
        surfaceLight = Color(0xFF29203D),
        border = Color(0xFF3D3058),
        domeBg = Color(0xFF191327),
        kcalColor = Color(0xFFC084FC),
        protColor = Color(0xFF34D399),
        carbsColor = Color(0xFFFBBF24),
        fatColor = Color(0xFFF472B6),
        workoutColor = Color(0xFFC084FC),
        muscleColor = Color(0xFF34D399)
    ),
    ThemePalette(
        id = "preset_neon_tokyo",
        name = "Neon Tokyo",
        background = Color(0xFF0A0A12),
        surface = Color(0xFF13131F),
        surfaceLight = Color(0xFF1C1C2D),
        border = Color(0xFF2D2D47),
        domeBg = Color(0xFF0F0F19),
        kcalColor = Color(0xFF22D3EE),
        protColor = Color(0xFFF472B6),
        carbsColor = Color(0xFFA3E635),
        fatColor = Color(0xFFC084FC),
        workoutColor = Color(0xFF22D3EE),
        muscleColor = Color(0xFFF472B6)
    ),
    ThemePalette(
        id = "preset_deep_ocean",
        name = "Deep Ocean",
        background = Color(0xFF06161C),
        surface = Color(0xFF0D2129),
        surfaceLight = Color(0xFF152D37),
        border = Color(0xFF23434F),
        domeBg = Color(0xFF0A1C23),
        kcalColor = Color(0xFF2DD4BF),
        protColor = Color(0xFFFB923C),
        carbsColor = Color(0xFFFDE047),
        fatColor = Color(0xFF818CF8),
        workoutColor = Color(0xFF2DD4BF),
        muscleColor = Color(0xFFFB923C)
    ),
    ThemePalette(
        id = "preset_rose_gold",
        name = "Rose Gold",
        background = Color(0xFF1A1315),
        surface = Color(0xFF251B1E),
        surfaceLight = Color(0xFF312428),
        border = Color(0xFF47363B),
        domeBg = Color(0xFF1F1719),
        kcalColor = Color(0xFFFDA4AF),
        protColor = Color(0xFFFCD34D),
        carbsColor = Color(0xFF93C5FD),
        fatColor = Color(0xFFC4B5FD),
        workoutColor = Color(0xFFFDA4AF),
        muscleColor = Color(0xFFFCD34D)
    ),
    ThemePalette(
        id = "preset_blood_moon",
        name = "Blood Moon",
        background = Color(0xFF160B0D),
        surface = Color(0xFF221114),
        surfaceLight = Color(0xFF2E181C),
        border = Color(0xFF47262B),
        domeBg = Color(0xFF1C0E11),
        kcalColor = Color(0xFFF87171),
        protColor = Color(0xFFFBBF24),
        carbsColor = Color(0xFF60A5FA),
        fatColor = Color(0xFFE879F9),
        workoutColor = Color(0xFFF87171),
        muscleColor = Color(0xFFFBBF24)
    ),
    ThemePalette(
        id = "preset_matcha_latte",
        name = "Matcha Latte",
        background = Color(0xFF131712),
        surface = Color(0xFF1D221B),
        surfaceLight = Color(0xFF272E25),
        border = Color(0xFF3A4436),
        domeBg = Color(0xFF181D17),
        kcalColor = Color(0xFF86EFAC),
        protColor = Color(0xFFFDBA74),
        carbsColor = Color(0xFF93C5FD),
        fatColor = Color(0xFFF9A8D4),
        workoutColor = Color(0xFF86EFAC),
        muscleColor = Color(0xFFFDBA74)
    ),
    ThemePalette(
        id = "preset_golden_hour",
        name = "Golden Hour",
        background = Color(0xFF1A150C),
        surface = Color(0xFF251E12),
        surfaceLight = Color(0xFF31281A),
        border = Color(0xFF4A3D28),
        domeBg = Color(0xFF1F190F),
        kcalColor = Color(0xFFFBBF24),
        protColor = Color(0xFFFB7185),
        carbsColor = Color(0xFF22D3EE),
        fatColor = Color(0xFFA78BFA),
        workoutColor = Color(0xFFFBBF24),
        muscleColor = Color(0xFFFB7185)
    ),
    ThemePalette(
        id = "preset_onyx_oled",
        name = "Onyx OLED",
        background = Color(0xFF000000),
        surface = Color(0xFF0D0D0D),
        surfaceLight = Color(0xFF1A1A1A),
        border = Color(0xFF2B2B2B),
        domeBg = Color(0xFF060606),
        kcalColor = Color(0xFF22C55E),
        protColor = Color(0xFFF97316),
        carbsColor = Color(0xFF3B82F6),
        fatColor = Color(0xFFA855F7),
        workoutColor = Color(0xFF3B82F6),
        muscleColor = Color(0xFF22C55E)
    ),
    ThemePalette(
        id = "preset_nordic_aurora",
        name = "Nordic Aurora",
        background = Color(0xFF0D1517),
        surface = Color(0xFF152024),
        surfaceLight = Color(0xFF1E2B30),
        border = Color(0xFF2F4248),
        domeBg = Color(0xFF111B1E),
        kcalColor = Color(0xFF5EEAD4),
        protColor = Color(0xFFC4B5FD),
        carbsColor = Color(0xFF86EFAC),
        fatColor = Color(0xFFF9A8D4),
        workoutColor = Color(0xFF5EEAD4),
        muscleColor = Color(0xFFC4B5FD)
    ),
    ThemePalette(
        id = "preset_mocha_espresso",
        name = "Mocha Espresso",
        background = Color(0xFF17120F),
        surface = Color(0xFF221B17),
        surfaceLight = Color(0xFF2D241F),
        border = Color(0xFF45382F),
        domeBg = Color(0xFF1C1613),
        kcalColor = Color(0xFFD4A373),
        protColor = Color(0xFF6EE7B7),
        carbsColor = Color(0xFF93C5FD),
        fatColor = Color(0xFFF0ABFC),
        workoutColor = Color(0xFFD4A373),
        muscleColor = Color(0xFF6EE7B7)
    ),
    ThemePalette(
        id = "preset_synthwave",
        name = "Synthwave 84",
        background = Color(0xFF150B22),
        surface = Color(0xFF201233),
        surfaceLight = Color(0xFF2B1942),
        border = Color(0xFF44295F),
        domeBg = Color(0xFF1A0E2A),
        kcalColor = Color(0xFFFF71CE),
        protColor = Color(0xFF01CDFE),
        carbsColor = Color(0xFFFFFB96),
        fatColor = Color(0xFFB967FF),
        workoutColor = Color(0xFF01CDFE),
        muscleColor = Color(0xFFFF71CE)
    ),
    ThemePalette(
        id = "preset_glacier_mint",
        name = "Glacier Mint",
        background = Color(0xFF101719),
        surface = Color(0xFF182124),
        surfaceLight = Color(0xFF222D31),
        border = Color(0xFF344449),
        domeBg = Color(0xFF141C1F),
        kcalColor = Color(0xFF67E8F9),
        protColor = Color(0xFFA7F3D0),
        carbsColor = Color(0xFFFDE68A),
        fatColor = Color(0xFFFBCFE8),
        workoutColor = Color(0xFF67E8F9),
        muscleColor = Color(0xFFA7F3D0)
    ),
    ThemePalette(
        id = "preset_rosso_corsa",
        name = "Rosso Corsa",
        background = Color(0xFF111111),
        surface = Color(0xFF1B1B1B),
        surfaceLight = Color(0xFF252525),
        border = Color(0xFF363636),
        domeBg = Color(0xFF161616),
        kcalColor = Color(0xFFF43F5E),
        protColor = Color(0xFFFACC15),
        carbsColor = Color(0xFF38BDF8),
        fatColor = Color(0xFFA78BFA),
        workoutColor = Color(0xFFF43F5E),
        muscleColor = Color(0xFFFACC15)
    )
)

val AvailableThemes = mutableStateListOf<ThemePalette>().apply {
    addAll(BasePresetThemes)
    addAll(ExtraPresetThemes)
}

object CustomThemeStorage {
    private const val PREFS_NAME = "bloom_app_data_v1"
    private const val KEY_CUSTOM_THEMES_ARRAY = "custom_themes_array_v2"

    fun loadIntoAvailableThemes(context: Context) {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_THEMES_ARRAY, null)

        val customList = mutableListOf<ThemePalette>()
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val bg = Color(o.optInt("background", 0xFF101014.toInt()))
                    val surf = Color(o.optInt("surface", 0xFF1A1A22.toInt()))
                    val defaultSurfLight = Color(
                        red = (surf.red + 0.05f).coerceIn(0f, 1f),
                        green = (surf.green + 0.05f).coerceIn(0f, 1f),
                        blue = (surf.blue + 0.06f).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                    val defaultBorder = Color(
                        red = (surf.red + 0.11f).coerceIn(0f, 1f),
                        green = (surf.green + 0.11f).coerceIn(0f, 1f),
                        blue = (surf.blue + 0.13f).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                    val surfLight = if (o.has("surfaceLight")) Color(o.optInt("surfaceLight")) else defaultSurfLight
                    val brd = if (o.has("border")) Color(o.optInt("border")) else defaultBorder
                    val dome = Color(
                        red = ((bg.red + surf.red) / 2f).coerceIn(0f, 1f),
                        green = ((bg.green + surf.green) / 2f).coerceIn(0f, 1f),
                        blue = ((bg.blue + surf.blue) / 2f).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                    customList.add(
                        ThemePalette(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            name = o.optString("name", "Mon Style"),
                            background = bg,
                            surface = surf,
                            surfaceLight = surfLight,
                            border = brd,
                            domeBg = dome,
                            kcalColor = Color(o.optInt("kcalColor", 0xFF10B981.toInt())),
                            protColor = Color(o.optInt("protColor", 0xFFF97316.toInt())),
                            carbsColor = Color(o.optInt("carbsColor", 0xFF38BDF8.toInt())),
                            fatColor = Color(o.optInt("fatColor", 0xFFA855F7.toInt())),
                            workoutColor = Color(o.optInt("workoutColor", 0xFF1A8CFF.toInt())),
                            muscleColor = Color(o.optInt("muscleColor", 0xFF1A8CFF.toInt())),
                            isCustom = true
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }

        AvailableThemes.clear()
        AvailableThemes.addAll(BasePresetThemes)
        AvailableThemes.addAll(customList)
        AvailableThemes.addAll(ExtraPresetThemes)
    }

    private fun persistCustomThemes(context: Context) {
        val customs = AvailableThemes.filter { it.isCustom }
        val arr = JSONArray()
        customs.forEach { palette ->
            arr.put(JSONObject().apply {
                put("id", palette.id)
                put("name", palette.name)
                put("background", palette.background.toArgb())
                put("surface", palette.surface.toArgb())
                put("surfaceLight", palette.surfaceLight.toArgb())
                put("border", palette.border.toArgb())
                put("kcalColor", palette.kcalColor.toArgb())
                put("protColor", palette.protColor.toArgb())
                put("carbsColor", palette.carbsColor.toArgb())
                put("fatColor", palette.fatColor.toArgb())
                put("workoutColor", palette.workoutColor.toArgb())
                put("muscleColor", palette.muscleColor.toArgb())
            })
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_THEMES_ARRAY, arr.toString())
            .apply()
    }

    fun createNewCustomTheme(context: Context, base: ThemePalette): Int {
        val customCount = AvailableThemes.count { it.isCustom } + 1
        val newTheme = base.copy(
            id = "custom_${UUID.randomUUID()}",
            name = "Style Perso $customCount",
            isCustom = true
        )
        // Rangé juste après les autres thèmes perso, avant ExtraPresetThemes
        val newIdx = BasePresetThemes.size + AvailableThemes.count { it.isCustom }
        AvailableThemes.add(newIdx, newTheme)
        persistCustomThemes(context)
        AppColors.currentPalette = newTheme
        return newIdx
    }

    fun updateThemeAt(context: Context, index: Int, updated: ThemePalette) {
        if (index !in AvailableThemes.indices) return
        val dome = Color(
            red = ((updated.background.red + updated.surface.red) / 2f).coerceIn(0f, 1f),
            green = ((updated.background.green + updated.surface.green) / 2f).coerceIn(0f, 1f),
            blue = ((updated.background.blue + updated.surface.blue) / 2f).coerceIn(0f, 1f),
            alpha = 1f
        )
        val finalTheme = updated.copy(domeBg = dome)
        AvailableThemes[index] = finalTheme
        if (AppColors.currentPalette.id == finalTheme.id) {
            AppColors.currentPalette = finalTheme
        }
        persistCustomThemes(context)
    }

    fun deleteCustomThemeAt(context: Context, index: Int): Int {
        if (index !in AvailableThemes.indices || !AvailableThemes[index].isCustom) return 0
        val currentId = AppColors.currentPalette.id
        val deletedId = AvailableThemes[index].id
        AvailableThemes.removeAt(index)
        persistCustomThemes(context)
        // On supprimait un autre thème que celui affiché : on garde celui affiché (sa position a pu bouger).
        if (currentId != deletedId) {
            val keptIdx = AvailableThemes.indexOfFirst { it.id == currentId }
            if (keptIdx >= 0) return keptIdx
        }
        val fallbackIdx = (index - 1).coerceIn(0, AvailableThemes.lastIndex)
        AppColors.currentPalette = AvailableThemes[fallbackIdx]
        return fallbackIdx
    }
}

object AppColors {
    var currentPalette by mutableStateOf(AvailableThemes.first())

    val Background get() = currentPalette.background
    val Surface get() = currentPalette.surface
    val SurfaceLight get() = currentPalette.surfaceLight
    val Border get() = currentPalette.border
    val DomeBg get() = currentPalette.domeBg

    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)

    val KcalGreen get() = currentPalette.kcalColor
    val ProtOrange get() = currentPalette.protColor
    val CarbsBlue get() = currentPalette.carbsColor
    val FatPurple get() = currentPalette.fatColor
    val WorkoutBlue get() = currentPalette.workoutColor
    val MuscleColor get() = currentPalette.muscleColor
    val DangerRed = Color(0xFFEF4444)
}

// --- INGRÉDIENTS & COMPOSITIONS ---
data class IngredientRef(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val unit: String = "g",
    val referenceAmount: Double = 100.0,
    val kcal: Int,
    val prot: Double,
    val carbs: Double,
    val fat: Double
)

data class MealIngredientEntry(
    val id: String = UUID.randomUUID().toString(),
    val ingredient: IngredientRef,
    val quantity: Double
) {
    private val ratio: Double
        get() = if (ingredient.referenceAmount > 0.0) quantity / ingredient.referenceAmount else 0.0

    val calculatedKcal: Int get() = (ingredient.kcal * ratio).roundToInt()
    val calculatedProt: Double get() = (ingredient.prot * ratio).round1Dec()
    val calculatedCarbs: Double get() = (ingredient.carbs * ratio).round1Dec()
    val calculatedFat: Double get() = (ingredient.fat * ratio).round1Dec()
}

val DefaultIngredientsCatalog = listOf(
    IngredientRef(
        id = "ing_milk_semi",
        name = "Lait demi-écrémé",
        unit = "ml",
        referenceAmount = 100.0,
        kcal = 46,
        prot = 3.2,
        carbs = 4.8,
        fat = 1.5
    ),
    IngredientRef(
        id = "ing_whey",
        name = "Whey Isolat",
        unit = "g",
        referenceAmount = 100.0,
        kcal = 372,
        prot = 82.0,
        carbs = 4.0,
        fat = 3.0
    ),
    IngredientRef(
        id = "ing_oats",
        name = "Flocons d'avoine",
        unit = "g",
        referenceAmount = 100.0,
        kcal = 365,
        prot = 13.0,
        carbs = 60.0,
        fat = 7.0
    ),
    IngredientRef(
        id = "ing_fb0",
        name = "Fromage blanc 0%",
        unit = "g",
        referenceAmount = 100.0,
        kcal = 48,
        prot = 8.0,
        carbs = 4.0,
        fat = 0.1
    ),
    IngredientRef(
        id = "ing_egg",
        name = "Œuf entier",
        unit = "unité",
        referenceAmount = 1.0,
        kcal = 75,
        prot = 6.5,
        carbs = 0.5,
        fat = 5.2
    ),
    IngredientRef(
        id = "ing_banana",
        name = "Banane",
        unit = "g",
        referenceAmount = 100.0,
        kcal = 89,
        prot = 1.1,
        carbs = 22.8,
        fat = 0.3
    )
)

// --- MODÈLES DE DONNÉES REPAS ---
data class Meal(
    val id: Long = generateUniqueMealId(),
    val name: String,
    val timeLabel: String,
    val kcal: Int,
    val prot: Double,
    val carbs: Double,
    val fat: Double,
    val dateIso: String = LocalDate.now().toString(),
    val baseKcal: Int = kcal,
    val baseProt: Double = prot,
    val baseCarbs: Double = carbs,
    val baseFat: Double = fat,
    val ingredients: List<MealIngredientEntry> = emptyList()
)

fun Meal.syncWithCatalog(catalog: List<IngredientRef>): Meal {
    if (ingredients.isEmpty()) return this
    val catalogMap = catalog.associateBy { it.id }
    var changed = false
    val syncedIngredients = ingredients.map { entry ->
        val latestRef = catalogMap[entry.ingredient.id]
        if (latestRef != null && latestRef != entry.ingredient) {
            changed = true
            entry.copy(ingredient = latestRef)
        } else {
            entry
        }
    }
    if (!changed) return this
    return copy(
        kcal = baseKcal + syncedIngredients.sumOf { it.calculatedKcal },
        prot = (baseProt + syncedIngredients.sumOf { it.calculatedProt }).round1Dec(),
        carbs = (baseCarbs + syncedIngredients.sumOf { it.calculatedCarbs }).round1Dec(),
        fat = (baseFat + syncedIngredients.sumOf { it.calculatedFat }).round1Dec(),
        ingredients = syncedIngredients
    )
}

data class DailyTargets(
    // 0 = pas d'objectif : au premier lancement tout est vide et les barres ne bougent pas.
    val kcal: Int = 0,
    val prot: Int = 0,
    val carbs: Int = 0,
    val fat: Int = 0
) {
    val isEmpty: Boolean get() = kcal <= 0 && prot <= 0 && carbs <= 0 && fat <= 0
}

data class WeightEntry(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String = LocalDate.now().toString(),
    val weightKg: Double
)

data class NutritionSettingsState(
    val targets: DailyTargets = DailyTargets(),
    val themeIndex: Int = 0,
    val weightKg: Double = 0.0,
    val heightCm: Int = 0,
    val age: Int = 21,
    val isGenderMale: Boolean = true,
    val activityLevel: Int = 1,
    val goalType: Int = -1,
    val isOnboarded: Boolean = false
)

fun calculateRecommendedTargets(
    isMale: Boolean,
    age: Int,
    heightCm: Int,
    weightKg: Double,
    activityLevel: Int,
    goalType: Int
): DailyTargets {
    val safeWeight = if (weightKg > 25.0) weightKg else 65.0
    val safeHeight = if (heightCm > 100) heightCm else 174
    val safeAge = if (age in 12..100) age else 21

    val bmr = 10.0 * safeWeight + 6.25 * safeHeight - 5.0 * safeAge + if (isMale) 5.0 else -161.0
    val activityMult = when (activityLevel) {
        0 -> 1.35
        1 -> 1.52
        else -> 1.68
    }
    val tdee = bmr * activityMult

    val targetKcal = when (goalType) {
        -1 -> (tdee * 0.80).roundToInt()
        1 -> (tdee * 1.10).roundToInt()
        else -> tdee.roundToInt()
    }.coerceAtLeast(1200)

    val protPerKg = when (goalType) {
        -1 -> 2.1
        1 -> 1.9
        else -> 1.8
    }
    val targetProt = (safeWeight * protPerKg).roundToInt()
    val targetFat = (safeWeight * 0.95).roundToInt().coerceAtLeast(40)
    val remainingKcal = (targetKcal - (targetProt * 4) - (targetFat * 9)).coerceAtLeast(200)
    val targetCarbs = (remainingKcal / 4.0).roundToInt()

    return DailyTargets(
        kcal = targetKcal,
        prot = targetProt,
        carbs = targetCarbs,
        fat = targetFat
    )
}

enum class MainTab { NUTRITION, GRAPHE }
enum class FocusedMetric { KCAL, PROT, CARBS, FAT }