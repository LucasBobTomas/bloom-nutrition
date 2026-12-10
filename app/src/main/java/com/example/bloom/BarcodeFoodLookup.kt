package com.example.bloom

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Valeurs nutritionnelles d'un produit scanné, pour 100 g ou 100 ml. */
data class ScannedFood(
    val barcode: String,
    val name: String,
    val unit: String, // "g" ou "ml"
    val kcal: Int,
    val prot: Double,
    val carbs: Double,
    val fat: Double
)

sealed class BarcodeLookupResult {
    data class Found(val food: ScannedFood) : BarcodeLookupResult()
    data class NotFound(val barcode: String) : BarcodeLookupResult()
    data class Error(val message: String) : BarcodeLookupResult()
}

object BarcodeFoodLookup {

    /**
     * Ouvre le scanner de Google Play services (aucune permission caméra à gérer)
     * et renvoie le code lu, ou null si l'utilisateur annule.
     */
    fun startScan(context: Context, onResult: (String?) -> Unit, onError: (String) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E
            )
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(context, options)
            .startScan()
            .addOnSuccessListener { barcode -> onResult(barcode.rawValue) }
            .addOnCanceledListener { onResult(null) }
            .addOnFailureListener { e -> onError(e.message ?: "Scanner indisponible") }
    }

    /** Cherche le produit dans Open Food Facts (base publique et gratuite). */
    suspend fun lookup(barcode: String): BarcodeLookupResult = withContext(Dispatchers.IO) {
        val code = barcode.filter { it.isDigit() }
        if (code.isEmpty()) return@withContext BarcodeLookupResult.NotFound(barcode)
        try {
            val url = URL(
                "https://world.openfoodfacts.org/api/v2/product/$code.json" +
                    "?fields=product_name_fr,product_name,brands,quantity,product_quantity_unit,nutriments"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Bloom/1.0 (Android; usage personnel)")
            }
            try {
                if (conn.responseCode == 404) return@withContext BarcodeLookupResult.NotFound(code)
                if (conn.responseCode !in 200..299) {
                    return@withContext BarcodeLookupResult.Error("Serveur indisponible (${conn.responseCode})")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                parse(code, body)
            } finally {
                conn.disconnect()
            }
        } catch (e: java.io.IOException) {
            BarcodeLookupResult.Error("Pas de connexion internet")
        } catch (e: Exception) {
            BarcodeLookupResult.Error("Réponse illisible")
        }
    }

    internal fun parse(code: String, body: String): BarcodeLookupResult {
        val root = JSONObject(body)
        if (root.optInt("status", 0) != 1) return BarcodeLookupResult.NotFound(code)
        val product = root.optJSONObject("product") ?: return BarcodeLookupResult.NotFound(code)
        val n = product.optJSONObject("nutriments") ?: JSONObject()

        fun num(key: String): Double? =
            if (n.has(key) && !n.isNull(key)) n.optDouble(key).takeIf { !it.isNaN() } else null

        val kcal = num("energy-kcal_100g") ?: num("energy_100g")?.let { it / 4.184 }
        val prot = num("proteins_100g")
        val carbs = num("carbohydrates_100g")
        val fat = num("fat_100g")
        if (kcal == null && prot == null && carbs == null && fat == null) {
            return BarcodeLookupResult.NotFound(code)
        }

        val baseName = product.optString("product_name_fr").ifBlank { product.optString("product_name") }.trim()
        val brand = product.optString("brands").split(',').firstOrNull()?.trim().orEmpty()
        val name = when {
            baseName.isNotEmpty() && brand.isNotEmpty() && !baseName.contains(brand, ignoreCase = true) -> "$baseName ($brand)"
            baseName.isNotEmpty() -> baseName
            brand.isNotEmpty() -> brand
            else -> "Produit $code"
        }

        val qtyUnit = product.optString("product_quantity_unit").lowercase()
        val qtyText = product.optString("quantity").lowercase()
        val isLiquid = qtyUnit == "ml" || Regex("""\d\s*(ml|cl|l)\b""").containsMatchIn(qtyText)

        return BarcodeLookupResult.Found(
            ScannedFood(
                barcode = code,
                name = name,
                unit = if (isLiquid) "ml" else "g",
                kcal = (kcal ?: 0.0).let { Math.round(it).toInt() },
                prot = (prot ?: 0.0).round1Dec(),
                carbs = (carbs ?: 0.0).round1Dec(),
                fat = (fat ?: 0.0).round1Dec()
            )
        )
    }
}
