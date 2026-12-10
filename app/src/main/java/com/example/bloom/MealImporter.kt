package com.example.bloom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// =========================================================================
// 1. MODÈLES D'IMPORTATION DE REPAS & FILE D'ATTENTE D'ALIMENTS
// =========================================================================

data class PendingIngredientImport(
    val ingredient: IngredientRef,
    val quantityForMeal: Double? = null
)

data class ParsedMealImport(
    val name: String,
    val moment: String,
    val baseKcal: Int,
    val baseProt: Double,
    val baseCarbs: Double,
    val baseFat: Double,
    val saveAsFavorite: Boolean,
    val favOnlyMode: Boolean,
    val existingIngredients: List<MealIngredientEntry>,
    val pendingNewIngredients: List<PendingIngredientImport>
) {
    private val pendingEntriesPreview: List<MealIngredientEntry>
        get() = pendingNewIngredients.mapNotNull { pending ->
            pending.quantityForMeal?.takeIf { it > 0.0 }?.let { qty ->
                MealIngredientEntry(ingredient = pending.ingredient, quantity = qty)
            }
        }

    val allPreviewIngredients: List<MealIngredientEntry>
        get() = existingIngredients + pendingEntriesPreview

    val totalKcal: Int get() = baseKcal + allPreviewIngredients.sumOf { it.calculatedKcal }
    val totalProt: Double get() = (baseProt + allPreviewIngredients.sumOf { it.calculatedProt }).round1Dec()
    val totalCarbs: Double get() = (baseCarbs + allPreviewIngredients.sumOf { it.calculatedCarbs }).round1Dec()
    val totalFat: Double get() = (baseFat + allPreviewIngredients.sumOf { it.calculatedFat }).round1Dec()
}

fun serializeMealToJson(
    name: String,
    moment: String,
    baseKcal: Int,
    baseProt: Double,
    baseCarbs: Double,
    baseFat: Double,
    saveAsFavorite: Boolean,
    favOnlyMode: Boolean,
    ingredients: List<MealIngredientEntry>
): String {
    return JSONObject().apply {
        put("name", name.ifBlank { moment })
        put("moment", moment)
        put("favorite", saveAsFavorite)
        if (favOnlyMode) put("mode", "FAV_ONLY")
        put("baseMacros", JSONObject().apply {
            put("kcal", baseKcal)
            put("prot", baseProt)
            put("carbs", baseCarbs)
            put("fat", baseFat)
        })
        val ingArr = JSONArray()
        ingredients.forEach { entry ->
            ingArr.put(JSONObject().apply {
                put("id", entry.ingredient.id)
                put("name", entry.ingredient.name)
                put("quantity", entry.quantity)
            })
        }
        put("ingredients", ingArr)
    }.toString(2)
}

fun buildAiMealCatalogPrompt(catalog: List<IngredientRef>): String {
    val catalogLines = catalog.joinToString("\n") { ing ->
        "${ing.id}:${ing.name} (ref: ${formatCleanNumber(ing.referenceAmount)}${ing.unit} -> ${ing.kcal}kcal, ${formatCleanNumber(ing.prot)}P, ${formatCleanNumber(ing.carbs)}G, ${formatCleanNumber(ing.fat)}L)"
    }

    return """
Je t'envoie la photo (ou la description) d'un repas. Estime ce qu'il contient, les quantités en grammes et les macros, puis réponds uniquement avec le JSON décrit plus bas, sans texte autour, pour que je puisse le coller dans mon appli de suivi nutrition.
Utilise en priorité les aliments de mon catalogue (avec leur id). Si un aliment n'y est pas, ajoute-le dans "newIngredients" avec ses valeurs pour 100 g.

Voici le catalogue exact des aliments enregistrés dans mon application Bloom :
$catalogLines

Génère-moi mon repas ou mes nouveaux aliments au format JSON strict suivant :
- "moment" : "Petit-déj", "Midi", "Collation" ou "Soir"
- "favorite" : true si je veux aussi l'ajouter en favori en même temps que ma journée, false sinon
- "mode" : "DAY" (par défaut, pour ma journée) ou "FAV_ONLY" (si je veux uniquement créer un favori sans l'ajouter à ma journée)
- "baseMacros" : macros directes du repas (accepte les flottants pour prot/carbs/fat ; mets 0 partout si tout passe par les ingrédients)
- "newIngredients" : uniquement pour les aliments qui NE SONT PAS encore dans mon catalogue ci-dessus (ils s'ouvriront un par un dans mon appli pour que je les valide)
- "ingredients" : liste des aliments du repas avec leur "id" (ou nom) et leur "quantity"

{
  "name": "Nom du repas",
  "moment": "Petit-déj",
  "favorite": false,
  "mode": "DAY",
  "baseMacros": {
    "kcal": 0,
    "prot": 0.0,
    "carbs": 0.0,
    "fat": 0.0
  },
  "newIngredients": [
    {
      "id": "ing_skyr",
      "name": "Skyr 0%",
      "unit": "g",
      "referenceAmount": 100,
      "kcal": 57,
      "prot": 10.0,
      "carbs": 4.0,
      "fat": 0.2
    }
  ],
  "ingredients": [
    { "id": "ing_oats", "quantity": 60 },
    { "id": "ing_skyr", "quantity": 150 }
  ]
}
    """.trimIndent()
}

// =========================================================================
// 2. PARSEUR HYBRIDE REPAS (JSON + TEXTE LIBRE)
// =========================================================================

object MealImportParser {
    private val validMoments = listOf("Petit-déj", "Midi", "Collation", "Soir")

    private fun normalizeMoment(raw: String): String {
        val lower = raw.trim().lowercase()
        return when {
            "petit" in lower || "dej" in lower || "déj" in lower || "matin" in lower -> "Petit-déj"
            "midi" in lower || "dejeuner" in lower || "déjeuner" in lower -> "Midi"
            "collation" in lower || "gouter" in lower || "goûter" in lower || "snack" in lower -> "Collation"
            "soir" in lower || "diner" in lower || "dîner" in lower -> "Soir"
            raw in validMoments -> raw
            else -> "Petit-déj"
        }
    }

    private fun stripAccents(str: String): String {
        return str.lowercase()
            .replace("é", "e").replace("è", "e").replace("ê", "e")
            .replace("à", "a").replace("â", "a")
            .replace("î", "i").replace("ï", "i")
            .replace("ô", "o").replace("ù", "u").replace("û", "u")
            .replace("ç", "c").replace("œ", "oe")
    }

    fun findBestIngredient(idOrName: String, catalog: List<IngredientRef>): IngredientRef? {
        val clean = idOrName.trim()
        if (clean.isBlank()) return null

        catalog.find { it.id.equals(clean, ignoreCase = true) }?.let { return it }
        catalog.find { it.name.equals(clean, ignoreCase = true) }?.let { return it }

        val normQuery = stripAccents(clean)
        catalog.find { stripAccents(it.name) == normQuery }?.let { return it }

        return catalog.find {
            val normTarget = stripAccents(it.name)
            normTarget.contains(normQuery) || normQuery.contains(normTarget)
        }
    }

    fun parse(rawInput: String, currentCatalog: List<IngredientRef>): ParsedMealImport? {
        val text = rawInput.trim()
        if (text.isBlank()) return null

        val jsonStart = text.indexOf('{')
        val jsonEnd = text.lastIndexOf('}')
        if (jsonStart != -1 && jsonEnd > jsonStart) {
            val candidateJson = text.substring(jsonStart, jsonEnd + 1)
            parseJsonMeal(candidateJson, currentCatalog)?.let { return it }
        }

        return parsePlainTextMeal(text, currentCatalog)
    }

    private fun parseJsonMeal(jsonStr: String, currentCatalog: List<IngredientRef>): ParsedMealImport? {
        return try {
            val root = JSONObject(jsonStr)
            if (root.has("exercises")) return null

            val hasMealKeys = root.has("name") || root.has("moment") ||
                    root.has("baseMacros") || root.has("macros") ||
                    root.has("ingredients") || root.has("newIngredients") ||
                    root.has("kcal") || root.has("prot")
            if (!hasMealKeys) return null

            val rawMoment = root.optString("moment", root.optString("timeLabel", "Petit-déj"))
            val moment = normalizeMoment(rawMoment)
            val name = root.optString("name", root.optString("title", "")).trim()

            val modeStr = root.optString("mode", root.optString("action", "DAY")).uppercase()
            val favOnlyMode = modeStr == "FAV_ONLY" || modeStr == "FAV" || modeStr == "FAVORITE_ONLY"
            val saveAsFavorite = root.optBoolean("favorite", root.optBoolean("addToFavorites", false)) || favOnlyMode

            val macrosObj = root.optJSONObject("baseMacros") ?: root.optJSONObject("macros")
            val baseKcal = macrosObj?.optInt("kcal", 0) ?: root.optInt("kcal", 0)
            val baseProt = (macrosObj?.optDouble("prot", 0.0) ?: root.optDouble("prot", 0.0))
                .let { if (it.isNaN()) 0.0 else it.round1Dec() }
            val baseCarbs = (macrosObj?.optDouble("carbs", 0.0) ?: root.optDouble("carbs", 0.0))
                .let { if (it.isNaN()) 0.0 else it.round1Dec() }
            val baseFat = (macrosObj?.optDouble("fat", 0.0) ?: root.optDouble("fat", 0.0))
                .let { if (it.isNaN()) 0.0 else it.round1Dec() }

            val pendingNewMap = LinkedHashMap<String, PendingIngredientImport>()

            val newIngArr = root.optJSONArray("newIngredients")
            if (newIngArr != null) {
                for (i in 0 until newIngArr.length()) {
                    val o = newIngArr.getJSONObject(i)
                    val newName = o.optString("name").trim()
                    if (newName.isBlank()) continue
                    val newId = o.optString("id").ifBlank { "ing_${UUID.randomUUID()}" }

                    val alreadyInCatalog = findBestIngredient(newId, currentCatalog)
                        ?: findBestIngredient(newName, currentCatalog)

                    if (alreadyInCatalog == null) {
                        val unit = o.optString("unit", "g").let { if (it in listOf("g", "ml", "unité")) it else "g" }
                        val refAmount = o.optDouble("referenceAmount", if (unit == "unité") 1.0 else 100.0)
                            .let { if (it <= 0.0) 100.0 else it }

                        val createdRef = IngredientRef(
                            id = newId,
                            name = newName,
                            unit = unit,
                            referenceAmount = refAmount,
                            kcal = o.optInt("kcal", 0),
                            prot = o.optDouble("prot", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                            carbs = o.optDouble("carbs", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                            fat = o.optDouble("fat", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() }
                        )
                        pendingNewMap[newId] = PendingIngredientImport(
                            ingredient = createdRef,
                            quantityForMeal = o.optDouble("quantity", 0.0).takeIf { !it.isNaN() && it > 0.0 }
                        )
                    }
                }
            }

            val existingEntries = mutableListOf<MealIngredientEntry>()
            val ingArr = root.optJSONArray("ingredients")
            if (ingArr != null) {
                for (i in 0 until ingArr.length()) {
                    val o = ingArr.getJSONObject(i)
                    val idOrName = o.optString("id").ifBlank { o.optString("name") }
                    val qty = o.optDouble("quantity", 0.0)
                    if (qty.isNaN() || qty <= 0.0) continue

                    val matchedExisting = findBestIngredient(idOrName, currentCatalog)
                    if (matchedExisting != null) {
                        val existingIdx = existingEntries.indexOfFirst { it.ingredient.id == matchedExisting.id }
                        if (existingIdx != -1) {
                            val prev = existingEntries[existingIdx]
                            existingEntries[existingIdx] = prev.copy(quantity = (prev.quantity + qty).round1Dec())
                        } else {
                            existingEntries.add(MealIngredientEntry(ingredient = matchedExisting, quantity = qty))
                        }
                        continue
                    }

                    val pendingMatchKey = pendingNewMap.entries.firstOrNull { (_, p) ->
                        p.ingredient.id.equals(idOrName, ignoreCase = true) ||
                                p.ingredient.name.equals(idOrName, ignoreCase = true)
                    }?.key

                    if (pendingMatchKey != null) {
                        val currentPending = pendingNewMap[pendingMatchKey]!!
                        val combinedQty = ((currentPending.quantityForMeal ?: 0.0) + qty).round1Dec()
                        pendingNewMap[pendingMatchKey] = currentPending.copy(quantityForMeal = combinedQty)
                    } else if (o.has("kcal") && o.optString("name").isNotBlank()) {
                        val inlineUnit = o.optString("unit", "g").let { if (it in listOf("g", "ml", "unité")) it else "g" }
                        val inlineRef = o.optDouble("referenceAmount", if (inlineUnit == "unité") 1.0 else 100.0)
                        val inlineId = o.optString("id").ifBlank { "ing_${UUID.randomUUID()}" }
                        val newRef = IngredientRef(
                            id = inlineId,
                            name = o.optString("name").trim(),
                            unit = inlineUnit,
                            referenceAmount = inlineRef,
                            kcal = o.optInt("kcal", 0),
                            prot = o.optDouble("prot", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                            carbs = o.optDouble("carbs", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() },
                            fat = o.optDouble("fat", 0.0).let { if (it.isNaN()) 0.0 else it.round1Dec() }
                        )
                        pendingNewMap[inlineId] = PendingIngredientImport(
                            ingredient = newRef,
                            quantityForMeal = qty
                        )
                    }
                }
            }

            ParsedMealImport(
                name = name,
                moment = moment,
                baseKcal = baseKcal,
                baseProt = baseProt,
                baseCarbs = baseCarbs,
                baseFat = baseFat,
                saveAsFavorite = saveAsFavorite,
                favOnlyMode = favOnlyMode,
                existingIngredients = existingEntries,
                pendingNewIngredients = pendingNewMap.values.toList()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePlainTextMeal(text: String, currentCatalog: List<IngredientRef>): ParsedMealImport? {
        val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        var name = ""
        var moment = "Petit-déj"
        var saveAsFav = false
        var favOnly = false
        var baseKcal = 0
        var baseProt = 0.0
        var baseCarbs = 0.0
        var baseFat = 0.0
        val existingEntries = mutableListOf<MealIngredientEntry>()

        val qtyFirstRegex = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(g|ml|u|unité|unites|unités)?\\s+(?:de\\s+|d')?(.+)$", RegexOption.IGNORE_CASE)
        val nameFirstRegex = Regex("^(.+?)\\s*[:=-]?\\s*(\\d+(?:[.,]\\d+)?)\\s*(g|ml|u|unité|unites|unités)?$", RegexOption.IGNORE_CASE)

        for (rawLine in lines) {
            val line = rawLine.removePrefix("-").removePrefix("•").removePrefix("*").trim()
            val lower = line.lowercase()

            if (lower == "fav" || lower == "favori" || lower == "#fav") {
                saveAsFav = true
                continue
            }
            if (lower == "fav_only" || lower == "favori seul") {
                saveAsFav = true
                favOnly = true
                continue
            }

            val kcalMatch = Regex("(\\d+)\\s*kcal", RegexOption.IGNORE_CASE).find(line)
            val protMatch = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:g\\s*)?(?:prot|p)\\b", RegexOption.IGNORE_CASE).find(line)
            val carbsMatch = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:g\\s*)?(?:gluc|carbs|g)\\b", RegexOption.IGNORE_CASE).find(line)
            val fatMatch = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:g\\s*)?(?:lip|fat|l)\\b", RegexOption.IGNORE_CASE).find(line)

            if (kcalMatch != null || protMatch != null || carbsMatch != null || fatMatch != null) {
                kcalMatch?.groupValues?.get(1)?.toIntOrNull()?.let { baseKcal = it }
                protMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()?.let { baseProt = it.round1Dec() }
                carbsMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()?.let { baseCarbs = it.round1Dec() }
                fatMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()?.let { baseFat = it.round1Dec() }
                continue
            }

            val m1 = qtyFirstRegex.find(line)
            if (m1 != null) {
                val qty = m1.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
                val ingQuery = m1.groupValues[3].trim()
                val matched = findBestIngredient(ingQuery, currentCatalog)
                if (matched != null && qty > 0.0) {
                    val idx = existingEntries.indexOfFirst { it.ingredient.id == matched.id }
                    if (idx != -1) {
                        existingEntries[idx] = existingEntries[idx].copy(quantity = (existingEntries[idx].quantity + qty).round1Dec())
                    } else {
                        existingEntries.add(MealIngredientEntry(ingredient = matched, quantity = qty))
                    }
                    continue
                }
            }

            val m2 = nameFirstRegex.find(line)
            if (m2 != null) {
                val ingQuery = m2.groupValues[1].trim()
                val qty = m2.groupValues[2].replace(',', '.').toDoubleOrNull() ?: 0.0
                val matched = findBestIngredient(ingQuery, currentCatalog)
                if (matched != null && qty > 0.0) {
                    val idx = existingEntries.indexOfFirst { it.ingredient.id == matched.id }
                    if (idx != -1) {
                        existingEntries[idx] = existingEntries[idx].copy(quantity = (existingEntries[idx].quantity + qty).round1Dec())
                    } else {
                        existingEntries.add(MealIngredientEntry(ingredient = matched, quantity = qty))
                    }
                    continue
                }
            }

            if (name.isEmpty()) {
                val normalizedM = normalizeMoment(line)
                if (line.lowercase() in listOf("petit-déj", "petit-dej", "petit dej", "midi", "collation", "soir")) {
                    moment = normalizedM
                } else {
                    name = line
                    moment = normalizeMoment(line)
                }
            }
        }

        val hasData = baseKcal > 0 || baseProt > 0.0 || baseCarbs > 0.0 || baseFat > 0.0 || existingEntries.isNotEmpty()
        if (!hasData) return null

        return ParsedMealImport(
            name = name,
            moment = moment,
            baseKcal = baseKcal,
            baseProt = baseProt,
            baseCarbs = baseCarbs,
            baseFat = baseFat,
            saveAsFavorite = saveAsFav,
            favOnlyMode = favOnly,
            existingIngredients = existingEntries,
            pendingNewIngredients = emptyList()
        )
    }
}

// =========================================================================
// 3. MODALE ÉDITEUR DE CODE REPAS { }
// =========================================================================

@Composable
fun MealCodeEditorDialog(
    currentName: String,
    currentMoment: String,
    baseKcal: Int,
    baseProt: Double,
    baseCarbs: Double,
    baseFat: Double,
    saveAsFavorite: Boolean,
    favOnlyMode: Boolean,
    currentIngredients: List<MealIngredientEntry>,
    ingredientsCatalog: List<IngredientRef>,
    onDismiss: () -> Unit,
    onApplyMealImport: (ParsedMealImport) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    val hasInitialContent = currentName.isNotBlank() ||
            baseKcal > 0 || baseProt > 0.0 || baseCarbs > 0.0 || baseFat > 0.0 ||
            currentIngredients.isNotEmpty()

    var codeText by remember {
        mutableStateOf(
            if (hasInitialContent) {
                serializeMealToJson(
                    name = currentName,
                    moment = currentMoment,
                    baseKcal = baseKcal,
                    baseProt = baseProt,
                    baseCarbs = baseCarbs,
                    baseFat = baseFat,
                    saveAsFavorite = saveAsFavorite,
                    favOnlyMode = favOnlyMode,
                    ingredients = currentIngredients
                )
            } else {
                ""
            }
        )
    }

    val previewMeal by remember(codeText, ingredientsCatalog) {
        derivedStateOf {
            if (codeText.isNotBlank()) MealImportParser.parse(codeText, ingredientsCatalog) else null
        }
    }

    var instructionsCopiedFeedback by remember { mutableStateOf(false) }
    var codeCopiedFeedback by remember { mutableStateOf(false) }
    var parseError by remember { mutableStateOf(false) }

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
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fermer",
                    color = AppColors.KcalGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onDismiss() }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (instructionsCopiedFeedback) AppColors.KcalGreen.copy(alpha = 0.2f)
                                else AppColors.SurfaceLight
                            )
                            .border(
                                width = 1.dp,
                                color = if (instructionsCopiedFeedback) AppColors.KcalGreen else AppColors.ProtOrange.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                val prompt = buildAiMealCatalogPrompt(ingredientsCatalog)
                                clipboardManager.setText(AnnotatedString(prompt))
                                instructionsCopiedFeedback = true
                            }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (instructionsCopiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = "Copier instructions",
                            tint = if (instructionsCopiedFeedback) AppColors.KcalGreen else AppColors.ProtOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (instructionsCopiedFeedback) "Prompt copié !" else "Copier le prompt IA",
                            color = if (instructionsCopiedFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            if (codeText.isBlank()) {
                                onApplyMealImport(
                                    ParsedMealImport(
                                        name = "",
                                        moment = currentMoment,
                                        baseKcal = 0,
                                        baseProt = 0.0,
                                        baseCarbs = 0.0,
                                        baseFat = 0.0,
                                        saveAsFavorite = false,
                                        favOnlyMode = false,
                                        existingIngredients = emptyList(),
                                        pendingNewIngredients = emptyList()
                                    )
                                )
                                onDismiss()
                            } else {
                                val parsed = previewMeal ?: MealImportParser.parse(codeText, ingredientsCatalog)
                                if (parsed != null) {
                                    onApplyMealImport(parsed)
                                    onDismiss()
                                } else {
                                    parseError = true
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = "Appliquer",
                            color = Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ÉDITEUR DE CODE / REPAS",
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.SurfaceLight)
                                .clickable {
                                    val clip = clipboardManager.getText()?.text ?: ""
                                    if (clip.isNotBlank()) {
                                        codeText = clip
                                        parseError = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = AppColors.KcalGreen, modifier = Modifier.size(14.dp))
                            Text("Coller", color = AppColors.KcalGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        if (codeText.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppColors.SurfaceLight)
                                    .clickable {
                                        clipboardManager.setText(AnnotatedString(codeText))
                                        codeCopiedFeedback = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (codeCopiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = if (codeCopiedFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (codeCopiedFeedback) "Copié" else "Copier",
                                    color = if (codeCopiedFeedback) AppColors.KcalGreen else AppColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AppColors.SurfaceLight)
                                    .clickable {
                                        codeText = ""
                                        parseError = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Effacer", color = AppColors.DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (parseError) {
                    Text(
                        text = "Aucun repas ou ingrédient reconnu. Vérifie le format JSON ou copie les instructions.",
                        color = AppColors.DangerRed,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (previewMeal != null) 0.48f else 1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.Surface)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    if (codeText.isEmpty()) {
                        Text(
                            text = """
Comment faire :
1. Appuie sur « Copier le prompt IA » en haut.
2. Colle-le dans ChatGPT ou Claude avec la photo de ton repas.
3. Copie la réponse, reviens ici et appuie sur « Coller ».

Exemple de réponse :
{
  "name": "Porridge Whey",
  "moment": "Petit-déj",
  "favorite": true,
  "mode": "DAY",
  "baseMacros": { "kcal": 0, "prot": 0.0, "carbs": 0.0, "fat": 0.0 },
  "ingredients": [
    { "id": "ing_oats", "quantity": 70 },
    { "id": "ing_whey", "quantity": 30 },
    { "id": "ing_milk_semi", "quantity": 200 }
  ]
}
                            """.trimIndent(),
                            color = AppColors.TextSecondary.copy(alpha = 0.45f),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp
                        )
                    }

                    BasicTextField(
                        value = codeText,
                        onValueChange = {
                            codeText = it
                            parseError = false
                        },
                        textStyle = TextStyle(
                            color = AppColors.TextPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp
                        ),
                        cursorBrush = SolidColor(AppColors.KcalGreen),
                        modifier = Modifier.fillMaxSize()
                    )
                }

                previewMeal?.let { meal ->
                    HorizontalDivider(color = AppColors.Border)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val titleTxt = meal.name.ifBlank { meal.moment }
                            Text(
                                text = "Aperçu : $titleTxt (${meal.moment})",
                                color = AppColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${meal.totalKcal} kcal • ${formatCleanNumber(meal.totalProt)}P ${formatCleanNumber(meal.totalCarbs)}G ${formatCleanNumber(meal.totalFat)}L",
                                color = AppColors.KcalGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (meal.favOnlyMode) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppColors.ProtOrange.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("★ Favori seul", color = AppColors.ProtOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else if (meal.saveAsFavorite) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppColors.ProtOrange.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("★ + Jour", color = AppColors.ProtOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (meal.pendingNewIngredients.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppColors.CarbsBlue.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${meal.pendingNewIngredients.size} nouv. à valider",
                                        color = AppColors.CarbsBlue,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(0.52f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (meal.baseKcal > 0 || meal.baseProt > 0.0 || meal.baseCarbs > 0.0 || meal.baseFat > 0.0) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AppColors.Surface)
                                        .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Macros directes", color = AppColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${meal.baseKcal} kcal • ${formatCleanNumber(meal.baseProt)}P ${formatCleanNumber(meal.baseCarbs)}G ${formatCleanNumber(meal.baseFat)}L",
                                        color = AppColors.CarbsBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        items(meal.existingIngredients, key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AppColors.Surface)
                                    .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.ingredient.name,
                                        color = AppColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

                        items(meal.pendingNewIngredients, key = { it.ingredient.id }) { pending ->
                            val ing = pending.ingredient
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AppColors.Surface)
                                    .border(1.dp, AppColors.CarbsBlue.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "✨ ${ing.name} (à valider)",
                                        color = AppColors.CarbsBlue,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Ref ${formatCleanNumber(ing.referenceAmount)}${ing.unit} : ${ing.kcal} kcal • ${formatCleanNumber(ing.prot)}P ${formatCleanNumber(ing.carbs)}G ${formatCleanNumber(ing.fat)}L",
                                        color = AppColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                if (pending.quantityForMeal != null && pending.quantityForMeal > 0.0) {
                                    Text(
                                        text = "${formatCleanNumber(pending.quantityForMeal)} ${ing.unit}",
                                        color = AppColors.ProtOrange,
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
    }
}

// =========================================================================
// 4. SÉLECTEUR D'ALIMENTS MULTI-SÉLECTION AVEC QUANTITÉ DIRECTE (IDÉE A)
// =========================================================================

@Composable
fun IngredientPickerDialog(
    ingredientsCatalog: List<IngredientRef>,
    onDismiss: () -> Unit,
    onCreateNewIngredient: () -> Unit,
    onInspectIngredient: (IngredientRef) -> Unit,
    onIngredientsSelected: (List<MealIngredientEntry>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedUnitFilter by remember { mutableStateOf<String?>(null) }

    var selectedQtyMap by remember { mutableStateOf(emptyMap<String, String>()) }

    val unitFilters = listOf(
        null to "Tous",
        "g" to "100g",
        "ml" to "100ml",
        "unité" to "Unité"
    )

    val filteredCatalog = remember(searchQuery, selectedUnitFilter, ingredientsCatalog) {
        ingredientsCatalog.filter { ing ->
            val qMatch = searchQuery.isBlank() || ing.name.contains(searchQuery, ignoreCase = true)
            val uMatch = selectedUnitFilter == null || ing.unit == selectedUnitFilter
            qMatch && uMatch
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColors.Background)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // BARRE SUPÉRIEURE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.Surface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Annuler",
                        color = AppColors.KcalGreen,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onDismiss() }
                    )
                    Text(
                        text = "Ajouter un Aliment",
                        color = AppColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "+ Créer",
                        color = AppColors.ProtOrange,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clickable { onCreateNewIngredient() }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // BARRE DE RECHERCHE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.Surface)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = AppColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Chercher un aliment...",
                                color = AppColors.TextSecondary,
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = TextStyle(fontFamily = BloomFontFamily, color = AppColors.TextPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(AppColors.KcalGreen),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Effacer",
                            tint = AppColors.TextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // FILTRES D'UNITÉ
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(unitFilters) { (unitKey, label) ->
                        val isSelected = selectedUnitFilter == unitKey
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) AppColors.KcalGreen else AppColors.Surface)
                                .border(
                                    1.dp,
                                    if (isSelected) AppColors.KcalGreen else AppColors.Border,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedUnitFilter = unitKey }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else AppColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // LISTE DES ALIMENTS
                if (filteredCatalog.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Aucun aliment trouvé.",
                                color = AppColors.TextSecondary,
                                fontSize = 14.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(AppColors.ProtOrange.copy(alpha = 0.2f))
                                    .border(1.dp, AppColors.ProtOrange, RoundedCornerShape(10.dp))
                                    .clickable { onCreateNewIngredient() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "+ Créer \"${searchQuery.ifBlank { "un aliment" }}\"",
                                    color = AppColors.ProtOrange,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(
                            bottom = if (selectedQtyMap.isNotEmpty()) 88.dp else 20.dp
                        )
                    ) {
                        items(filteredCatalog, key = { it.id }) { ing ->
                            val isSelected = ing.id in selectedQtyMap
                            val currentQtyText = selectedQtyMap[ing.id] ?: ""
                            val defaultQtyStr = when (ing.unit) {
                                "ml" -> "200"
                                "g" -> "30"
                                else -> "1"
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) AppColors.KcalGreen.copy(alpha = 0.14f)
                                        else Color.Transparent
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedQtyMap = if (isSelected) {
                                                selectedQtyMap - ing.id
                                            } else {
                                                selectedQtyMap + (ing.id to defaultQtyStr)
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.size(44.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape)
                                                .background(AppColors.SurfaceLight)
                                                .border(
                                                    1.dp,
                                                    if (isSelected) AppColors.KcalGreen else AppColors.Border,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val refLabel = if (ing.unit == "unité") "1u" else "${ing.referenceAmount.toInt()}${ing.unit}"
                                            Text(
                                                text = refLabel,
                                                color = if (isSelected) AppColors.KcalGreen else AppColors.ProtOrange,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }

                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(AppColors.KcalGreen),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Sélectionné",
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ing.name,
                                            color = AppColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${ing.kcal} kcal • ${formatCleanNumber(ing.prot)}P • ${formatCleanNumber(ing.carbs)}G • ${formatCleanNumber(ing.fat)}L",
                                            color = AppColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    }

                                    if (isSelected) {
                                        Row(
                                            modifier = Modifier
                                                .width(78.dp)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(AppColors.Background)
                                                .border(1.dp, AppColors.KcalGreen, RoundedCornerShape(9.dp))
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BasicTextField(
                                                value = currentQtyText,
                                                onValueChange = { input ->
                                                    val filtered = buildString {
                                                        var hasSep = false
                                                        for (ch in input) {
                                                            if (ch.isDigit()) append(ch)
                                                            else if ((ch == '.' || ch == ',') && !hasSep) {
                                                                append(ch)
                                                                hasSep = true
                                                            }
                                                        }
                                                    }
                                                    selectedQtyMap = selectedQtyMap + (ing.id to filtered)
                                                },
                                                textStyle = TextStyle(fontFamily = BloomFontFamily, 
                                                    color = AppColors.TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    textAlign = TextAlign.Center
                                                ),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                cursorBrush = SolidColor(AppColors.KcalGreen),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = ing.unit,
                                                color = AppColors.KcalGreen,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(AppColors.SurfaceLight)
                                            .clickable { onInspectIngredient(ing) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "i",
                                            color = AppColors.TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                HorizontalDivider(color = AppColors.Border.copy(alpha = 0.5f), thickness = 0.8.dp)
                            }
                        }
                    }
                }
            }

            if (selectedQtyMap.isNotEmpty()) {
                val count = selectedQtyMap.size
                val btnLabel = if (count == 1) "Ajouter 1 aliment" else "Ajouter $count aliments"

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Button(
                        onClick = {
                            val entries = selectedQtyMap.mapNotNull { (ingId, qtyStr) ->
                                val ing = ingredientsCatalog.find { it.id == ingId } ?: return@mapNotNull null
                                val fallbackQty = when (ing.unit) {
                                    "ml" -> 200.0
                                    "g" -> 30.0
                                    else -> 1.0
                                }
                                val qty = qtyStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: fallbackQty
                                MealIngredientEntry(ingredient = ing, quantity = qty)
                            }
                            onIngredientsSelected(entries)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.KcalGreen)
                    ) {
                        Text(
                            text = btnLabel,
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}