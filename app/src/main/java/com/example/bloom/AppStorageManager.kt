package com.example.bloom

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

object AppStorageManager {
    private const val PREFS_NAME = "bloom_app_data_v1"

    private const val KEY_MEALS = "meals"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_NUTRITION_SETTINGS = "nutrition_settings"
    private const val KEY_WEIGHT_HISTORY = "weight_history"
    private const val KEY_INGREDIENTS = "ingredients_catalog"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Lit un tableau JSON élément par élément : un élément abîmé est sauté au lieu de faire perdre
     * toute la liste. Si quelque chose n'a pas pu être lu, le texte d'origine est mis de côté sous
     * "<clé>_illisible" (il part aussi dans les exports) avant que l'appli ne réenregistre la liste.
     */
    private fun <T> parseListKeepingRaw(
        context: Context,
        key: String,
        raw: String,
        parseItem: (JSONObject, Int) -> T?
    ): List<T> {
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            keepUnreadableCopy(context, key, raw)
            return emptyList()
        }
        var skipped = false
        val result = (0 until arr.length()).mapNotNull { i ->
            try {
                parseItem(arr.getJSONObject(i), i)
            } catch (_: Exception) {
                skipped = true
                null
            }
        }
        if (skipped) keepUnreadableCopy(context, key, raw)
        return result
    }

    private fun keepUnreadableCopy(context: Context, key: String, raw: String) {
        prefs(context).edit().putString("${key}_illisible", raw).apply()
    }

    // --- REPAS, FAVORIS & INGRÉDIENTS ---
    fun saveMeals(context: Context, meals: List<Meal>) {
        prefs(context).edit().putString(KEY_MEALS, mealsToJson(meals).toString()).apply()
    }

    fun loadMeals(context: Context): List<Meal> {
        val raw = prefs(context).getString(KEY_MEALS, null) ?: return emptyList()
        return jsonToMeals(context, KEY_MEALS, raw)
    }

    fun saveFavorites(context: Context, favorites: List<Meal>) {
        prefs(context).edit().putString(KEY_FAVORITES, mealsToJson(favorites).toString()).apply()
    }

    fun loadFavorites(context: Context): List<Meal> {
        val raw = prefs(context).getString(KEY_FAVORITES, null) ?: return emptyList()
        return jsonToMeals(context, KEY_FAVORITES, raw)
    }

    fun saveIngredientsCatalog(context: Context, ingredients: List<IngredientRef>) {
        val arr = JSONArray()
        ingredients.forEach { ing ->
            arr.put(JSONObject().apply {
                put("id", ing.id)
                put("name", ing.name)
                put("unit", ing.unit)
                put("referenceAmount", ing.referenceAmount)
                put("kcal", ing.kcal)
                put("prot", ing.prot)
                put("carbs", ing.carbs)
                put("fat", ing.fat)
            })
        }
        prefs(context).edit().putString(KEY_INGREDIENTS, arr.toString()).apply()
    }

    /**
     * La v1.0 démarrait avec des aliments de base. On les retire une seule fois,
     * seulement s'ils n'ont pas été modifiés : les aliments créés par l'utilisateur restent.
     */
    private fun removeUntouchedDefaultIngredientsOnce(context: Context, list: List<IngredientRef>): List<IngredientRef> {
        val flag = "default_ingredients_removed_v1"
        if (prefs(context).getBoolean(flag, false)) return list
        val cleaned = list.filterNot { it in DefaultIngredientsCatalog }
        prefs(context).edit().putBoolean(flag, true).apply()
        return cleaned
    }

    fun loadIngredientsCatalog(context: Context): List<IngredientRef> = removeUntouchedDefaultIngredientsOnce(
        context, loadIngredientsCatalogRaw(context)
    )

    private fun loadIngredientsCatalogRaw(context: Context): List<IngredientRef> {
        val raw =
            prefs(context).getString(KEY_INGREDIENTS, null) ?: return emptyList()
        return parseListKeepingRaw(context, KEY_INGREDIENTS, raw) { o, _ ->
            IngredientRef(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "Ingrédient"),
                unit = o.optString("unit", "g"),
                referenceAmount = o.optDouble("referenceAmount", 100.0),
                kcal = o.optInt("kcal", 0),
                prot = o.optDouble("prot", 0.0),
                carbs = o.optDouble("carbs", 0.0),
                fat = o.optDouble("fat", 0.0)
            )
        }
    }

    private fun mealsToJson(meals: List<Meal>): JSONArray {
        val arr = JSONArray()
        meals.forEach { m ->
            val ingArr = JSONArray()
            m.ingredients.forEach { entry ->
                ingArr.put(JSONObject().apply {
                    put("id", entry.id)
                    put("quantity", entry.quantity)
                    put("ingredient", JSONObject().apply {
                        put("id", entry.ingredient.id)
                        put("name", entry.ingredient.name)
                        put("unit", entry.ingredient.unit)
                        put("referenceAmount", entry.ingredient.referenceAmount)
                        put("kcal", entry.ingredient.kcal)
                        put("prot", entry.ingredient.prot)
                        put("carbs", entry.ingredient.carbs)
                        put("fat", entry.ingredient.fat)
                    })
                })
            }

            arr.put(JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("timeLabel", m.timeLabel)
                put("kcal", m.kcal)
                put("prot", m.prot)
                put("carbs", m.carbs)
                put("fat", m.fat)
                put("dateIso", m.dateIso)
                put("baseKcal", m.baseKcal)
                put("baseProt", m.baseProt)
                put("baseCarbs", m.baseCarbs)
                put("baseFat", m.baseFat)
                put("ingredients", ingArr)
            })
        }
        return arr
    }

    private fun jsonToMeals(context: Context, key: String, raw: String): List<Meal> {
        val todayIso = java.time.LocalDate.now().toString()
        return parseListKeepingRaw(context, key, raw) { o, _ ->
            val kcal = o.optInt("kcal", 0)
            val prot = o.optDouble("prot", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() }
            val carbs =
                o.optDouble("carbs", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() }
            val fat = o.optDouble("fat", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() }

            val ingArr = o.optJSONArray("ingredients")
            val parsedIngredients = if (ingArr != null) {
                (0 until ingArr.length()).mapNotNull { j ->
                    val entryObj = ingArr.getJSONObject(j)
                    val ingObj = entryObj.optJSONObject("ingredient") ?: return@mapNotNull null
                    MealIngredientEntry(
                        id = entryObj.optString("id", UUID.randomUUID().toString()),
                        quantity = entryObj.optDouble("quantity", 100.0),
                        ingredient = IngredientRef(
                            id = ingObj.optString("id", UUID.randomUUID().toString()),
                            name = ingObj.optString("name", "Ingrédient"),
                            unit = ingObj.optString("unit", "g"),
                            referenceAmount = ingObj.optDouble("referenceAmount", 100.0),
                            kcal = ingObj.optInt("kcal", 0),
                            prot = ingObj.optDouble("prot", 0.0),
                            carbs = ingObj.optDouble("carbs", 0.0),
                            fat = ingObj.optDouble("fat", 0.0)
                        )
                    )
                }
            } else emptyList()

            Meal(
                id = o.optLong("id", generateUniqueMealId()),
                name = o.optString("name", ""),
                timeLabel = o.optString("timeLabel", ""),
                kcal = kcal,
                prot = prot,
                carbs = carbs,
                fat = fat,
                dateIso = o.optString("dateIso", todayIso).ifBlank { todayIso },
                baseKcal = o.optInt("baseKcal", if (parsedIngredients.isEmpty()) kcal else 0),
                baseProt = o.optDouble(
                    "baseProt",
                    if (parsedIngredients.isEmpty()) prot else 0.0
                ).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                baseCarbs = o.optDouble(
                    "baseCarbs",
                    if (parsedIngredients.isEmpty()) carbs else 0.0
                ).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                baseFat = o.optDouble("baseFat", if (parsedIngredients.isEmpty()) fat else 0.0)
                    .let { if (it.isNaN()) 0.0 else it.round1Dec() },
                ingredients = parsedIngredients
            )
        }
    }

    // --- HISTORIQUE DE PESÉES ---
    fun saveWeightHistory(context: Context, entries: List<WeightEntry>) {
        val arr = JSONArray()
        entries.sortedBy { it.dateIso }.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("dateIso", w.dateIso)
                put("weightKg", w.weightKg)
            })
        }
        prefs(context).edit().putString(KEY_WEIGHT_HISTORY, arr.toString()).apply()
    }

    fun loadWeightHistory(context: Context): List<WeightEntry> {
        val raw = prefs(context).getString(KEY_WEIGHT_HISTORY, null)
        val parsed = if (raw != null) {
            parseListKeepingRaw(context, KEY_WEIGHT_HISTORY, raw) { o, _ ->
                val w = o.optDouble("weightKg", 0.0)
                val date = o.optString("dateIso", "")
                if (w > 0.0 && date.isNotBlank()) {
                    WeightEntry(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        dateIso = date,
                        weightKg = w.round1Dec()
                    )
                } else null
            }
        } else emptyList()

        if (parsed.isNotEmpty()) return parsed.sortedBy { it.dateIso }

        val nutriSettings = loadNutritionSettings(context)
        return if (nutriSettings.weightKg > 0.0) {
            listOf(
                WeightEntry(
                    dateIso = java.time.LocalDate.now().toString(),
                    weightKg = nutriSettings.weightKg.round1Dec()
                )
            )
        } else emptyList()
    }

    // --- PARAMÈTRES NUTRITION & PROFIL ---
    fun saveNutritionSettings(context: Context, settings: NutritionSettingsState) {
        val obj = JSONObject().apply {
            put("kcal", settings.targets.kcal)
            put("prot", settings.targets.prot)
            put("carbs", settings.targets.carbs)
            put("fat", settings.targets.fat)
            put("themeIndex", settings.themeIndex)
            put("weightKg", settings.weightKg)
            put("heightCm", settings.heightCm)
            put("age", settings.age)
            put("isGenderMale", settings.isGenderMale)
            put("activityLevel", settings.activityLevel)
            put("goalType", settings.goalType)
            put("isOnboarded", settings.isOnboarded)
        }
        prefs(context).edit().putString(KEY_NUTRITION_SETTINGS, obj.toString()).apply()
    }

    fun loadNutritionSettings(context: Context): NutritionSettingsState {
        CustomThemeStorage.loadIntoAvailableThemes(context)
        val raw = prefs(context).getString(KEY_NUTRITION_SETTINGS, null)
            ?: return NutritionSettingsState()
        return try {
            val obj = JSONObject(raw)
            val defaults = DailyTargets()
            val w = obj.optDouble("weightKg", 0.0)
            val h = obj.optInt("heightCm", 0)
            val onboarded = obj.optBoolean("isOnboarded", w > 0.0 && h > 0)

            NutritionSettingsState(
                targets = DailyTargets(
                    kcal = obj.optInt("kcal", defaults.kcal),
                    prot = obj.optInt("prot", defaults.prot),
                    carbs = obj.optInt("carbs", defaults.carbs),
                    fat = obj.optInt("fat", defaults.fat)
                ),
                themeIndex = obj.optInt("themeIndex", 0),
                weightKg = w,
                heightCm = h,
                age = obj.optInt("age", 21),
                isGenderMale = obj.optBoolean("isGenderMale", true),
                activityLevel = obj.optInt("activityLevel", 1),
                goalType = obj.optInt("goalType", -1),
                isOnboarded = onboarded
            )
        } catch (_: Exception) {
            NutritionSettingsState()
        }
    }

    // --- EXPORT / IMPORT SAUVEGARDE COMPLÈTE PC ---
    fun exportFullBackupJson(context: Context): String {
        val appCtx = context.applicationContext
        val mainPrefs = prefs(appCtx)
        val dataObj = JSONObject()
        mainPrefs.all.forEach { (key, value) ->
            if (value is String) {
                dataObj.put(key, value)
            }
        }
        return JSONObject().apply {
            put("app", "Bloom")
            put("version", 1)
            put("exportedAt", Instant.now().toString())
            put("data", dataObj)
        }.toString(2)
    }

    fun importFullBackupJson(context: Context, rawInput: String): Boolean {
        val text = rawInput.trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start == -1 || end <= start) return false

        return try {
            val root = JSONObject(text.substring(start, end + 1))
            val dataObj = root.optJSONObject("data") ?: root
            val knownKeys = setOf(
                KEY_MEALS, KEY_FAVORITES, KEY_NUTRITION_SETTINGS,
                KEY_WEIGHT_HISTORY, KEY_INGREDIENTS,
                "custom_themes_array_v2"
            )
            val editor = prefs(context).edit()
            var importedCount = 0
            val keys = dataObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k in knownKeys) {
                    val v = dataObj.optString(k, "")
                    if (v.isNotEmpty()) {
                        editor.putString(k, v)
                        importedCount++
                    }
                }
            }
            if (importedCount == 0) return false
            editor.commit()

            CustomThemeStorage.loadIntoAvailableThemes(context)
            true
        } catch (_: Exception) {
            false
        }
    }
}